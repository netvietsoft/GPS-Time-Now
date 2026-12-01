package com.nextai.camera.ads;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

import com.google.android.gms.ads.AdValue;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.AdapterResponseInfo;
import com.google.android.gms.ads.OnPaidEventListener;
import com.google.android.gms.ads.ResponseInfo;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.nextai.camera.FirebaseAnalyticsManager;
import com.nextai.camera.telemetry.AnalyticsSchema;

/**
 * Wires Google Mobile Ads SDK OnPaidEventListener (ILRD) across every ad format
 * (Banner, Collapsible Banner, Native, MREC, App Open, Interstitial, Rewarded)
 * and emits standard GA4 ad_impression revenue events (value, currency, ad_source).
 */
public final class AdRevenueReporter {

    private static final String TAG = "AdRevenueReporter";
    private static final String META_MANUAL_FIREBASE_ILRD =
            "com.nextai.camera.ads.MANUAL_FIREBASE_AD_IMPRESSION";

    private static volatile Boolean sManualFirebaseEnabled;

    private AdRevenueReporter() {
    }

    public static void attach(final AdView adView, final String adFormat,
                              final String adUnitId, final String placement) {
        if (adView == null) {
            return;
        }
        final Context ctx = adView.getContext();
        adView.setOnPaidEventListener(new OnPaidEventListener() {
            @Override
            public void onPaidEvent(AdValue adValue) {
                reportPaidEvent(ctx, adValue, adView.getResponseInfo(), adFormat, adUnitId, placement);
            }
        });
    }

    public static void attach(final Context ctx, final AppOpenAd ad,
                              final String adUnitId, final String placement) {
        if (ad == null) {
            return;
        }
        ad.setOnPaidEventListener(new OnPaidEventListener() {
            @Override
            public void onPaidEvent(AdValue adValue) {
                reportPaidEvent(ctx, adValue, ad.getResponseInfo(), "app_open", adUnitId, placement);
            }
        });
    }

    public static void attach(final Context ctx, final InterstitialAd ad,
                              final String adUnitId, final String placement) {
        if (ad == null) {
            return;
        }
        ad.setOnPaidEventListener(new OnPaidEventListener() {
            @Override
            public void onPaidEvent(AdValue adValue) {
                reportPaidEvent(ctx, adValue, ad.getResponseInfo(), "interstitial", adUnitId, placement);
            }
        });
    }

    public static void attach(final Context ctx, final RewardedAd ad,
                              final String adUnitId, final String placement) {
        if (ad == null) {
            return;
        }
        ad.setOnPaidEventListener(new OnPaidEventListener() {
            @Override
            public void onPaidEvent(AdValue adValue) {
                reportPaidEvent(ctx, adValue, ad.getResponseInfo(), "rewarded", adUnitId, placement);
            }
        });
    }

    public static void attach(final Context ctx, final NativeAd ad,
                              final String adUnitId, final String placement) {
        if (ad == null) {
            return;
        }
        ad.setOnPaidEventListener(new OnPaidEventListener() {
            @Override
            public void onPaidEvent(AdValue adValue) {
                reportPaidEvent(ctx, adValue, ad.getResponseInfo(), "native", adUnitId, placement);
            }
        });
    }

    private static void reportPaidEvent(Context ctx, AdValue adValue, ResponseInfo responseInfo,
                                        String adFormat, String adUnitId, String placement) {
        if (adValue == null) {
            return;
        }
        try {
            double value = AnalyticsSchema.microsToCurrencyValue(adValue.getValueMicros());
            String currency = AnalyticsSchema.normalizeCurrency(adValue.getCurrencyCode());
            String precision = AnalyticsSchema.precisionLabel(adValue.getPrecisionType());
            String adSource = resolveAdSourceName(responseInfo);

            Log.i(TAG, "[ILRD] ad_impression | format=" + adFormat
                    + " unit=" + adUnitId
                    + " source=" + adSource
                    + " value=" + value + " " + currency
                    + " precision=" + precision
                    + " placement=" + placement);

            if (isManualFirebaseImpressionEnabled(ctx)) {
                FirebaseAnalyticsManager.logAdImpression(
                        adFormat, adUnitId, adSource, value, currency, precision, placement);
            }
        } catch (Throwable t) {
            Log.w(TAG, "ILRD paid event reporting warning: " + t.getMessage(), t);
        }
    }

    private static String resolveAdSourceName(ResponseInfo info) {
        if (info == null) {
            return AnalyticsSchema.AD_PLATFORM_ADMOB;
        }
        try {
            AdapterResponseInfo loaded = info.getLoadedAdapterResponseInfo();
            if (loaded != null) {
                String sourceName = loaded.getAdSourceName();
                if (sourceName != null && !sourceName.trim().isEmpty()) {
                    return sourceName.trim();
                }
                String adapterClass = loaded.getAdapterClassName();
                if (adapterClass != null && !adapterClass.trim().isEmpty()) {
                    return adapterClass.trim();
                }
            }
            String mediation = info.getMediationAdapterClassName();
            if (mediation != null && !mediation.trim().isEmpty()) {
                return mediation.trim();
            }
        } catch (Throwable t) {
            Log.w(TAG, "ResponseInfo lookup warning: " + t.getMessage());
        }
        return AnalyticsSchema.AD_PLATFORM_ADMOB;
    }

    private static boolean isManualFirebaseImpressionEnabled(Context ctx) {
        Boolean cached = sManualFirebaseEnabled;
        if (cached != null) {
            return cached.booleanValue();
        }
        boolean enabled = true;
        if (ctx != null) {
            try {
                ApplicationInfo ai = ctx.getPackageManager().getApplicationInfo(
                        ctx.getPackageName(), PackageManager.GET_META_DATA);
                Bundle meta = ai != null ? ai.metaData : null;
                if (meta != null && meta.containsKey(META_MANUAL_FIREBASE_ILRD)) {
                    enabled = meta.getBoolean(META_MANUAL_FIREBASE_ILRD, true);
                }
            } catch (Throwable t) {
                Log.w(TAG, "Unable to read ILRD manifest toggle: " + t.getMessage());
            }
        }
        sManualFirebaseEnabled = Boolean.valueOf(enabled);
        return enabled;
    }
}
