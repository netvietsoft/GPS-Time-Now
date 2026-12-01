package com.nextai.camera;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.analytics.FirebaseAnalytics;
import com.nextai.camera.telemetry.AnalyticsSchema;

import org.json.JSONObject;

import java.util.Iterator;

/**
 * Production Firebase Analytics & Telemetry Manager.
 * Parameter names strictly match the 9 Custom Dimensions registered in GA4 Admin
 * (properties/561596763) and standard GA4 ad_impression (ILRD) revenue schema.
 */
public final class FirebaseAnalyticsManager {

    public static final String TAG = "FirebaseAnalytics";

    private static volatile FirebaseAnalytics sFirebaseAnalytics;
    private static Context sContext;

    private FirebaseAnalyticsManager() {
    }

    public static synchronized void init(Context ctx) {
        if (ctx == null) {
            return;
        }
        sContext = ctx.getApplicationContext();
        if (sFirebaseAnalytics != null) {
            return;
        }
        try {
            if (FirebaseApp.getApps(sContext).isEmpty()) {
                FirebaseApp.initializeApp(sContext);
            }
            sFirebaseAnalytics = FirebaseAnalytics.getInstance(sContext);
            sFirebaseAnalytics.setAnalyticsCollectionEnabled(true);
            String versionName = resolveAppVersionName(sContext);
            sFirebaseAnalytics.setUserProperty("app_version", versionName);
            Log.i(TAG, "FirebaseAnalytics initialized | version=" + versionName);
        } catch (Throwable t) {
            Log.w(TAG, "FirebaseAnalytics init failed: " + t.getMessage(), t);
        }
    }

    public static void logScreen(String screenName) {
        if (screenName == null || screenName.trim().isEmpty()) {
            return;
        }
        com.nextai.camera.crash.FirebaseCrashlyticsManager.setScreenContext(screenName);
        Bundle params = new Bundle();
        params.putString(FirebaseAnalytics.Param.SCREEN_NAME, AnalyticsSchema.sanitizeParam(screenName));
        params.putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity");
        logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, params);
    }

    public static void logButtonClick(String buttonName) {
        logButtonClick(buttonName, null, null);
    }

    public static void logButtonClick(String buttonName, String extraKey, String extraValue) {
        Bundle params = new Bundle();
        params.putString(AnalyticsSchema.PARAM_BUTTON_ID, AnalyticsSchema.sanitizeParam(buttonName));
        if (extraKey != null && !extraKey.isEmpty() && extraValue != null) {
            String safeKey = AnalyticsSchema.sanitizeName(extraKey);
            String safeVal = AnalyticsSchema.sanitizeParam(extraValue);
            params.putString(safeKey, safeVal);
            if (!AnalyticsSchema.PARAM_DETAILS.equals(safeKey) && !AnalyticsSchema.PARAM_MODE.equals(safeKey)) {
                params.putString(AnalyticsSchema.PARAM_DETAILS, AnalyticsSchema.sanitizeParam(safeKey + "=" + safeVal));
            }
        }
        logEvent(AnalyticsSchema.EVENT_UI_BUTTON_CLICK, params);
    }

    public static void logCameraCapture(String mode, String resolution, String ratio, String templateName) {
        Bundle params = new Bundle();
        params.putString(AnalyticsSchema.PARAM_MODE, AnalyticsSchema.nonEmptyOrDefault(mode, "photo"));
        params.putString(AnalyticsSchema.PARAM_WATERMARK_TITLE, AnalyticsSchema.nonEmptyOrDefault(templateName, "Watermark"));
        params.putString(AnalyticsSchema.PARAM_DETAILS, AnalyticsSchema.buildCaptureDetails(resolution, ratio));
        params.putString(AnalyticsSchema.PARAM_RESOLUTION, AnalyticsSchema.sanitizeParam(resolution));
        params.putString(AnalyticsSchema.PARAM_ASPECT_RATIO, AnalyticsSchema.sanitizeParam(ratio));
        logEvent(AnalyticsSchema.EVENT_CAMERA_CAPTURE, params);
    }

    public static void logAdEvent(String adType, String unitId, String action) {
        logAdEvent(adType, unitId, action, null);
    }

    public static void logAdEvent(String adType, String unitId, String action, String details) {
        Bundle params = new Bundle();
        params.putString(AnalyticsSchema.PARAM_AD_TYPE, AnalyticsSchema.nonEmptyOrDefault(adType, "unknown"));
        params.putString(AnalyticsSchema.PARAM_AD_UNIT_ID, AnalyticsSchema.sanitizeParam(unitId));
        params.putString(AnalyticsSchema.PARAM_AD_ACTION, AnalyticsSchema.nonEmptyOrDefault(action, "unknown"));
        params.putString(AnalyticsSchema.PARAM_DETAILS, AnalyticsSchema.nonEmptyOrDefault(details, action));
        logEvent(AnalyticsSchema.EVENT_AD_LIFECYCLE, params);
    }

    public static void logAdImpression(String adFormat, String adUnitId, String adSource,
                                       double value, String currency, String precision, String placement) {
        Bundle params = new Bundle();
        params.putString(FirebaseAnalytics.Param.AD_PLATFORM, AnalyticsSchema.AD_PLATFORM_ADMOB);
        params.putString(FirebaseAnalytics.Param.AD_SOURCE,
                AnalyticsSchema.nonEmptyOrDefault(adSource, AnalyticsSchema.AD_PLATFORM_ADMOB));
        params.putString(FirebaseAnalytics.Param.AD_FORMAT, AnalyticsSchema.nonEmptyOrDefault(adFormat, "unknown"));
        params.putString(FirebaseAnalytics.Param.AD_UNIT_NAME, AnalyticsSchema.sanitizeParam(adUnitId));
        params.putString(FirebaseAnalytics.Param.CURRENCY, AnalyticsSchema.normalizeCurrency(currency));
        params.putDouble(FirebaseAnalytics.Param.VALUE, Math.max(0.0, value));
        params.putString(AnalyticsSchema.PARAM_PRECISION_TYPE, AnalyticsSchema.nonEmptyOrDefault(precision, "unknown"));
        params.putString(AnalyticsSchema.PARAM_AD_TYPE, AnalyticsSchema.nonEmptyOrDefault(adFormat, "unknown"));
        params.putString(AnalyticsSchema.PARAM_AD_UNIT_ID, AnalyticsSchema.sanitizeParam(adUnitId));
        params.putString(AnalyticsSchema.PARAM_DETAILS, AnalyticsSchema.buildImpressionDetails(placement, precision));
        logEvent(FirebaseAnalytics.Event.AD_IMPRESSION, params);
    }

    public static void logTaskEvent(String category, String action, String details) {
        Bundle params = new Bundle();
        params.putString(AnalyticsSchema.PARAM_CATEGORY, AnalyticsSchema.nonEmptyOrDefault(category, "system"));
        params.putString(AnalyticsSchema.PARAM_ACTION, AnalyticsSchema.nonEmptyOrDefault(action, "unknown"));
        params.putString(AnalyticsSchema.PARAM_DETAILS, AnalyticsSchema.nonEmptyOrDefault(details, action));
        logEvent(AnalyticsSchema.EVENT_TASK_EVENT, params);
    }

    public static void logEvent(String eventName, JSONObject jsonParams) {
        Bundle bundle = new Bundle();
        if (jsonParams != null) {
            Iterator<String> keys = jsonParams.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                Object val = jsonParams.opt(key);
                if (val == null || val == JSONObject.NULL) continue;
                String safeKey = AnalyticsSchema.sanitizeName(key);
                if (val instanceof Number) {
                    bundle.putDouble(safeKey, ((Number) val).doubleValue());
                } else {
                    bundle.putString(safeKey, AnalyticsSchema.sanitizeParam(String.valueOf(val)));
                }
            }
        }
        logEvent(eventName, bundle);
    }

    public static void logEvent(String eventName, Bundle params) {
        if (eventName == null || eventName.trim().isEmpty()) {
            return;
        }
        FirebaseAnalytics fa = sFirebaseAnalytics;
        if (fa == null && sContext != null) {
            init(sContext);
            fa = sFirebaseAnalytics;
        }
        if (fa == null) {
            Log.w(TAG, "Dropping event before init: " + eventName);
            return;
        }
        try {
            String safeName = AnalyticsSchema.sanitizeName(eventName);
            fa.logEvent(safeName, params != null ? params : new Bundle());
        } catch (Throwable t) {
            Log.w(TAG, "logEvent warning (" + eventName + "): " + t.getMessage(), t);
        }
    }

    public static void setUserProperty(String name, String value) {
        if (name == null || name.trim().isEmpty()) {
            return;
        }
        FirebaseAnalytics fa = sFirebaseAnalytics;
        if (fa == null && sContext != null) {
            init(sContext);
            fa = sFirebaseAnalytics;
        }
        if (fa == null) {
            Log.w(TAG, "Dropping user property before init: " + name);
            return;
        }
        try {
            String safeName = AnalyticsSchema.sanitizeName(name);
            String safeVal = value != null ? AnalyticsSchema.sanitizeParam(value) : "";
            if (safeVal.length() > 36) {
                safeVal = safeVal.substring(0, 36);
            }
            fa.setUserProperty(safeName, safeVal);
        } catch (Throwable t) {
            Log.w(TAG, "setUserProperty warning (" + name + "): " + t.getMessage(), t);
        }
    }

    private static String resolveAppVersionName(Context ctx) {
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo info = pm.getPackageInfo(ctx.getPackageName(), 0);
            if (info != null && info.versionName != null) {
                return info.versionName;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Unable to read PackageInfo.versionName: " + t.getMessage(), t);
        }
        return "3.0.7";
    }
}
