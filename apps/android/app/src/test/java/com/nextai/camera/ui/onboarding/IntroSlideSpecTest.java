package com.nextai.camera.ui.onboarding;

/**
 * Pure JVM unit tests for IntroSlideSpec slide descriptors and authentic template metadata.
 */
public final class IntroSlideSpecTest {

    public static void main(String[] args) {
        testIntroSlides();
        testAuthenticIndustryCards();
        System.out.println("[IntroSlideSpecTest] PASS (2 intro slides, 4 authentic templates 120/21/80/43 verified)");
    }

    private static void testIntroSlides() {
        IntroSlideSpec.SlideContent[] slides = IntroSlideSpec.introSlides();
        assertEqual(2, slides.length, "Intro must define exactly 2 slides before Language step");
        assertEqual(4, IntroSlideSpec.TOTAL_ONBOARDING_STEPS, "Total onboarding steps must be 4");
        assertEqual("Step 1 / 4", slides[0].stepBadge, "Slide 1 badge mismatch");
        assertEqual("Step 2 / 4", slides[1].stepBadge, "Slide 2 badge mismatch");
        assertNonEmpty(slides[0].titleKey, "Slide 1 title key");
        assertNonEmpty(slides[1].subtitleKey, "Slide 2 subtitle key");
    }

    private static void testAuthenticIndustryCards() {
        IntroSlideSpec.IndustryCardSpec[] cards = IntroSlideSpec.industryCards();
        assertEqual(4, cards.length, "Slide 2 must define 4 industry cards for 2x2 grid");
        String[] expectedTemplates = { "120", "21", "80", "43" };
        String[] expectedDrawables = {
            "intro_demo_site", "intro_demo_checkin", "intro_demo_delivery", "intro_demo_patrol"
        };
        for (int i = 0; i < cards.length; i++) {
            IntroSlideSpec.IndustryCardSpec c = cards[i];
            assertEqual(expectedTemplates[i], c.templateId, "Template ID mismatch at card " + i);
            assertEqual(expectedDrawables[i], c.drawableKey, "Drawable key mismatch at card " + i);
            assertNonEmpty(c.badgeText, "Card badge");
            assertNonEmpty(c.stampTitle, "Stamp title");
            assertNonEmpty(c.timeText, "Time text");
            assertNonEmpty(c.dateWeatherText, "Date/weather text");
            assertNonEmpty(c.addressText, "Address text");
            assertNonEmpty(c.coordsText, "Coordinates text");
        }
    }

    private static void assertEqual(Object expected, Object actual, String msg) {
        if (!expected.equals(actual)) {
            throw new AssertionError(msg + ": expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertNonEmpty(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new AssertionError(label + " must not be empty");
        }
    }
}
