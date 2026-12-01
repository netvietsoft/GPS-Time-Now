package com.nextai.camera;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.google.ads.mediation.admob.AdMobAdapter;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.initialization.InitializationStatus;
import com.google.android.gms.ads.initialization.OnInitializationCompleteListener;
import com.nextai.camera.ads.AdFrequencyPolicy;
import com.nextai.camera.ads.AdPreloadController;
import com.nextai.camera.ads.AdRevenueReporter;
import com.nextai.camera.ads.FullscreenAdPresenter;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Production Google Mobile Ads SDK facade orchestrating splash ad preloading,
 * cold-start & background-resume App Open ads, intro/capture Interstitials,
 * Rewarded Ad-Free passes, banner slots, and VIP suppression.
 */
public final class AdsManager {

    public static final String TAG = "AdsManager";
    public static final String ADMOB_APP_ID = "ca-app-pub-4108090245719282~4971723590";
    public static final String BANNER_UNIT_ID = "ca-app-pub-4108090245719282/7130983073";
    // Replace with dedicated Native Advanced Unit ID from AdMob Console when created
    public static final String NATIVE_UNIT_ID = "ca-app-pub-4108090245719282/7130983073";
    public static final String INTERSTITIAL_UNIT_ID = "ca-app-pub-4108090245719282/3467070230";
    public static final String APP_OPEN_UNIT_ID = "ca-app-pub-4108090245719282/8527825223";
    public static final String REWARDED_UNIT_ID = "ca-app-pub-4108090245719282/3972456366";

    private static final long[] BANNER_RETRY_MS = { 15_000L, 30_000L, 60_000L };

    private static final AdFrequencyPolicy POLICY = new AdFrequencyPolicy();
    private static final AdPreloadController PRELOADER = new AdPreloadController(
            POLICY, INTERSTITIAL_UNIT_ID, APP_OPEN_UNIT_ID, REWARDED_UNIT_ID);
    private static final FullscreenAdPresenter PRESENTER = new FullscreenAdPresenter(
            POLICY, PRELOADER, INTERSTITIAL_UNIT_ID, APP_OPEN_UNIT_ID, REWARDED_UNIT_ID);
    private static final List<WeakReference<BannerSlotHolder>> ACTIVE_BANNERS =
            new ArrayList<WeakReference<BannerSlotHolder>>();
    private static final ExecutorService SDK_INIT_EXECUTOR = Executors.newSingleThreadExecutor();

    private static boolean sInitialized = false;
    private static volatile boolean sSdkReady = false;
    private static boolean sLifecycleRegistered = false;
    private static int sStartedActivities = 0;

    private static final class BannerSlotHolder {
        final WeakReference<Activity> activityRef;
        final LinearLayout wrapper;
        final FrameLayout slot;
        final boolean collapsibleBottom;
        final Handler retryHandler = new Handler(Looper.getMainLooper());
        AdView adView;
        int widthDp;
        int retryCount;
        boolean adLoaded;

        BannerSlotHolder(Activity act, LinearLayout wrapper, FrameLayout slot, boolean collapsibleBottom) {
            this.activityRef = new WeakReference<Activity>(act);
            this.wrapper = wrapper;
            this.slot = slot;
            this.collapsibleBottom = collapsibleBottom;
        }
    }

    private AdsManager() {
    }

    public static synchronized void init(Context context) {
        if (context == null || sInitialized) {
            return;
        }
        sInitialized = true;
        final Context appCtx = context.getApplicationContext();
        registerLifecycleWatcher(appCtx);
        // Official Google Mobile Ads ANR-prevention pattern: initialize off the main thread
        SDK_INIT_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    MobileAds.initialize(appCtx, new OnInitializationCompleteListener() {
                        @Override
                        public void onInitializationComplete(InitializationStatus status) {
                            sSdkReady = true;
                            Log.i(TAG, "Google MobileAds SDK initialized for App ID: " + ADMOB_APP_ID);
                            FirebaseAnalyticsManager.logAdEvent("sdk_init", ADMOB_APP_ID, "initialized", "mobile_ads_sdk");
                            PRELOADER.preloadAll(appCtx);
                        }
                    });
                } catch (Throwable t) {
                    Log.w(TAG, "MobileAds.initialize warning: " + t.getMessage(), t);
                }
            }
        });
    }

    public static void preloadForSplash(Context context) {
        if (context == null) {
            return;
        }
        init(context);
        if (sSdkReady) {
            PRELOADER.preloadAll(context);
        }
    }

    public static void addPreloadListener(Runnable listener) {
        PRELOADER.registerLoadListener(listener);
    }

    public static void removePreloadListener(Runnable listener) {
        PRELOADER.unregisterLoadListener(listener);
    }

    public static boolean hasFreshAppOpen() {
        return PRELOADER.hasFreshAppOpen();
    }

    public static boolean hasFreshInterstitial() {
        return PRELOADER.hasFreshInterstitial();
    }

    public static boolean isSplashAdReady(boolean requireInterstitial) {
        return sSdkReady && PRELOADER.isSplashPreloadReady(requireInterstitial);
    }

    public static void setVipAdFree(boolean isVip) {
        POLICY.setVipAdFree(isVip);
        if (POLICY.isAdFreeActive(System.currentTimeMillis())) {
            PRELOADER.clearAllCachedAds();
        }
        syncBannerVisibility();
    }

    public static boolean isAdFreeActive() {
        return POLICY.isAdFreeActive(System.currentTimeMillis());
    }

    public static void grantRewardedAdFreePass() {
        POLICY.grantTemporaryAdFree(System.currentTimeMillis(), AdFrequencyPolicy.REWARD_AD_FREE_DURATION_MS);
        PRELOADER.clearAllCachedAds();
        syncBannerVisibility();
    }

    public static void pushAdSuppression() {
        POLICY.pushSuppression();
    }

    public static void popAdSuppression() {
        POLICY.popSuppression();
    }

    public static void showAppOpenOnColdStart(Activity act, Runnable onContinue) {
        if (!POLICY.canShowColdStartAppOpen(System.currentTimeMillis())) {
            if (onContinue != null) onContinue.run();
            return;
        }
        PRESENTER.showAppOpen(act, "cold_start", false, onContinue);
    }

    public static void showIntroInterstitial(Activity act, String placement, Runnable onContinue) {
        if (!POLICY.canShowIntroInterstitial(System.currentTimeMillis())) {
            if (onContinue != null) onContinue.run();
            return;
        }
        PRESENTER.showInterstitial(act, placement, true, onContinue);
    }

    public static void onMediaSaved(Activity act, Runnable onContinue) {
        if (!POLICY.onMediaSavedShouldShowInterstitial(System.currentTimeMillis())) {
            if (onContinue != null) onContinue.run();
            return;
        }
        PRESENTER.showInterstitial(act, "media_saved", false, onContinue);
    }

    public static void showTransitionInterstitial(Activity act, String placement, Runnable onContinue) {
        if (!POLICY.canShowInterstitial(System.currentTimeMillis())) {
            if (onContinue != null) onContinue.run();
            return;
        }
        PRESENTER.showInterstitial(act, placement, false, onContinue);
    }

    public static void showRewardedAd(Activity act, Runnable onRewardEarned, Runnable onUnavailable) {
        PRESENTER.showRewarded(act, onRewardEarned, onUnavailable);
    }

    public static View createBannerAdView(final Activity act) {
        return createBannerInternal(act, false);
    }

    public static View createCollapsibleBannerAdView(final Activity act) {
        return createBannerInternal(act, true);
    }

    private static View createBannerInternal(final Activity act, boolean collapsibleBottom) {
        init(act);
        LinearLayout wrapper = new LinearLayout(act);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setBackgroundColor(CupertinoUi.BG_WHITE);
        wrapper.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrapper.setVisibility(POLICY.isAdFreeActive(System.currentTimeMillis()) ? View.GONE : View.VISIBLE);

        View topDivider = new View(act);
        topDivider.setBackgroundColor(collapsibleBottom ? CupertinoUi.BORDER_MUTED : CupertinoUi.BRAND);
        wrapper.addView(topDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, CupertinoUi.dp(act, collapsibleBottom ? 1 : 2)));

        final FrameLayout slot = new FrameLayout(act);
        slot.setBackgroundColor(collapsibleBottom ? CupertinoUi.BG_WHITE : CupertinoUi.BG_TINTED);
        int vertPad = CupertinoUi.dp(act, collapsibleBottom ? 8 : 4);
        slot.setPadding(0, vertPad, 0, vertPad);
        slot.setMinimumHeight(CupertinoUi.dp(act, 60));
        wrapper.addView(slot, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final BannerSlotHolder holder = new BannerSlotHolder(act, wrapper, slot, collapsibleBottom);
        registerBannerHolder(holder);
        attachBannerListeners(act, holder);
        return wrapper;
    }

    private static void maybeShowAppOpenOnResume(Activity act) {
        if (act == null || act.isFinishing() || act.isDestroyed()) return;
        if (act.getClass().getName().contains("AdActivity")) return;
        if (PRESENTER.isShowingFullscreenAd()) return;
        if (!POLICY.canShowAppOpen(System.currentTimeMillis()) || !PRELOADER.hasFreshAppOpen()) return;
        PRESENTER.showAppOpen(act, "background_resume", true, null);
    }

    private static void attachBannerListeners(final Activity act, final BannerSlotHolder holder) {
        holder.slot.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                int wPx = right - left - holder.slot.getPaddingLeft() - holder.slot.getPaddingRight();
                int widthDp = (int) (wPx / act.getResources().getDisplayMetrics().density);
                if (widthDp <= 0 || widthDp == holder.widthDp) return;
                holder.widthDp = widthDp;
                loadBannerIntoHolder(act, holder);
            }
        });
        holder.slot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) {
                detachBannerHolder(holder);
            }
        });
    }

    private static void loadBannerIntoHolder(final Activity act, final BannerSlotHolder holder) {
        if (holder.widthDp <= 0 || POLICY.isAdFreeActive(System.currentTimeMillis())) return;
        holder.retryHandler.removeCallbacksAndMessages(null);
        destroyCurrentBannerAd(holder);
        try {
            AdView ad = new AdView(act);
            holder.adView = ad;
            holder.adLoaded = false;
            AdSize adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(act, holder.widthDp);
            ad.setAdSize(adSize);
            holder.slot.setMinimumHeight(Math.max(
                    CupertinoUi.dp(act, 60), adSize.getHeightInPixels(act) + CupertinoUi.dp(act, 8)));
            ad.setAdUnitId(BANNER_UNIT_ID);
            final String bannerType = holder.collapsibleBottom ? "banner_collapsible" : "banner";
            final String bannerPlacement = holder.collapsibleBottom ? "ads_policy_collapsible" : "camera_anchored";
            AdRevenueReporter.attach(ad, bannerType, BANNER_UNIT_ID, bannerPlacement);
            ad.setAdListener(new AdListener() {
                @Override public void onAdLoaded() {
                    holder.adLoaded = true;
                    holder.retryCount = 0;
                    FirebaseAnalyticsManager.logAdEvent(bannerType, BANNER_UNIT_ID, "sdk_loaded", bannerPlacement);
                }
                @Override public void onAdClicked() {
                    FirebaseAnalyticsManager.logAdEvent(bannerType, BANNER_UNIT_ID, "clicked", bannerPlacement);
                }
                @Override public void onAdFailedToLoad(LoadAdError error) {
                    holder.adLoaded = false;
                    FirebaseAnalyticsManager.logAdEvent(bannerType, BANNER_UNIT_ID, "load_failed",
                            "code=" + error.getCode() + ":" + error.getMessage());
                    scheduleBannerRetry(act, holder, error);
                }
            });
            holder.slot.addView(ad, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            AdRequest.Builder reqBuilder = new AdRequest.Builder();
            if (holder.collapsibleBottom) {
                Bundle extras = new Bundle();
                extras.putString("collapsible", "bottom");
                reqBuilder.addNetworkExtrasBundle(AdMobAdapter.class, extras);
            }
            ad.loadAd(reqBuilder.build());
        } catch (Throwable t) {
            Log.w(TAG, "Adaptive banner creation failed: " + t.getMessage(), t);
        }
    }

    private static void scheduleBannerRetry(final Activity act, final BannerSlotHolder holder, LoadAdError error) {
        Log.w(TAG, "Adaptive banner failed (" + error.getCode() + "): " + error.getMessage());
        if (holder.retryCount >= BANNER_RETRY_MS.length || POLICY.isAdFreeActive(System.currentTimeMillis())) return;
        long delay = BANNER_RETRY_MS[holder.retryCount++];
        Log.w(TAG, "Scheduling banner retry #" + holder.retryCount + " in " + delay + "ms");
        holder.retryHandler.postDelayed(new Runnable() {
            @Override public void run() {
                if (holder.slot.isAttachedToWindow()) {
                    loadBannerIntoHolder(act, holder);
                }
            }
        }, delay);
    }

    private static void registerLifecycleWatcher(Context appCtx) {
        if (sLifecycleRegistered || !(appCtx instanceof Application)) return;
        sLifecycleRegistered = true;
        ((Application) appCtx).registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle out) { }
            @Override public void onActivityDestroyed(Activity a) { }
            @Override public void onActivityStarted(Activity activity) {
                boolean returning = (sStartedActivities == 0);
                sStartedActivities++;
                if (returning && !POLICY.isAdFreeActive(System.currentTimeMillis())) {
                    if (sSdkReady) {
                        PRELOADER.onForegroundPreload(activity);
                    }
                    refreshFailedBanners();
                    maybeShowAppOpenOnResume(activity);
                }
            }
            @Override public void onActivityStopped(Activity activity) {
                if (sStartedActivities > 0) sStartedActivities--;
                if (sStartedActivities == 0 && !PRESENTER.isShowingFullscreenAd()) {
                    POLICY.onAppBackgrounded(System.currentTimeMillis());
                }
            }
        });
    }

    private static synchronized void registerBannerHolder(BannerSlotHolder holder) {
        ACTIVE_BANNERS.add(new WeakReference<BannerSlotHolder>(holder));
    }

    private static synchronized void syncBannerVisibility() {
        int vis = POLICY.isAdFreeActive(System.currentTimeMillis()) ? View.GONE : View.VISIBLE;
        Iterator<WeakReference<BannerSlotHolder>> it = ACTIVE_BANNERS.iterator();
        while (it.hasNext()) {
            BannerSlotHolder holder = it.next().get();
            if (holder == null) {
                it.remove();
            } else {
                holder.wrapper.setVisibility(vis);
            }
        }
    }

    private static synchronized void refreshFailedBanners() {
        Iterator<WeakReference<BannerSlotHolder>> it = ACTIVE_BANNERS.iterator();
        while (it.hasNext()) {
            BannerSlotHolder holder = it.next().get();
            Activity act = holder != null ? holder.activityRef.get() : null;
            if (holder == null || act == null) {
                it.remove();
            } else if (!holder.adLoaded && holder.slot.isAttachedToWindow() && holder.widthDp > 0) {
                holder.retryCount = 0;
                loadBannerIntoHolder(act, holder);
            }
        }
    }

    private static void detachBannerHolder(BannerSlotHolder holder) {
        holder.retryHandler.removeCallbacksAndMessages(null);
        destroyCurrentBannerAd(holder);
        holder.widthDp = 0;
    }

    private static void destroyCurrentBannerAd(BannerSlotHolder holder) {
        if (holder.adView != null) {
            holder.slot.removeView(holder.adView);
            holder.adView.destroy();
            holder.adView = null;
        }
    }
}
