package com.nextai.camera.ads;

/**
 * Pure JVM unit test verifying AdFrequencyPolicy cooldowns, cold-start App Open,
 * background-resume App Open, intro interstitial transitions, media capture cadence,
 * 1-hour cache expiry, backoff retry schedule, and VIP/Rewarded Ad-Free rules.
 */
public final class AdFrequencyPolicyTest {

    public static void main(String[] args) {
        AdFrequencyPolicy policy = new AdFrequencyPolicy();
        long t = 1_000_000L;

        // 1. Media capture cadence: every 3rd save + 60s cooldown
        assertTrue(!policy.onMediaSavedShouldShowInterstitial(t), "Capture #1 should not show ad");
        assertTrue(!policy.onMediaSavedShouldShowInterstitial(t + 1000L), "Capture #2 should not show ad");
        assertTrue(policy.onMediaSavedShouldShowInterstitial(t + 2000L), "Capture #3 should show ad");
        policy.recordInterstitialShown(t + 2000L);

        assertTrue(!policy.canShowInterstitial(t + 30_000L), "Interstitial blocked inside 60s cooldown");
        assertTrue(policy.canShowInterstitial(t + 65_000L), "Interstitial allowed after 60s cooldown");

        // 2. Cold-start App Open & Intro Interstitial sequence
        policy.resetForTest();
        assertTrue(policy.canShowColdStartAppOpen(t), "Cold-start App Open allowed immediately after splash");
        policy.recordAppOpenShown(t);
        assertTrue(!policy.canShowColdStartAppOpen(t + 10_000L), "Cold-start App Open respects 30s cooldown");
        assertTrue(policy.canShowIntroInterstitial(t + 2_000L), "Intro Interstitial allowed right after cold-start App Open");
        policy.recordInterstitialShown(t + 2_000L);
        assertTrue(policy.canShowIntroInterstitial(t + 5_000L), "Intro 2 Interstitial allowed between consecutive intro steps");

        // 3. App Open background resume >= 3s, 30s cooldown, and 25s cross-format gap
        policy.resetForTest();
        policy.onAppBackgrounded(t);
        assertTrue(!policy.canShowAppOpen(t + 1_500L), "App Open blocked when background < 3s");
        assertTrue(policy.canShowAppOpen(t + 4_000L), "App Open allowed when background >= 3s");
        policy.recordAppOpenShown(t + 4_000L);

        assertTrue(!policy.canShowInterstitial(t + 20_000L), "Cross-format gap blocks normal Interstitial < 25s");
        assertTrue(policy.canShowInterstitial(t + 30_000L), "Normal Interstitial allowed >= 25s after App Open");

        policy.onAppBackgrounded(t + 10_000L);
        assertTrue(!policy.canShowAppOpen(t + 20_000L), "App Open blocked inside 30s cooldown");
        assertTrue(policy.canShowAppOpen(t + 36_000L), "App Open allowed after 30s cooldown");

        // 4. Cache 1-hour expiry
        assertTrue(policy.isCacheFresh(t, t + 3_500_000L), "Ad cache < 1h must stay fresh");
        assertTrue(!policy.isCacheFresh(t, t + 3_600_000L), "Ad cache >= 1h must expire");

        // 5. Exponential backoff retries (5s -> 15s -> 30s -> 60s -> 120s -> stop)
        assertTrue(policy.computeRetryDelayMs(1) == 5_000L, "Retry #1 must be 5s");
        assertTrue(policy.computeRetryDelayMs(2) == 15_000L, "Retry #2 must be 15s");
        assertTrue(policy.computeRetryDelayMs(3) == 30_000L, "Retry #3 must be 30s");
        assertTrue(policy.computeRetryDelayMs(4) == 60_000L, "Retry #4 must be 60s");
        assertTrue(policy.computeRetryDelayMs(5) == 120_000L, "Retry #5 must be 120s");
        assertTrue(policy.computeRetryDelayMs(6) == -1L, "Retries must stop after 5 failures");

        // 6. VIP Ad-Free, 30-min Rewarded Pass, and Suppression Push/Pop
        policy.resetForTest();
        policy.pushSuppression();
        assertTrue(!policy.canShowInterstitial(t), "Suppression must block interstitial");
        assertTrue(!policy.canShowIntroInterstitial(t), "Suppression must block intro interstitial");
        assertTrue(!policy.canShowColdStartAppOpen(t), "Suppression must block cold-start App Open");
        policy.popSuppression();
        assertTrue(policy.canShowInterstitial(t), "Pop suppression restores interstitial");

        policy.grantTemporaryAdFree(t, AdFrequencyPolicy.REWARD_AD_FREE_DURATION_MS);
        assertTrue(policy.isAdFreeActive(t + 10_000L), "Rewarded pass active inside 30 min");
        assertTrue(!policy.canShowIntroInterstitial(t + 10_000L), "Rewarded pass blocks intro ads");
        assertTrue(!policy.isAdFreeActive(t + AdFrequencyPolicy.REWARD_AD_FREE_DURATION_MS + 1L), "Rewarded pass expires after 30 min");

        policy.setVipAdFree(true);
        assertTrue(policy.isAdFreeActive(t + 999_999_999L), "VIP Ad-Free permanently blocks ads");
        assertTrue(!policy.canShowColdStartAppOpen(t + 999_999_999L), "VIP blocks cold-start App Open");

        System.out.println("[AdFrequencyPolicyTest] PASS (cold-start/resume App Open, intro interstitial, cooldowns, cache & VIP verified)");
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
