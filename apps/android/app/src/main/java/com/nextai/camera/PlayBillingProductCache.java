package com.nextai.camera;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.ProductDetailsResponseListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryProductDetailsResult;
import com.nextai.camera.ui.paywall.SubscriptionPricingFormatter.LiveOfferPricing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe cache & offer selector for live Google Play Billing ProductDetails.
 * Ensures the exact localized price, currency, billing period, and offerToken
 * displayed on the Paywall match Google Play's checkout sheet 1:1.
 */
public final class PlayBillingProductCache {

    private static final String TAG = "PlayBilling910";
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static final String[] PLUS_SUBS_SKUS = new String[] {
        PlayBillingCatalog.SKU_PLUS_ANNUAL,
        PlayBillingCatalog.SKU_PLUS_MONTHLY,
        PlayBillingCatalog.SKU_PLUS_WEEKLY
    };

    private static final Map<String, ProductDetails> PRODUCT_CACHE =
            new ConcurrentHashMap<String, ProductDetails>();
    private static final Map<String, LiveOfferPricing> PRICING_CACHE =
            new ConcurrentHashMap<String, LiveOfferPricing>();

    public interface PricingCallback {
        void onPricingLoaded(Map<String, LiveOfferPricing> livePricingByProductId);
        void onPricingUnavailable(String reason);
    }

    private PlayBillingProductCache() {
    }

    public static void clear() {
        PRODUCT_CACHE.clear();
        PRICING_CACHE.clear();
    }

    public static ProductDetails getCachedProduct(String productId) {
        return productId != null ? PRODUCT_CACHE.get(productId) : null;
    }

    public static LiveOfferPricing getCachedPricing(String productId) {
        return productId != null ? PRICING_CACHE.get(productId) : null;
    }

    public static boolean hasAllPlusPricingCached() {
        for (String sku : PLUS_SUBS_SKUS) {
            if (!PRICING_CACHE.containsKey(sku)) {
                return false;
            }
        }
        return true;
    }

    public static Map<String, LiveOfferPricing> snapshotPricing() {
        return new HashMap<String, LiveOfferPricing>(PRICING_CACHE);
    }

    public static void queryPlusSubscriptions(BillingClient client, final PricingCallback callback) {
        if (client == null || !client.isReady()) {
            postUnavailable(callback, "Google Play Billing client not ready");
            return;
        }
        List<QueryProductDetailsParams.Product> products =
                new ArrayList<QueryProductDetailsParams.Product>(PLUS_SUBS_SKUS.length);
        for (String sku : PLUS_SUBS_SKUS) {
            products.add(QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(sku)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build());
        }
        QueryProductDetailsParams params = QueryProductDetailsParams.newBuilder()
                .setProductList(products)
                .build();
        client.queryProductDetailsAsync(params, new ProductDetailsResponseListener() {
            @Override
            public void onProductDetailsResponse(BillingResult br, QueryProductDetailsResult result) {
                handleBatchResponse(br, result, callback);
            }
        });
    }

    public static ProductDetails.SubscriptionOfferDetails selectBestOffer(
            List<ProductDetails.SubscriptionOfferDetails> offers, String expectedBasePlan) {
        if (offers == null || offers.isEmpty()) {
            return null;
        }
        ProductDetails.SubscriptionOfferDetails trialOffer = null;
        ProductDetails.SubscriptionOfferDetails introOffer = null;
        ProductDetails.SubscriptionOfferDetails baseOffer = null;
        for (ProductDetails.SubscriptionOfferDetails offer : offers) {
            if (offer == null || offer.getOfferToken() == null || offer.getOfferToken().isEmpty()) {
                continue;
            }
            boolean baseMatches = expectedBasePlan == null || expectedBasePlan.isEmpty()
                    || expectedBasePlan.equalsIgnoreCase(offer.getBasePlanId());
            if (!baseMatches) {
                continue;
            }
            List<ProductDetails.PricingPhase> phases = extractPhases(offer);
            if (hasZeroPricePhase(phases) && trialOffer == null) {
                trialOffer = offer;
            } else if (offer.getOfferId() != null && !offer.getOfferId().isEmpty() && introOffer == null) {
                introOffer = offer;
            } else if (baseOffer == null) {
                baseOffer = offer;
            }
        }
        if (trialOffer != null) return trialOffer;
        if (introOffer != null) return introOffer;
        if (baseOffer != null) return baseOffer;
        return offers.get(0);
    }

    public static LiveOfferPricing extractLivePricing(ProductDetails pd) {
        if (pd == null) return null;
        String productId = pd.getProductId();
        String expectedBasePlan = PlayBillingCatalog.getBasePlanId(productId);
        ProductDetails.SubscriptionOfferDetails offer =
                selectBestOffer(pd.getSubscriptionOfferDetails(), expectedBasePlan);
        if (offer == null) return null;

        List<ProductDetails.PricingPhase> phases = extractPhases(offer);
        if (phases.isEmpty()) return null;

        ProductDetails.PricingPhase recurring = phases.get(phases.size() - 1);
        String trialIso = "";
        String introFormatted = "";
        String introIso = "";
        for (int i = 0; i < phases.size() - 1; i++) {
            ProductDetails.PricingPhase p = phases.get(i);
            if (p.getPriceAmountMicros() == 0L && trialIso.isEmpty()) {
                trialIso = safe(p.getBillingPeriod());
            } else if (p.getPriceAmountMicros() > 0L
                    && p.getPriceAmountMicros() < recurring.getPriceAmountMicros()
                    && introFormatted.isEmpty()) {
                introFormatted = safe(p.getFormattedPrice());
                introIso = safe(p.getBillingPeriod());
            }
        }
        return new LiveOfferPricing(
                productId,
                safe(offer.getBasePlanId()),
                safe(pd.getName()),
                safe(offer.getOfferToken()),
                safe(recurring.getFormattedPrice()),
                safe(recurring.getPriceCurrencyCode()),
                recurring.getPriceAmountMicros(),
                safe(recurring.getBillingPeriod()),
                trialIso,
                introFormatted,
                introIso);
    }

    private static void handleBatchResponse(BillingResult br, QueryProductDetailsResult result,
                                            final PricingCallback callback) {
        if (br.getResponseCode() != BillingClient.BillingResponseCode.OK) {
            String reason = "Query subscriptions failed (" + br.getResponseCode() + "): "
                    + br.getDebugMessage();
            Log.w(TAG, reason);
            postUnavailable(callback, reason);
            return;
        }
        List<ProductDetails> list = result != null ? result.getProductDetailsList() : null;
        if (list == null || list.isEmpty()) {
            Log.w(TAG, "Google Play returned 0 subscription products");
            postUnavailable(callback, "No subscription products returned by Google Play");
            return;
        }
        for (ProductDetails pd : list) {
            if (pd == null) continue;
            PRODUCT_CACHE.put(pd.getProductId(), pd);
            LiveOfferPricing live = extractLivePricing(pd);
            if (live != null) {
                PRICING_CACHE.put(pd.getProductId(), live);
                Log.i(TAG, "Live Play SKU " + live.productId + " (" + live.basePlanId + "): "
                        + live.formattedPrice + "/" + live.billingPeriodIso
                        + " currency=" + live.currencyCode + " trial=" + live.trialPeriodIso);
            }
        }
        final Map<String, LiveOfferPricing> snap = snapshotPricing();
        if (snap.isEmpty()) {
            postUnavailable(callback, "Subscription offers missing pricing phases");
            return;
        }
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onPricingLoaded(snap);
            }
        });
    }

    private static List<ProductDetails.PricingPhase> extractPhases(
            ProductDetails.SubscriptionOfferDetails offer) {
        if (offer == null || offer.getPricingPhases() == null
                || offer.getPricingPhases().getPricingPhaseList() == null) {
            return Collections.emptyList();
        }
        return offer.getPricingPhases().getPricingPhaseList();
    }

    private static boolean hasZeroPricePhase(List<ProductDetails.PricingPhase> phases) {
        for (ProductDetails.PricingPhase phase : phases) {
            if (phase != null && phase.getPriceAmountMicros() == 0L) {
                return true;
            }
        }
        return false;
    }

    private static void postUnavailable(final PricingCallback callback, final String reason) {
        if (callback == null) return;
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                callback.onPricingUnavailable(reason);
            }
        });
    }

    private static String safe(String s) {
        return s != null ? s : "";
    }
}
