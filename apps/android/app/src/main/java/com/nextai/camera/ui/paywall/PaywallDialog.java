package com.nextai.camera.ui.paywall;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.nextai.camera.AdsManager;
import com.nextai.camera.CupertinoUi;
import com.nextai.camera.FirebaseAnalyticsManager;
import com.nextai.camera.I18n;
import com.nextai.camera.PlayBillingManager;
import com.nextai.camera.PlayBillingProductCache;
import com.nextai.camera.WatermarkModel;
import com.nextai.camera.ui.common.DialogInsetsHelper;
import com.nextai.camera.ui.paywall.SubscriptionPricingFormatter.LiveOfferPricing;
import com.photo.gps.timenow.R;

import java.util.Map;

/**
 * Time Now VIP Paywall dialog: top-left 5s-delayed close button, no crown icon,
 * 1-Week default selected card (#0066DC white text), full units, and policy link.
 */
public final class PaywallDialog {

    private static final String TAG = "PaywallDialog";
    private static final long CLOSE_REVEAL_DELAY_MS = 5000L;
    private static final long CLOSE_FADE_DURATION_MS = 400L;

    private final Activity act;
    private final WatermarkModel model;
    private final Runnable onUpdate;
    private final Runnable onDismissed;
    private final boolean allowExitOffer;
    private final PaywallPlan[] basePlans = PaywallPlan.loadingPlans();
    private final PaywallPlan[] plans = PaywallPlan.loadingPlans();
    private final PaywallPlanCardView[] cardViews = new PaywallPlanCardView[plans.length];
    private final Handler timerHandler = new Handler(Looper.getMainLooper());

    private Dialog dialog;
    private ImageView closeButton;
    private TextView termsDisclosureView;
    private CupertinoUi.RokuShimmerCtaButton ctaButton;
    private Runnable revealCloseRunnable;
    private boolean canDismiss;
    private boolean adSuppressed;
    private boolean dismissed;
    private int selectedPlanIndex = PaywallPlan.DEFAULT_PLAN_INDEX;

    private PaywallDialog(Activity act, WatermarkModel model, Runnable onUpdate,
                          Runnable onDismissed, boolean allowExitOffer) {
        this.act = act;
        this.model = model;
        this.onUpdate = onUpdate;
        this.onDismissed = onDismissed;
        this.allowExitOffer = allowExitOffer;
    }

    public static void show(Activity act, WatermarkModel model, Runnable onUpdate, Runnable onDismissed) {
        if (act == null || act.isFinishing()) {
            Log.w(TAG, "Cannot show paywall: invalid or finishing activity");
            return;
        }
        new PaywallDialog(act, model, onUpdate, onDismissed, true).present();
    }

    public static void showFromOffer(Activity act, WatermarkModel model, Runnable onUpdate) {
        if (act == null || act.isFinishing()) {
            Log.w(TAG, "Cannot show paywall from offer: invalid or finishing activity");
            return;
        }
        new PaywallDialog(act, model, onUpdate, null, false).present();
    }

    private void present() {
        FirebaseAnalyticsManager.logScreen("screen_vip_purchase");
        dialog = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_BODY);
        root.addView(buildTopCloseBar());
        root.addView(buildContentScroll());

        scheduleCloseRevealAndBackGuard();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface unused) {
                cleanupOnDismiss();
            }
        });

        applyCachedPricingSynchronously();
        refreshSelection();
        dialog.setContentView(root);
        DialogInsetsHelper.applySystemBarInsets(act, dialog, root, CupertinoUi.BG_BODY, true);
        if (!adSuppressed) {
            adSuppressed = true;
            AdsManager.pushAdSuppression();
        }
        dialog.show();
        loadLiveGooglePlayPricing();
    }

    private void applyCachedPricingSynchronously() {
        if (!PlayBillingProductCache.hasAllPlusPricingCached()) {
            return;
        }
        applyPricingMap(PlayBillingProductCache.snapshotPricing());
    }

    private void loadLiveGooglePlayPricing() {
        PlayBillingManager.loadPlusSubscriptionPricing(act, new PlayBillingProductCache.PricingCallback() {
            @Override
            public void onPricingLoaded(Map<String, LiveOfferPricing> liveMap) {
                if (dismissed || act.isFinishing() || act.isDestroyed()) return;
                applyPricingMap(liveMap);
                refreshSelection();
            }

            @Override
            public void onPricingUnavailable(String reason) {
                if (dismissed || act.isFinishing() || act.isDestroyed()) return;
                Log.w(TAG, "Live Google Play pricing unavailable: " + reason);
                for (int i = 0; i < plans.length; i++) {
                    if (!plans[i].isPriceLoaded) {
                        plans[i] = PaywallPlan.unavailable(basePlans[i]);
                        if (cardViews[i] != null) cardViews[i].bindPlan(plans[i]);
                    }
                }
                refreshSelection();
            }
        });
    }

    private void applyPricingMap(Map<String, LiveOfferPricing> liveMap) {
        if (liveMap == null) return;
        for (int i = 0; i < plans.length; i++) {
            LiveOfferPricing live = liveMap.get(basePlans[i].productId);
            plans[i] = SubscriptionPricingFormatter.applyLiveOffer(basePlans[i], live);
            if (cardViews[i] != null) {
                cardViews[i].bindPlan(plans[i]);
            }
        }
    }

    private View buildTopCloseBar() {
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setPadding(dp(12), dp(2), dp(12), dp(2));
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        closeButton = new ImageView(act);
        closeButton.setImageResource(R.drawable.btn_close_on_light);
        CupertinoUi.applyDarkGrayIconTint(closeButton);
        closeButton.setPadding(dp(8), dp(8), dp(8), dp(8));
        closeButton.setAlpha(0f);
        closeButton.setVisibility(View.INVISIBLE);

        RelativeLayout.LayoutParams closeLp = new RelativeLayout.LayoutParams(dp(38), dp(38));
        closeLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        closeLp.addRule(RelativeLayout.CENTER_VERTICAL);
        closeButton.setLayoutParams(closeLp);
        closeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleCloseAction();
            }
        });
        topBar.addView(closeButton);
        return topBar;
    }

    private void scheduleCloseRevealAndBackGuard() {
        revealCloseRunnable = new Runnable() {
            @Override
            public void run() {
                canDismiss = true;
                closeButton.setVisibility(View.VISIBLE);
                closeButton.animate().alpha(1f).setDuration(CLOSE_FADE_DURATION_MS).start();
            }
        };
        timerHandler.postDelayed(revealCloseRunnable, CLOSE_REVEAL_DELAY_MS);
        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface unused, int keyCode, KeyEvent event) {
                if (keyCode != KeyEvent.KEYCODE_BACK) return false;
                if (canDismiss && event.getAction() == KeyEvent.ACTION_UP) {
                    handleCloseAction();
                }
                return true;
            }
        });
    }

    private ScrollView buildContentScroll() {
        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout contentCol = new LinearLayout(act);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setGravity(Gravity.CENTER_HORIZONTAL);
        contentCol.setPadding(dp(16), dp(2), dp(16), dp(16));
        contentCol.setClipChildren(false);
        contentCol.setClipToPadding(false);

        PaywallSectionsView.addHeaderSection(act, model, contentCol);
        buildPlanCards(contentCol);
        contentCol.addView(PaywallSectionsView.buildFeaturesCard(act, model));
        termsDisclosureView = PaywallSectionsView.createTermsBox(act);
        contentCol.addView(termsDisclosureView);
        buildCtaSection(contentCol);
        contentCol.addView(PaywallSectionsView.buildLegalFooter(act, model,
                new Runnable() {
                    @Override public void run() { openPolicyUrl(); }
                },
                new Runnable() {
                    @Override public void run() { handleRestorePurchase(); }
                }));

        scroll.addView(contentCol);
        return scroll;
    }

    private void buildPlanCards(LinearLayout parent) {
        for (int i = 0; i < plans.length; i++) {
            final int index = i;
            cardViews[i] = new PaywallPlanCardView(act, plans[i], new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedPlanIndex = index;
                    refreshSelection();
                }
            });
            parent.addView(cardViews[i].rootCard);
        }
    }

    private void buildCtaSection(LinearLayout parent) {
        ctaButton = new CupertinoUi.RokuShimmerCtaButton(act);
        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        ctaLp.setMargins(0, 0, 0, dp(4));
        ctaButton.setLayoutParams(ctaLp);
        ctaButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchSelectedPlanPurchase();
            }
        });
        parent.addView(ctaButton);

        TextView freeBasicBtn = new TextView(act);
        freeBasicBtn.setText(I18n.tr(model, "paywall_free_basic"));
        freeBasicBtn.setTextSize(12.5f);
        freeBasicBtn.setTypeface(Typeface.DEFAULT_BOLD);
        freeBasicBtn.setTextColor(CupertinoUi.INK_SECONDARY);
        freeBasicBtn.setGravity(Gravity.CENTER);
        freeBasicBtn.setPadding(dp(16), dp(8), dp(16), dp(4));
        freeBasicBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                if (onDismissed != null) onDismissed.run();
            }
        });
        parent.addView(freeBasicBtn);
    }

    private void handleRestorePurchase() {
        PlayBillingManager.restorePurchases(act, new PlayBillingManager.RestoreCallback() {
            @Override
            public void onRestoreSuccess(String productId) {
                if (model != null) {
                    model.isVipPlus = true;
                    model.saveState(act);
                }
                AdsManager.setVipAdFree(true);
                Toast.makeText(act, "Time Now Plus restored (" + productId + ")", Toast.LENGTH_SHORT).show();
                if (onUpdate != null) onUpdate.run();
                if (dialog != null) dialog.dismiss();
                if (onDismissed != null) onDismissed.run();
            }

            @Override
            public void onNoPurchaseFound() {
                Toast.makeText(act, "No active Google Play subscription found", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onRestoreError(String errorMsg) {
                Toast.makeText(act, "Restore failed: " + errorMsg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void refreshSelection() {
        for (int i = 0; i < cardViews.length; i++) {
            cardViews[i].setSelected(i == selectedPlanIndex);
        }
        PaywallPlan selected = plans[selectedPlanIndex];
        boolean alreadyVip = (model != null && model.isVipPlus);
        ctaButton.setText(alreadyVip ? I18n.tr(model, "paywall_vip_active") : selected.ctaLabel);
        termsDisclosureView.setText(selected.termsDisclosure);
    }

    private void openPolicyUrl() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(PaywallPlan.POLICY_URL));
            act.startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "Unable to open policy URL: " + PaywallPlan.POLICY_URL, t);
            Toast.makeText(act, PaywallPlan.POLICY_URL, Toast.LENGTH_SHORT).show();
        }
    }

    private void handleCloseAction() {
        if (!canDismiss) return;
        dialog.dismiss();
        if (onDismissed != null) {
            onDismissed.run();
        } else if (allowExitOffer && model != null && !model.isVipPlus) {
            LimitedOfferDialog.show(act, model, onUpdate);
        }
    }

    private void launchSelectedPlanPurchase() {
        PaywallPlan selected = plans[selectedPlanIndex];
        if (selected.isPriceUnavailable) {
            for (int i = 0; i < plans.length; i++) {
                plans[i] = basePlans[i];
                if (cardViews[i] != null) cardViews[i].bindPlan(plans[i]);
            }
            refreshSelection();
            loadLiveGooglePlayPricing();
            return;
        }
        FirebaseAnalyticsManager.logButtonClick("btn_activate_plus");
        int skuIndex = selected.billingSkuIndex;
        PlayBillingManager.launchBillingFlow(act, false, skuIndex, new PlayBillingManager.PurchaseCallback() {
            @Override
            public void onPurchaseSuccess(String productId, String orderId) {
                if (model != null) {
                    model.isVipPlus = true;
                    model.saveState(act);
                }
                AdsManager.setVipAdFree(true);
                if (onUpdate != null) onUpdate.run();
                Toast.makeText(act, "Time Now VIP Activated (" + orderId + ")", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                if (onDismissed != null) onDismissed.run();
            }

            @Override
            public void onPurchaseError(String errorMsg) {
                Log.w(TAG, "Billing error: " + errorMsg);
                Toast.makeText(act, "Google Play Billing: " + errorMsg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void cleanupOnDismiss() {
        dismissed = true;
        if (adSuppressed) {
            adSuppressed = false;
            AdsManager.popAdSuppression();
        }
        if (revealCloseRunnable != null) {
            timerHandler.removeCallbacks(revealCloseRunnable);
        }
        if (ctaButton != null) {
            ctaButton.stopAnimations();
        }
        for (int i = 0; i < cardViews.length; i++) {
            if (cardViews[i] != null) {
                cardViews[i].stopAnimations();
            }
        }
    }

    private int dp(float val) {
        return CupertinoUi.dp(act, val);
    }
}
