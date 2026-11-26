package com.nextai.camera.notifications;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Loads notification copy on demand from assets/notifications/time_now_notifications_365_days_en.json
 * without retaining all 1,095 entries permanently in RAM.
 */
public final class WorkNotificationCatalog {

    private static final String TAG = "WorkNotifCatalog";
    private static final String ASSET_PATH = "notifications/time_now_notifications_365_days_en.json";

    public static final class NotificationCopy {
        public final String id;
        public final int dayNumber;
        public final int slotIndex;
        public final String slotId;
        public final String slotTime;
        public final String slotContext;
        public final String title;
        public final String body;
        public final String cta;
        public final String action;

        public NotificationCopy(int dayNumber, int slotIndex, String title, String body,
                                String cta, String action) {
            this.dayNumber = dayNumber;
            this.slotIndex = slotIndex;
            this.slotId = WorkNotificationPlan.SLOT_IDS[slotIndex];
            this.slotTime = WorkNotificationPlan.SLOT_TIMES[slotIndex];
            this.slotContext = WorkNotificationPlan.SLOT_CONTEXTS[slotIndex];
            this.id = WorkNotificationPlan.formatNotificationId(dayNumber, slotIndex);
            this.title = title;
            this.body = body;
            this.cta = cta;
            this.action = action;
        }
    }

    private WorkNotificationCatalog() {
    }

    public static NotificationCopy loadEntry(Context ctx, int dayNumber, int slotIndex) {
        int safeDay = Math.max(1, Math.min(WorkNotificationPlan.TOTAL_DAYS, dayNumber));
        int safeSlot = Math.max(0, Math.min(WorkNotificationPlan.SLOT_COUNT - 1, slotIndex));
        try {
            String jsonRaw = readAssetUtf8(ctx, ASSET_PATH);
            JSONObject root = new JSONObject(jsonRaw);
            String cta = root.optString("cta", WorkNotificationPlan.DEFAULT_CTA);
            String action = root.optString("action", WorkNotificationPlan.ACTION_OPEN_GPS_CAMERA);
            JSONArray days = root.getJSONArray("days");
            JSONArray daySlots = days.getJSONArray(safeDay - 1);
            JSONArray pair = daySlots.getJSONArray(safeSlot);
            String title = pair.optString(0, "").trim();
            String body = pair.optString(1, "").trim();
            if (!title.isEmpty() && !body.isEmpty()) {
                return new NotificationCopy(safeDay, safeSlot, title, body, cta, action);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to load notification asset day=" + safeDay + " slot=" + safeSlot
                    + ": " + t.getMessage(), t);
        }
        return buildFallbackCopy(safeDay, safeSlot);
    }

    private static String readAssetUtf8(Context ctx, String path) throws Exception {
        InputStream is = ctx.getApplicationContext().getAssets().open(path);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = is.read(buffer)) != -1) {
                bos.write(buffer, 0, read);
            }
            return bos.toString("UTF-8");
        } finally {
            is.close();
        }
    }

    private static NotificationCopy buildFallbackCopy(int dayNumber, int slotIndex) {
        if (slotIndex == 1) {
            return new NotificationCopy(dayNumber, slotIndex,
                    "Before Your Lunch Break",
                    "Before lunch, photograph your current work progress with location, full date, and time.",
                    WorkNotificationPlan.DEFAULT_CTA, WorkNotificationPlan.ACTION_OPEN_GPS_CAMERA);
        }
        if (slotIndex == 2) {
            return new NotificationCopy(dayNumber, slotIndex,
                    "One Photo Before You Leave",
                    "Finishing your shift? Take a work-area photo with GPS, date, and time for a clear closing record.",
                    WorkNotificationPlan.DEFAULT_CTA, WorkNotificationPlan.ACTION_OPEN_GPS_CAMERA);
        }
        return new NotificationCopy(dayNumber, slotIndex,
                "Your Workday Starts with a Photo",
                "Starting work? Photograph your task area with GPS, date, and time to record the beginning.",
                WorkNotificationPlan.DEFAULT_CTA, WorkNotificationPlan.ACTION_OPEN_GPS_CAMERA);
    }
}
