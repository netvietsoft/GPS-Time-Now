package com.nextai.camera.notifications;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Pure JVM unit tests for 365-day work photo notification scheduling,
 * deduplication, cyclic wrap-around, timezone shifts, and Firebase click-time analytics.
 */
public final class WorkNotificationPlanTest {

    public static void main(String[] args) {
        testDayNumberCycle();
        testSkipMissedBacklogAndSameDayAdvance();
        testEveningAdvancesToNextDayMorning();
        testDeduplicationSkipsAlreadyPostedSlot();
        testTimezoneRecomputation();
        testFirebaseClickBucketsAndPeakResolution();
        System.out.println("[WorkNotificationPlanTest] PASS (365-day cycle, skip-missed, dedup, TZ & peak click-hour verified)");
    }

    private static void testDayNumberCycle() {
        assertEqual(1, WorkNotificationPlan.computeDayNumber("2026-01-01", "2026-01-01"), "Day 1");
        assertEqual(2, WorkNotificationPlan.computeDayNumber("2026-01-01", "2026-01-02"), "Day 2");
        assertEqual(365, WorkNotificationPlan.computeDayNumber("2026-01-01", "2026-12-31"), "Day 365");
        assertEqual(1, WorkNotificationPlan.computeDayNumber("2026-01-01", "2027-01-01"), "Day 366 restarts Day 1");
        assertEqual(1, WorkNotificationPlan.computeDayNumber("2026-05-10", "2026-05-01"), "Clock drift clamps to Day 1");
        assertEqual("tn_d001_0800", WorkNotificationPlan.formatNotificationId(1, 0), "ID Day 1 08:00");
        assertEqual("tn_d365_1700", WorkNotificationPlan.formatNotificationId(365, 2), "ID Day 365 17:00");
    }

    private static void testSkipMissedBacklogAndSameDayAdvance() {
        TimeZone tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
        long at0730 = epochMs(tz, 2026, 11, 20, 7, 30);
        WorkNotificationPlan.ScheduledTrigger t1 =
                WorkNotificationPlan.computeNextTrigger(at0730, tz, "2026-11-20", "");
        assertEqual("0800", t1.slotId, "07:30 -> 08:00 slot");
        assertEqual(1, t1.dayNumber, "Same day 1 for 08:00");

        long at1430 = epochMs(tz, 2026, 11, 20, 14, 30);
        WorkNotificationPlan.ScheduledTrigger t2 =
                WorkNotificationPlan.computeNextTrigger(at1430, tz, "2026-11-20", "");
        assertEqual("1700", t2.slotId, "14:30 skips missed 08:00 & 12:00 -> picks 17:00");
        assertEqual(1, t2.dayNumber, "Same day 1 for 17:00");
        assertTrue(t2.triggerAtMs > at1430, "Trigger must be strictly in the future");
    }

    private static void testEveningAdvancesToNextDayMorning() {
        TimeZone tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
        long at1915 = epochMs(tz, 2026, 11, 20, 19, 15);
        WorkNotificationPlan.ScheduledTrigger t =
                WorkNotificationPlan.computeNextTrigger(at1915, tz, "2026-11-20", "");
        assertEqual("2026-11-21", t.localDateYmd, "After 17:00 moves to next local day");
        assertEqual(2, t.dayNumber, "Next local day is Day 2");
        assertEqual("0800", t.slotId, "First slot of next day is 08:00");
        assertEqual("tn_d002_0800", t.notifId, "Day 2 08:00 ID");
    }

    private static void testDeduplicationSkipsAlreadyPostedSlot() {
        TimeZone tz = TimeZone.getTimeZone("Asia/Ho_Chi_Minh");
        long at0759 = epochMs(tz, 2026, 11, 20, 7, 59);
        WorkNotificationPlan.ScheduledTrigger t =
                WorkNotificationPlan.computeNextTrigger(at0759, tz, "2026-11-20", "2026-11-20_0800");
        assertEqual("1200", t.slotId, "Already-posted 08:00 slot must be skipped for 12:00");
    }

    private static void testTimezoneRecomputation() {
        TimeZone utc = TimeZone.getTimeZone("UTC");
        TimeZone tokyo = TimeZone.getTimeZone("Asia/Tokyo");
        long instant = epochMs(utc, 2026, 11, 20, 4, 0); // 04:00 UTC = 13:00 JST
        WorkNotificationPlan.ScheduledTrigger utcTrig =
                WorkNotificationPlan.computeNextTrigger(instant, utc, "2026-11-20", "");
        WorkNotificationPlan.ScheduledTrigger tokyoTrig =
                WorkNotificationPlan.computeNextTrigger(instant, tokyo, "2026-11-20", "");
        assertEqual("0800", utcTrig.slotId, "At 04:00 UTC next slot is 08:00 UTC");
        assertEqual("1700", tokyoTrig.slotId, "At 13:00 Tokyo next slot is 17:00 Tokyo");
    }

    private static void testFirebaseClickBucketsAndPeakResolution() {
        assertEqual("08:00", WorkNotificationPlan.formatHourLabel(8), "Hour label 08:00");
        assertEqual("17:00", WorkNotificationPlan.formatHourLabel(17), "Hour label 17:00");
        assertEqual("06_09_morning", WorkNotificationPlan.computeClickTimeBucket(8), "Morning bucket");
        assertEqual("12_14_lunch", WorkNotificationPlan.computeClickTimeBucket(12), "Lunch bucket");
        assertEqual("17_20_evening", WorkNotificationPlan.computeClickTimeBucket(17), "Evening bucket");
        assertEqual("instant_0_5m", WorkNotificationPlan.computeOpenDelayBucket(3), "Instant bucket");
        assertEqual("quick_5_15m", WorkNotificationPlan.computeOpenDelayBucket(12), "Quick bucket");
        assertEqual("late_60m_plus", WorkNotificationPlan.computeOpenDelayBucket(75), "Late bucket");

        String topSlot = WorkNotificationPlan.resolveTopLabel(
                new int[]{ 4, 11, 7 }, WorkNotificationPlan.SLOT_TIMES);
        assertEqual("12:00", topSlot, "Peak slot must be 12:00");
    }

    private static long epochMs(TimeZone tz, int year, int month1Based, int day, int hour, int minute) {
        Calendar cal = Calendar.getInstance(tz);
        cal.clear();
        cal.set(year, month1Based - 1, day, hour, minute, 0);
        return cal.getTimeInMillis();
    }

    private static void assertEqual(Object expected, Object actual, String msg) {
        if (!expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
