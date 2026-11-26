package com.nextai.camera.ui.onboarding;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;

import com.nextai.camera.AdsManager;
import com.nextai.camera.CupertinoUi;
import com.nextai.camera.OriginalDialogs;
import com.nextai.camera.WatermarkModel;
import com.nextai.camera.ads.AdFrequencyPolicy;
import com.nextai.camera.ui.common.DialogInsetsHelper;
import com.nextai.camera.ui.share.MessagingShareHelper;
import com.photo.gps.timenow.R;

/**
 * Branded Cupertino Light Splash / Flash screen that actively warms up AdMob
 * App Open and Interstitial ads within a bounded preload window before proceeding.
 */
public final class SplashAdPreloadDialog {

    private static final String TAG = "SplashAdPreloadDialog";
    private static final long PROGRESS_TICK_MS = 120L;
    private static final long COMPLETE_FLASH_DELAY_MS = 140L;

    private final Activity act;
    private final boolean requireInterstitial;
    private final Runnable onFinished;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long startedAtMs = SystemClock.elapsedRealtime();

    private Dialog dialog;
    private SplashCanvasView canvasView;
    private Bitmap splashLogoBmp;
    private Runnable preloadListener;
    private boolean finished;
    private boolean waitingForAds;
    private int progressPct = 18;

    private SplashAdPreloadDialog(Activity act, boolean requireInterstitial, Runnable onFinished) {
        this.act = act;
        this.requireInterstitial = requireInterstitial;
        this.onFinished = onFinished;
    }

    public static void show(Activity act, WatermarkModel model, boolean requireInterstitial,
                            Runnable onFinished) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            if (onFinished != null) onFinished.run();
            return;
        }
        new SplashAdPreloadDialog(act, requireInterstitial, onFinished).present();
    }

    private void present() {
        waitingForAds = !AdsManager.isAdFreeActive() && OriginalDialogs.isNetworkAvailable(act);
        if (waitingForAds) {
            AdsManager.preloadForSplash(act);
        }

        dialog = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);
        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                return keyCode == KeyEvent.KEYCODE_BACK;
            }
        });

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inScaled = false;
        Bitmap rawLogo = BitmapFactory.decodeResource(act.getResources(), R.drawable.ic_nextai_launcher, opts);
        splashLogoBmp = MessagingShareHelper.createFivePercentRoundedBitmap(rawLogo);
        if (rawLogo != null && rawLogo != splashLogoBmp && !rawLogo.isRecycled()) {
            rawLogo.recycle();
        }

        canvasView = new SplashCanvasView(act);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface unused) {
                cleanupResources();
            }
        });

        dialog.setContentView(canvasView);
        DialogInsetsHelper.applySystemBarInsets(act, dialog, canvasView, CupertinoUi.BG_SPLASH_TOP, true);
        dialog.show();

        startPreloadGate();
    }

    private void startPreloadGate() {
        preloadListener = new Runnable() {
            @Override
            public void run() {
                evaluateCompletion(false);
            }
        };
        if (waitingForAds) {
            AdsManager.addPreloadListener(preloadListener);
        }
        handler.postDelayed(progressTicker, PROGRESS_TICK_MS);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                evaluateCompletion(false);
            }
        }, AdFrequencyPolicy.SPLASH_MIN_HOLD_MS);

        long maxWait = waitingForAds
                ? AdFrequencyPolicy.SPLASH_AD_PRELOAD_TIMEOUT_MS
                : AdFrequencyPolicy.SPLASH_MIN_HOLD_MS + 150L;
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                evaluateCompletion(true);
            }
        }, maxWait);
    }

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            if (finished) return;
            long elapsed = SystemClock.elapsedRealtime() - startedAtMs;
            long budget = waitingForAds
                    ? AdFrequencyPolicy.SPLASH_AD_PRELOAD_TIMEOUT_MS
                    : AdFrequencyPolicy.SPLASH_MIN_HOLD_MS;
            int target = Math.min(92, 18 + (int) ((elapsed * 74L) / Math.max(1L, budget)));
            if (target > progressPct) {
                progressPct = target;
                if (canvasView != null) canvasView.invalidate();
            }
            if (!evaluateCompletion(false)) {
                handler.postDelayed(this, PROGRESS_TICK_MS);
            }
        }
    };

    private boolean evaluateCompletion(boolean forceTimeout) {
        if (finished) return true;
        long elapsed = SystemClock.elapsedRealtime() - startedAtMs;
        if (!forceTimeout && elapsed < AdFrequencyPolicy.SPLASH_MIN_HOLD_MS) {
            return false;
        }
        boolean ready = !waitingForAds || forceTimeout || AdsManager.isSplashAdReady(requireInterstitial);
        if (!ready) {
            return false;
        }
        finished = true;
        progressPct = 100;
        if (canvasView != null) canvasView.invalidate();
        Log.i(TAG, "Splash preload finished | elapsed=" + elapsed + "ms | appOpenReady="
                + AdsManager.hasFreshAppOpen() + " | interReady=" + AdsManager.hasFreshInterstitial());
        handler.removeCallbacksAndMessages(null);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                dismissAndContinue();
            }
        }, COMPLETE_FLASH_DELAY_MS);
        return true;
    }

    private void dismissAndContinue() {
        try {
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }
        } catch (Throwable t) {
            Log.w(TAG, "Splash dialog dismiss warning: " + t.getMessage(), t);
        }
        cleanupResources();
        if (!act.isFinishing() && !act.isDestroyed() && onFinished != null) {
            onFinished.run();
        }
    }

    private void cleanupResources() {
        handler.removeCallbacksAndMessages(null);
        if (preloadListener != null) {
            AdsManager.removePreloadListener(preloadListener);
            preloadListener = null;
        }
        Bitmap bmp = splashLogoBmp;
        splashLogoBmp = null;
        if (bmp != null && !bmp.isRecycled()) {
            bmp.recycle();
        }
    }

    private int dp(int v) {
        return CupertinoUi.dp(act, v);
    }

    private float dpf(float v) {
        return v * act.getResources().getDisplayMetrics().density;
    }

    private final class SplashCanvasView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF rf = new RectF();
        private final android.graphics.Path logoClipPath = new android.graphics.Path();
        private LinearGradient cachedBgGrad;
        private int cachedBgHeight = -1;

        SplashCanvasView(Activity context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth();
            int ht = getHeight();
            if (w <= 0 || ht <= 0) return;

            if (cachedBgGrad == null || cachedBgHeight != ht) {
                cachedBgHeight = ht;
                cachedBgGrad = new LinearGradient(0, 0, 0, ht,
                        new int[]{CupertinoUi.BG_SPLASH_TOP, CupertinoUi.BG_SOFT, CupertinoUi.BG_WHITE},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            }
            p.setStyle(Paint.Style.FILL);
            p.setShader(cachedBgGrad);
            c.drawRect(0, 0, w, ht, p);
            p.setShader(null);

            float cx = w * 0.50f;
            float cy = ht * 0.35f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dpf(1f));
            p.setColor(CupertinoUi.PAYWALL_CHECK_TINT_BG);
            c.drawCircle(cx, cy, dp(108), p);
            c.drawCircle(cx, cy, dp(78), p);

            float logoHalf = drawNativeLogo(c, cx, cy);
            float pillY = drawTitleAndBadge(c, cx, cy, logoHalf);
            drawProgressBar(c, w, ht, cx, pillY);
        }

        private float drawNativeLogo(Canvas c, float cx, float cy) {
            float logoHalf = dp(50);
            float cornerR = (logoHalf * 2f) * MessagingShareHelper.APP_ICON_CORNER_RATIO;
            Bitmap bmp = splashLogoBmp;
            if (bmp != null && !bmp.isRecycled()) {
                rf.set(cx - logoHalf, cy - logoHalf, cx + logoHalf, cy + logoHalf);
                logoClipPath.reset();
                logoClipPath.addRoundRect(rf, cornerR, cornerR, android.graphics.Path.Direction.CW);
                c.save();
                c.clipPath(logoClipPath);
                p.setStyle(Paint.Style.FILL);
                p.setAlpha(255);
                c.drawBitmap(bmp, null, rf, p);
                c.restore();
            } else {
                rf.set(cx - logoHalf, cy - logoHalf, cx + logoHalf, cy + logoHalf);
                p.setStyle(Paint.Style.FILL);
                p.setColor(CupertinoUi.PAYWALL_TITLE_BLUE);
                c.drawRoundRect(rf, cornerR, cornerR, p);
            }
            return logoHalf;
        }

        private float drawTitleAndBadge(Canvas c, float cx, float cy, float logoHalf) {
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(dpf(29f));
            p.setTextAlign(Paint.Align.LEFT);
            float timeW = p.measureText("Time");
            float nowW = p.measureText(" Now");
            float titleStartX = cx - (timeW + nowW) * 0.5f;
            float titleY = cy + logoHalf + dp(36);
            p.setColor(CupertinoUi.BRAND);
            c.drawText("Time", titleStartX, titleY, p);
            p.setColor(CupertinoUi.INK_DARK);
            c.drawText(" Now", titleStartX + timeW, titleY, p);
            p.setTextAlign(Paint.Align.CENTER);

            p.setColor(CupertinoUi.BRAND_INK);
            p.setTextSize(dpf(16f));
            c.drawText("Timestamp & GPS Camera", cx, titleY + dp(26), p);

            float pillW = dp(250);
            float pillY = titleY + dp(44);
            rf.set(cx - pillW * 0.5f, pillY, cx + pillW * 0.5f, pillY + dp(30));
            p.setColor(CupertinoUi.BG_WHITE);
            c.drawRoundRect(rf, dp(15), dp(15), p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dpf(1f));
            p.setColor(CupertinoUi.STATUS_GREEN);
            c.drawRoundRect(rf, dp(15), dp(15), p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(CupertinoUi.INK_DARK);
            p.setTextSize(dpf(12.5f));
            c.drawText("✓ 100% True Time & GPS Location", cx, pillY + dpf(19.5f), p);
            return pillY;
        }

        private void drawProgressBar(Canvas c, int w, int ht, float cx, float pillY) {
            float barW = w * 0.64f;
            float barH = dpf(7f);
            float barX = (w - barW) * 0.5f;
            float barY = Math.max(pillY + dp(68), ht - getPaddingBottom() - dp(68));
            rf.set(barX, barY, barX + barW, barY + barH);
            p.setColor(CupertinoUi.BORDER_SUBTLE);
            c.drawRoundRect(rf, dp(4), dp(4), p);

            float fillW = barW * Math.min(1f, progressPct / 100f);
            rf.set(barX, barY, barX + fillW, barY + barH);
            p.setColor(CupertinoUi.BRAND);
            c.drawRoundRect(rf, dp(4), dp(4), p);

            p.setColor(CupertinoUi.INK_MUTED);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(dpf(13.5f));
            String statusText = waitingForAds
                    ? "Loading camera & preparing ads..."
                    : "Loading camera & live GPS...";
            c.drawText(statusText, cx, barY - dp(12), p);
        }
    }
}
