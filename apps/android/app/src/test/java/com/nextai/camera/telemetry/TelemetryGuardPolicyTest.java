package com.nextai.camera.telemetry;

/**
 * Pure JVM unit tests ensuring GA4 telemetry spam (routine memory_metric & task_event)
 * is strictly dropped while real RAM > 80% alerts and error tasks are forwarded cleanly.
 */
public final class TelemetryGuardPolicyTest {

    public static void main(String[] args) {
        long mb = 1024L * 1024L;
        long now = 1_700_000_000_000L;

        // 1. Routine memory snapshots (< 80% Java and < 80% system RAM) MUST NOT fire to GA4
        assertFalse(
                TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                        45 * mb, 256 * mb, 2200 * mb, 4096 * mb, false, "periodic_tick", now, 0L),
                "Normal periodic tick must be blocked from GA4");
        assertFalse(
                TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                        120 * mb, 256 * mb, 1000 * mb, 4096 * mb, false, "camera_capture_mode_1", now, 0L),
                "Normal camera capture (<80% RAM) must be blocked from GA4");

        // 2. Java heap > 80% MUST trigger GA4 alert (respecting 5-minute cooldown)
        assertTrue(
                TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                        215 * mb, 256 * mb, 2000 * mb, 4096 * mb, false, "camera_capture_mode_1", now, 0L),
                "Java heap > 80% must emit memory_metric alert");
        assertFalse(
                TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                        215 * mb, 256 * mb, 2000 * mb, 4096 * mb, false, "camera_capture_mode_1",
                        now + 60_000L, now),
                "Memory alert within 5-minute cooldown must be rate-limited");
        assertTrue(
                TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                        215 * mb, 256 * mb, 2000 * mb, 4096 * mb, false, "camera_capture_mode_1",
                        now + TelemetryGuardPolicy.MIN_MEMORY_ALERT_INTERVAL_MS, now),
                "Memory alert after cooldown must be allowed");

        // 3. System RAM > 80% or Android isLowMemory MUST trigger GA4 alert
        assertTrue(
                TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                        40 * mb, 256 * mb, 600 * mb, 4096 * mb, false, "trim_TRIM_MEMORY_RUNNING_LOW", now, 0L),
                "System RAM > 80% used must emit memory_metric alert");
        assertTrue(
                TelemetryGuardPolicy.shouldSendMemoryAlertToGa4(
                        40 * mb, 256 * mb, 2000 * mb, 4096 * mb, true, "critical_low_memory", now + 1000L, now),
                "isLowMemory must bypass cooldown immediately");

        // 4. Routine lifecycle & shutter task_events MUST NOT fire to GA4
        assertFalse(TelemetryGuardPolicy.shouldSendTaskEventToGa4("activity_lifecycle", "created"),
                "activity_lifecycle/created must NOT spam GA4");
        assertFalse(TelemetryGuardPolicy.shouldSendTaskEventToGa4("activity_lifecycle", "resumed"),
                "activity_lifecycle/resumed must NOT spam GA4");
        assertFalse(TelemetryGuardPolicy.shouldSendTaskEventToGa4("application", "startup"),
                "application/startup must NOT spam GA4");
        assertFalse(TelemetryGuardPolicy.shouldSendTaskEventToGa4("camera_shutter", "capture"),
                "camera_shutter/capture must NOT duplicate camera_capture in GA4");
        assertFalse(TelemetryGuardPolicy.shouldSendTaskEventToGa4("memory_trim", "TRIM_MEMORY_UI_HIDDEN"),
                "Routine UI_HIDDEN trim must NOT spam GA4");

        // 5. Severe memory & error task_events MUST fire to GA4
        assertTrue(TelemetryGuardPolicy.shouldSendTaskEventToGa4("memory_low", "critical_low_memory"),
                "memory_low must fire to GA4");
        assertTrue(TelemetryGuardPolicy.shouldSendTaskEventToGa4("memory_trim", "TRIM_MEMORY_RUNNING_CRITICAL"),
                "TRIM_MEMORY_RUNNING_CRITICAL must fire to GA4");
        assertTrue(TelemetryGuardPolicy.shouldSendTaskEventToGa4("camera_error", "capture_failed"),
                "camera_error must fire to GA4");

        // 6. Formatted details fit strictly within GA4 100-char limit
        String memDetails = TelemetryGuardPolicy.formatMemoryDetails(215.4, 256.0, 84.1, 92.3, 512.0, 4096.0, false);
        assertTrue(memDetails.length() <= 100 && memDetails.contains("84%"), "Unexpected memDetails: " + memDetails);
        String taskDetails = TelemetryGuardPolicy.formatTaskDetails("MainActivity", 42, 18);
        assertTrue(taskDetails.length() <= 100 && taskDetails.contains("MainActivity"), "Unexpected taskDetails: " + taskDetails);

        System.out.println("[TelemetryGuardPolicyTest] PASS (RAM > 80% gate, cooldown, & task_event noise filter verified)");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertFalse(boolean cond, String msg) {
        if (cond) throw new AssertionError(msg);
    }
}
