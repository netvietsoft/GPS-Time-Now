package com.nextai.camera.telemetry;

import java.util.Locale;

/**
 * Single Source of Truth for GA4 / Firebase Analytics event names, all 9 GA4 Admin
 * Custom Dimension parameter keys (property 561596763), and AdMob ILRD revenue fields.
 * Pure JVM (zero Android imports) so schema compliance is verified by unit tests.
 */
public final class AnalyticsSchema {

    // Canonical GA4 event names
    public static final String EVENT_UI_BUTTON_CLICK = "ui_button_click";
    public static final String EVENT_CAMERA_CAPTURE = "camera_capture";
    public static final String EVENT_AD_LIFECYCLE = "ad_lifecycle";
    public static final String EVENT_AD_IMPRESSION = "ad_impression";
    public static final String EVENT_TASK_EVENT = "task_event";
    public static final String EVENT_MEMORY_METRIC = "memory_metric";

    // Exact 9 Custom Dimension parameter names registered in GA4 Admin (properties/561596763)
    public static final String PARAM_BUTTON_ID = "button_id";
    public static final String PARAM_MODE = "mode";
    public static final String PARAM_WATERMARK_TITLE = "watermark_title";
    public static final String PARAM_AD_TYPE = "ad_type";
    public static final String PARAM_AD_UNIT_ID = "ad_unit_id";
    public static final String PARAM_AD_ACTION = "ad_action";
    public static final String PARAM_DETAILS = "details";
    public static final String PARAM_CATEGORY = "category";
    public static final String PARAM_ACTION = "action";

    // Extra capture context parameters
    public static final String PARAM_RESOLUTION = "resolution";
    public static final String PARAM_ASPECT_RATIO = "aspect_ratio";

    // Standard GA4 ad_impression (ILRD) revenue parameters
    public static final String PARAM_AD_PLATFORM = "ad_platform";
    public static final String PARAM_AD_SOURCE = "ad_source";
    public static final String PARAM_AD_FORMAT = "ad_format";
    public static final String PARAM_AD_UNIT_NAME = "ad_unit_name";
    public static final String PARAM_CURRENCY = "currency";
    public static final String PARAM_VALUE = "value";
    public static final String PARAM_PRECISION_TYPE = "precision_type";

    public static final String AD_PLATFORM_ADMOB = "AdMob";
    public static final String DEFAULT_CURRENCY = "USD";

    // AdValue.PrecisionType integer constants mirrored for pure-JVM testing
    public static final int PRECISION_UNKNOWN = 0;
    public static final int PRECISION_ESTIMATED = 1;
    public static final int PRECISION_PUBLISHER_PROVIDED = 2;
    public static final int PRECISION_PRECISE = 3;

    private AnalyticsSchema() {
    }

    public static double microsToCurrencyValue(long valueMicros) {
        if (valueMicros <= 0L) {
            return 0.0;
        }
        return valueMicros / 1_000_000.0;
    }

    public static String normalizeCurrency(String rawCurrency) {
        if (rawCurrency == null) {
            return DEFAULT_CURRENCY;
        }
        String trimmed = rawCurrency.trim().toUpperCase(Locale.US);
        if (trimmed.length() == 3 && trimmed.matches("[A-Z]{3}")) {
            return trimmed;
        }
        return DEFAULT_CURRENCY;
    }

    public static String precisionLabel(int precisionType) {
        switch (precisionType) {
            case PRECISION_ESTIMATED:
                return "estimated";
            case PRECISION_PUBLISHER_PROVIDED:
                return "publisher_provided";
            case PRECISION_PRECISE:
                return "precise";
            default:
                return "unknown";
        }
    }

    public static String buildCaptureDetails(String resolution, String aspectRatio) {
        String res = nonEmptyOrDefault(resolution, "auto");
        String ratio = nonEmptyOrDefault(aspectRatio, "default");
        return sanitizeParam(res + " | ratio=" + ratio);
    }

    public static String buildImpressionDetails(String placement, String precisionLabel) {
        String place = nonEmptyOrDefault(placement, "default");
        String prec = nonEmptyOrDefault(precisionLabel, "unknown");
        return sanitizeParam(place + " | " + prec);
    }

    public static String nonEmptyOrDefault(String raw, String fallback) {
        if (raw != null) {
            String trimmed = raw.trim();
            if (!trimmed.isEmpty()) {
                return sanitizeParam(trimmed);
            }
        }
        return sanitizeParam(fallback != null ? fallback : "default");
    }

    public static String sanitizeName(String raw) {
        if (raw == null) {
            return "unknown";
        }
        String safe = raw.trim().toLowerCase(Locale.US).replaceAll("[^a-z0-9_]", "_");
        if (safe.isEmpty() || Character.isDigit(safe.charAt(0))) {
            safe = "e_" + safe;
        }
        return safe.length() > 40 ? safe.substring(0, 40) : safe;
    }

    public static String sanitizeParam(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.length() > 100 ? raw.substring(0, 100) : raw;
    }
}
