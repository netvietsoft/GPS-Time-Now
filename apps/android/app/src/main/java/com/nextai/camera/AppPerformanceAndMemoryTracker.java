package com.nextai.camera;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.os.Bundle;
import android.os.Debug;
import android.os.Process;
import android.util.Log;

import com.nextai.camera.telemetry.AnalyticsSchema;
import com.nextai.camera.telemetry.TelemetryGuardPolicy;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight Runtime Memory & Critical Task Monitor for Time Now (com.photo.gps.timenow).
 * Routine lifecycle and normal memory snapshots stay local (Logcat) only;
 * GA4 events are strictly gated by TelemetryGuardPolicy (RAM > 80% / low-memory / error tasks)
 * to eliminate event noise and GA4 API sampling.
 */
public final class AppPerformanceAndMemoryTracker {

    public static final String TAG = "MemoryAndTaskTracker";

    private static final ExecutorService sMonitorExecutor = Executors.newSingleThreadExecutor();

    private static volatile Application sApp;
    private static boolean sInitialized = false;
    private static volatile String sCurrentActivityName = "None";
    private static volatile int sCurrentTaskId = -1;
    private static volatile long sLastMemoryAlertSentMs = 0L;

    private AppPerformanceAndMemoryTracker() {
    }

    public static synchronized void init(Application app) {
        if (app == null || (sInitialized && sApp != null)) {
            return;
        }
        sApp = app;
        sInitialized = true;
        Log.i(TAG, "Runtime memory/task guard active | PID=" + Process.myPid());

        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                sCurrentActivityName = activity.getClass().getSimpleName();
                sCurrentTaskId = activity.getTaskId();
            }

            @Override
            public void onActivityStarted(Activity activity) {
                sCurrentActivityName = activity.getClass().getSimpleName();
                sCurrentTaskId = activity.getTaskId();
            }

            @Override
            public void onActivityResumed(Activity activity) {
                sCurrentActivityName = activity.getClass().getSimpleName();
                sCurrentTaskId = activity.getTaskId();
            }

            @Override public void onActivityPaused(Activity activity) { }
            @Override public void onActivityStopped(Activity activity) { }
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) { }
            @Override public void onActivityDestroyed(Activity activity) { }
        });
    }

    /**
     * Records a task diagnostic locally, forwarding to GA4 ONLY for error / critical memory events
     * with aligned Custom Dimension keys (category, action, details).
     */
    public static void recordTaskEvent(String category, String action, String targetName, int taskId) {
        try {
            String resolvedTarget = targetName != null ? targetName : sCurrentActivityName;
            int resolvedTaskId = taskId >= 0 ? taskId : sCurrentTaskId;
            int threads = Thread.activeCount();
            if (!TelemetryGuardPolicy.shouldSendTaskEventToGa4(category, action)) {
                Log.d(TAG, "[TASK] " + category + "/" + action + " -> " + resolvedTarget);
                return;
            }
            String details = TelemetryGuardPolicy.formatTaskDetails(resolvedTarget, resolvedTaskId, threads);
            Log.w(TAG, "[TASK_ALERT] " + category + "/" + action + " | " + details);
            FirebaseAnalyticsManager.logTaskEvent(category, action, details);
        } catch (Throwable t) {
            Log.w(TAG, "Error recording task event: " + t.getMessage(), t);
        }
    }

    /**
     * Evaluates memory pressure off the main thread. Emits GA4 memory_metric ONLY when
     * RAM usage exceeds 80% or Android flags low-memory / critical trim (rate-limited).
     */
    public static void recordMemorySnapshot(final String triggerReason) {
        sMonitorExecutor.execute(new Runnable() {
            @Override
            public void run() {
                evaluateMemoryAndAlertIfCritical(triggerReason);
            }
        });
    }

    public static void onTrimMemory(int level) {
        String levelName = mapTrimLevelName(level);
        Log.w(TAG, "[MEMORY_TRIM] System requested memory trim: " + levelName + " (" + level + ")");
        if (level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                || level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
                || level == ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            recordTaskEvent("memory_trim", levelName, sCurrentActivityName, sCurrentTaskId);
            recordMemorySnapshot("trim_" + levelName);
        }
    }

    public static void onLowMemory() {
        Log.e(TAG, "[MEMORY_LOW] System reported CRITICAL low memory!");
        recordTaskEvent("memory_low", "critical_low_memory", sCurrentActivityName, sCurrentTaskId);
        recordMemorySnapshot("critical_low_memory");
    }

    public static void log(String tag, String level, String message) {
        Log.i(TAG, "[" + level + "] [" + tag + "] " + message);
    }

    private static void evaluateMemoryAndAlertIfCritical(String triggerReason) {
        try {
            Runtime rt = Runtime.getRuntime();
            long javaMaxBytes = rt.maxMemory();
            long javaUsedBytes = Math.max(0L, rt.totalMemory() - rt.freeMemory());
            long nativeAllocBytes = Debug.getNativeHeapAllocatedSize();

            long sysAvailBytes = 0L;
            long sysTotalBytes = 0L;
            boolean isLowMem = false;
            Application app = sApp;
            if (app != null) {
                try {
                    ActivityManager am = (ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
                    if (am != null) {
                        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                        am.getMemoryInfo(mi);
                        sysAvailBytes = mi.availMem;
                        sysTotalBytes = mi.totalMem;
                        isLowMem = mi.lowMemory;
                    }
                } catch (Throwable memErr) {
                    Log.w(TAG, "ActivityManager.getMemoryInfo warning: " + memErr.getMessage());
                }
            }

            long now = System.currentTimeMillis();
            boolean shouldAlert = TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                    javaUsedBytes, javaMaxBytes, sysAvailBytes, sysTotalBytes,
                    isLowMem, triggerReason, now, sLastMemoryAlertSentMs);
            if (!shouldAlert) {
                return;
            }
            sLastMemoryAlertSentMs = now;

            double javaUsedMb = toMb(javaUsedBytes);
            double javaMaxMb = toMb(javaMaxBytes);
            double javaPct = TelemetryGuardPolicy.computeUsagePercent(javaUsedBytes, javaMaxBytes);
            double nativeAllocMb = toMb(nativeAllocBytes);
            double sysAvailMb = toMb(sysAvailBytes);
            double sysTotalMb = toMb(sysTotalBytes);
            String details = TelemetryGuardPolicy.formatMemoryDetails(
                    javaUsedMb, javaMaxMb, javaPct, nativeAllocMb, sysAvailMb, sysTotalMb, isLowMem);

            Log.w(TAG, "[MEMORY_ALERT] trigger=" + triggerReason + " | " + details);

            Bundle params = new Bundle();
            params.putString(AnalyticsSchema.PARAM_CATEGORY, "memory_alert");
            params.putString(AnalyticsSchema.PARAM_ACTION, AnalyticsSchema.nonEmptyOrDefault(triggerReason, "high_ram"));
            params.putString(AnalyticsSchema.PARAM_DETAILS, details);
            params.putDouble("java_used_mb", javaUsedMb);
            params.putDouble("java_max_mb", javaMaxMb);
            params.putDouble("java_usage_pct", javaPct);
            params.putDouble("native_allocated_mb", nativeAllocMb);
            params.putDouble("system_avail_mb", sysAvailMb);
            params.putString("is_low_memory", String.valueOf(isLowMem));
            FirebaseAnalyticsManager.logEvent(AnalyticsSchema.EVENT_MEMORY_METRIC, params);
        } catch (Throwable t) {
            Log.w(TAG, "Error evaluating memory snapshot: " + t.getMessage(), t);
        }
    }

    private static double toMb(long bytes) {
        return Math.round((bytes / (1024.0 * 1024.0)) * 100.0) / 100.0;
    }

    private static String mapTrimLevelName(int level) {
        switch (level) {
            case ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE:
                return "TRIM_MEMORY_RUNNING_MODERATE";
            case ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW:
                return "TRIM_MEMORY_RUNNING_LOW";
            case ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL:
                return "TRIM_MEMORY_RUNNING_CRITICAL";
            case ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN:
                return "TRIM_MEMORY_UI_HIDDEN";
            case ComponentCallbacks2.TRIM_MEMORY_BACKGROUND:
                return "TRIM_MEMORY_BACKGROUND";
            case ComponentCallbacks2.TRIM_MEMORY_MODERATE:
                return "TRIM_MEMORY_MODERATE";
            case ComponentCallbacks2.TRIM_MEMORY_COMPLETE:
                return "TRIM_MEMORY_COMPLETE";
            default:
                return "TRIM_MEMORY_LEVEL_" + level;
        }
    }
}
