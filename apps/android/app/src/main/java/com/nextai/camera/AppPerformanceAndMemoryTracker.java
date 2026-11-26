package com.nextai.camera;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Real-time Task, Memory & System Log Recorder for Time Now (com.photo.gps.timenow).
 * Tracks:
 * 1. Task & Activity Lifecycle (Task ID, Activity Stack, Thread Count, Background/Foreground)
 * 2. Memory Consumption (Java Heap, Native Heap, PSS RAM, Low Memory warnings, onTrimMemory)
 * 3. Log Stream (Internal JSONL, Logcat & Firebase Analytics Dispatcher)
 */
public class AppPerformanceAndMemoryTracker {
    public static final String TAG = "MemoryAndTaskTracker";

    private static final ExecutorService sDiskExecutor = Executors.newSingleThreadExecutor();
    private static final Handler sMainHandler = new Handler(Looper.getMainLooper());

    private static Application sApp;
    private static boolean sInitialized = false;
    private static String sCurrentActivityName = "None";
    private static int sCurrentTaskId = -1;
    private static boolean sIsInForeground = false;
    private static int sForegroundActivityCount = 0;

    private static final Runnable sPeriodicMonitorRunnable = new Runnable() {
        @Override
        public void run() {
            try {
                if (sIsInForeground) {
                    recordMemorySnapshot("periodic_tick");
                }
            } catch (Throwable tickErr) {
                Log.w(TAG, "Periodic memory tick warning: " + tickErr.getMessage());
            } finally {
                // Schedule next tick every 30 seconds
                sMainHandler.postDelayed(this, 30000);
            }
        }
    };

    public static synchronized void init(Application app) {
        if (sInitialized && sApp != null) return;
        sApp = app;
        sInitialized = true;

        Log.i(TAG, "AppPerformanceAndMemoryTracker initializing | PID=" + Process.myPid());

        // Register Activity Lifecycle Callbacks to automatically track Task & Memory
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                sCurrentActivityName = activity.getClass().getSimpleName();
                sCurrentTaskId = activity.getTaskId();
                recordTaskEvent("activity_lifecycle", "created", sCurrentActivityName, sCurrentTaskId);
                recordMemorySnapshot("activity_created_" + sCurrentActivityName);
            }

            @Override
            public void onActivityStarted(Activity activity) {
                sForegroundActivityCount++;
                sIsInForeground = (sForegroundActivityCount > 0);
                sCurrentActivityName = activity.getClass().getSimpleName();
                sCurrentTaskId = activity.getTaskId();
                recordTaskEvent("activity_lifecycle", "started", sCurrentActivityName, sCurrentTaskId);
            }

            @Override
            public void onActivityResumed(Activity activity) {
                sCurrentActivityName = activity.getClass().getSimpleName();
                sCurrentTaskId = activity.getTaskId();
                recordTaskEvent("activity_lifecycle", "resumed", sCurrentActivityName, sCurrentTaskId);
                recordMemorySnapshot("activity_resumed_" + sCurrentActivityName);
            }

            @Override
            public void onActivityPaused(Activity activity) {
                recordTaskEvent("activity_lifecycle", "paused", activity.getClass().getSimpleName(), activity.getTaskId());
            }

            @Override
            public void onActivityStopped(Activity activity) {
                sForegroundActivityCount = Math.max(0, sForegroundActivityCount - 1);
                sIsInForeground = (sForegroundActivityCount > 0);
                recordTaskEvent("activity_lifecycle", "stopped", activity.getClass().getSimpleName(), activity.getTaskId());
                if (!sIsInForeground) {
                    recordMemorySnapshot("app_entered_background");
                }
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
                recordTaskEvent("activity_lifecycle", "destroyed", activity.getClass().getSimpleName(), activity.getTaskId());
            }
        });

        // Initial snapshot
        recordTaskEvent("application", "startup", "NextAiApplication", -1);
        recordMemorySnapshot("app_startup");

        // Start periodic monitoring
        sMainHandler.postDelayed(sPeriodicMonitorRunnable, 15000);
    }

    /**
     * Record a Task Event (Task execution, background job, activity transition).
     */
    public static void recordTaskEvent(String taskType, String action, String targetName, int taskId) {
        try {
            long now = System.currentTimeMillis();
            SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
            isoFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

            JSONObject obj = new JSONObject();
            obj.put("event_type", "task_record");
            obj.put("task_type", taskType);
            obj.put("action", action);
            obj.put("target", targetName != null ? targetName : sCurrentActivityName);
            obj.put("task_id", taskId >= 0 ? taskId : sCurrentTaskId);
            obj.put("pid", Process.myPid());
            obj.put("active_threads", Thread.activeCount());
            obj.put("is_foreground", sIsInForeground);
            obj.put("timestamp", now);
            obj.put("iso_time", isoFormat.format(new Date(now)));

            // Logcat output
            Log.i(TAG, "[TASK] " + action + " -> " + targetName + " (TaskID=" + taskId + ", Threads=" + Thread.activeCount() + ")");

            // Append to internal task log
            writeToDiskLog("task_history.jsonl", obj.toString());

            // Dispatch to Firebase Analytics
            JSONObject fbParams = new JSONObject();
            fbParams.put("task_type", taskType);
            fbParams.put("task_action", action);
            fbParams.put("task_target", targetName);
            fbParams.put("task_id", taskId);
            fbParams.put("thread_count", Thread.activeCount());
            FirebaseAnalyticsManager.logEvent("task_event", fbParams);

        } catch (Throwable t) {
            Log.e(TAG, "Error recording task event: " + t.getMessage());
        }
    }

    /**
     * Capture comprehensive Memory Snapshot (Java Heap, Native Heap, System RAM, PSS).
     */
    public static void recordMemorySnapshot(final String triggerReason) {
        sDiskExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Runtime rt = Runtime.getRuntime();
                    long freeMemBytes = rt.freeMemory();
                    long totalMemBytes = rt.totalMemory();
                    long maxMemBytes = rt.maxMemory();
                    long usedMemBytes = totalMemBytes - freeMemBytes;

                    double javaUsedMb = Math.round((usedMemBytes / (1024.0 * 1024.0)) * 100.0) / 100.0;
                    double javaTotalMb = Math.round((totalMemBytes / (1024.0 * 1024.0)) * 100.0) / 100.0;
                    double javaMaxMb = Math.round((maxMemBytes / (1024.0 * 1024.0)) * 100.0) / 100.0;

                    long nativeAllocBytes = Debug.getNativeHeapAllocatedSize();
                    long nativeFreeBytes = Debug.getNativeHeapFreeSize();
                    long nativeTotalBytes = Debug.getNativeHeapSize();

                    double nativeAllocMb = Math.round((nativeAllocBytes / (1024.0 * 1024.0)) * 100.0) / 100.0;
                    double nativeFreeMb = Math.round((nativeFreeBytes / (1024.0 * 1024.0)) * 100.0) / 100.0;
                    double nativeTotalMb = Math.round((nativeTotalBytes / (1024.0 * 1024.0)) * 100.0) / 100.0;

                    // System RAM via ActivityManager
                    double systemAvailMb = 0;
                    double systemTotalMb = 0;
                    boolean isLowMem = false;
                    double lowMemThresholdMb = 0;

                    if (sApp != null) {
                        try {
                            ActivityManager am = (ActivityManager) sApp.getSystemService(Context.ACTIVITY_SERVICE);
                            if (am != null) {
                                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                                am.getMemoryInfo(mi);
                                systemAvailMb = Math.round((mi.availMem / (1024.0 * 1024.0)) * 100.0) / 100.0;
                                systemTotalMb = Math.round((mi.totalMem / (1024.0 * 1024.0)) * 100.0) / 100.0;
                                isLowMem = mi.lowMemory;
                                lowMemThresholdMb = Math.round((mi.threshold / (1024.0 * 1024.0)) * 100.0) / 100.0;
                            }
                        } catch (Throwable memErr) {
                            Log.w(TAG, "ActivityManager.getMemoryInfo warning: " + memErr.getMessage());
                        }
                    }

                    long now = System.currentTimeMillis();
                    SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
                    isoFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

                    JSONObject mem = new JSONObject();
                    mem.put("event_type", "memory_snapshot");
                    mem.put("trigger", triggerReason != null ? triggerReason : "manual");
                    mem.put("timestamp", now);
                    mem.put("iso_time", isoFormat.format(new Date(now)));
                    mem.put("current_activity", sCurrentActivityName);
                    mem.put("task_id", sCurrentTaskId);
                    mem.put("active_threads", Thread.activeCount());

                    // Java Heap
                    JSONObject javaHeap = new JSONObject();
                    javaHeap.put("used_mb", javaUsedMb);
                    javaHeap.put("total_mb", javaTotalMb);
                    javaHeap.put("max_mb", javaMaxMb);
                    mem.put("java_heap", javaHeap);

                    // Native Heap (C++ / OpenCV / Media)
                    JSONObject nativeHeap = new JSONObject();
                    nativeHeap.put("allocated_mb", nativeAllocMb);
                    nativeHeap.put("free_mb", nativeFreeMb);
                    nativeHeap.put("total_mb", nativeTotalMb);
                    mem.put("native_heap", nativeHeap);

                    // System Memory
                    JSONObject sysMem = new JSONObject();
                    sysMem.put("available_mb", systemAvailMb);
                    sysMem.put("total_mb", systemTotalMb);
                    sysMem.put("is_low_memory", isLowMem);
                    sysMem.put("threshold_mb", lowMemThresholdMb);
                    mem.put("system_ram", sysMem);

                    String payload = mem.toString();

                    // Logcat output for live streaming
                    Log.i(TAG, "[MEMORY] Trigger: " + triggerReason +
                            " | JavaHeap: " + javaUsedMb + "/" + javaMaxMb + "MB" +
                            " | NativeHeap: " + nativeAllocMb + "/" + nativeTotalMb + "MB" +
                            " | SysRAM Avail: " + systemAvailMb + "/" + systemTotalMb + "MB (Low=" + isLowMem + ")");

                    // Write to internal disk log
                    writeToDiskLog("memory_snapshots.jsonl", payload);

                    // Also format a human-readable CSV line
                    String csvLine = String.format(Locale.US,
                            "%s,%s,%s,%d,%d,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%b\n",
                            isoFormat.format(new Date(now)),
                            triggerReason,
                            sCurrentActivityName,
                            sCurrentTaskId,
                            Thread.activeCount(),
                            javaUsedMb,
                            javaMaxMb,
                            nativeAllocMb,
                            nativeTotalMb,
                            systemAvailMb,
                            systemTotalMb,
                            isLowMem);
                    writeToDiskLog("memory_log.csv", csvLine);

                    // Dispatch to Firebase Analytics
                    JSONObject fbParams = new JSONObject();
                    fbParams.put("trigger", triggerReason);
                    fbParams.put("java_used_mb", javaUsedMb);
                    fbParams.put("java_max_mb", javaMaxMb);
                    fbParams.put("native_allocated_mb", nativeAllocMb);
                    fbParams.put("system_avail_mb", systemAvailMb);
                    fbParams.put("is_low_memory", isLowMem);
                    fbParams.put("active_threads", Thread.activeCount());
                    fbParams.put("task_id", sCurrentTaskId);
                    FirebaseAnalyticsManager.logEvent("memory_metric", fbParams);

                } catch (Throwable t) {
                    Log.e(TAG, "Error recording memory snapshot: " + t.getMessage());
                }
            }
        });
    }

    /**
     * Handle Android onTrimMemory notifications
     */
    public static void onTrimMemory(int level) {
        String levelName;
        switch (level) {
            case android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE:
                levelName = "TRIM_MEMORY_RUNNING_MODERATE";
                break;
            case android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW:
                levelName = "TRIM_MEMORY_RUNNING_LOW";
                break;
            case android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL:
                levelName = "TRIM_MEMORY_RUNNING_CRITICAL";
                break;
            case android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN:
                levelName = "TRIM_MEMORY_UI_HIDDEN";
                break;
            case android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND:
                levelName = "TRIM_MEMORY_BACKGROUND";
                break;
            case android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE:
                levelName = "TRIM_MEMORY_MODERATE";
                break;
            case android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE:
                levelName = "TRIM_MEMORY_COMPLETE";
                break;
            default:
                levelName = "TRIM_MEMORY_LEVEL_" + level;
                break;
        }

        Log.w(TAG, "[MEMORY_TRIM] System requested memory trim: " + levelName + " (" + level + ")");
        recordTaskEvent("memory_trim", levelName, sCurrentActivityName, sCurrentTaskId);
        recordMemorySnapshot("trim_" + levelName);
    }

    /**
     * Handle Android onLowMemory notifications
     */
    public static void onLowMemory() {
        Log.e(TAG, "[MEMORY_LOW] System reported CRITICAL low memory!");
        recordTaskEvent("memory_low", "critical_low_memory", sCurrentActivityName, sCurrentTaskId);
        recordMemorySnapshot("critical_low_memory");
    }

    /**
     * General Structured Logger for application actions.
     */
    public static void log(String tag, String level, String message) {
        try {
            long now = System.currentTimeMillis();
            SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
            isoFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

            String logEntry = String.format(Locale.US, "[%s] [%s] [%s] %s\n",
                    isoFormat.format(new Date(now)),
                    level.toUpperCase(Locale.US),
                    tag,
                    message);

            writeToDiskLog("app_general.log", logEntry);
        } catch (Throwable logErr) {
            Log.w(TAG, "Structured log format warning: " + logErr.getMessage());
        }
    }

    private static final long MAX_LOG_FILE_BYTES = 512L * 1024L;

    private static void writeToDiskLog(final String fileName, final String line) {
        sDiskExecutor.execute(new Runnable() {
            @Override
            public void run() {
                if (sApp == null) return;
                FileOutputStream fos = null;
                try {
                    File f = new File(sApp.getFilesDir(), fileName);
                    boolean append = !(f.exists() && f.length() >= MAX_LOG_FILE_BYTES);
                    fos = new FileOutputStream(f, append);
                    fos.write((line.endsWith("\n") ? line : line + "\n").getBytes(StandardCharsets.UTF_8));
                } catch (Throwable diskErr) {
                    Log.w(TAG, "Disk log write warning (" + fileName + "): " + diskErr.getMessage());
                } finally {
                    if (fos != null) {
                        try {
                            fos.close();
                        } catch (Throwable closeErr) {
                            Log.w(TAG, "Disk log close warning: " + closeErr.getMessage());
                        }
                    }
                }
            }
        });
    }
}
