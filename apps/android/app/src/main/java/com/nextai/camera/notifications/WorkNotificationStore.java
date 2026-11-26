package com.nextai.camera.notifications;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.TimeZone;

/**
 * Persistent SharedPreferences repository for notification preferences, 365-day start date,
 * duplicate prevention, per-slot/per-hour click tallies, and short-window capture attribution.
 */
public final class WorkNotificationStore {

    private static final String PREFS_NAME = "timenow_work_notifications";
    private static final String KEY_ENABLED = "reminders_enabled";
    private static final String KEY_START_DATE = "start_date_ymd";
    private static final String KEY_LAST_POSTED = "last_posted_key";
    private static final String KEY_LAST_SCHEDULED = "last_scheduled_key";
    private static final String KEY_SLOT_PREFIX = "slot_clicks_";
    private static final String KEY_HOUR_PREFIX = "hour_clicks_";

    private static final String KEY_ATTR_NOTIF_ID = "attr_notif_id";
    private static final String KEY_ATTR_SLOT_ID = "attr_slot_id";
    private static final String KEY_ATTR_SLOT_TIME = "attr_slot_time";
    private static final String KEY_ATTR_CLICK_HOUR = "attr_click_hour_label";
    private static final String KEY_ATTR_OPENED_AT = "attr_opened_at_ms";
    private static final long CAPTURE_ATTRIBUTION_WINDOW_MS = 5L * 60L * 1000L;

    public static final class PendingCaptureAttribution {
        public final String notifId;
        public final String slotId;
        public final String slotTime;
        public final String clickHourLabel;

        PendingCaptureAttribution(String notifId, String slotId, String slotTime, String clickHourLabel) {
            this.notifId = notifId;
            this.slotId = slotId;
            this.slotTime = slotTime;
            this.clickHourLabel = clickHourLabel;
        }
    }

    private WorkNotificationStore() {
    }

    public static boolean isEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static String getOrInitStartDateYmd(Context ctx, long nowMs, TimeZone tz) {
        SharedPreferences sp = prefs(ctx);
        String saved = sp.getString(KEY_START_DATE, "");
        if (WorkNotificationPlan.isValidYmd(saved)) {
            return saved;
        }
        String today = WorkNotificationPlan.formatDateYmd(nowMs, tz);
        sp.edit().putString(KEY_START_DATE, today).apply();
        return today;
    }

    public static String getLastPostedKey(Context ctx) {
        return prefs(ctx).getString(KEY_LAST_POSTED, "");
    }

    public static void markPostedKey(Context ctx, String dedupKey) {
        if (dedupKey == null || dedupKey.isEmpty()) {
            return;
        }
        prefs(ctx).edit().putString(KEY_LAST_POSTED, dedupKey).apply();
    }

    public static boolean isAlreadyPosted(Context ctx, String dedupKey) {
        return dedupKey != null && !dedupKey.isEmpty() && dedupKey.equals(getLastPostedKey(ctx));
    }

    public static boolean markScheduledIfNew(Context ctx, String dedupKey) {
        if (dedupKey == null || dedupKey.isEmpty()) {
            return false;
        }
        SharedPreferences sp = prefs(ctx);
        if (dedupKey.equals(sp.getString(KEY_LAST_SCHEDULED, ""))) {
            return false;
        }
        sp.edit().putString(KEY_LAST_SCHEDULED, dedupKey).apply();
        return true;
    }

    public static void recordOpenStats(Context ctx, String slotId, int clickHour24) {
        SharedPreferences sp = prefs(ctx);
        String slotKey = KEY_SLOT_PREFIX + slotId;
        int safeHour = Math.max(0, Math.min(23, clickHour24));
        String hourKey = KEY_HOUR_PREFIX + safeHour;
        sp.edit()
                .putInt(slotKey, sp.getInt(slotKey, 0) + 1)
                .putInt(hourKey, sp.getInt(hourKey, 0) + 1)
                .apply();
    }

    public static String resolveTopClickedSlot(Context ctx) {
        SharedPreferences sp = prefs(ctx);
        int[] counts = new int[WorkNotificationPlan.SLOT_COUNT];
        for (int i = 0; i < WorkNotificationPlan.SLOT_COUNT; i++) {
            counts[i] = sp.getInt(KEY_SLOT_PREFIX + WorkNotificationPlan.SLOT_IDS[i], 0);
        }
        return WorkNotificationPlan.resolveTopLabel(counts, WorkNotificationPlan.SLOT_TIMES);
    }

    public static String resolveTopClickHourLabel(Context ctx) {
        SharedPreferences sp = prefs(ctx);
        int[] counts = new int[24];
        String[] labels = new String[24];
        for (int h = 0; h < 24; h++) {
            counts[h] = sp.getInt(KEY_HOUR_PREFIX + h, 0);
            labels[h] = WorkNotificationPlan.formatHourLabel(h);
        }
        return WorkNotificationPlan.resolveTopLabel(counts, labels);
    }

    public static void savePendingCaptureAttribution(Context ctx, String notifId, String slotId,
                                                     String slotTime, String clickHourLabel, long openedAtMs) {
        prefs(ctx).edit()
                .putString(KEY_ATTR_NOTIF_ID, notifId)
                .putString(KEY_ATTR_SLOT_ID, slotId)
                .putString(KEY_ATTR_SLOT_TIME, slotTime)
                .putString(KEY_ATTR_CLICK_HOUR, clickHourLabel)
                .putLong(KEY_ATTR_OPENED_AT, openedAtMs)
                .apply();
    }

    public static PendingCaptureAttribution consumePendingCaptureAttribution(Context ctx, long nowMs) {
        SharedPreferences sp = prefs(ctx);
        long openedAt = sp.getLong(KEY_ATTR_OPENED_AT, 0L);
        String notifId = sp.getString(KEY_ATTR_NOTIF_ID, "");
        if (openedAt <= 0L || notifId.isEmpty() || (nowMs - openedAt) > CAPTURE_ATTRIBUTION_WINDOW_MS) {
            return null;
        }
        PendingCaptureAttribution attr = new PendingCaptureAttribution(
                notifId,
                sp.getString(KEY_ATTR_SLOT_ID, "0800"),
                sp.getString(KEY_ATTR_SLOT_TIME, "08:00"),
                sp.getString(KEY_ATTR_CLICK_HOUR, "08:00"));
        sp.edit().remove(KEY_ATTR_OPENED_AT).remove(KEY_ATTR_NOTIF_ID).apply();
        return attr;
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}
