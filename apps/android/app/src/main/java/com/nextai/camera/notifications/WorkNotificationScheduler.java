package com.nextai.camera.notifications;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.util.Log;

import com.nextai.camera.CupertinoUi;
import com.nextai.camera.MainActivity;
import com.photo.gps.timenow.R;

import java.util.TimeZone;

/**
 * Schedules and posts Time Now's 365-day work photo reminders (08:00, 12:00, 17:00)
 * using Play-safe AlarmManager windows, deduplication, and Firebase click-time tracking.
 */
public final class WorkNotificationScheduler {

    public static final String TAG = "WorkNotifScheduler";
    public static final String CHANNEL_ID = "timenow_work_photo_reminders";
    public static final String ACTION_FIRE_REMINDER = "com.photo.gps.timenow.action.FIRE_WORK_REMINDER";
    public static final String ACTION_DISMISSED_REMINDER = "com.photo.gps.timenow.action.DISMISSED_WORK_REMINDER";

    private static final int REQ_ALARM_NEXT = 41001;
    private static final int REQ_OPEN_BODY = 41010;
    private static final int REQ_OPEN_CTA = 41020;
    private static final int REQ_DISMISS = 41030;
    private static final int NOTIF_ID_BASE = 5100;
    private static final String EXTRA_CONSUMED_FLAG = "tn_notif_handled";

    private WorkNotificationScheduler() {
    }

    public static void ensureScheduled(Context ctx) {
        if (ctx == null) return;
        Context appCtx = ctx.getApplicationContext();
        ensureChannel(appCtx);
        if (!WorkNotificationStore.isEnabled(appCtx)) {
            cancelPendingAlarm(appCtx);
            return;
        }
        long nowMs = System.currentTimeMillis();
        TimeZone tz = TimeZone.getDefault();
        String startYmd = WorkNotificationStore.getOrInitStartDateYmd(appCtx, nowMs, tz);
        String lastPosted = WorkNotificationStore.getLastPostedKey(appCtx);
        WorkNotificationPlan.ScheduledTrigger next =
                WorkNotificationPlan.computeNextTrigger(nowMs, tz, startYmd, lastPosted);

        scheduleAlarm(appCtx, next);
        if (WorkNotificationStore.markScheduledIfNew(appCtx, next.dedupKey)) {
            WorkNotificationAnalytics.logScheduled(appCtx, next);
        }
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        Context appCtx = ctx.getApplicationContext();
        WorkNotificationStore.setEnabled(appCtx, enabled);
        if (enabled) {
            ensureScheduled(appCtx);
        } else {
            cancelPendingAlarm(appCtx);
        }
    }

    public static boolean isEnabled(Context ctx) {
        return ctx != null && WorkNotificationStore.isEnabled(ctx.getApplicationContext());
    }

    public static boolean hasNotificationPermission(Context ctx) {
        if (ctx == null) return false;
        if (Build.VERSION.SDK_INT >= 33
                && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm == null || nm.areNotificationsEnabled();
    }

    public static boolean postReminder(Context ctx, int dayNumber, int slotIndex,
                                       String localDateYmd, boolean bypassDedup) {
        if (ctx == null) return false;
        Context appCtx = ctx.getApplicationContext();
        ensureChannel(appCtx);
        if (!WorkNotificationStore.isEnabled(appCtx) && !bypassDedup) {
            Log.i(TAG, "Skip post: user disabled reminders");
            return false;
        }
        if (!hasNotificationPermission(appCtx)) {
            Log.w(TAG, "Skip post: notification permission disabled");
            return false;
        }

        int safeSlot = Math.max(0, Math.min(WorkNotificationPlan.SLOT_COUNT - 1, slotIndex));
        String dateKey = WorkNotificationPlan.isValidYmd(localDateYmd)
                ? localDateYmd : WorkNotificationPlan.formatDateYmd(System.currentTimeMillis(), TimeZone.getDefault());
        String dedupKey = WorkNotificationPlan.formatDedupKey(dateKey, WorkNotificationPlan.SLOT_IDS[safeSlot]);
        if (!bypassDedup && WorkNotificationStore.isAlreadyPosted(appCtx, dedupKey)) {
            Log.i(TAG, "Skip duplicate reminder for " + dedupKey);
            return false;
        }

        WorkNotificationCatalog.NotificationCopy copy = WorkNotificationCatalog.loadEntry(appCtx, dayNumber, safeSlot);
        long postedAtMs = System.currentTimeMillis();
        Notification notification = buildNotification(appCtx, copy, dateKey, postedAtMs);

        NotificationManager nm = (NotificationManager) appCtx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            Log.w(TAG, "NotificationManager unavailable");
            return false;
        }
        nm.notify(NOTIF_ID_BASE + safeSlot, notification);
        if (!bypassDedup) {
            WorkNotificationStore.markPostedKey(appCtx, dedupKey);
        }
        WorkNotificationAnalytics.logPosted(appCtx, copy, dateKey, postedAtMs);
        return true;
    }

    public static boolean handleLaunchIntent(Activity act, Intent intent, Runnable onOpenGpsCamera) {
        if (act == null || intent == null) return false;
        String actionId = intent.getStringExtra(WorkNotificationAnalytics.EXTRA_ACTION_ID);
        if (!WorkNotificationPlan.ACTION_OPEN_GPS_CAMERA.equals(actionId)) {
            return false;
        }
        if (intent.getBooleanExtra(EXTRA_CONSUMED_FLAG, false)) {
            return false;
        }
        intent.putExtra(EXTRA_CONSUMED_FLAG, true);
        WorkNotificationAnalytics.logOpened(act.getApplicationContext(), intent);
        if (onOpenGpsCamera != null) {
            onOpenGpsCamera.run();
        }
        return true;
    }

    public static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Work Photo Reminders", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Daily GPS work photo reminders at 08:00, 12:00, and 17:00.");
        channel.enableVibration(true);
        nm.createNotificationChannel(channel);
    }

    private static void scheduleAlarm(Context ctx, WorkNotificationPlan.ScheduledTrigger trigger) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            Log.w(TAG, "AlarmManager unavailable");
            return;
        }
        PendingIntent pi = buildFirePendingIntent(ctx, trigger);
        try {
            am.cancel(pi);
            if (Build.VERSION.SDK_INT >= 23) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi);
            } else {
                am.set(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to schedule alarm: " + t.getMessage(), t);
        }
    }

    private static void cancelPendingAlarm(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(ctx, WorkNotificationReceiver.class);
        intent.setAction(ACTION_FIRE_REMINDER);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, REQ_ALARM_NEXT, intent, immutableFlags(PendingIntent.FLAG_NO_CREATE));
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    private static Notification buildNotification(Context ctx, WorkNotificationCatalog.NotificationCopy copy,
                                                  String localDateYmd, long postedAtMs) {
        PendingIntent bodyPi = buildOpenCameraPendingIntent(
                ctx, copy, localDateYmd, postedAtMs, "notification_body", REQ_OPEN_BODY + copy.slotIndex);
        PendingIntent ctaPi = buildOpenCameraPendingIntent(
                ctx, copy, localDateYmd, postedAtMs, "cta_take_photo", REQ_OPEN_CTA + copy.slotIndex);
        PendingIntent dismissPi = buildDismissPendingIntent(
                ctx, copy, postedAtMs, REQ_DISMISS + copy.slotIndex);

        Notification.Builder builder = (Build.VERSION.SDK_INT >= 26)
                ? new Notification.Builder(ctx, CHANNEL_ID)
                : new Notification.Builder(ctx);
        builder.setSmallIcon(R.drawable.ic_notif_camera)
                .setContentTitle(copy.title)
                .setContentText(copy.body)
                .setStyle(new Notification.BigTextStyle().bigText(copy.body))
                .setAutoCancel(true)
                .setContentIntent(bodyPi)
                .setDeleteIntent(dismissPi)
                .setWhen(postedAtMs)
                .setShowWhen(true)
                .setCategory(Notification.CATEGORY_REMINDER);

        if (Build.VERSION.SDK_INT >= 21) {
            builder.setColor(CupertinoUi.BRAND);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            builder.setLargeIcon(Icon.createWithResource(ctx, R.drawable.ic_nextai_launcher));
        }
        Notification.Action takePhotoAction = new Notification.Action.Builder(
                Icon.createWithResource(ctx, R.drawable.ic_notif_camera), copy.cta, ctaPi).build();
        builder.addAction(takePhotoAction);
        return builder.build();
    }

    private static PendingIntent buildFirePendingIntent(Context ctx, WorkNotificationPlan.ScheduledTrigger t) {
        Intent intent = new Intent(ctx, WorkNotificationReceiver.class);
        intent.setAction(ACTION_FIRE_REMINDER);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_DAY_NUMBER, t.dayNumber);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_SLOT_ID, t.slotId);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_LOCAL_DATE, t.localDateYmd);
        return PendingIntent.getBroadcast(ctx, REQ_ALARM_NEXT, intent, immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT));
    }

    private static PendingIntent buildOpenCameraPendingIntent(Context ctx, WorkNotificationCatalog.NotificationCopy copy,
                                                              String localDateYmd, long postedAtMs,
                                                              String openSource, int requestCode) {
        Intent intent = new Intent(ctx, MainActivity.class);
        intent.setAction(WorkNotificationPlan.ACTION_OPEN_GPS_CAMERA);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_ACTION_ID, copy.action);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_NOTIF_ID, copy.id);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_DAY_NUMBER, copy.dayNumber);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_SLOT_ID, copy.slotId);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_SLOT_TIME, copy.slotTime);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_SLOT_CONTEXT, copy.slotContext);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_LOCAL_DATE, localDateYmd);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_POSTED_AT_MS, postedAtMs);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_OPEN_SOURCE, openSource);
        return PendingIntent.getActivity(ctx, requestCode, intent, immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT));
    }

    private static PendingIntent buildDismissPendingIntent(Context ctx, WorkNotificationCatalog.NotificationCopy copy,
                                                           long postedAtMs, int requestCode) {
        Intent intent = new Intent(ctx, WorkNotificationReceiver.class);
        intent.setAction(ACTION_DISMISSED_REMINDER);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_NOTIF_ID, copy.id);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_DAY_NUMBER, copy.dayNumber);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_SLOT_ID, copy.slotId);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_SLOT_TIME, copy.slotTime);
        intent.putExtra(WorkNotificationAnalytics.EXTRA_POSTED_AT_MS, postedAtMs);
        return PendingIntent.getBroadcast(ctx, requestCode, intent, immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT));
    }

    private static int immutableFlags(int baseFlags) {
        return Build.VERSION.SDK_INT >= 23 ? (baseFlags | PendingIntent.FLAG_IMMUTABLE) : baseFlags;
    }
}
