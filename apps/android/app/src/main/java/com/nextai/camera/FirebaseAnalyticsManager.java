package com.nextai.camera;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.analytics.FirebaseAnalytics;

import org.json.JSONObject;

import java.util.Iterator;
import java.util.Locale;

/**
 * Production Firebase Analytics & Telemetry Manager.
 * Reads configuration exclusively from res/values/strings.xml via FirebaseApp.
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
        params.putString(FirebaseAnalytics.Param.SCREEN_NAME, sanitizeParam(screenName));
        params.putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity");
        logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, params);
    }

    public static void logButtonClick(String buttonName) {
        logButtonClick(buttonName, null, null);
    }

    public static void logButtonClick(String buttonName, String extraKey, String extraValue) {
        Bundle params = new Bundle();
        params.putString("button_id", sanitizeParam(buttonName));
        if (extraKey != null && !extraKey.isEmpty() && extraValue != null) {
            params.putString(sanitizeName(extraKey), sanitizeParam(extraValue));
        }
        logEvent("ui_button_click", params);
    }

    public static void logCameraCapture(String mode, String resolution, String ratio, String templateName) {
        Bundle params = new Bundle();
        params.putString("capture_mode", sanitizeParam(mode));
        params.putString("resolution", sanitizeParam(resolution));
        params.putString("aspect_ratio", sanitizeParam(ratio));
        params.putString("watermark_template", sanitizeParam(templateName));
        logEvent("camera_capture", params);
    }

    public static void logAdEvent(String adType, String unitId, String status) {
        logAdEvent(adType, unitId, status, null);
    }

    public static void logAdEvent(String adType, String unitId, String status, String detail) {
        Bundle params = new Bundle();
        params.putString("ad_type", sanitizeParam(adType));
        params.putString("ad_unit_id", sanitizeParam(unitId));
        params.putString("ad_status", sanitizeParam(status));
        if (detail != null && !detail.isEmpty()) {
            params.putString("ad_detail", sanitizeParam(detail));
        }
        logEvent("ad_lifecycle", params);
    }

    public static void logEvent(String eventName, JSONObject jsonParams) {
        Bundle bundle = new Bundle();
        if (jsonParams != null) {
            Iterator<String> keys = jsonParams.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                Object val = jsonParams.opt(key);
                if (val == null || val == JSONObject.NULL) continue;
                String safeKey = sanitizeName(key);
                if (val instanceof Number) {
                    bundle.putDouble(safeKey, ((Number) val).doubleValue());
                } else {
                    bundle.putString(safeKey, sanitizeParam(String.valueOf(val)));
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
            String safeName = sanitizeName(eventName);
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
            String safeName = sanitizeName(name);
            String safeVal = value != null ? sanitizeParam(value) : "";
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
        return "3.0.0";
    }

    private static String sanitizeName(String raw) {
        if (raw == null) {
            return "unknown";
        }
        String safe = raw.trim().toLowerCase(Locale.US).replaceAll("[^a-z0-9_]", "_");
        if (safe.isEmpty() || Character.isDigit(safe.charAt(0))) {
            safe = "e_" + safe;
        }
        return safe.length() > 40 ? safe.substring(0, 40) : safe;
    }

    private static String sanitizeParam(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.length() > 100 ? raw.substring(0, 100) : raw;
    }
}
