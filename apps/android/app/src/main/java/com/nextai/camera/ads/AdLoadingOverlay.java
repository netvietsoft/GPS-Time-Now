package com.nextai.camera.ads;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.nextai.camera.CupertinoUi;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Fullscreen non-cancelable "Loading Ad..." transition buffer (0.7s) shown right before
 * displaying a fullscreen ad so stray taps cannot trigger accidental AdMob clicks.
 */
public final class AdLoadingOverlay {

    private static final String TAG = "AdLoadingOverlay";

    private AdLoadingOverlay() {
    }

    public static void showAndRun(final Activity act, long delayMs, final Runnable onReady) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            if (onReady != null) onReady.run();
            return;
        }
        final Handler handler = new Handler(Looper.getMainLooper());
        final Dialog overlay = buildOverlayDialog(act);
        final AtomicBoolean dispatched = new AtomicBoolean(false);
        final Runnable completeTask = new Runnable() {
            @Override
            public void run() {
                if (!dispatched.compareAndSet(false, true)) {
                    return;
                }
                dismissSafely(overlay);
                if (!act.isFinishing() && !act.isDestroyed() && onReady != null) {
                    onReady.run();
                }
            }
        };

        overlay.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                handler.removeCallbacksAndMessages(null);
            }
        });

        try {
            overlay.show();
            handler.postDelayed(completeTask, Math.max(0L, delayMs));
        } catch (Throwable t) {
            Log.w(TAG, "Unable to show loading overlay: " + t.getMessage(), t);
            handler.removeCallbacksAndMessages(null);
            completeTask.run();
        }
    }

    private static Dialog buildOverlayDialog(Activity act) {
        Dialog dlg = new Dialog(act, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(false);
        dlg.setCanceledOnTouchOutside(false);
        dlg.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                return keyCode == KeyEvent.KEYCODE_BACK;
            }
        });

        Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(CupertinoUi.AD_LOADING_SCRIM));
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        }

        FrameLayout scrim = new FrameLayout(act);
        scrim.setClickable(true);
        scrim.setFocusable(true);
        scrim.setBackgroundColor(CupertinoUi.AD_LOADING_SCRIM);

        LinearLayout card = buildCardView(act);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        scrim.addView(card, cardLp);
        dlg.setContentView(scrim);
        return dlg;
    }

    private static LinearLayout buildCardView(Activity act) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setMinimumWidth(CupertinoUi.dp(act, 196));
        card.setPadding(CupertinoUi.dp(act, 24), CupertinoUi.dp(act, 20),
                CupertinoUi.dp(act, 24), CupertinoUi.dp(act, 18));
        card.setBackground(CupertinoUi.rounded(act, CupertinoUi.BG_WHITE, 16f, 0, 0));
        if (Build.VERSION.SDK_INT >= 21) {
            card.setElevation(CupertinoUi.dp(act, 8));
        }

        ProgressBar spinner = new ProgressBar(act);
        spinner.setIndeterminate(true);
        if (Build.VERSION.SDK_INT >= 21) {
            spinner.setIndeterminateTintList(ColorStateList.valueOf(CupertinoUi.BRAND));
        }
        int spinSize = CupertinoUi.dp(act, 30);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(spinSize, spinSize);
        spLp.setMargins(0, 0, 0, CupertinoUi.dp(act, 12));
        card.addView(spinner, spLp);

        TextView titleTv = new TextView(act);
        titleTv.setText("Loading Ad...");
        titleTv.setTextSize(15f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_PRIMARY);
        titleTv.setGravity(Gravity.CENTER);
        card.addView(titleTv);

        TextView subTv = new TextView(act);
        subTv.setText("Please wait a moment");
        subTv.setTextSize(12f);
        subTv.setTextColor(CupertinoUi.INK_MUTED);
        subTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.setMargins(0, CupertinoUi.dp(act, 4), 0, 0);
        card.addView(subTv, subLp);
        return card;
    }

    private static void dismissSafely(Dialog overlay) {
        try {
            if (overlay.isShowing()) {
                overlay.dismiss();
            }
        } catch (Throwable t) {
            Log.w(TAG, "Dismiss loading overlay warning: " + t.getMessage(), t);
        }
    }
}
