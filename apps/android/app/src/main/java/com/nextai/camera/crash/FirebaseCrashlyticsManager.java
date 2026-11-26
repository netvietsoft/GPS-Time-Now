package com.nextai.camera.crash;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.crashlytics.FirebaseCrashlytics;

/**
 * Production Firebase Crashlytics Manager for Time Now (com.photo.gps.timenow).
 * Initializes Crashlytics collection, attaches device/session diagnostic keys,
 * logs structured breadcrumbs, and reports caught non-fatal exceptions.
 */
public final class FirebaseCrashlyticsManager {

    public static final String TAG = "TimeNowCrashlytics";
    private static final String MAPPING_FILE_ID_RESOURCE = "com.google.firebase.crashlytics.mapping_file_id";

    private static volatile FirebaseCrashlytics sCrashlytics;
    private static volatile Context sAppContext;

    private FirebaseCrashlyticsManager() {
    }

    public static synchronized void init(Context context) {
        if (context == null) {
            return;
        }
        sAppContext = context.getApplicationContext();
        if (sCrashlytics != null) {
            return;
        }
        try {
            if (FirebaseApp.getApps(sAppContext).isEmpty()) {
                FirebaseApp.initializeApp(sAppContext);
            }
            String mappingId = resolveMappingFileId(sAppContext);
            if (!CrashlyticsSanitizer.isValidMappingFileId(mappingId)) {
                Log.w(TAG, "Invalid or missing Crashlytics mapping_file_id resource: " + mappingId);
            }
            FirebaseCrashlytics instance = FirebaseCrashlytics.getInstance();
            instance.setCrashlyticsCollectionEnabled(true);
            sCrashlytics = instance;
            applyStartupMetadata(sAppContext, instance, mappingId);
            instance.sendUnsentReports();
        } catch (Throwable t) {
            Log.e(TAG, "FirebaseCrashlytics init failed: " + t.getMessage(), t);
        }
    }

    public static void logBreadcrumb(String tag, String message) {
        FirebaseCrashlytics instance = resolveInstance();
        if (instance == null) {
            return;
        }
        try {
            instance.log(CrashlyticsSanitizer.formatBreadcrumb(tag, message));
        } catch (Throwable t) {
            Log.w(TAG, "Failed to log Crashlytics breadcrumb: " + t.getMessage(), t);
        }
    }

    public static void setScreenContext(String screenName) {
        if (screenName == null || screenName.trim().isEmpty()) {
            return;
        }
        String safeScreen = CrashlyticsSanitizer.sanitizeValue(screenName);
        setCustomKey("active_screen", safeScreen);
        logBreadcrumb("screen", safeScreen);
    }

    public static void setLanguageContext(String languageCode) {
        if (languageCode == null || languageCode.trim().isEmpty()) {
            return;
        }
        setCustomKey("active_language", languageCode);
    }

    public static void setCustomKey(String key, String value) {
        FirebaseCrashlytics instance = resolveInstance();
        if (instance == null) {
            return;
        }
        try {
            instance.setCustomKey(
                    CrashlyticsSanitizer.sanitizeKey(key),
                    CrashlyticsSanitizer.sanitizeValue(value));
        } catch (Throwable t) {
            Log.w(TAG, "Failed to set Crashlytics custom key (" + key + "): " + t.getMessage(), t);
        }
    }

    public static void setCustomKey(String key, boolean value) {
        FirebaseCrashlytics instance = resolveInstance();
        if (instance == null) {
            return;
        }
        try {
            instance.setCustomKey(CrashlyticsSanitizer.sanitizeKey(key), value);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to set Crashlytics bool key (" + key + "): " + t.getMessage(), t);
        }
    }

    public static void setCustomKey(String key, int value) {
        FirebaseCrashlytics instance = resolveInstance();
        if (instance == null) {
            return;
        }
        try {
            instance.setCustomKey(CrashlyticsSanitizer.sanitizeKey(key), value);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to set Crashlytics int key (" + key + "): " + t.getMessage(), t);
        }
    }

    public static void recordNonFatal(String contextTag, Throwable error) {
        if (error == null) {
            return;
        }
        FirebaseCrashlytics instance = resolveInstance();
        if (instance == null) {
            Log.w(TAG, "Crashlytics not ready; skipping non-fatal [" + contextTag + "]: " + error.getMessage());
            return;
        }
        try {
            String safeTag = CrashlyticsSanitizer.sanitizeKey(contextTag);
            instance.setCustomKey("last_non_fatal_context", safeTag);
            instance.log(CrashlyticsSanitizer.formatBreadcrumb(safeTag, String.valueOf(error.getMessage())));
            instance.recordException(error);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to record non-fatal exception: " + t.getMessage(), t);
        }
    }

    public static void onTrimMemory(int level) {
        String levelName = CrashlyticsSanitizer.describeTrimLevel(level);
        setCustomKey("last_trim_memory", levelName);
        logBreadcrumb("memory", levelName);
    }

    public static void onLowMemory() {
        setCustomKey("low_memory_warning", true);
        logBreadcrumb("memory", "onLowMemory critical warning");
    }

    private static FirebaseCrashlytics resolveInstance() {
        FirebaseCrashlytics current = sCrashlytics;
        if (current == null && sAppContext != null) {
            init(sAppContext);
            current = sCrashlytics;
        }
        return current;
    }

    private static void applyStartupMetadata(Context ctx, FirebaseCrashlytics instance, String mappingId) {
        String versionName = "unknown";
        long versionCode = 0L;
        try {
            PackageInfo info = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
            if (info != null) {
                if (info.versionName != null) {
                    versionName = info.versionName;
                }
                versionCode = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            }
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "Unable to resolve PackageInfo for Crashlytics metadata: " + e.getMessage(), e);
        }

        instance.setCustomKey("app_package", CrashlyticsSanitizer.sanitizeValue(ctx.getPackageName()));
        instance.setCustomKey("app_version", CrashlyticsSanitizer.sanitizeValue(versionName));
        instance.setCustomKey("version_code", versionCode);
        instance.setCustomKey("android_sdk", Build.VERSION.SDK_INT);
        instance.setCustomKey("device_model", CrashlyticsSanitizer.sanitizeValue(Build.MANUFACTURER + " " + Build.MODEL));
        instance.log(CrashlyticsSanitizer.formatBreadcrumb("startup",
                "Time Now v" + versionName + " (vc=" + versionCode + ", sdk=" + Build.VERSION.SDK_INT + ")"));
        Log.i(TAG, "FirebaseCrashlytics initialized | version=" + versionName
                + " | vc=" + versionCode + " | mappingId=" + mappingId);
    }

    private static String resolveMappingFileId(Context ctx) {
        int resId = ctx.getResources().getIdentifier(MAPPING_FILE_ID_RESOURCE, "string", ctx.getPackageName());
        if (resId == 0) {
            return "";
        }
        try {
            return ctx.getResources().getString(resId);
        } catch (Throwable t) {
            Log.w(TAG, "Unable to read Crashlytics mapping_file_id string: " + t.getMessage(), t);
            return "";
        }
    }
}
