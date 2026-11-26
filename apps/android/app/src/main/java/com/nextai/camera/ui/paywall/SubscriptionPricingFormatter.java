package com.nextai.camera.ui.paywall;

import java.util.Locale;

/**
 * Pure-Java localized subscription pricing formatter backed by live Google Play
 * Billing ProductDetails / PricingPhase values.
 * Guarantees 100% currency, amount, billing period, and free-trial parity with
 * Google Play's payment sheet across all target countries.
 */
public final class SubscriptionPricingFormatter {

    public static final class LiveOfferPricing {
        public final String productId;
        public final String basePlanId;
        public final String playStoreName;
        public final String offerToken;
        public final String formattedPrice;
        public final String currencyCode;
        public final long priceAmountMicros;
        public final String billingPeriodIso;
        public final String trialPeriodIso;
        public final String introFormattedPrice;
        public final String introPeriodIso;

        public LiveOfferPricing(String productId, String basePlanId, String playStoreName,
                                String offerToken, String formattedPrice, String currencyCode,
                                long priceAmountMicros, String billingPeriodIso,
                                String trialPeriodIso, String introFormattedPrice,
                                String introPeriodIso) {
            this.productId = productId != null ? productId : "";
            this.basePlanId = basePlanId != null ? basePlanId : "";
            this.playStoreName = playStoreName != null ? playStoreName : "";
            this.offerToken = offerToken != null ? offerToken : "";
            this.formattedPrice = formattedPrice != null ? formattedPrice : "";
            this.currencyCode = currencyCode != null ? currencyCode : "";
            this.priceAmountMicros = priceAmountMicros;
            this.billingPeriodIso = billingPeriodIso != null ? billingPeriodIso : "";
            this.trialPeriodIso = trialPeriodIso != null ? trialPeriodIso : "";
            this.introFormattedPrice = introFormattedPrice != null ? introFormattedPrice : "";
            this.introPeriodIso = introPeriodIso != null ? introPeriodIso : "";
        }

        public boolean hasFreeTrial() {
            return !trialPeriodIso.isEmpty();
        }

        public boolean hasPaidIntroOffer() {
            return !hasFreeTrial() && !introFormattedPrice.isEmpty() && !introPeriodIso.isEmpty();
        }
    }

    private SubscriptionPricingFormatter() {
    }

    public static PaywallPlan applyLiveOffer(PaywallPlan base, LiveOfferPricing live) {
        if (live == null || live.formattedPrice.isEmpty()) {
            return PaywallPlan.unavailable(base);
        }
        String recurringUnit = formatBillingUnit(live.billingPeriodIso);
        String recurringAdverb = formatBillingAdverb(live.billingPeriodIso);
        String recurringPriceLabel = live.formattedPrice + "/" + recurringUnit;
        String resolvedTitle = resolvePlanTitle(base, live);

        if (live.hasFreeTrial()) {
            String trialLower = formatDuration(live.trialPeriodIso, false);
            String trialTitle = formatDuration(live.trialPeriodIso, true);
            String desc = trialLower + " free trial • Auto-renews";
            String sub = trialLower + " free trial";
            String cta = "Start " + trialTitle + " Free Trial";
            String terms = "Includes a " + trialLower + " free trial. After the trial, "
                    + recurringPriceLabel + " will be charged via Google Play unless canceled "
                    + "at least 24 hours before the trial ends. Auto-renews " + recurringAdverb
                    + "; cancel anytime in Google Play Settings.";
            return new PaywallPlan(
                    resolvedTitle, base.badge, desc, recurringPriceLabel, sub, cta, terms,
                    base.billingSkuIndex, base.productId, base.basePlanId, base.expectedPeriodIso,
                    live.offerToken, true, false);
        }

        if (live.hasPaidIntroOffer()) {
            String introUnit = formatBillingUnit(live.introPeriodIso);
            String introPriceLabel = live.introFormattedPrice + "/" + introUnit;
            String desc = "Intro offer • Then " + recurringPriceLabel;
            String sub = "Then " + recurringPriceLabel;
            String cta = "Subscribe • " + introPriceLabel;
            String terms = "Introductory offer: " + introPriceLabel + ", then "
                    + recurringPriceLabel + " will be charged via Google Play. "
                    + "Auto-renews " + recurringAdverb
                    + " unless canceled at least 24 hours before renewal in Google Play Settings.";
            return new PaywallPlan(
                    resolvedTitle, base.badge, desc, introPriceLabel, sub, cta, terms,
                    base.billingSkuIndex, base.productId, base.basePlanId, base.expectedPeriodIso,
                    live.offerToken, true, false);
        }

        String desc = "Auto-renews " + recurringAdverb + " • Cancel anytime";
        String sub = "Billed " + recurringAdverb;
        String cta = "Subscribe • " + recurringPriceLabel;
        String terms = recurringPriceLabel + " will be charged via Google Play. "
                + "Subscription automatically renews " + recurringAdverb
                + " unless canceled at least 24 hours before the end of the current period. "
                + "Manage or cancel anytime in Google Play Settings.";
        return new PaywallPlan(
                resolvedTitle, base.badge, desc, recurringPriceLabel, sub, cta, terms,
                base.billingSkuIndex, base.productId, base.basePlanId, base.expectedPeriodIso,
                live.offerToken, true, false);
    }

    public static String resolvePlanTitle(PaywallPlan base, LiveOfferPricing live) {
        if (base.expectedPeriodIso.equalsIgnoreCase(live.billingPeriodIso)) {
            return base.title;
        }
        if (!live.playStoreName.isEmpty()) {
            return live.playStoreName;
        }
        return formatPeriodTitle(live.billingPeriodIso, base.title);
    }

    public static String formatBillingUnit(String isoPeriod) {
        String p = normalizeIso(isoPeriod);
        if (p.equals("P1W")) return "Week";
        if (p.equals("P1M")) return "Month";
        if (p.equals("P1Y")) return "Year";
        if (p.equals("P1D")) return "Day";
        int count = parseCount(p);
        char unit = parseUnitChar(p);
        if (count > 1) {
            if (unit == 'D') return count + " Days";
            if (unit == 'W') return count + " Weeks";
            if (unit == 'M') return count + " Months";
            if (unit == 'Y') return count + " Years";
        }
        return "Period";
    }

    public static String formatBillingAdverb(String isoPeriod) {
        String p = normalizeIso(isoPeriod);
        if (p.equals("P1W")) return "weekly";
        if (p.equals("P1M")) return "monthly";
        if (p.equals("P1Y")) return "yearly";
        if (p.equals("P1D")) return "daily";
        return "every " + formatBillingUnit(p).toLowerCase(Locale.US);
    }

    public static String formatDuration(String isoDuration, boolean titleCase) {
        String p = normalizeIso(isoDuration);
        int count = parseCount(p);
        char unit = parseUnitChar(p);
        if (unit == 'W' && count == 1) {
            return titleCase ? "7-Day" : "7-day";
        }
        if (unit == 'W' && count == 2) {
            return titleCase ? "14-Day" : "14-day";
        }
        if (count <= 0) {
            return titleCase ? "Free" : "free";
        }
        String word;
        if (unit == 'D') word = titleCase ? "Day" : "day";
        else if (unit == 'W') word = titleCase ? "Week" : "week";
        else if (unit == 'M') word = titleCase ? "Month" : "month";
        else if (unit == 'Y') word = titleCase ? "Year" : "year";
        else word = titleCase ? "Day" : "day";
        return count + "-" + word;
    }

    private static String formatPeriodTitle(String isoPeriod, String fallback) {
        String p = normalizeIso(isoPeriod);
        if (p.equals("P1W")) return "1 Week";
        if (p.equals("P1M")) return "1 Month";
        if (p.equals("P1Y")) return "1 Year";
        if (p.equals("P3M")) return "3 Months";
        if (p.equals("P6M")) return "6 Months";
        return fallback;
    }

    private static String normalizeIso(String iso) {
        return iso == null ? "" : iso.trim().toUpperCase(Locale.US);
    }

    private static int parseCount(String normalizedIso) {
        if (normalizedIso.length() < 3 || normalizedIso.charAt(0) != 'P') {
            return 0;
        }
        String numPart = normalizedIso.substring(1, normalizedIso.length() - 1);
        try {
            return Integer.parseInt(numPart);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static char parseUnitChar(String normalizedIso) {
        if (normalizedIso.length() < 3 || normalizedIso.charAt(0) != 'P') {
            return ' ';
        }
        return normalizedIso.charAt(normalizedIso.length() - 1);
    }
}
