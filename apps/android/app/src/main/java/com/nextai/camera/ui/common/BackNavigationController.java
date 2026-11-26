package com.nextai.camera.ui.common;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Pure-Java hardware Back navigation state machine tracking active camera modes
 * so Back cancels active work or steps back to previous modes before offering Exit.
 */
public final class BackNavigationController {

    public static final int DEFAULT_CAMERA_MODE = 1; // Photo mode
    public static final int MAX_HISTORY = 10;

    public enum BackAction {
        CANCEL_COUNTDOWN,
        STOP_VIDEO_RECORDING,
        RESTORE_PREVIOUS_MODE,
        SHOW_EXIT_DIALOG
    }

    public static final class Decision {
        public final BackAction action;
        public final int targetCameraMode;

        public Decision(BackAction action, int targetCameraMode) {
            this.action = action;
            this.targetCameraMode = targetCameraMode;
        }
    }

    private final Deque<Integer> modeHistory = new ArrayDeque<Integer>();

    public synchronized void recordModeTransition(int fromMode, int toMode) {
        if (fromMode == toMode) {
            return;
        }
        Integer top = modeHistory.peek();
        if (top == null || top.intValue() != fromMode) {
            if (modeHistory.size() >= MAX_HISTORY) {
                modeHistory.removeLast();
            }
            modeHistory.push(fromMode);
        }
    }

    public synchronized Decision resolveBackAction(boolean countdownActive,
                                                   boolean recordingVideo,
                                                   int currentMode) {
        if (countdownActive) {
            return new Decision(BackAction.CANCEL_COUNTDOWN, currentMode);
        }
        if (recordingVideo) {
            return new Decision(BackAction.STOP_VIDEO_RECORDING, currentMode);
        }
        while (!modeHistory.isEmpty() && modeHistory.peek().intValue() == currentMode) {
            modeHistory.pop();
        }
        if (!modeHistory.isEmpty()) {
            return new Decision(BackAction.RESTORE_PREVIOUS_MODE, modeHistory.pop().intValue());
        }
        if (currentMode != DEFAULT_CAMERA_MODE) {
            return new Decision(BackAction.RESTORE_PREVIOUS_MODE, DEFAULT_CAMERA_MODE);
        }
        return new Decision(BackAction.SHOW_EXIT_DIALOG, DEFAULT_CAMERA_MODE);
    }

    public synchronized void clear() {
        modeHistory.clear();
    }
}
