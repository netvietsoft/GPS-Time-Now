package com.nextai.camera.i18n;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.Map;

/**
 * Pure-JVM unit tests verifying 100% EN -> 50-language synchronization,
 * zero dead languages, brand-name preservation, and case-insensitive key lookup.
 */
public final class I18nCatalogTest {

    private static final String[] EXPECTED_NON_EN_CODES = new String[] {
        "vi", "zh-CN", "zh-TW", "es", "hi", "ar", "pt", "bn", "ru", "ja",
        "de", "ko", "fr", "tr", "it", "id", "th", "pl", "uk", "nl",
        "ms", "fil", "fa", "ur", "ta", "te", "mr", "gu", "kn", "ml",
        "pa", "ro", "el", "cs", "sv", "hu", "he", "da", "fi", "no",
        "sk", "bg", "hr", "sr", "ca", "lt", "sl", "my", "km"
    };

    private static final String[] CORE_TRANSLATED_KEYS = new String[] {
        "settings", "language", "save", "cancel",
        "exit_title", "intro_continue", "select_language"
    };

    public static void main(String[] args) throws Exception {
        String assetPath = args.length > 0
                ? args[0]
                : "app/src/main/assets/i18n/translations.json";
        File file = new File(assetPath);
        if (!file.exists()) {
            throw new AssertionError("Missing i18n asset file: " + file.getAbsolutePath());
        }
        String json = new String(Files.readAllBytes(file.toPath()), Charset.forName("UTF-8"));
        Map<String, Map<String, String>> catalog = I18nCatalogParser.parseCatalogJson(json);

        testAllFiftyLanguagesCovered(catalog);
        testFullKeyParityAndBrandPreservation(catalog);
        testEveryLanguageGenuinelyTranslated(catalog);
        testCaseInsensitiveAndLegacyLookup(catalog);

        System.out.println("[I18nCatalogTest] PASS (50/50 languages x "
                + I18nCatalogParser.getEnglishStrings().size()
                + " canonical keys = 100% synced, 0 dead languages)");
    }

    private static void testAllFiftyLanguagesCovered(Map<String, Map<String, String>> catalog) {
        if (catalog.size() != EXPECTED_NON_EN_CODES.length) {
            throw new AssertionError("Expected " + EXPECTED_NON_EN_CODES.length
                    + " non-EN languages in JSON, got " + catalog.size());
        }
        for (String code : EXPECTED_NON_EN_CODES) {
            String norm = I18nCatalogParser.normalizeLangCode(code);
            if (!catalog.containsKey(norm)) {
                throw new AssertionError("Missing language dictionary in translations.json: " + code);
            }
        }
    }

    private static void testFullKeyParityAndBrandPreservation(Map<String, Map<String, String>> catalog) {
        Map<String, String> enMap = I18nCatalogParser.getEnglishStrings();
        for (String code : EXPECTED_NON_EN_CODES) {
            String norm = I18nCatalogParser.normalizeLangCode(code);
            Map<String, String> langMap = catalog.get(norm);
            for (Map.Entry<String, String> enEntry : enMap.entrySet()) {
                String key = enEntry.getKey();
                String enVal = enEntry.getValue();
                String trVal = langMap.get(key);
                if (trVal == null || trVal.trim().isEmpty()) {
                    throw new AssertionError("Missing or empty key '" + key + "' for language '" + code + "'");
                }
                if (enVal.contains("Time Now") && !trVal.contains("Time Now")) {
                    throw new AssertionError("Brand 'Time Now' missing in lang='" + code
                            + "', key='" + key + "', val='" + trVal + "'");
                }
            }
            if (langMap.size() != enMap.size()) {
                throw new AssertionError("Extra/mismatched keys in lang='" + code
                        + "': expected " + enMap.size() + ", got " + langMap.size());
            }
        }
    }

    private static void testEveryLanguageGenuinelyTranslated(Map<String, Map<String, String>> catalog) {
        Map<String, String> enMap = I18nCatalogParser.getEnglishStrings();
        for (String code : EXPECTED_NON_EN_CODES) {
            String norm = I18nCatalogParser.normalizeLangCode(code);
            Map<String, String> langMap = catalog.get(norm);
            int translatedCore = 0;
            for (String key : CORE_TRANSLATED_KEYS) {
                if (!enMap.get(key).equals(langMap.get(key))) {
                    translatedCore++;
                }
            }
            if (translatedCore < CORE_TRANSLATED_KEYS.length) {
                throw new AssertionError("Language '" + code + "' has untranslated core keys ("
                        + translatedCore + "/" + CORE_TRANSLATED_KEYS.length + ")");
            }
        }
    }

    private static void testCaseInsensitiveAndLegacyLookup(Map<String, Map<String, String>> catalog) {
        assertEqual("verify_photos", I18nCatalogParser.resolveCanonicalKey("Verify Photos"), "Legacy EN -> key");
        assertEqual("login_teamspace", I18nCatalogParser.resolveCanonicalKey("Log in to Teamspace  →"), "Teamspace EN -> key");
        assertEqual("zh-tw", I18nCatalogParser.normalizeLangCode("ZH-TW"), "Case-insensitive code normalization");
        assertEqual("設定", catalog.get("zh-tw").get("settings"), "zh-TW settings translation");
        assertEqual("繼續", catalog.get("zh-tw").get("intro_continue"), "zh-TW continue translation");
        assertEqual("Ayarlar", catalog.get("tr").get("settings"), "tr settings translation");
        assertEqual("Impostazioni", catalog.get("it").get("settings"), "it settings translation");
        assertEqual("Ustawienia", catalog.get("pl").get("settings"), "pl settings translation");
        assertEqual("Cài đặt", catalog.get("vi").get("settings"), "vi settings translation");
    }

    private static void assertEqual(Object expected, Object actual, String msg) {
        if (!expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + ", actual=" + actual);
        }
    }
}
