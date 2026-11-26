package com.nextai.camera.location;

/**
 * Pure JVM unit test verifying hemisphere-aware GPS coordinate formatting across
 * all four global quadrants (NE, NW, SE, SW) and origin.
 */
public final class LocationGeocodeHelperTest {

    public static void main(String[] args) {
        assertEquals("21.03768°N  105.79351°E",
                LocationGeocodeHelper.formatCoordinates(21.03768, 105.79351), "Hanoi (NE)");
        assertEquals("37.77490°N  122.41940°W",
                LocationGeocodeHelper.formatCoordinates(37.77490, -122.41940), "San Francisco (NW)");
        assertEquals("33.86880°S  151.20930°E",
                LocationGeocodeHelper.formatCoordinates(-33.86880, 151.20930), "Sydney (SE)");
        assertEquals("23.55052°S  46.63331°W",
                LocationGeocodeHelper.formatCoordinates(-23.55052, -46.63331), "Sao Paulo (SW)");
        assertEquals("0.00000°N  0.00000°E",
                LocationGeocodeHelper.formatCoordinates(0.0, 0.0), "Origin");

        System.out.println("[LocationGeocodeHelperTest] PASS (all 4 global GPS quadrants verified)");
    }

    private static void assertEquals(String expected, String actual, String label) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + ": expected=" + expected + " actual=" + actual);
        }
    }
}
