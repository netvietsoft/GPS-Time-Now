package com.nextai.camera.notifications;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Pure-Java scheduling, 365-day cyclic indexing, deduplication, and Firebase click-time
 * bucketing rules for Time Now's 3x daily work photo notifications (08:00, 12:00, 17:00).
 */
public final class WorkNotificationPlan {

    public static final int TOTAL_DAYS = 365;
    public static final int SLOT_COUNT = 3;
    public static final String ACTION_OPEN_GPS_CAMERA = "OPEN_GPS_CAMERA";
    public static final String DEFAULT_CTA = "Take Photo";

    public static final int[] SLOT_HOURS = { 8, 12, 17 };
    public static final int[] SLOT_MINUTES = { 0, 0, 0 };
    public static final String[] SLOT_IDS = { "0800", "1200", "1700" };
    public static final String[] SLOT_TIMES = { "08:00", "12:00", "17:00" };
    public static final String[] SLOT_CONTEXTS = { "work_start", "midday_checkout", "shift_end" };

    private static final String[] WEEKDAY_LABELS = {
        "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"
    };
    private static final long MILLIS_PER_DAY = 86_400_000L;

    public static final class ScheduledTrigger {
        public final String localDateYmd;
        public final int dayNumber;
        public final int slotIndex;
        public final String slotId;
        public final String slotTime;
        public final String slotContext;
        public final String notifId;
        public final String dedupKey;
        public final long triggerAtMs;

        public ScheduledTrigger(String localDateYmd, int dayNumber, int slotIndex, long triggerAtMs) {
            this.localDateYmd = localDateYmd;
            this.dayNumber = dayNumber;
            this.slotIndex = slotIndex;
            this.slotId = SLOT_IDS[slotIndex];
            this.slotTime = SLOT_TIMES[slotIndex];
            this.slotContext = SLOT_CONTEXTS[slotIndex];
            this.notifId = formatNotificationId(dayNumber, slotIndex);
            this.dedupKey = formatDedupKey(localDateYmd, this.slotId);
            this.triggerAtMs = triggerAtMs;
        }
    }

    private WorkNotificationPlan() {
    }

    public static String formatDateYmd(Calendar cal) {
        return String.format(Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
    }

    public static String formatDateYmd(long epochMs, TimeZone tz) {
        Calendar cal = Calendar.getInstance(tz != null ? tz : TimeZone.getDefault());
        cal.setTimeInMillis(epochMs);
        return formatDateYmd(cal);
    }

    public static int computeDayNumber(String startDateYmd, String currentDateYmd) {
        long startDay = parseYmdToEpochDay(startDateYmd);
        long currentDay = parseYmdToEpochDay(currentDateYmd);
        if (startDay < 0 || currentDay < 0 || currentDay < startDay) {
            return 1;
        }
        long diff = currentDay - startDay;
        return (int) (diff % TOTAL_DAYS) + 1;
    }

    /**
     * Computes the next strictly-future reminder slot in device-local time.
     * Missed past slots are skipped (never delivers a backlog), and already-posted slots
     * matching lastPostedKey are skipped to prevent duplicates.
     */
    public static ScheduledTrigger computeNextTrigger(long nowMs, TimeZone tz,
                                                      String startDateYmd, String lastPostedKey) {
        TimeZone zone = (tz != null) ? tz : TimeZone.getDefault();
        Calendar probe = Calendar.getInstance(zone);
        probe.setTimeInMillis(nowMs);
        String effectiveStart = isValidYmd(startDateYmd) ? startDateYmd : formatDateYmd(probe);

        for (int dayOffset = 0; dayOffset <= 2; dayOffset++) {
            Calendar dayCal = Calendar.getInstance(zone);
            dayCal.setTimeInMillis(nowMs);
            dayCal.add(Calendar.DAY_OF_YEAR, dayOffset);
            String dateYmd = formatDateYmd(dayCal);
            int dayNum = computeDayNumber(effectiveStart, dateYmd);

            for (int slotIdx = 0; slotIdx < SLOT_COUNT; slotIdx++) {
                Calendar slotCal = (Calendar) dayCal.clone();
                slotCal.set(Calendar.HOUR_OF_DAY, SLOT_HOURS[slotIdx]);
                slotCal.set(Calendar.MINUTE, SLOT_MINUTES[slotIdx]);
                slotCal.set(Calendar.SECOND, 0);
                slotCal.set(Calendar.MILLISECOND, 0);

                long slotMs = slotCal.getTimeInMillis();
                String dedupKey = formatDedupKey(dateYmd, SLOT_IDS[slotIdx]);
                if (slotMs > nowMs && !dedupKey.equals(lastPostedKey)) {
                    return new ScheduledTrigger(dateYmd, dayNum, slotIdx, slotMs);
                }
            }
        }
        return buildFallbackNextMorning(nowMs, zone, effectiveStart);
    }

    public static String formatNotificationId(int dayNumber, int slotIndex) {
        int safeDay = Math.max(1, Math.min(TOTAL_DAYS, dayNumber));
        int safeSlot = Math.max(0, Math.min(SLOT_COUNT - 1, slotIndex));
        return String.format(Locale.US, "tn_d%03d_%s", safeDay, SLOT_IDS[safeSlot]);
    }

    public static String formatDedupKey(String localDateYmd, String slotId) {
        return localDateYmd + "_" + slotId;
    }

    public static String formatHourLabel(int hour24) {
        int clamped = Math.max(0, Math.min(23, hour24));
        return String.format(Locale.US, "%02d:00", clamped);
    }

    public static String computeClickTimeBucket(int hour24) {
        if (hour24 < 6) return "00_06_late_night";
        if (hour24 < 9) return "06_09_morning";
        if (hour24 < 12) return "09_12_late_morning";
        if (hour24 < 14) return "12_14_lunch";
        if (hour24 < 17) return "14_17_afternoon";
        if (hour24 < 20) return "17_20_evening";
        return "20_24_night";
    }

    public static String computeOpenDelayBucket(long delayMinutes) {
        if (delayMinutes <= 5L) return "instant_0_5m";
        if (delayMinutes <= 15L) return "quick_5_15m";
        if (delayMinutes <= 60L) return "medium_15_60m";
        return "late_60m_plus";
    }

    public static String weekdayLabel(int calendarDayOfWeek) {
        int idx = calendarDayOfWeek - Calendar.SUNDAY;
        if (idx < 0 || idx >= WEEKDAY_LABELS.length) {
            return "Mon";
        }
        return WEEKDAY_LABELS[idx];
    }

    public static boolean isWeekend(int calendarDayOfWeek) {
        return calendarDayOfWeek == Calendar.SATURDAY || calendarDayOfWeek == Calendar.SUNDAY;
    }

    public static int resolveSlotIndex(String slotId) {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (SLOT_IDS[i].equals(slotId)) {
                return i;
            }
        }
        return 0;
    }

    public static String resolveTopLabel(int[] counts, String[] labels) {
        if (counts == null || labels == null || counts.length == 0 || counts.length != labels.length) {
            return "unknown";
        }
        int bestIdx = -1;
        int bestCount = 0;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > bestCount) {
                bestCount = counts[i];
                bestIdx = i;
            }
        }
        return bestIdx >= 0 ? labels[bestIdx] : "unknown";
    }

    public static boolean isValidYmd(String ymd) {
        return parseYmdToEpochDay(ymd) >= 0;
    }

    private static ScheduledTrigger buildFallbackNextMorning(long nowMs, TimeZone zone, String effectiveStart) {
        Calendar cal = Calendar.getInstance(zone);
        cal.setTimeInMillis(nowMs);
        cal.add(Calendar.DAY_OF_YEAR, 1);
        cal.set(Calendar.HOUR_OF_DAY, SLOT_HOURS[0]);
        cal.set(Calendar.MINUTE, SLOT_MINUTES[0]);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        String dateYmd = formatDateYmd(cal);
        int dayNum = computeDayNumber(effectiveStart, dateYmd);
        return new ScheduledTrigger(dateYmd, dayNum, 0, cal.getTimeInMillis());
    }

    private static long parseYmdToEpochDay(String ymd) {
        if (ymd == null || ymd.length() != 10 || ymd.charAt(4) != '-' || ymd.charAt(7) != '-') {
            return -1L;
        }
        try {
            int year = Integer.parseInt(ymd.substring(0, 4));
            int month = Integer.parseInt(ymd.substring(5, 7));
            int day = Integer.parseInt(ymd.substring(8, 10));
            if (month < 1 || month > 12 || day < 1 || day > 31) {
                return -1L;
            }
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.clear();
            utc.set(year, month - 1, day, 12, 0, 0);
            return utc.getTimeInMillis() / MILLIS_PER_DAY;
        } catch (NumberFormatException ex) {
            return -1L;
        }
    }
}
