package com.nextai.camera.ui.common;

/**
 * Pure JVM unit test verifying hardware Back history restoration and exit confirmation trigger.
 */
public final class BackNavigationControllerTest {

    public static void main(String[] args) {
        BackNavigationController nav = new BackNavigationController();

        // 1. Mode history chain: Photo (1) -> Video (0) -> Clock (2)
        nav.recordModeTransition(1, 0);
        nav.recordModeTransition(0, 0); // Duplicate consecutive transition ignored
        nav.recordModeTransition(0, 2);

        BackNavigationController.Decision d1 = nav.resolveBackAction(false, false, 2);
        assertEquals(BackNavigationController.BackAction.RESTORE_PREVIOUS_MODE, d1.action, "Back from Clock -> Video");
        assertTrue(d1.targetCameraMode == 0, "Expected Video mode (0)");

        BackNavigationController.Decision d2 = nav.resolveBackAction(false, false, 0);
        assertEquals(BackNavigationController.BackAction.RESTORE_PREVIOUS_MODE, d2.action, "Back from Video -> Photo");
        assertTrue(d2.targetCameraMode == 1, "Expected Photo mode (1)");

        BackNavigationController.Decision d3 = nav.resolveBackAction(false, false, 1);
        assertEquals(BackNavigationController.BackAction.SHOW_EXIT_DIALOG, d3.action, "Back on Photo -> Show Exit Dialog");

        // 2. Fallback from non-Photo mode when history is empty returns to Photo
        nav.clear();
        BackNavigationController.Decision fallback = nav.resolveBackAction(false, false, 0);
        assertEquals(BackNavigationController.BackAction.RESTORE_PREVIOUS_MODE, fallback.action, "Empty history non-Photo -> Photo");
        assertTrue(fallback.targetCameraMode == 1, "Fallback target must be Photo (1)");

        // 3. Countdown & active video recording priority over mode history
        BackNavigationController.Decision cancelCd = nav.resolveBackAction(true, false, 1);
        assertEquals(BackNavigationController.BackAction.CANCEL_COUNTDOWN, cancelCd.action, "Countdown takes priority");

        BackNavigationController.Decision stopVid = nav.resolveBackAction(false, true, 0);
        assertEquals(BackNavigationController.BackAction.STOP_VIDEO_RECORDING, stopVid.action, "Recording stop takes priority");

        System.out.println("[BackNavigationControllerTest] PASS (mode history, countdown/video cancel, exit prompt verified)");
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
