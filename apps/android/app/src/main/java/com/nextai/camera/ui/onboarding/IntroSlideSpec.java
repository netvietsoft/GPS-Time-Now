package com.nextai.camera.ui.onboarding;

/**
 * Pure-Java immutable descriptors for Time Now onboarding intro slides
 * and the 4 authentic industry watermark templates showcased on Slide 2.
 */
public final class IntroSlideSpec {

    public static final int TOTAL_ONBOARDING_STEPS = 4;

    public static final class SlideContent {
        public final int stepIndex;
        public final String stepBadge;
        public final String titleKey;
        public final String subtitleKey;

        public SlideContent(int stepIndex, String stepBadge, String titleKey, String subtitleKey) {
            this.stepIndex = stepIndex;
            this.stepBadge = stepBadge;
            this.titleKey = titleKey;
            this.subtitleKey = subtitleKey;
        }
    }

    public static final class IndustryCardSpec {
        public final String templateId;
        public final String badgeText;
        public final String stampTitle;
        public final String timeText;
        public final String dateWeatherText;
        public final String addressText;
        public final String coordsText;
        public final String badgeToneKey;
        public final String drawableKey;

        public IndustryCardSpec(String templateId, String badgeText, String stampTitle,
                                String timeText, String dateWeatherText, String addressText,
                                String coordsText, String badgeToneKey, String drawableKey) {
            this.templateId = templateId;
            this.badgeText = badgeText;
            this.stampTitle = stampTitle;
            this.timeText = timeText;
            this.dateWeatherText = dateWeatherText;
            this.addressText = addressText;
            this.coordsText = coordsText;
            this.badgeToneKey = badgeToneKey;
            this.drawableKey = drawableKey;
        }
    }

    private IntroSlideSpec() {
    }

    public static SlideContent[] introSlides() {
        return new SlideContent[] {
            new SlideContent(0, "Step 1 / 4", "intro_step1_title", "intro_step1_sub"),
            new SlideContent(1, "Step 2 / 4", "intro_step2_title", "intro_step2_sub")
        };
    }

    public static IndustryCardSpec[] industryCards() {
        return new IndustryCardSpec[] {
            new IndustryCardSpec(
                    "120", "CONSTRUCTION", "Construction Record",
                    "09:42", "20/11/2026 09:42", "Metro Line 1 • Site A",
                    "21.03768°N  105.79351°E", "brand", "intro_demo_site"),
            new IndustryCardSpec(
                    "21", "ATTENDANCE", "Clock in",
                    "08:00", "20/11/2026 • 29°C Sunny", "420 Market St, San Francisco",
                    "37.79124°N  122.39881°W", "green", "intro_demo_checkin"),
            new IndustryCardSpec(
                    "80", "DELIVERY POD", "Completed",
                    "14:15", "11/20/2026 • 29°C Sunny", "420 Market St, San Francisco",
                    "37.79124°N  122.39881°W", "amber", "intro_demo_delivery"),
            new IndustryCardSpec(
                    "43", "SECURITY PATROL", "Security Patrol",
                    "17:30", "20 Nov 2026", "Gate B • Patrol Clear",
                    "21.03768°N  105.79351°E", "cyan", "intro_demo_patrol")
        };
    }
}
