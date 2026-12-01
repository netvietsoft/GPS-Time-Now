package com.nextai.camera.ads;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.OnUserEarnedRewardListener;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.rewarded.RewardItem;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.nextai.camera.FirebaseAnalyticsManager;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Single-responsibility presenter for fullscreen AdMob formats (App Open, Interstitial, Rewarded).
 * Guarantees at most one fullscreen ad at a time, reliable completion callbacks,
 * and a bounded in-flight wait window for intro interstitial transitions.
 */
public final class FullscreenAdPresenter {

    private static final String TAG = "FullscreenAdPresenter";

    private final AdFrequencyPolicy policy;
    private final AdPreloadController preloader;
    private final String interstitialUnitId;
    private final String appOpenUnitId;
    private final String rewardedUnitId;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile boolean showingFullscreenAd;

    public FullscreenAdPresenter(AdFrequencyPolicy policy, AdPreloadController preloader,
                                 String interstitialUnitId, String appOpenUnitId, String rewardedUnitId) {
        this.policy = policy;
        this.preloader = preloader;
        this.interstitialUnitId = interstitialUnitId;
        this.appOpenUnitId = appOpenUnitId;
        this.rewardedUnitId = rewardedUnitId;
    }

    public boolean isShowingFullscreenAd() {
        return showingFullscreenAd;
    }

    public void showAppOpen(final Activity act, final String placement, boolean useLoadingBuffer,
                            final Runnable onContinue) {
        if (!isValidHost(act) || showingFullscreenAd) {
            runSafely(onContinue);
            return;
        }
        final AppOpenAd ad = preloader.takeFreshAppOpen(act);
        if (ad == null) {
            runSafely(onContinue);
            return;
        }
        showingFullscreenAd = true;
        policy.recordAppOpenShown(System.currentTimeMillis());
        if (useLoadingBuffer) {
            AdLoadingOverlay.showAndRun(act, AdFrequencyPolicy.LOADING_BUFFER_MS, new Runnable() {
                @Override
                public void run() {
                    presentAppOpen(act, ad, placement, onContinue);
                }
            });
        } else {
            presentAppOpen(act, ad, placement, onContinue);
        }
    }

    public void showInterstitial(final Activity act, final String placement, boolean waitIfLoading,
                                 final Runnable onContinue) {
        if (!isValidHost(act) || showingFullscreenAd) {
            runSafely(onContinue);
            return;
        }
        final InterstitialAd ready = preloader.takeFreshInterstitial(act);
        if (ready != null) {
            launchInterstitialWithOverlay(act, ready, placement, onContinue);
            return;
        }
        if (!waitIfLoading || !preloader.isLoadingInterstitial()) {
            runSafely(onContinue);
            return;
        }
        waitForInFlightInterstitial(act, placement, onContinue);
    }

    public void showRewarded(final Activity act, final Runnable onRewardEarned,
                             final Runnable onUnavailable) {
        if (!isValidHost(act) || showingFullscreenAd) {
            runSafely(onUnavailable);
            return;
        }
        final RewardedAd ad = preloader.takeFreshRewarded(act);
        if (ad == null) {
            runSafely(onUnavailable);
            return;
        }
        showingFullscreenAd = true;
        AdLoadingOverlay.showAndRun(act, AdFrequencyPolicy.LOADING_BUFFER_MS, new Runnable() {
            @Override
            public void run() {
                presentRewarded(act, ad, onRewardEarned, onUnavailable);
            }
        });
    }

    private void waitForInFlightInterstitial(final Activity act, final String placement,
                                             final Runnable onContinue) {
        final AtomicBoolean resolved = new AtomicBoolean(false);
        final Runnable[] listenerHolder = new Runnable[1];
        final Runnable timeoutTask = new Runnable() {
            @Override
            public void run() {
                if (!resolved.compareAndSet(false, true)) {
                    return;
                }
                preloader.unregisterLoadListener(listenerHolder[0]);
                InterstitialAd lateAd = preloader.takeFreshInterstitial(act);
                if (lateAd != null && isValidHost(act) && !showingFullscreenAd) {
                    launchInterstitialWithOverlay(act, lateAd, placement, onContinue);
                } else {
                    runSafely(onContinue);
                }
            }
        };
        listenerHolder[0] = new Runnable() {
            @Override
            public void run() {
                if (preloader.isLoadingInterstitial() && !preloader.hasFreshInterstitial()) {
                    return;
                }
                if (!resolved.compareAndSet(false, true)) {
                    return;
                }
                mainHandler.removeCallbacks(timeoutTask);
                preloader.unregisterLoadListener(listenerHolder[0]);
                InterstitialAd loaded = preloader.takeFreshInterstitial(act);
                if (loaded != null && isValidHost(act) && !showingFullscreenAd) {
                    launchInterstitialWithOverlay(act, loaded, placement, onContinue);
                } else {
                    runSafely(onContinue);
                }
            }
        };
        preloader.registerLoadListener(listenerHolder[0]);
        mainHandler.postDelayed(timeoutTask, AdFrequencyPolicy.INTRO_AD_WAIT_TIMEOUT_MS);
    }

    private void launchInterstitialWithOverlay(final Activity act, final InterstitialAd ad,
                                               final String placement, final Runnable onContinue) {
        showingFullscreenAd = true;
        policy.recordInterstitialShown(System.currentTimeMillis());
        AdLoadingOverlay.showAndRun(act, AdFrequencyPolicy.LOADING_BUFFER_MS, new Runnable() {
            @Override
            public void run() {
                presentInterstitial(act, ad, placement, onContinue);
            }
        });
    }

    private void presentAppOpen(final Activity act, AppOpenAd ad,
                                final String placement, final Runnable onContinue) {
        if (!isValidHost(act)) {
            showingFullscreenAd = false;
            runSafely(onContinue);
            return;
        }
        final AtomicBoolean finished = new AtomicBoolean(false);
        final Runnable finishOnce = new Runnable() {
            @Override
            public void run() {
                if (finished.compareAndSet(false, true)) {
                    showingFullscreenAd = false;
                    preloader.preloadAppOpen(act);
                    runSafely(onContinue);
                }
            }
        };
        AdRevenueReporter.attach(act, ad, appOpenUnitId, placement);
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdClicked() {
                FirebaseAnalyticsManager.logAdEvent("app_open_ad", appOpenUnitId, "clicked", placement);
            }

            @Override
            public void onAdDismissedFullScreenContent() {
                FirebaseAnalyticsManager.logAdEvent("app_open_ad", appOpenUnitId, "dismissed", placement);
                finishOnce.run();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError adError) {
                Log.w(TAG, "AppOpen show failed (" + placement + "): " + adError.getMessage());
                FirebaseAnalyticsManager.logAdEvent("app_open_ad", appOpenUnitId, "show_failed",
                        placement + ":" + adError.getCode());
                finishOnce.run();
            }
        });
        FirebaseAnalyticsManager.logAdEvent("app_open_ad", appOpenUnitId, "impression", placement);
        try {
            ad.show(act);
        } catch (Throwable t) {
            Log.w(TAG, "AppOpen ad.show threw: " + t.getMessage(), t);
            finishOnce.run();
        }
    }

    private void presentInterstitial(final Activity act, InterstitialAd ad,
                                     final String placement, final Runnable onContinue) {
        if (!isValidHost(act)) {
            showingFullscreenAd = false;
            runSafely(onContinue);
            return;
        }
        final AtomicBoolean finished = new AtomicBoolean(false);
        final Runnable finishOnce = new Runnable() {
            @Override
            public void run() {
                if (finished.compareAndSet(false, true)) {
                    showingFullscreenAd = false;
                    preloader.preloadInterstitial(act);
                    runSafely(onContinue);
                }
            }
        };
        AdRevenueReporter.attach(act, ad, interstitialUnitId, placement);
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdClicked() {
                FirebaseAnalyticsManager.logAdEvent("interstitial", interstitialUnitId, "clicked", placement);
            }

            @Override
            public void onAdDismissedFullScreenContent() {
                FirebaseAnalyticsManager.logAdEvent("interstitial", interstitialUnitId, "dismissed", placement);
                finishOnce.run();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError adError) {
                Log.w(TAG, "Interstitial show failed (" + placement + "): " + adError.getMessage());
                FirebaseAnalyticsManager.logAdEvent("interstitial", interstitialUnitId, "show_failed",
                        placement + ":" + adError.getCode());
                finishOnce.run();
            }
        });
        FirebaseAnalyticsManager.logAdEvent("interstitial", interstitialUnitId, "impression", placement);
        try {
            ad.show(act);
        } catch (Throwable t) {
            Log.w(TAG, "Interstitial ad.show threw: " + t.getMessage(), t);
            finishOnce.run();
        }
    }

    private void presentRewarded(final Activity act, RewardedAd ad,
                                 final Runnable onRewardEarned, final Runnable onUnavailable) {
        if (!isValidHost(act)) {
            showingFullscreenAd = false;
            runSafely(onUnavailable);
            return;
        }
        policy.recordRewardedShown(System.currentTimeMillis());
        AdRevenueReporter.attach(act, ad, rewardedUnitId, "reward_ad_free");
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdClicked() {
                FirebaseAnalyticsManager.logAdEvent("rewarded", rewardedUnitId, "clicked", "reward_ad_free");
            }

            @Override
            public void onAdDismissedFullScreenContent() {
                showingFullscreenAd = false;
                FirebaseAnalyticsManager.logAdEvent("rewarded", rewardedUnitId, "dismissed", "reward_ad_free");
                preloader.preloadRewarded(act);
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError adError) {
                showingFullscreenAd = false;
                Log.w(TAG, "Rewarded show failed: " + adError.getMessage());
                FirebaseAnalyticsManager.logAdEvent("rewarded", rewardedUnitId, "show_failed",
                        "reward_ad_free:" + adError.getCode());
                runSafely(onUnavailable);
            }
        });
        FirebaseAnalyticsManager.logAdEvent("rewarded", rewardedUnitId, "impression", "reward_ad_free");
        try {
            ad.show(act, new OnUserEarnedRewardListener() {
                @Override
                public void onUserEarnedReward(RewardItem rewardItem) {
                    FirebaseAnalyticsManager.logAdEvent("rewarded", rewardedUnitId, "reward_granted", "reward_ad_free");
                    runSafely(onRewardEarned);
                }
            });
        } catch (Throwable t) {
            showingFullscreenAd = false;
            Log.w(TAG, "Rewarded ad.show threw: " + t.getMessage(), t);
            runSafely(onUnavailable);
        }
    }

    private static boolean isValidHost(Activity act) {
        return act != null && !act.isFinishing() && !act.isDestroyed();
    }

    private static void runSafely(Runnable r) {
        if (r != null) {
            r.run();
        }
    }
}
