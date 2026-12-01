package com.nextai.camera.telemetry;

import java.util.Locale;

/**
 * Pure-JVM telemetry gate preventing GA4 event spam & API sampling.
 * Drops routine periodic memory snapshots and lifecycle task events from GA4;
 * only forwards high-RAM alerts (> 80% / low-memory) and error/critical task events.
 */
public final class TelemetryGuardPolicy {

    public static final double RAM_ALERT_THRESHOLD_PERCENT = 80.0;
    public static final long MIN_MEMORY_ALERT_INTERVAL_MS = 5L * 60L * 1000L;

    private TelemetryGuardPolicy() {
    }

    public static double computeUsagePercent(long usedBytes, long totalBytes) {
        if (totalBytes <= 0L || usedBytes <= 0L) {
            return 0.0;
        }
        double pct = (usedBytes * 100.0) / totalBytes;
        return Math.min(100.0, Math.round(pct * 10.0) / 10.0);
    }

    public static boolean isCriticalMemoryCondition(long javaUsedBytes, long javaMaxBytes,
                                                    long systemAvailBytes, long systemTotalBytes,
                                                    boolean isLowMemory, String triggerReason) {
        if (isLowMemory) {
            return true;
        }
        if (triggerReason != null) {
            String lower = triggerReason.toLowerCase(Locale.US);
            if (lower.contains("critical_low_memory")
                    || lower.contains("trim_memory_running_critical")
                    || lower.contains("trim_memory_complete")) {
                return true;
            }
        }
        double javaPct = computeUsagePercent(javaUsedBytes, javaMaxBytes);
        if (javaPct > RAM_ALERT_THRESHOLD_PERCENT) {
            return true;
        }
        long sysUsedBytes = Math.max(0L, systemTotalBytes - systemAvailBytes);
        double sysPct = computeUsagePercent(sysUsedBytes, systemTotalBytes);
        return sysPct > RAM_ALERT_THRESHOLD_PERCENT;
    }

    public static boolean shouldSendMemoryAlertToGa4(long javaUsedBytes, long javaMaxBytes,
                                                     long systemAvailBytes, long systemTotalBytes,
                                                     boolean isLowMemory, String triggerReason,
                                                     long nowMs, long lastSentMs) {
        if (!isCriticalMemoryCondition(
                javaUsedBytes, javaMaxBytes, systemAvailBytes, systemTotalBytes, isLowMemory, triggerReason)) {
            return false;
        }
        boolean isImmediateCritical = isLowMemory
                || (triggerReason != null && triggerReason.toLowerCase(Locale.US).contains("critical_low_memory"));
        if (isImmediateCritical) {
            return true;
        }
        if (lastSentMs <= 0L) {
            return true;
        }
        return (nowMs - lastSentMs) >= MIN_MEMORY_ALERT_INTERVAL_MS;
    }

    public static boolean shouldSendTaskEventToGa4(String category, String action) {
        String cat = category != null ? category.trim().toLowerCase(Locale.US) : "";
        String act = action != null ? action.trim().toLowerCase(Locale.US) : "";

        // Never forward routine lifecycle or normal shutter events to GA4 task_event
        if ("activity_lifecycle".equals(cat) || "application".equals(cat) || "camera_shutter".equals(cat)) {
            return false;
        }
        if ("memory_low".equals(cat)) {
            return true;
        }
        if ("memory_trim".equals(cat)) {
            return act.contains("running_low")
                    || act.contains("running_critical")
                    || act.contains("complete");
        }
        if (cat.endsWith("_error") || "error".equals(cat)) {
            return true;
        }
        return act.contains("error")
                || act.contains("fail")
                || act.contains("crash")
                || act.contains("timeout")
                || act.contains("critical")
                || act.contains("low_memory");
    }

    public static String formatMemoryDetails(double javaUsedMb, double javaMaxMb, double javaPct,
                                             double nativeAllocMb, double sysAvailMb, double sysTotalMb,
                                             boolean isLowMemory) {
        String raw = String.format(
                Locale.US,
                "java=%.0f/%.0fMB(%.0f%%) native=%.0fMB sysAvail=%.0f/%.0fMB low=%b",
                javaUsedMb, javaMaxMb, javaPct, nativeAllocMb, sysAvailMb, sysTotalMb, isLowMemory);
        return AnalyticsSchema.sanitizeParam(raw);
    }

    public static String formatTaskDetails(String targetName, int taskId, int activeThreads) {
        String target = AnalyticsSchema.nonEmptyOrDefault(targetName, "unknown");
        String raw = String.format(Locale.US, "%s | task=%d | threads=%d", target, taskId, activeThreads);
        return AnalyticsSchema.sanitizeParam(raw);
    }
}
