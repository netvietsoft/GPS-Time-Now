package com.nextai.camera.crash;

import java.util.Locale;

/**
 * Pure-Java payload sanitizer and metadata validator for Firebase Crashlytics.
 * Keeps custom keys, breadcrumbs, and mapping IDs compliant with Crashlytics SDK limits.
 */
public final class CrashlyticsSanitizer {

    public static final int MAX_KEY_LENGTH = 64;
    public static final int MAX_VALUE_LENGTH = 1024;
    public static final int MAX_BREADCRUMB_LENGTH = 512;

    private CrashlyticsSanitizer() {
    }

    public static String sanitizeKey(String rawKey) {
        if (rawKey == null) {
            return "unknown_key";
        }
        String normalized = rawKey.trim()
                .toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9_]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.isEmpty()) {
            return "unknown_key";
        }
        if (Character.isDigit(normalized.charAt(0))) {
            normalized = "k_" + normalized;
        }
        return normalized.length() > MAX_KEY_LENGTH
                ? normalized.substring(0, MAX_KEY_LENGTH)
                : normalized;
    }

    public static String sanitizeValue(String rawValue) {
        if (rawValue == null) {
            return "";
        }
        String singleLine = rawValue.replaceAll("[\\r\\n]+", " ").trim();
        return singleLine.length() > MAX_VALUE_LENGTH
                ? singleLine.substring(0, MAX_VALUE_LENGTH)
                : singleLine;
    }

    public static String formatBreadcrumb(String tag, String message) {
        String safeTag = sanitizeKey(tag);
        String safeMsg = sanitizeValue(message);
        String combined = safeMsg.isEmpty() ? "[" + safeTag + "]" : "[" + safeTag + "] " + safeMsg;
        return combined.length() > MAX_BREADCRUMB_LENGTH
                ? combined.substring(0, MAX_BREADCRUMB_LENGTH)
                : combined;
    }

    public static boolean isValidMappingFileId(String mappingFileId) {
        if (mappingFileId == null || mappingFileId.length() != 32) {
            return false;
        }
        for (int i = 0; i < mappingFileId.length(); i++) {
            char c = mappingFileId.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!hex) {
                return false;
            }
        }
        return true;
    }

    public static String describeTrimLevel(int level) {
        switch (level) {
            case 5:
                return "TRIM_MEMORY_RUNNING_MODERATE";
            case 10:
                return "TRIM_MEMORY_RUNNING_LOW";
            case 15:
                return "TRIM_MEMORY_RUNNING_CRITICAL";
            case 20:
                return "TRIM_MEMORY_UI_HIDDEN";
            case 40:
                return "TRIM_MEMORY_BACKGROUND";
            case 60:
                return "TRIM_MEMORY_MODERATE";
            case 80:
                return "TRIM_MEMORY_COMPLETE";
            default:
                return "TRIM_MEMORY_" + level;
        }
    }
}
