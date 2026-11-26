package com.nextai.camera.ads;

/**
 * Pure-Java AdMob frequency capping, VIP/Rewarded Ad-Free state,
 * foreground-return gating, and exponential-backoff retry policy.
 */
public final class AdFrequencyPolicy {

    public static final long INTERSTITIAL_COOLDOWN_MS = 60_000L;
    public static final int INTERSTITIAL_CAPTURE_INTERVAL = 3;
    public static final long APP_OPEN_COOLDOWN_MS = 30_000L;
    public static final long APP_OPEN_MIN_BACKGROUND_MS = 3_000L;
    public static final long CROSS_FORMAT_GAP_MS = 25_000L;
    public static final long AD_CACHE_MAX_AGE_MS = 3_600_000L;
    public static final long LOADING_BUFFER_MS = 700L;
    public static final long SPLASH_MIN_HOLD_MS = 1_200L;
    public static final long SPLASH_AD_PRELOAD_TIMEOUT_MS = 4_500L;
    public static final long INTRO_AD_WAIT_TIMEOUT_MS = 1_500L;
    public static final long REWARD_AD_FREE_DURATION_MS = 30L * 60_000L;
    public static final int MAX_RETRY_ATTEMPTS = 5;

    private static final long[] RETRY_BACKOFF_MS = {
        5_000L, 15_000L, 30_000L, 60_000L, 120_000L
    };

    private boolean vipAdFree;
    private long tempAdFreeUntilMs;
    private int suppressionDepth;
    private int mediaSaveCount;
    private long lastInterstitialShownMs;
    private long lastAppOpenShownMs;
    private long lastAnyFullscreenAdMs;
    private long lastBackgroundedMs;

    public synchronized void setVipAdFree(boolean isVip) {
        vipAdFree = isVip;
    }

    public synchronized void grantTemporaryAdFree(long nowMs, long durationMs) {
        if (durationMs > 0L) {
            tempAdFreeUntilMs = Math.max(tempAdFreeUntilMs, nowMs + durationMs);
        }
    }

    public synchronized boolean isAdFreeActive(long nowMs) {
        return vipAdFree || nowMs < tempAdFreeUntilMs;
    }

    public synchronized void pushSuppression() {
        suppressionDepth++;
    }

    public synchronized void popSuppression() {
        if (suppressionDepth > 0) {
            suppressionDepth--;
        }
    }

    public synchronized boolean isSuppressed() {
        return suppressionDepth > 0;
    }

    public synchronized void onAppBackgrounded(long nowMs) {
        lastBackgroundedMs = nowMs;
    }

    public synchronized long getBackgroundDurationMs(long nowMs) {
        if (lastBackgroundedMs <= 0L || nowMs < lastBackgroundedMs) {
            return 0L;
        }
        return nowMs - lastBackgroundedMs;
    }

    public synchronized boolean canShowInterstitial(long nowMs) {
        if (isAdFreeActive(nowMs) || isSuppressed()) {
            return false;
        }
        if (lastInterstitialShownMs > 0L && (nowMs - lastInterstitialShownMs) < INTERSTITIAL_COOLDOWN_MS) {
            return false;
        }
        return lastAnyFullscreenAdMs <= 0L || (nowMs - lastAnyFullscreenAdMs) >= CROSS_FORMAT_GAP_MS;
    }

    public synchronized boolean onMediaSavedShouldShowInterstitial(long nowMs) {
        if (isAdFreeActive(nowMs) || isSuppressed()) {
            return false;
        }
        mediaSaveCount++;
        if (mediaSaveCount < INTERSTITIAL_CAPTURE_INTERVAL) {
            return false;
        }
        if (!canShowInterstitial(nowMs)) {
            return false;
        }
        mediaSaveCount = 0;
        return true;
    }

    public synchronized boolean canShowIntroInterstitial(long nowMs) {
        return !isAdFreeActive(nowMs) && !isSuppressed();
    }

    public synchronized boolean canShowColdStartAppOpen(long nowMs) {
        if (isAdFreeActive(nowMs) || isSuppressed()) {
            return false;
        }
        return lastAppOpenShownMs <= 0L || (nowMs - lastAppOpenShownMs) >= APP_OPEN_COOLDOWN_MS;
    }

    public synchronized boolean canShowAppOpen(long nowMs) {
        if (isAdFreeActive(nowMs) || isSuppressed()) {
            return false;
        }
        if (getBackgroundDurationMs(nowMs) < APP_OPEN_MIN_BACKGROUND_MS) {
            return false;
        }
        if (lastAppOpenShownMs > 0L && (nowMs - lastAppOpenShownMs) < APP_OPEN_COOLDOWN_MS) {
            return false;
        }
        return lastAnyFullscreenAdMs <= 0L || (nowMs - lastAnyFullscreenAdMs) >= CROSS_FORMAT_GAP_MS;
    }

    public synchronized void recordInterstitialShown(long nowMs) {
        lastInterstitialShownMs = nowMs;
        lastAnyFullscreenAdMs = nowMs;
    }

    public synchronized void recordAppOpenShown(long nowMs) {
        lastAppOpenShownMs = nowMs;
        lastAnyFullscreenAdMs = nowMs;
    }

    public synchronized void recordRewardedShown(long nowMs) {
        lastAnyFullscreenAdMs = nowMs;
    }

    public boolean isCacheFresh(long loadedAtMs, long nowMs) {
        return loadedAtMs > 0L && nowMs >= loadedAtMs && (nowMs - loadedAtMs) < AD_CACHE_MAX_AGE_MS;
    }

    public long computeRetryDelayMs(int consecutiveFailures) {
        if (consecutiveFailures <= 0 || consecutiveFailures > MAX_RETRY_ATTEMPTS) {
            return -1L;
        }
        return RETRY_BACKOFF_MS[consecutiveFailures - 1];
    }

    public synchronized void resetForTest() {
        vipAdFree = false;
        tempAdFreeUntilMs = 0L;
        suppressionDepth = 0;
        mediaSaveCount = 0;
        lastInterstitialShownMs = 0L;
        lastAppOpenShownMs = 0L;
        lastAnyFullscreenAdMs = 0L;
        lastBackgroundedMs = 0L;
    }
}
