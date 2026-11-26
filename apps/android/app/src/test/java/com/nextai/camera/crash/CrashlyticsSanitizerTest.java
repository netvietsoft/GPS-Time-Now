package com.nextai.camera.crash;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure JVM unit test verifying Crashlytics sanitization helpers and canonical mapping_file_id resource.
 */
public final class CrashlyticsSanitizerTest {

    public static void main(String[] args) throws Exception {
        assertEquals("active_screen", CrashlyticsSanitizer.sanitizeKey(" Active Screen!! "), "Key normalization");
        assertEquals("k_123_metric", CrashlyticsSanitizer.sanitizeKey("123-Metric"), "Leading digit prefix");
        assertEquals("unknown_key", CrashlyticsSanitizer.sanitizeKey("   "), "Blank key fallback");
        assertEquals("unknown_key", CrashlyticsSanitizer.sanitizeKey(null), "Null key fallback");

        StringBuilder longKey = new StringBuilder();
        for (int i = 0; i < 90; i++) {
            longKey.append('a');
        }
        assertTrue(CrashlyticsSanitizer.sanitizeKey(longKey.toString()).length() == CrashlyticsSanitizer.MAX_KEY_LENGTH,
                "Key truncated to 64 chars");

        assertEquals("hello world", CrashlyticsSanitizer.sanitizeValue("  hello\r\nworld  "), "Newline stripping");
        assertEquals("[screen] CameraMain", CrashlyticsSanitizer.formatBreadcrumb("Screen", "CameraMain"), "Breadcrumb format");

        assertTrue(CrashlyticsSanitizer.isValidMappingFileId("7c4e9b218f6a4035d1e8c72a9b4f6034"), "Valid 32-hex ID");
        assertTrue(!CrashlyticsSanitizer.isValidMappingFileId(""), "Empty ID rejected");
        assertTrue(!CrashlyticsSanitizer.isValidMappingFileId("7C4E9B218F6A4035D1E8C72A9B4F6034"), "Uppercase rejected");
        assertTrue(!CrashlyticsSanitizer.isValidMappingFileId("short_id"), "Short ID rejected");

        assertEquals("TRIM_MEMORY_RUNNING_CRITICAL", CrashlyticsSanitizer.describeTrimLevel(15), "Trim level 15");
        assertEquals("TRIM_MEMORY_COMPLETE", CrashlyticsSanitizer.describeTrimLevel(80), "Trim level 80");

        // Verify res/values/crashlytics.xml defines a valid 32-char lowercase hex mapping_file_id
        Path crashXml = Paths.get("app", "src", "main", "res", "values", "crashlytics.xml");
        if (!Files.exists(crashXml)) {
            crashXml = Paths.get("src", "main", "res", "values", "crashlytics.xml");
        }
        assertTrue(Files.exists(crashXml), "crashlytics.xml must exist at " + crashXml.toAbsolutePath());
        String xml = new String(Files.readAllBytes(crashXml), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("name=\"com\\.google\\.firebase\\.crashlytics\\.mapping_file_id\"[^>]*>([^<]+)<")
                .matcher(xml);
        assertTrue(m.find(), "com.google.firebase.crashlytics.mapping_file_id entry missing in crashlytics.xml");
        String mappingId = m.group(1).trim();
        assertTrue(CrashlyticsSanitizer.isValidMappingFileId(mappingId),
                "mapping_file_id in crashlytics.xml must be 32-char lowercase hex, got: " + mappingId);

        System.out.println("[CrashlyticsSanitizerTest] PASS (sanitizer + mapping_file_id=" + mappingId + " verified)");
    }

    private static void assertEquals(Object expected, Object actual, String msg) {
        if (!expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
