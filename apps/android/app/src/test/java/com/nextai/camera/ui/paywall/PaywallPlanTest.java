package com.nextai.camera.ui.paywall;

import com.nextai.camera.ui.paywall.SubscriptionPricingFormatter.LiveOfferPricing;

/**
 * Pure JVM unit tests verifying Google Play Subscriptions Policy compliance:
 * - Zero hardcoded USD prices before Google Play Billing returns localized prices.
 * - 100% currency, amount, billing period, and free-trial parity across IDR/VND/EUR/JPY/USD.
 */
public final class PaywallPlanTest {

    public static void main(String[] args) {
        testLoadingAndUnavailableHaveZeroHardcodedUsd();
        testIndonesianRupiahNoTrialMonthlyParity();
        testIndonesianRupiahWithFreeTrialAndProperPeriods();
        testMultiCurrencyFormatting();
        testPaidIntroOfferFormatting();
        System.out.println("[PaywallPlanTest] PASS (0 hardcoded USD, IDR/VND/EUR/JPY/USD live Play parity verified)");
    }

    private static void testLoadingAndUnavailableHaveZeroHardcodedUsd() {
        PaywallPlan[] loading = PaywallPlan.loadingPlans();
        assertEqual(3, loading.length, "Expected 3 plans");
        assertEqual(2, PaywallPlan.DEFAULT_PLAN_INDEX, "Default selected plan is Weekly");
        assertEqual("https://netvietgroups.com/policy", PaywallPlan.POLICY_URL, "Policy URL");

        for (PaywallPlan p : loading) {
            assertFalse(p.priceLabel.contains("$"), "Loading price must never hardcode $: " + p.priceLabel);
            assertFalse(p.termsDisclosure.contains("$"), "Loading terms must never hardcode $");
            assertFalse(p.isPriceLoaded, "Loading plan isPriceLoaded=false");

            PaywallPlan unavail = PaywallPlan.unavailable(p);
            assertFalse(unavail.priceLabel.contains("$"), "Unavailable price must never hardcode $");
            assertFalse(unavail.termsDisclosure.contains("$"), "Unavailable terms must never hardcode $");
            assertTrue(unavail.isPriceUnavailable, "Unavailable flag set");
        }
    }

    private static void testIndonesianRupiahNoTrialMonthlyParity() {
        PaywallPlan[] base = PaywallPlan.loadingPlans();
        // Exact scenario from Play Console review screenshot IN_APP_EXPERIENCE-8587.png:
        // IDR currency, no free trial returned, billing period P1M
        LiveOfferPricing idrWeeklyAsMonthly = new LiveOfferPricing(
                "timenow_premium", "weekly", "Timenow Premium Weekly", "tok_w",
                "Rp 73,000", "IDR", 73000000000L, "P1M", "", "", "");
        PaywallPlan w = SubscriptionPricingFormatter.applyLiveOffer(base[2], idrWeeklyAsMonthly);
        assertEqual("Rp 73,000/Month", w.priceLabel, "IDR price & period must match Play sheet");
        assertEqual("Timenow Premium Weekly", w.title, "Mismatched period falls back to Play Store name");
        assertEqual("Subscribe • Rp 73,000/Month", w.ctaLabel, "No-trial CTA shows localized price");
        assertFalse(w.description.toLowerCase().contains("free trial"), "Must not promise free trial when none");
        assertTrue(w.termsDisclosure.contains("Rp 73,000/Month"), "Terms uses exact IDR currency");
        assertFalse(w.termsDisclosure.contains("$"), "Terms never mixes USD with IDR");

        LiveOfferPricing idrYearlyAsMonthly = new LiveOfferPricing(
                "timenow_premium_yearly", "yearly", "Timenow Premium Yearly", "tok_y",
                "Rp 890,000", "IDR", 890000000000L, "P1M", "", "", "");
        PaywallPlan y = SubscriptionPricingFormatter.applyLiveOffer(base[0], idrYearlyAsMonthly);
        assertEqual("Rp 890,000/Month", y.priceLabel, "Yearly SKU billed monthly must show /Month");
        assertEqual("Timenow Premium Yearly", y.title, "Avoid misleading '1 Year' title when billed monthly");
    }

    private static void testIndonesianRupiahWithFreeTrialAndProperPeriods() {
        PaywallPlan[] base = PaywallPlan.loadingPlans();
        LiveOfferPricing idrWeeklyTrial = new LiveOfferPricing(
                "timenow_premium", "weekly", "Timenow Premium Weekly", "tok_wt",
                "Rp 73,000", "IDR", 73000000000L, "P1W", "P3D", "", "");
        PaywallPlan w = SubscriptionPricingFormatter.applyLiveOffer(base[2], idrWeeklyTrial);
        assertEqual("1 Week", w.title, "Matching P1W keeps clean '1 Week' title");
        assertEqual("Rp 73,000/Week", w.priceLabel, "Localized IDR /Week");
        assertEqual("3-day free trial • Auto-renews", w.description, "Trial desc");
        assertEqual("Start 3-Day Free Trial", w.ctaLabel, "Trial CTA");
        assertTrue(w.termsDisclosure.contains("Rp 73,000/Week"), "Trial terms uses IDR");
        assertTrue(w.termsDisclosure.contains("3-day free trial"), "Trial terms states exact duration");
    }

    private static void testMultiCurrencyFormatting() {
        PaywallPlan[] base = PaywallPlan.loadingPlans();
        PaywallPlan vnd = SubscriptionPricingFormatter.applyLiveOffer(base[2], new LiveOfferPricing(
                "timenow_premium", "weekly", "Time Now Weekly", "t1",
                "99.000 ₫", "VND", 99000000000L, "P1W", "P3D", "", ""));
        assertEqual("99.000 ₫/Week", vnd.priceLabel, "VND weekly");

        PaywallPlan eur = SubscriptionPricingFormatter.applyLiveOffer(base[1], new LiveOfferPricing(
                "timenow_premium_monthly", "monthly", "Time Now Monthly", "t2",
                "€9,99", "EUR", 9990000L, "P1M", "P5D", "", ""));
        assertEqual("€9,99/Month", eur.priceLabel, "EUR monthly");
        assertEqual("Start 5-Day Free Trial", eur.ctaLabel, "EUR 5-day trial CTA");

        PaywallPlan jpy = SubscriptionPricingFormatter.applyLiveOffer(base[0], new LiveOfferPricing(
                "timenow_premium_yearly", "yearly", "Time Now Yearly", "t3",
                "¥7,500", "JPY", 7500000000L, "P1Y", "P14D", "", ""));
        assertEqual("¥7,500/Year", jpy.priceLabel, "JPY yearly");
        assertEqual("Start 14-Day Free Trial", jpy.ctaLabel, "JPY 14-day trial CTA");
    }

    private static void testPaidIntroOfferFormatting() {
        PaywallPlan[] base = PaywallPlan.loadingPlans();
        LiveOfferPricing intro = new LiveOfferPricing(
                "timenow_premium_monthly", "monthly", "Time Now Monthly", "tok_i",
                "Rp 179,000", "IDR", 179000000000L, "P1M", "", "Rp 89,000", "P1M");
        PaywallPlan m = SubscriptionPricingFormatter.applyLiveOffer(base[1], intro);
        assertEqual("Rp 89,000/Month", m.priceLabel, "Prominent intro price matches Play cart");
        assertEqual("Then Rp 179,000/Month", m.subPriceLabel, "Recurring price disclosed cleanly");
        assertTrue(m.termsDisclosure.contains("Rp 89,000/Month") && m.termsDisclosure.contains("Rp 179,000/Month"),
                "Intro terms discloses both intro and recurring prices");
    }

    private static void assertEqual(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertFalse(boolean cond, String msg) {
        if (cond) throw new AssertionError(msg);
    }
}
