package com.nextai.camera.notifications;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import com.nextai.camera.FirebaseAnalyticsManager;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Firebase Analytics tracker for Time Now work notifications.
 * Captures exact scheduled slot (08:00/12:00/17:00), actual local click hour (00:00..23:00),
 * time-of-day bucket, day-of-week, open delay, and user properties for peak engagement analysis.
 */
public final class WorkNotificationAnalytics {

    public static final String TAG = "WorkNotifAnalytics";

    public static final String EXTRA_NOTIF_ID = "tn_notif_id";
    public static final String EXTRA_DAY_NUMBER = "tn_day_number";
    public static final String EXTRA_SLOT_ID = "tn_slot_id";
    public static final String EXTRA_SLOT_TIME = "tn_slot_time";
    public static final String EXTRA_SLOT_CONTEXT = "tn_slot_context";
    public static final String EXTRA_LOCAL_DATE = "tn_local_date";
    public static final String EXTRA_POSTED_AT_MS = "tn_posted_at_ms";
    public static final String EXTRA_OPEN_SOURCE = "tn_open_source";
    public static final String EXTRA_ACTION_ID = "tn_action_id";

    private WorkNotificationAnalytics() {
    }

    public static void logScheduled(Context ctx, WorkNotificationPlan.ScheduledTrigger trigger) {
        if (ctx == null || trigger == null) return;
        FirebaseAnalyticsManager.init(ctx);
        Bundle p = new Bundle();
        p.putString("notif_id", trigger.notifId);
        p.putLong("day_number", trigger.dayNumber);
        p.putString("slot_id", trigger.slotId);
        p.putString("slot_time", trigger.slotTime);
        p.putString("slot_context", trigger.slotContext);
        p.putString("local_date", trigger.localDateYmd);
        FirebaseAnalyticsManager.logEvent("notif_scheduled", p);
        Log.i(TAG, "Scheduled " + trigger.notifId + " (" + trigger.slotTime + " on " + trigger.localDateYmd + ")");
    }

    public static void logPosted(Context ctx, WorkNotificationCatalog.NotificationCopy copy,
                                 String localDateYmd, long postedAtMs) {
        if (ctx == null || copy == null) return;
        FirebaseAnalyticsManager.init(ctx);
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        cal.setTimeInMillis(postedAtMs);
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int dow = cal.get(Calendar.DAY_OF_WEEK);

        Bundle p = new Bundle();
        p.putString("notif_id", copy.id);
        p.putLong("day_number", copy.dayNumber);
        p.putString("slot_id", copy.slotId);
        p.putString("slot_time", copy.slotTime);
        p.putString("slot_context", copy.slotContext);
        p.putLong("posted_hour", hour);
        p.putString("posted_hour_label", WorkNotificationPlan.formatHourLabel(hour));
        p.putString("day_of_week", WorkNotificationPlan.weekdayLabel(dow));
        p.putString("is_weekend", String.valueOf(WorkNotificationPlan.isWeekend(dow)));
        p.putString("local_date", localDateYmd);
        FirebaseAnalyticsManager.logEvent("notif_posted", p);
        Log.i(TAG, "Posted " + copy.id + " slot=" + copy.slotTime + " hour=" + hour);
    }

    public static void logOpened(Context ctx, Intent intent) {
        if (ctx == null || intent == null) return;
        FirebaseAnalyticsManager.init(ctx);

        long nowMs = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        cal.setTimeInMillis(nowMs);
        int clickHour = cal.get(Calendar.HOUR_OF_DAY);
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        String clickHourLabel = WorkNotificationPlan.formatHourLabel(clickHour);

        String notifId = safeExtra(intent, EXTRA_NOTIF_ID, "tn_d001_0800");
        int dayNumber = intent.getIntExtra(EXTRA_DAY_NUMBER, 1);
        String slotId = safeExtra(intent, EXTRA_SLOT_ID, "0800");
        String slotTime = safeExtra(intent, EXTRA_SLOT_TIME, "08:00");
        String slotContext = safeExtra(intent, EXTRA_SLOT_CONTEXT, "work_start");
        String openSource = safeExtra(intent, EXTRA_OPEN_SOURCE, "notification_body");
        String localDate = safeExtra(intent, EXTRA_LOCAL_DATE, WorkNotificationPlan.formatDateYmd(cal));
        long postedAtMs = intent.getLongExtra(EXTRA_POSTED_AT_MS, nowMs);
        long delayMin = Math.max(0L, (nowMs - postedAtMs) / 60_000L);

        Bundle p = new Bundle();
        p.putString("notif_id", notifId);
        p.putLong("day_number", dayNumber);
        p.putString("slot_id", slotId);
        p.putString("slot_time", slotTime);
        p.putString("slot_context", slotContext);
        p.putString("open_source", openSource);
        p.putLong("click_hour", clickHour);
        p.putString("click_hour_label", clickHourLabel);
        p.putString("click_time_bucket", WorkNotificationPlan.computeClickTimeBucket(clickHour));
        p.putString("day_of_week", WorkNotificationPlan.weekdayLabel(dow));
        p.putString("is_weekend", String.valueOf(WorkNotificationPlan.isWeekend(dow)));
        p.putLong("open_delay_minutes", delayMin);
        p.putString("open_delay_bucket", WorkNotificationPlan.computeOpenDelayBucket(delayMin));
        p.putString("local_date", localDate);
        FirebaseAnalyticsManager.logEvent("notif_opened", p);

        WorkNotificationStore.recordOpenStats(ctx, slotId, clickHour);
        String topSlot = WorkNotificationStore.resolveTopClickedSlot(ctx);
        String topHour = WorkNotificationStore.resolveTopClickHourLabel(ctx);
        FirebaseAnalyticsManager.setUserProperty("top_notif_slot", topSlot);
        FirebaseAnalyticsManager.setUserProperty("top_notif_click_hour", topHour);
        WorkNotificationStore.savePendingCaptureAttribution(ctx, notifId, slotId, slotTime, clickHourLabel, nowMs);

        Log.i(TAG, "Opened " + notifId + " slot=" + slotTime + " clickHour=" + clickHourLabel
                + " delayMin=" + delayMin + " topSlot=" + topSlot + " topHour=" + topHour);
    }

    public static void logDismissed(Context ctx, Intent intent) {
        if (ctx == null || intent == null) return;
        FirebaseAnalyticsManager.init(ctx);
        long nowMs = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        cal.setTimeInMillis(nowMs);
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        long postedAtMs = intent.getLongExtra(EXTRA_POSTED_AT_MS, nowMs);
        long delayMin = Math.max(0L, (nowMs - postedAtMs) / 60_000L);

        Bundle p = new Bundle();
        p.putString("notif_id", safeExtra(intent, EXTRA_NOTIF_ID, "unknown"));
        p.putLong("day_number", intent.getIntExtra(EXTRA_DAY_NUMBER, 1));
        p.putString("slot_id", safeExtra(intent, EXTRA_SLOT_ID, "0800"));
        p.putString("slot_time", safeExtra(intent, EXTRA_SLOT_TIME, "08:00"));
        p.putLong("dismiss_hour", hour);
        p.putString("dismiss_hour_label", WorkNotificationPlan.formatHourLabel(hour));
        p.putLong("open_delay_minutes", delayMin);
        FirebaseAnalyticsManager.logEvent("notif_dismissed", p);
    }

    public static void logPhotoCapturedIfAttributed(Context ctx, String templateName) {
        if (ctx == null) return;
        WorkNotificationStore.PendingCaptureAttribution attr =
                WorkNotificationStore.consumePendingCaptureAttribution(ctx, System.currentTimeMillis());
        if (attr == null) return;

        FirebaseAnalyticsManager.init(ctx);
        Bundle p = new Bundle();
        p.putString("notif_id", attr.notifId);
        p.putString("slot_id", attr.slotId);
        p.putString("slot_time", attr.slotTime);
        p.putString("click_hour_label", attr.clickHourLabel);
        p.putString("watermark_template", templateName != null ? templateName : "Time&Location");
        FirebaseAnalyticsManager.logEvent("notif_camera_captured", p);
        Log.i(TAG, "Attributed camera capture to " + attr.notifId + " (slot=" + attr.slotTime + ")");
    }

    private static String safeExtra(Intent intent, String key, String fallback) {
        String val = intent.getStringExtra(key);
        return (val != null && !val.trim().isEmpty()) ? val.trim() : fallback;
    }
}
