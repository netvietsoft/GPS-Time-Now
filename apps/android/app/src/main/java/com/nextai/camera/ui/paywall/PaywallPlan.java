package com.nextai.camera.ui.paywall;

/**
 * Immutable Paywall subscription plan view model.
 * Never hardcodes USD prices on screen: cards start in a currency-neutral loading state
 * and bind 100% live localized Google Play Billing prices, periods, and trials.
 */
public final class PaywallPlan {

    public static final String POLICY_URL = "https://netvietgroups.com/policy";
    public static final int DEFAULT_PLAN_INDEX = 2; // Weekly plan selected by default

    public final String title;
    public final String badge;
    public final String description;
    public final String priceLabel;
    public final String subPriceLabel;
    public final String ctaLabel;
    public final String termsDisclosure;
    public final int billingSkuIndex;
    public final String productId;
    public final String basePlanId;
    public final String expectedPeriodIso;
    public final String offerToken;
    public final boolean isPriceLoaded;
    public final boolean isPriceUnavailable;

    public PaywallPlan(String title, String badge, String description, String priceLabel,
                       String subPriceLabel, String ctaLabel, String termsDisclosure,
                       int billingSkuIndex, String productId, String basePlanId,
                       String expectedPeriodIso, String offerToken,
                       boolean isPriceLoaded, boolean isPriceUnavailable) {
        this.title = title;
        this.badge = badge;
        this.description = description;
        this.priceLabel = priceLabel;
        this.subPriceLabel = subPriceLabel;
        this.ctaLabel = ctaLabel;
        this.termsDisclosure = termsDisclosure;
        this.billingSkuIndex = billingSkuIndex;
        this.productId = productId;
        this.basePlanId = basePlanId;
        this.expectedPeriodIso = expectedPeriodIso;
        this.offerToken = offerToken != null ? offerToken : "";
        this.isPriceLoaded = isPriceLoaded;
        this.isPriceUnavailable = isPriceUnavailable;
    }

    public static PaywallPlan[] loadingPlans() {
        return new PaywallPlan[]{
            new PaywallPlan(
                "1 Year",
                "Best Value",
                "Loading local price from Google Play...",
                "...",
                null,
                "Loading Google Play Plans...",
                "Loading localized subscription pricing and billing terms from Google Play...",
                0,
                "timenow_premium_yearly",
                "yearly",
                "P1Y",
                "",
                false,
                false
            ),
            new PaywallPlan(
                "1 Month",
                "Popular",
                "Loading local price from Google Play...",
                "...",
                null,
                "Loading Google Play Plans...",
                "Loading localized subscription pricing and billing terms from Google Play...",
                1,
                "timenow_premium_monthly",
                "monthly",
                "P1M",
                "",
                false,
                false
            ),
            new PaywallPlan(
                "1 Week",
                null,
                "Loading local price from Google Play...",
                "...",
                null,
                "Loading Google Play Plans...",
                "Loading localized subscription pricing and billing terms from Google Play...",
                3,
                "timenow_premium",
                "weekly",
                "P1W",
                "",
                false,
                false
            )
        };
    }

    public static PaywallPlan unavailable(PaywallPlan base) {
        return new PaywallPlan(
            base.title,
            base.badge,
            "Price unavailable • Check Google Play",
            "--",
            null,
            "Retry Google Play Pricing",
            "Localized subscription pricing could not be loaded from Google Play. "
                    + "Please check your internet connection and Google Play account, "
                    + "or continue with Free Basic.",
            base.billingSkuIndex,
            base.productId,
            base.basePlanId,
            base.expectedPeriodIso,
            "",
            false,
            true
        );
    }
}
