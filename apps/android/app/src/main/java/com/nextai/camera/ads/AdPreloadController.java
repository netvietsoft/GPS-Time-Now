package com.nextai.camera.ads;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.nextai.camera.FirebaseAnalyticsManager;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Manages preloaded fullscreen AdMob instances, 1-hour expiry checks,
 * exponential-backoff retry scheduling on load failures, and foreground refresh.
 */
public final class AdPreloadController {

    private static final String TAG = "AdPreloadController";
    private static final long LOADING_STALE_TIMEOUT_MS = 20_000L;

    private final AdFrequencyPolicy policy;
    private final String interstitialUnitId;
    private final String appOpenUnitId;
    private final String rewardedUnitId;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final CopyOnWriteArrayList<Runnable> loadListeners = new CopyOnWriteArrayList<Runnable>();

    private volatile Context appCtx;
    private volatile InterstitialAd interstitialAd;
    private volatile long interstitialLoadedAtMs;
    private volatile boolean loadingInterstitial;
    private volatile long loadingInterstitialAtMs;
    private volatile boolean interstitialRequested;
    private int interstitialFailures;
    private Runnable interstitialRetryRunnable;

    private volatile AppOpenAd appOpenAd;
    private volatile long appOpenLoadedAtMs;
    private volatile boolean loadingAppOpen;
    private volatile long loadingAppOpenAtMs;
    private volatile boolean appOpenRequested;
    private int appOpenFailures;
    private Runnable appOpenRetryRunnable;

    private volatile RewardedAd rewardedAd;
    private volatile long rewardedLoadedAtMs;
    private volatile boolean loadingRewarded;
    private volatile long loadingRewardedAtMs;
    private int rewardedFailures;
    private Runnable rewardedRetryRunnable;

    public AdPreloadController(AdFrequencyPolicy policy, String interstitialUnitId,
                               String appOpenUnitId, String rewardedUnitId) {
        this.policy = policy;
        this.interstitialUnitId = interstitialUnitId;
        this.appOpenUnitId = appOpenUnitId;
        this.rewardedUnitId = rewardedUnitId;
    }

    public void preloadAll(final Context ctx) {
        if (ctx == null) return;
        appCtx = ctx.getApplicationContext();
        if (policy.isAdFreeActive(System.currentTimeMillis())) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                preloadAppOpen(appCtx);
                preloadInterstitial(appCtx);
                preloadRewarded(appCtx);
            }
        });
    }

    public void onForegroundPreload(final Context ctx) {
        if (ctx == null) return;
        appCtx = ctx.getApplicationContext();
        if (policy.isAdFreeActive(System.currentTimeMillis())) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                cancelAllRetries();
                interstitialFailures = 0;
                appOpenFailures = 0;
                rewardedFailures = 0;
                discardExpiredAds(System.currentTimeMillis());
                Log.i(TAG, "Smart Preload Foreground triggered");
                preloadAppOpen(appCtx);
                preloadInterstitial(appCtx);
                preloadRewarded(appCtx);
            }
        });
    }

    public synchronized void preloadInterstitial(final Context ctx) {
        long now = System.currentTimeMillis();
        if (ctx == null || policy.isAdFreeActive(now)) return;
        if (loadingInterstitial && (now - loadingInterstitialAtMs) < LOADING_STALE_TIMEOUT_MS) return;
        if (interstitialAd != null && policy.isCacheFresh(interstitialLoadedAtMs, now)) return;
        appCtx = ctx.getApplicationContext();
        cancelRetry(interstitialRetryRunnable);
        interstitialRetryRunnable = null;
        loadingInterstitial = true;
        loadingInterstitialAtMs = now;
        interstitialRequested = true;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                try {
                    Log.i(TAG, "Requesting InterstitialAd: " + interstitialUnitId);
                    InterstitialAd.load(appCtx, interstitialUnitId, new AdRequest.Builder().build(),
                            new InterstitialAdLoadCallback() {
                                @Override public void onAdLoaded(InterstitialAd ad) {
                                    onInterstitialLoaded(ad);
                                }
                                @Override public void onAdFailedToLoad(LoadAdError error) {
                                    onInterstitialFailed(error);
                                }
                            });
                } catch (Throwable t) {
                    loadingInterstitial = false;
                    Log.w(TAG, "Interstitial load threw: " + t.getMessage(), t);
                    notifyLoadListeners();
                }
            }
        });
    }

    public synchronized void preloadAppOpen(final Context ctx) {
        long now = System.currentTimeMillis();
        if (ctx == null || policy.isAdFreeActive(now)) return;
        if (loadingAppOpen && (now - loadingAppOpenAtMs) < LOADING_STALE_TIMEOUT_MS) return;
        if (appOpenAd != null && policy.isCacheFresh(appOpenLoadedAtMs, now)) return;
        appCtx = ctx.getApplicationContext();
        cancelRetry(appOpenRetryRunnable);
        appOpenRetryRunnable = null;
        loadingAppOpen = true;
        loadingAppOpenAtMs = now;
        appOpenRequested = true;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                try {
                    Log.i(TAG, "Requesting AppOpenAd: " + appOpenUnitId);
                    AppOpenAd.load(appCtx, appOpenUnitId, new AdRequest.Builder().build(),
                            new AppOpenAd.AppOpenAdLoadCallback() {
                                @Override public void onAdLoaded(AppOpenAd ad) {
                                    onAppOpenLoaded(ad);
                                }
                                @Override public void onAdFailedToLoad(LoadAdError error) {
                                    onAppOpenFailed(error);
                                }
                            });
                } catch (Throwable t) {
                    loadingAppOpen = false;
                    Log.w(TAG, "AppOpen load threw: " + t.getMessage(), t);
                    notifyLoadListeners();
                }
            }
        });
    }

    public synchronized void preloadRewarded(final Context ctx) {
        long now = System.currentTimeMillis();
        if (ctx == null || policy.isAdFreeActive(now)) return;
        if (loadingRewarded && (now - loadingRewardedAtMs) < LOADING_STALE_TIMEOUT_MS) return;
        if (rewardedAd != null && policy.isCacheFresh(rewardedLoadedAtMs, now)) return;
        appCtx = ctx.getApplicationContext();
        cancelRetry(rewardedRetryRunnable);
        rewardedRetryRunnable = null;
        loadingRewarded = true;
        loadingRewardedAtMs = now;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                try {
                    Log.i(TAG, "Requesting RewardedAd: " + rewardedUnitId);
                    RewardedAd.load(appCtx, rewardedUnitId, new AdRequest.Builder().build(),
                            new RewardedAdLoadCallback() {
                                @Override public void onAdLoaded(RewardedAd ad) {
                                    onRewardedLoaded(ad);
                                }
                                @Override public void onAdFailedToLoad(LoadAdError error) {
                                    onRewardedFailed(error);
                                }
                            });
                } catch (Throwable t) {
                    loadingRewarded = false;
                    Log.w(TAG, "Rewarded load threw: " + t.getMessage(), t);
                }
            }
        });
    }

    public void registerLoadListener(Runnable listener) {
        if (listener != null) {
            loadListeners.addIfAbsent(listener);
        }
    }

    public void unregisterLoadListener(Runnable listener) {
        if (listener != null) {
            loadListeners.remove(listener);
        }
    }

    public synchronized boolean hasFreshAppOpen() {
        return appOpenAd != null && policy.isCacheFresh(appOpenLoadedAtMs, System.currentTimeMillis());
    }

    public synchronized boolean hasFreshInterstitial() {
        return interstitialAd != null && policy.isCacheFresh(interstitialLoadedAtMs, System.currentTimeMillis());
    }

    public synchronized boolean isLoadingAppOpen() {
        return loadingAppOpen;
    }

    public synchronized boolean isLoadingInterstitial() {
        return loadingInterstitial;
    }

    public synchronized boolean isSplashPreloadReady(boolean requireInterstitial) {
        if (policy.isAdFreeActive(System.currentTimeMillis())) {
            return true;
        }
        boolean appOpenDone = hasFreshAppOpen() || (appOpenRequested && !loadingAppOpen);
        if (!requireInterstitial) {
            return appOpenDone;
        }
        boolean interDone = hasFreshInterstitial() || (interstitialRequested && !loadingInterstitial);
        return appOpenDone && interDone;
    }

    public synchronized InterstitialAd takeFreshInterstitial(Context ctx) {
        long now = System.currentTimeMillis();
        if (interstitialAd != null && policy.isCacheFresh(interstitialLoadedAtMs, now)) {
            InterstitialAd out = interstitialAd;
            interstitialAd = null;
            interstitialLoadedAtMs = 0L;
            preloadInterstitial(ctx);
            return out;
        }
        interstitialAd = null;
        interstitialLoadedAtMs = 0L;
        preloadInterstitial(ctx);
        return null;
    }

    public synchronized AppOpenAd takeFreshAppOpen(Context ctx) {
        long now = System.currentTimeMillis();
        if (appOpenAd != null && policy.isCacheFresh(appOpenLoadedAtMs, now)) {
            AppOpenAd out = appOpenAd;
            appOpenAd = null;
            appOpenLoadedAtMs = 0L;
            preloadAppOpen(ctx);
            return out;
        }
        appOpenAd = null;
        appOpenLoadedAtMs = 0L;
        preloadAppOpen(ctx);
        return null;
    }

    public synchronized RewardedAd takeFreshRewarded(Context ctx) {
        long now = System.currentTimeMillis();
        if (rewardedAd != null && policy.isCacheFresh(rewardedLoadedAtMs, now)) {
            RewardedAd out = rewardedAd;
            rewardedAd = null;
            rewardedLoadedAtMs = 0L;
            preloadRewarded(ctx);
            return out;
        }
        rewardedAd = null;
        rewardedLoadedAtMs = 0L;
        preloadRewarded(ctx);
        return null;
    }

    public synchronized void clearAllCachedAds() {
        cancelAllRetries();
        interstitialAd = null;
        interstitialLoadedAtMs = 0L;
        appOpenAd = null;
        appOpenLoadedAtMs = 0L;
        rewardedAd = null;
        rewardedLoadedAtMs = 0L;
    }

    private synchronized void onInterstitialLoaded(InterstitialAd ad) {
        loadingInterstitial = false;
        interstitialFailures = 0;
        interstitialAd = ad;
        interstitialLoadedAtMs = System.currentTimeMillis();
        Log.i(TAG, "Interstitial preloaded and ready");
        FirebaseAnalyticsManager.logAdEvent("interstitial", interstitialUnitId, "loaded", "preload");
        notifyLoadListeners();
    }

    private synchronized void onInterstitialFailed(LoadAdError err) {
        loadingInterstitial = false;
        interstitialAd = null;
        interstitialLoadedAtMs = 0L;
        interstitialFailures++;
        long delayMs = policy.computeRetryDelayMs(interstitialFailures);
        Log.w(TAG, "Interstitial failed (" + err.getCode() + "): " + err.getMessage());
        FirebaseAnalyticsManager.logAdEvent("interstitial", interstitialUnitId, "load_failed",
                "code=" + err.getCode());
        if (delayMs > 0L && appCtx != null) {
            Log.w(TAG, "Scheduling interstitial retry #" + interstitialFailures + " in " + delayMs + "ms");
            interstitialRetryRunnable = new Runnable() {
                @Override public void run() { preloadInterstitial(appCtx); }
            };
            mainHandler.postDelayed(interstitialRetryRunnable, delayMs);
        }
        notifyLoadListeners();
    }

    private synchronized void onAppOpenLoaded(AppOpenAd ad) {
        loadingAppOpen = false;
        appOpenFailures = 0;
        appOpenAd = ad;
        appOpenLoadedAtMs = System.currentTimeMillis();
        Log.i(TAG, "AppOpen preloaded and ready");
        FirebaseAnalyticsManager.logAdEvent("app_open_ad", appOpenUnitId, "loaded", "preload");
        notifyLoadListeners();
    }

    private synchronized void onAppOpenFailed(LoadAdError err) {
        loadingAppOpen = false;
        appOpenAd = null;
        appOpenLoadedAtMs = 0L;
        appOpenFailures++;
        long delayMs = policy.computeRetryDelayMs(appOpenFailures);
        Log.w(TAG, "AppOpen failed (" + err.getCode() + "): " + err.getMessage());
        FirebaseAnalyticsManager.logAdEvent("app_open_ad", appOpenUnitId, "load_failed",
                "code=" + err.getCode());
        if (delayMs > 0L && appCtx != null) {
            Log.w(TAG, "Scheduling app_open retry #" + appOpenFailures + " in " + delayMs + "ms");
            appOpenRetryRunnable = new Runnable() {
                @Override public void run() { preloadAppOpen(appCtx); }
            };
            mainHandler.postDelayed(appOpenRetryRunnable, delayMs);
        }
        notifyLoadListeners();
    }

    private synchronized void onRewardedLoaded(RewardedAd ad) {
        loadingRewarded = false;
        rewardedFailures = 0;
        rewardedAd = ad;
        rewardedLoadedAtMs = System.currentTimeMillis();
        Log.i(TAG, "Rewarded preloaded and ready");
        FirebaseAnalyticsManager.logAdEvent("rewarded", rewardedUnitId, "loaded", "preload");
    }

    private synchronized void onRewardedFailed(LoadAdError err) {
        loadingRewarded = false;
        rewardedAd = null;
        rewardedLoadedAtMs = 0L;
        rewardedFailures++;
        long delayMs = policy.computeRetryDelayMs(rewardedFailures);
        Log.w(TAG, "Rewarded failed (" + err.getCode() + "): " + err.getMessage());
        FirebaseAnalyticsManager.logAdEvent("rewarded", rewardedUnitId, "load_failed",
                "code=" + err.getCode());
        if (delayMs > 0L && appCtx != null) {
            Log.w(TAG, "Scheduling rewarded retry #" + rewardedFailures + " in " + delayMs + "ms");
            rewardedRetryRunnable = new Runnable() {
                @Override public void run() { preloadRewarded(appCtx); }
            };
            mainHandler.postDelayed(rewardedRetryRunnable, delayMs);
        }
    }

    private void discardExpiredAds(long nowMs) {
        if (interstitialAd != null && !policy.isCacheFresh(interstitialLoadedAtMs, nowMs)) {
            interstitialAd = null;
            interstitialLoadedAtMs = 0L;
        }
        if (appOpenAd != null && !policy.isCacheFresh(appOpenLoadedAtMs, nowMs)) {
            appOpenAd = null;
            appOpenLoadedAtMs = 0L;
        }
        if (rewardedAd != null && !policy.isCacheFresh(rewardedLoadedAtMs, nowMs)) {
            rewardedAd = null;
            rewardedLoadedAtMs = 0L;
        }
    }

    private void cancelAllRetries() {
        cancelRetry(interstitialRetryRunnable);
        interstitialRetryRunnable = null;
        cancelRetry(appOpenRetryRunnable);
        appOpenRetryRunnable = null;
        cancelRetry(rewardedRetryRunnable);
        rewardedRetryRunnable = null;
    }

    private void cancelRetry(Runnable r) {
        if (r != null) {
            mainHandler.removeCallbacks(r);
        }
    }

    private void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            mainHandler.post(action);
        }
    }

    private void notifyLoadListeners() {
        if (loadListeners.isEmpty()) {
            return;
        }
        final List<Runnable> snapshot = new ArrayList<Runnable>(loadListeners);
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                for (Runnable listener : snapshot) {
                    try {
                        listener.run();
                    } catch (Throwable t) {
                        Log.w(TAG, "Ad preload listener error: " + t.getMessage(), t);
                    }
                }
            }
        });
    }
}
