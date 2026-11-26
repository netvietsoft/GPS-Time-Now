package com.nextai.camera;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.AcknowledgePurchaseResponseListener;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.ProductDetailsResponseListener;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesResponseListener;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryProductDetailsResult;
import com.android.billingclient.api.QueryPurchasesParams;

import com.nextai.camera.ui.paywall.SubscriptionPricingFormatter.LiveOfferPricing;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Production Google Play Billing Library v9.1.0 Client & Subscription Manager.
 * Never grants entitlements offline or logs mock purchases.
 */
public final class PlayBillingManager {

    public static final String TAG = "PlayBilling910";
    public static final String BILLING_CLIENT_VERSION = "9.1.0";

    public static final String SKU_PLUS_ANNUAL = PlayBillingCatalog.SKU_PLUS_ANNUAL;
    public static final String SKU_PLUS_MONTHLY = PlayBillingCatalog.SKU_PLUS_MONTHLY;
    public static final String SKU_PLUS_LIFETIME = PlayBillingCatalog.SKU_PLUS_LIFETIME;
    public static final String SKU_PLUS_WEEKLY = PlayBillingCatalog.SKU_PLUS_WEEKLY;
    public static final String SKU_BIZ_ANNUAL = PlayBillingCatalog.SKU_BIZ_ANNUAL;
    public static final String SKU_BIZ_MONTHLY = PlayBillingCatalog.SKU_BIZ_MONTHLY;
    public static final String SKU_BIZ_ENTERPRISE = PlayBillingCatalog.SKU_BIZ_ENTERPRISE;

    public interface PurchaseCallback {
        void onPurchaseSuccess(String productId, String orderId);
        void onPurchaseError(String errorMsg);
    }

    public interface RestoreCallback {
        void onRestoreSuccess(String productId);
        void onNoPurchaseFound();
        void onRestoreError(String errorMsg);
    }

    public interface EntitlementSyncCallback {
        void onEntitlementSynced(boolean hasActiveVip, String activeProductId);
    }

    private interface ConnectionCallback {
        void onConnected();
        void onUnavailable(String reason);
    }

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static volatile BillingClient sBillingClient;
    private static volatile PurchaseCallback sPendingCallback;

    private static final PurchasesUpdatedListener PURCHASES_LISTENER = new PurchasesUpdatedListener() {
        @Override
        public void onPurchasesUpdated(BillingResult billingResult, List<Purchase> purchases) {
            handlePurchasesUpdated(billingResult, purchases);
        }
    };

    private PlayBillingManager() {
    }

    public static synchronized void init(Context context) {
        if (context == null || sBillingClient != null) {
            return;
        }
        Context appCtx = context.getApplicationContext();
        PendingPurchasesParams pendingParams = PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build();
        sBillingClient = BillingClient.newBuilder(appCtx)
                .setListener(PURCHASES_LISTENER)
                .enablePendingPurchases(pendingParams)
                .enableAutoServiceReconnection()
                .build();
        ensureConnected(appCtx, null);
    }

    public static void shutdown() {
        BillingClient client = sBillingClient;
        sBillingClient = null;
        sPendingCallback = null;
        PlayBillingProductCache.clear();
        if (client == null) {
            return;
        }
        try {
            client.endConnection();
        } catch (Throwable t) {
            Log.w(TAG, "endConnection warning: " + t.getMessage(), t);
        }
    }

    public static void loadPlusSubscriptionPricing(final Context context,
                                                   final PlayBillingProductCache.PricingCallback callback) {
        if (PlayBillingProductCache.hasAllPlusPricingCached()) {
            final Map<String, LiveOfferPricing> cached = PlayBillingProductCache.snapshotPricing();
            MAIN_HANDLER.post(new Runnable() {
                @Override
                public void run() {
                    if (callback != null) callback.onPricingLoaded(cached);
                }
            });
            return;
        }
        if (context == null) {
            if (callback != null) callback.onPricingUnavailable("Context unavailable");
            return;
        }
        init(context);
        ensureConnected(context, new ConnectionCallback() {
            @Override
            public void onConnected() {
                PlayBillingProductCache.queryPlusSubscriptions(sBillingClient, callback);
            }

            @Override
            public void onUnavailable(String reason) {
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (callback != null) callback.onPricingUnavailable(reason);
                    }
                });
            }
        });
    }

    public static String getProductId(boolean isBusiness, int skuIndex) {
        return PlayBillingCatalog.getProductId(isBusiness, skuIndex);
    }

    public static double getPriceUsdForProduct(String productId) {
        return PlayBillingCatalog.getPriceUsdForProduct(productId);
    }

    public static String getBillingLibraryStatus(Context ctx) {
        init(ctx);
        boolean ready = sBillingClient != null && sBillingClient.isReady();
        return "Google Play Billing Library v" + BILLING_CLIENT_VERSION
                + (ready ? " (Connected)" : " (Connecting / Play Store Unavailable)");
    }

    public static void launchBillingFlow(final Activity activity, final boolean isBusiness,
                                         final int skuIndex, final PurchaseCallback callback) {
        if (activity == null || activity.isFinishing()) {
            notifyError(callback, "Activity unavailable for billing");
            return;
        }
        init(activity);
        final String productId = PlayBillingCatalog.getProductId(isBusiness, skuIndex);
        final String productType = resolveProductType(productId);
        ensureConnected(activity, new ConnectionCallback() {
            @Override
            public void onConnected() {
                queryAndLaunchProduct(activity, productId, productType, callback);
            }

            @Override
            public void onUnavailable(String reason) {
                notifyError(callback, reason);
            }
        });
    }

    public static void restorePurchases(final Context context, final RestoreCallback callback) {
        if (context == null) {
            postRestoreError(callback, "Context unavailable");
            return;
        }
        init(context);
        ensureConnected(context, new ConnectionCallback() {
            @Override
            public void onConnected() {
                queryActivePurchases(BillingClient.ProductType.SUBS, callback, true);
            }

            @Override
            public void onUnavailable(String reason) {
                postRestoreError(callback, reason);
            }
        });
    }

    /**
     * Silently verifies active VIP entitlements against Google Play on app launch.
     * Leaves local state unchanged if Play Store is offline/unavailable so offline VIP users are unaffected.
     */
    public static void syncActiveEntitlements(Context context, final EntitlementSyncCallback callback) {
        if (context == null || callback == null) {
            return;
        }
        restorePurchases(context, new RestoreCallback() {
            @Override
            public void onRestoreSuccess(String productId) {
                callback.onEntitlementSynced(true, productId);
            }

            @Override
            public void onNoPurchaseFound() {
                callback.onEntitlementSynced(false, null);
            }

            @Override
            public void onRestoreError(String errorMsg) {
                Log.w(TAG, "Silent entitlement sync skipped (Play unavailable): " + errorMsg);
            }
        });
    }

    private static void ensureConnected(Context ctx, final ConnectionCallback callback) {
        if (sBillingClient == null) {
            init(ctx);
        }
        final BillingClient client = sBillingClient;
        if (client == null) {
            if (callback != null) callback.onUnavailable("BillingClient init failed");
            return;
        }
        if (client.isReady()) {
            if (callback != null) callback.onConnected();
            return;
        }
        client.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(BillingResult result) {
                if (result.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                    Log.i(TAG, "BillingClient v" + BILLING_CLIENT_VERSION + " connected");
                    PlayBillingProductCache.queryPlusSubscriptions(sBillingClient, null);
                    if (callback != null) callback.onConnected();
                    return;
                }
                String reason = "Billing unavailable (" + result.getResponseCode() + "): "
                        + result.getDebugMessage();
                Log.w(TAG, reason);
                if (callback != null) callback.onUnavailable(reason);
            }

            @Override
            public void onBillingServiceDisconnected() {
                Log.w(TAG, "Billing service disconnected");
            }
        });
    }

    private static void queryAndLaunchProduct(final Activity activity, final String productId,
                                              final String productType, final PurchaseCallback callback) {
        BillingClient client = sBillingClient;
        if (client == null || !client.isReady()) {
            notifyError(callback, "Google Play Billing not ready");
            return;
        }
        ProductDetails cached = PlayBillingProductCache.getCachedProduct(productId);
        if (cached != null) {
            String expectedBasePlan = PlayBillingCatalog.getBasePlanId(productId);
            final BillingFlowParams flowParams = buildBillingFlowParams(cached, productType, expectedBasePlan);
            MAIN_HANDLER.post(new Runnable() {
                @Override
                public void run() {
                    launchUiFlow(activity, flowParams, callback);
                }
            });
            return;
        }
        QueryProductDetailsParams.Product product = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(productType)
                .build();
        QueryProductDetailsParams params = QueryProductDetailsParams.newBuilder()
                .setProductList(Collections.singletonList(product))
                .build();
        client.queryProductDetailsAsync(params, new ProductDetailsResponseListener() {
            @Override
            public void onProductDetailsResponse(BillingResult br, QueryProductDetailsResult result) {
                handleProductDetails(activity, productId, productType, br, result, callback);
            }
        });
    }

    private static void handleProductDetails(final Activity activity, String productId, String productType,
                                             BillingResult br, QueryProductDetailsResult result,
                                             final PurchaseCallback callback) {
        if (br.getResponseCode() != BillingClient.BillingResponseCode.OK) {
            notifyError(callback, "Product lookup failed (" + br.getResponseCode() + "): " + br.getDebugMessage());
            return;
        }
        List<ProductDetails> detailsList = result != null ? result.getProductDetailsList() : null;
        if (detailsList == null || detailsList.isEmpty()) {
            notifyError(callback, "SKU not configured on Google Play Console: " + productId);
            return;
        }
        ProductDetails pd = detailsList.get(0);
        String expectedBasePlan = PlayBillingCatalog.getBasePlanId(productId);
        final BillingFlowParams flowParams = buildBillingFlowParams(pd, productType, expectedBasePlan);
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                launchUiFlow(activity, flowParams, callback);
            }
        });
    }

    private static BillingFlowParams buildBillingFlowParams(ProductDetails pd, String productType,
                                                            String expectedBasePlan) {
        BillingFlowParams.ProductDetailsParams.Builder pdBuilder =
                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd);
        if (BillingClient.ProductType.SUBS.equals(productType)) {
            ProductDetails.SubscriptionOfferDetails bestOffer =
                    PlayBillingProductCache.selectBestOffer(pd.getSubscriptionOfferDetails(), expectedBasePlan);
            if (bestOffer != null && bestOffer.getOfferToken() != null && !bestOffer.getOfferToken().isEmpty()) {
                pdBuilder.setOfferToken(bestOffer.getOfferToken());
            }
        }
        return BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(Collections.singletonList(pdBuilder.build()))
                .build();
    }

    private static void launchUiFlow(Activity activity, BillingFlowParams flowParams, PurchaseCallback callback) {
        BillingClient client = sBillingClient;
        if (client == null || activity.isFinishing()) {
            notifyError(callback, "Activity closed before Play Billing sheet opened");
            return;
        }
        sPendingCallback = callback;
        BillingResult launchResult = client.launchBillingFlow(activity, flowParams);
        if (launchResult.getResponseCode() != BillingClient.BillingResponseCode.OK) {
            sPendingCallback = null;
            notifyError(callback, "Unable to open Google Play Billing ("
                    + launchResult.getResponseCode() + "): " + launchResult.getDebugMessage());
        }
    }

    private static void handlePurchasesUpdated(BillingResult billingResult, List<Purchase> purchases) {
        PurchaseCallback callback = sPendingCallback;
        sPendingCallback = null;
        int code = billingResult.getResponseCode();
        if (code == BillingClient.BillingResponseCode.USER_CANCELED) {
            notifyError(callback, "Purchase cancelled");
            return;
        }
        if (code != BillingClient.BillingResponseCode.OK || purchases == null || purchases.isEmpty()) {
            notifyError(callback, "Purchase failed (" + code + "): " + billingResult.getDebugMessage());
            return;
        }
        for (Purchase purchase : purchases) {
            processVerifiedPurchase(purchase, callback);
        }
    }

    private static void processVerifiedPurchase(Purchase purchase, final PurchaseCallback callback) {
        if (purchase.getPurchaseState() != Purchase.PurchaseState.PURCHASED) {
            notifyError(callback, "Purchase pending verification");
            return;
        }
        List<String> products = purchase.getProducts();
        final String productId = (products != null && !products.isEmpty()) ? products.get(0) : SKU_PLUS_ANNUAL;
        final String orderId = purchase.getOrderId() != null ? purchase.getOrderId() : "";
        acknowledgeIfNeeded(purchase);
        LiveOfferPricing live = PlayBillingProductCache.getCachedPricing(productId);
        double loggedPrice = (live != null && live.priceAmountMicros > 0L)
                ? (live.priceAmountMicros / 1_000_000.0)
                : PlayBillingCatalog.getPriceUsdForProduct(productId);
        String loggedCurrency = (live != null && !live.currencyCode.isEmpty()) ? live.currencyCode : "USD";
        FacebookAnalyticsManager.logPurchase(productId, loggedPrice, loggedCurrency, orderId);
        Log.i(TAG, "Verified Play purchase | product=" + productId + " order=" + orderId);
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onPurchaseSuccess(productId, orderId);
            }
        });
    }

    private static void queryActivePurchases(final String productType, final RestoreCallback callback,
                                             final boolean fallbackToInApp) {
        BillingClient client = sBillingClient;
        if (client == null || !client.isReady()) {
            postRestoreError(callback, "Google Play Billing unavailable");
            return;
        }
        QueryPurchasesParams params = QueryPurchasesParams.newBuilder()
                .setProductType(productType)
                .build();
        client.queryPurchasesAsync(params, new PurchasesResponseListener() {
            @Override
            public void onQueryPurchasesResponse(BillingResult br, List<Purchase> purchases) {
                handleRestoreResponse(br, purchases, callback, fallbackToInApp);
            }
        });
    }

    private static void handleRestoreResponse(BillingResult br, List<Purchase> purchases,
                                              final RestoreCallback callback, boolean fallbackToInApp) {
        if (br.getResponseCode() != BillingClient.BillingResponseCode.OK) {
            postRestoreError(callback, "Restore failed (" + br.getResponseCode() + "): " + br.getDebugMessage());
            return;
        }
        String foundSku = findFirstPurchasedVipSku(purchases);
        if (foundSku != null) {
            postRestoreSuccess(callback, foundSku);
            return;
        }
        if (fallbackToInApp) {
            queryActivePurchases(BillingClient.ProductType.INAPP, callback, false);
            return;
        }
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onNoPurchaseFound();
            }
        });
    }

    private static String findFirstPurchasedVipSku(List<Purchase> purchases) {
        if (purchases == null) {
            return null;
        }
        for (Purchase purchase : purchases) {
            if (purchase.getPurchaseState() != Purchase.PurchaseState.PURCHASED) {
                continue;
            }
            for (String sku : purchase.getProducts()) {
                if (PlayBillingCatalog.isEntitledVipProduct(sku)) {
                    acknowledgeIfNeeded(purchase);
                    return sku;
                }
            }
        }
        return null;
    }

    private static void acknowledgeIfNeeded(Purchase purchase) {
        if (purchase.isAcknowledged() || sBillingClient == null) {
            return;
        }
        AcknowledgePurchaseParams params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.getPurchaseToken())
                .build();
        sBillingClient.acknowledgePurchase(params, new AcknowledgePurchaseResponseListener() {
            @Override
            public void onAcknowledgePurchaseResponse(BillingResult billingResult) {
                if (billingResult.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                    Log.w(TAG, "Acknowledge failed: " + billingResult.getDebugMessage());
                }
            }
        });
    }

    private static String resolveProductType(String productId) {
        return PlayBillingCatalog.isInAppProduct(productId)
                ? BillingClient.ProductType.INAPP
                : BillingClient.ProductType.SUBS;
    }

    private static void notifyError(final PurchaseCallback callback, final String message) {
        Log.w(TAG, "Billing error: " + message);
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onPurchaseError(message);
            }
        });
    }

    private static void postRestoreSuccess(final RestoreCallback callback, final String productId) {
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onRestoreSuccess(productId);
            }
        });
    }

    private static void postRestoreError(final RestoreCallback callback, final String message) {
        Log.w(TAG, "Restore error: " + message);
        MAIN_HANDLER.post(new Runnable() {
            @Override
            public void run() {
                if (callback != null) callback.onRestoreError(message);
            }
        });
    }
}
