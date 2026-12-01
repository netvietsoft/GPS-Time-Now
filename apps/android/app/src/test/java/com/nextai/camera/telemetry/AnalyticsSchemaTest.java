package com.nextai.camera.telemetry;

/**
 * Pure JVM unit tests verifying GA4 Admin Custom Dimension key alignment
 * and ILRD ad_impression revenue/currency/precision normalization.
 */
public final class AnalyticsSchemaTest {

    public static void main(String[] args) {
        // 1. Verify exact 9 GA4 Admin Custom Dimension keys (properties/561596763)
        assertEq("button_id", AnalyticsSchema.PARAM_BUTTON_ID);
        assertEq("mode", AnalyticsSchema.PARAM_MODE);
        assertEq("watermark_title", AnalyticsSchema.PARAM_WATERMARK_TITLE);
        assertEq("ad_type", AnalyticsSchema.PARAM_AD_TYPE);
        assertEq("ad_unit_id", AnalyticsSchema.PARAM_AD_UNIT_ID);
        assertEq("ad_action", AnalyticsSchema.PARAM_AD_ACTION);
        assertEq("details", AnalyticsSchema.PARAM_DETAILS);
        assertEq("category", AnalyticsSchema.PARAM_CATEGORY);
        assertEq("action", AnalyticsSchema.PARAM_ACTION);

        // 2. Verify standard GA4 ad_impression keys
        assertEq("ad_impression", AnalyticsSchema.EVENT_AD_IMPRESSION);
        assertEq("ad_platform", AnalyticsSchema.PARAM_AD_PLATFORM);
        assertEq("ad_source", AnalyticsSchema.PARAM_AD_SOURCE);
        assertEq("ad_format", AnalyticsSchema.PARAM_AD_FORMAT);
        assertEq("ad_unit_name", AnalyticsSchema.PARAM_AD_UNIT_NAME);
        assertEq("currency", AnalyticsSchema.PARAM_CURRENCY);
        assertEq("value", AnalyticsSchema.PARAM_VALUE);

        // 3. Verify micros -> currency value conversion
        assertClose(0.0, AnalyticsSchema.microsToCurrencyValue(0L));
        assertClose(0.0, AnalyticsSchema.microsToCurrencyValue(-500L));
        assertClose(0.0025, AnalyticsSchema.microsToCurrencyValue(2500L));
        assertClose(1.234567, AnalyticsSchema.microsToCurrencyValue(1234567L));

        // 4. Verify ISO currency normalization
        assertEq("USD", AnalyticsSchema.normalizeCurrency(null));
        assertEq("USD", AnalyticsSchema.normalizeCurrency(""));
        assertEq("USD", AnalyticsSchema.normalizeCurrency("usd"));
        assertEq("VND", AnalyticsSchema.normalizeCurrency(" vnd "));
        assertEq("USD", AnalyticsSchema.normalizeCurrency("INVALID"));

        // 5. Verify precision labels & details helpers
        assertEq("unknown", AnalyticsSchema.precisionLabel(AnalyticsSchema.PRECISION_UNKNOWN));
        assertEq("estimated", AnalyticsSchema.precisionLabel(AnalyticsSchema.PRECISION_ESTIMATED));
        assertEq("publisher_provided", AnalyticsSchema.precisionLabel(AnalyticsSchema.PRECISION_PUBLISHER_PROVIDED));
        assertEq("precise", AnalyticsSchema.precisionLabel(AnalyticsSchema.PRECISION_PRECISE));
        assertEq("FHD 1080P | ratio=4:3", AnalyticsSchema.buildCaptureDetails("FHD 1080P", "4:3"));
        assertEq("cold_start | estimated", AnalyticsSchema.buildImpressionDetails("cold_start", "estimated"));
        assertEq("fallback", AnalyticsSchema.nonEmptyOrDefault("   ", "fallback"));

        System.out.println("[AnalyticsSchemaTest] PASS (all 9 GA4 custom dimensions + ILRD helpers verified)");
    }

    private static void assertEq(String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected '" + expected + "' but got '" + actual + "'");
        }
    }

    private static void assertClose(double expected, double actual) {
        if (Math.abs(expected - actual) > 1e-9) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
