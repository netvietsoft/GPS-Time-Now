package com.nextai.camera.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Recomputes future work photo notification schedules after device reboot,
 * package update, manual clock change, or time-zone change (never backlogs missed reminders).
 */
public final class WorkNotificationRescheduleReceiver extends BroadcastReceiver {

    private static final String TAG = "WorkNotifReschedule";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (ctx == null || intent == null) {
            return;
        }
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            Log.i(TAG, "Recomputing work photo notification schedule for action=" + action);
            WorkNotificationScheduler.ensureScheduled(ctx);
        }
    }
}
