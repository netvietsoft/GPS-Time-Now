package com.nextai.camera.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Internal non-exported BroadcastReceiver handling scheduled work photo reminder triggers
 * and user swipe-dismiss analytics events.
 */
public final class WorkNotificationReceiver extends BroadcastReceiver {

    private static final String TAG = "WorkNotifReceiver";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (ctx == null || intent == null) {
            return;
        }
        String action = intent.getAction();
        if (WorkNotificationScheduler.ACTION_FIRE_REMINDER.equals(action)) {
            int dayNumber = intent.getIntExtra(WorkNotificationAnalytics.EXTRA_DAY_NUMBER, 1);
            String slotId = intent.getStringExtra(WorkNotificationAnalytics.EXTRA_SLOT_ID);
            int slotIndex = WorkNotificationPlan.resolveSlotIndex(slotId);
            String localDate = intent.getStringExtra(WorkNotificationAnalytics.EXTRA_LOCAL_DATE);
            boolean previewBypass = intent.getBooleanExtra("tn_debug_preview", false);

            WorkNotificationScheduler.postReminder(ctx, dayNumber, slotIndex, localDate, previewBypass);
            WorkNotificationScheduler.ensureScheduled(ctx);
            return;
        }
        if (WorkNotificationScheduler.ACTION_DISMISSED_REMINDER.equals(action)) {
            WorkNotificationAnalytics.logDismissed(ctx, intent);
            return;
        }
        Log.w(TAG, "Ignoring unexpected internal action: " + action);
    }
}
