package com.nextai.camera.ui.share;

/**
 * Pure JVM unit test verifying MediaShareFileProvider path-traversal defenses
 * and MIME type mapping for photos, videos, and work reports.
 */
public final class MediaShareFileProviderTest {

    public static void main(String[] args) {
        // 1. Safe filename acceptance
        assertTrue(MediaShareFileProvider.isSafeFileName("TN_1795511192997.jpg"), "Standard photo name must be accepted");
        assertTrue(MediaShareFileProvider.isSafeFileName("TN_VID_1795511192997.mp4"), "Standard video name must be accepted");
        assertTrue(MediaShareFileProvider.isSafeFileName("TimeNow_Report_2026.pdf"), "PDF report name must be accepted");

        // 2. Path traversal & injection rejection
        assertTrue(!MediaShareFileProvider.isSafeFileName(null), "Null filename must be rejected");
        assertTrue(!MediaShareFileProvider.isSafeFileName(""), "Empty filename must be rejected");
        assertTrue(!MediaShareFileProvider.isSafeFileName("../shared_prefs/timenow_prefs.xml"), "Parent traversal must be rejected");
        assertTrue(!MediaShareFileProvider.isSafeFileName("subdir/photo.jpg"), "Forward slash path must be rejected");
        assertTrue(!MediaShareFileProvider.isSafeFileName("subdir\\photo.jpg"), "Backslash path must be rejected");
        assertTrue(!MediaShareFileProvider.isSafeFileName("photo\0.jpg"), "Null byte must be rejected");

        // 3. Accurate MIME type mapping
        assertEquals("image/jpeg", MediaShareFileProvider.resolveMimeType("TN_123.jpg"), "JPG MIME");
        assertEquals("image/jpeg", MediaShareFileProvider.resolveMimeType("TN_123.JPEG"), "Uppercase JPEG MIME");
        assertEquals("image/png", MediaShareFileProvider.resolveMimeType("logo.png"), "PNG MIME");
        assertEquals("video/mp4", MediaShareFileProvider.resolveMimeType("TN_VID_123.mp4"), "MP4 MIME");
        assertEquals("application/pdf", MediaShareFileProvider.resolveMimeType("report.pdf"), "PDF MIME");
        assertEquals("application/zip", MediaShareFileProvider.resolveMimeType("archive.zip"), "ZIP MIME");
        assertEquals("application/vnd.google-earth.kmz", MediaShareFileProvider.resolveMimeType("track.kmz"), "KMZ MIME");
        assertEquals("application/vnd.ms-excel", MediaShareFileProvider.resolveMimeType("sheet.xls"), "XLS MIME");
        assertEquals("application/octet-stream", MediaShareFileProvider.resolveMimeType("unknown.bin"), "Fallback MIME");

        System.out.println("[MediaShareFileProviderTest] PASS (path traversal security & MIME mapping verified)");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void assertEquals(String expected, String actual, String msg) {
        if (!expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + " actual=" + actual);
        }
    }
}
