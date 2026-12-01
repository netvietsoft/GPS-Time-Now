package com.nextai.camera.ads;

import android.app.Activity;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.nativead.MediaView;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdOptions;
import com.google.android.gms.ads.nativead.NativeAdView;
import com.nextai.camera.AdsManager;
import com.nextai.camera.CupertinoUi;
import com.nextai.camera.FirebaseAnalyticsManager;

/**
 * Self-contained AdMob Native Advanced card host with automatic MEDIUM_RECTANGLE (300x250)
 * production fallback when no dedicated Native Advanced Ad Unit ID is configured yet.
 */
public final class NativeAdCardHost {

    private static final String TAG = "NativeAdCardHost";
    private static final String META_NATIVE_UNIT = "com.nextai.camera.ads.NATIVE_ADVANCED_AD_UNIT_ID";

    private final Activity act;
    private final LinearLayout rootContainer;
    private final FrameLayout adSlot;
    private final TextView statusTv;
    private NativeAd activeNativeAd;
    private AdView fallbackAdView;
    private boolean destroyed;

    public NativeAdCardHost(Activity act) {
        this.act = act;
        this.rootContainer = new LinearLayout(act);
        this.rootContainer.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, rootContainer);

        this.rootContainer.addView(buildSponsoredHeader());

        this.adSlot = new FrameLayout(act);
        this.adSlot.setMinimumHeight(dp(250));
        this.adSlot.setPadding(dp(6), dp(2), dp(6), dp(6));
        this.statusTv = createLoadingPlaceholder();
        this.adSlot.addView(statusTv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        this.rootContainer.addView(adSlot, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    public View getView() {
        return rootContainer;
    }

    public void load() {
        if (destroyed || act == null || act.isFinishing() || act.isDestroyed()) {
            return;
        }
        if (AdsManager.isAdFreeActive()) {
            rootContainer.setVisibility(View.GONE);
            return;
        }
        AdsManager.init(act);
        String nativeUnitId = resolveNativeUnitId();
        boolean hasDedicatedNativeUnit = !nativeUnitId.isEmpty()
                && !nativeUnitId.equals(AdsManager.BANNER_UNIT_ID);
        if (hasDedicatedNativeUnit) {
            loadRealNativeAd(nativeUnitId);
        } else {
            Log.i(TAG, "No dedicated Native Unit ID configured yet; loading 300x250 fallback ad");
            loadMediumRectangleFallback();
        }
    }

    public void destroy() {
        destroyed = true;
        if (activeNativeAd != null) {
            try {
                activeNativeAd.destroy();
            } catch (Throwable t) {
                Log.w(TAG, "NativeAd destroy warning: " + t.getMessage());
            }
            activeNativeAd = null;
        }
        if (fallbackAdView != null) {
            try {
                fallbackAdView.destroy();
            } catch (Throwable t) {
                Log.w(TAG, "Fallback AdView destroy warning: " + t.getMessage());
            }
            fallbackAdView = null;
        }
    }

    private void loadRealNativeAd(final String unitId) {
        try {
            AdLoader loader = new AdLoader.Builder(act, unitId)
                    .forNativeAd(new NativeAd.OnNativeAdLoadedListener() {
                        @Override
                        public void onNativeAdLoaded(NativeAd nativeAd) {
                            if (destroyed || act.isFinishing() || act.isDestroyed()) {
                                nativeAd.destroy();
                                return;
                            }
                            bindLoadedNativeAd(nativeAd, unitId);
                        }
                    })
                    .withAdListener(new AdListener() {
                        @Override
                        public void onAdFailedToLoad(LoadAdError error) {
                            Log.w(TAG, "NativeAd load failed (" + error.getCode() + "): " + error.getMessage());
                            FirebaseAnalyticsManager.logAdEvent("native", unitId, "load_failed", error.getMessage());
                            if (!destroyed) {
                                loadMediumRectangleFallback();
                            }
                        }

                        @Override
                        public void onAdClicked() {
                            FirebaseAnalyticsManager.logAdEvent("native", unitId, "clicked", "ads_policy_native");
                        }
                    })
                    .withNativeAdOptions(new NativeAdOptions.Builder()
                            .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                            .build())
                    .build();
            loader.loadAd(new AdRequest.Builder().build());
        } catch (Throwable t) {
            Log.w(TAG, "NativeAd loader init failed: " + t.getMessage(), t);
            loadMediumRectangleFallback();
        }
    }

    private void bindLoadedNativeAd(NativeAd nativeAd, String unitId) {
        if (activeNativeAd != null) {
            activeNativeAd.destroy();
        }
        activeNativeAd = nativeAd;
        AdRevenueReporter.attach(act, nativeAd, unitId, "ads_policy_native");
        NativeAdView adView = buildNativeAdView(nativeAd);
        adSlot.removeAllViews();
        adSlot.addView(adView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FirebaseAnalyticsManager.logAdEvent("native", unitId, "loaded", "ads_policy_native");
    }

    private NativeAdView buildNativeAdView(NativeAd ad) {
        NativeAdView nav = new NativeAdView(act);
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(4), dp(2), dp(4), dp(2));

        LinearLayout header = buildNativeHeaderRow(nav, ad);
        col.addView(header);

        MediaView mediaView = new MediaView(act);
        LinearLayout.LayoutParams mvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(132));
        mvLp.setMargins(0, dp(8), 0, dp(8));
        col.addView(mediaView, mvLp);
        nav.setMediaView(mediaView);

        if (ad.getCallToAction() != null) {
            TextView ctaBtn = new TextView(act);
            ctaBtn.setText(ad.getCallToAction());
            ctaBtn.setTextSize(14f);
            CupertinoUi.stylePrimaryBtn(act, ctaBtn);
            col.addView(ctaBtn, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            nav.setCallToActionView(ctaBtn);
        }

        nav.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        nav.setNativeAd(ad);
        return nav;
    }

    private LinearLayout buildNativeHeaderRow(NativeAdView nav, NativeAd ad) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        if (ad.getIcon() != null) {
            ImageView iconIv = new ImageView(act);
            iconIv.setImageDrawable(ad.getIcon().getDrawable());
            LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            iLp.setMargins(0, 0, dp(10), 0);
            row.addView(iconIv, iLp);
            nav.setIconView(iconIv);
        }

        LinearLayout txtCol = new LinearLayout(act);
        txtCol.setOrientation(LinearLayout.VERTICAL);

        TextView headTv = new TextView(act);
        headTv.setText(ad.getHeadline() != null ? ad.getHeadline() : "");
        headTv.setTextSize(14f);
        headTv.setTypeface(Typeface.DEFAULT_BOLD);
        headTv.setTextColor(CupertinoUi.INK_PRIMARY);
        headTv.setMaxLines(1);
        headTv.setEllipsize(TextUtils.TruncateAt.END);
        txtCol.addView(headTv);
        nav.setHeadlineView(headTv);

        if (ad.getBody() != null) {
            TextView bodyTv = new TextView(act);
            bodyTv.setText(ad.getBody());
            bodyTv.setTextSize(11.5f);
            bodyTv.setTextColor(CupertinoUi.INK_MUTED);
            bodyTv.setMaxLines(2);
            bodyTv.setEllipsize(TextUtils.TruncateAt.END);
            txtCol.addView(bodyTv);
            nav.setBodyView(bodyTv);
        }
        row.addView(txtCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private void loadMediumRectangleFallback() {
        if (destroyed || act.isFinishing() || act.isDestroyed()) return;
        try {
            if (fallbackAdView != null) {
                fallbackAdView.destroy();
            }
            final AdView adView = new AdView(act);
            adView.setAdUnitId(AdsManager.BANNER_UNIT_ID);
            adView.setAdSize(AdSize.MEDIUM_RECTANGLE);
            AdRevenueReporter.attach(adView, "native_mrec", AdsManager.BANNER_UNIT_ID, "ads_policy_mrec");
            adView.setAdListener(new AdListener() {
                @Override
                public void onAdLoaded() {
                    if (destroyed) return;
                    statusTv.setVisibility(View.GONE);
                    FirebaseAnalyticsManager.logAdEvent(
                            "native_mrec", AdsManager.BANNER_UNIT_ID, "loaded", "ads_policy_mrec");
                }

                @Override
                public void onAdClicked() {
                    FirebaseAnalyticsManager.logAdEvent(
                            "native_mrec", AdsManager.BANNER_UNIT_ID, "clicked", "ads_policy_mrec");
                }

                @Override
                public void onAdFailedToLoad(LoadAdError error) {
                    Log.w(TAG, "Fallback MREC ad failed: " + error.getMessage());
                    FirebaseAnalyticsManager.logAdEvent(
                            "native_mrec", AdsManager.BANNER_UNIT_ID, "load_failed",
                            "code=" + error.getCode() + ":" + error.getMessage());
                }
            });
            fallbackAdView = adView;
            adSlot.removeAllViews();
            adSlot.addView(statusTv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            adSlot.addView(adView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            adView.loadAd(new AdRequest.Builder().build());
        } catch (Throwable t) {
            Log.w(TAG, "Fallback MREC load warning: " + t.getMessage(), t);
        }
    }

    private LinearLayout buildSponsoredHeader() {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(2));

        TextView badge = new TextView(act);
        badge.setText("Ad");
        badge.setTextSize(10f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(CupertinoUi.BG_WHITE);
        badge.setBackground(CupertinoUi.rounded(act, CupertinoUi.BRAND, 4f, 0, 0));
        badge.setPadding(dp(6), dp(1.5f), dp(6), dp(1.5f));
        row.addView(badge);

        TextView lbl = new TextView(act);
        lbl.setText("  Sponsored");
        lbl.setTextSize(11f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(CupertinoUi.INK_MUTED);
        row.addView(lbl);
        return row;
    }

    private TextView createLoadingPlaceholder() {
        TextView tv = new TextView(act);
        tv.setText("Loading sponsored content...");
        tv.setTextSize(12f);
        tv.setTextColor(CupertinoUi.INK_MUTED);
        return tv;
    }

    private String resolveNativeUnitId() {
        try {
            ApplicationInfo ai = act.getPackageManager().getApplicationInfo(
                    act.getPackageName(), PackageManager.GET_META_DATA);
            Bundle meta = ai != null ? ai.metaData : null;
            if (meta != null) {
                String fromMeta = meta.getString(META_NATIVE_UNIT);
                if (fromMeta != null && !fromMeta.trim().isEmpty()) {
                    return fromMeta.trim();
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Unable to read native ad meta-data: " + t.getMessage());
        }
        return AdsManager.NATIVE_UNIT_ID;
    }

    private int dp(float val) {
        return CupertinoUi.dp(act, val);
    }
}
