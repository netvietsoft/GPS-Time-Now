package com.nextai.camera.ui.common;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextai.camera.AdsManager;
import com.nextai.camera.CupertinoUi;
import com.nextai.camera.I18n;
import com.nextai.camera.WatermarkModel;

import java.lang.ref.WeakReference;

/**
 * Cupertino Light exit confirmation popup styled with Roku-balanced two-button proportions:
 * secondary outlined Exit button (left) and primary Brand-Blue Stay button (right).
 */
public final class ExitConfirmDialog {

    private static final String TAG = "ExitConfirmDialog";
    private static WeakReference<Dialog> sActiveDialogRef;

    private ExitConfirmDialog() {
    }

    public static void show(final Activity act, WatermarkModel model, final Runnable onConfirmExit) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            return;
        }
        Dialog existing = sActiveDialogRef != null ? sActiveDialogRef.get() : null;
        if (existing != null && existing.isShowing()) {
            return;
        }

        final Dialog dlg = buildDialogShell(act);
        final LinearLayout card = buildDialogCard(act, model, dlg, onConfirmExit);

        FrameLayout scrim = new FrameLayout(act);
        scrim.setBackgroundColor(CupertinoUi.AD_LOADING_SCRIM);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSafely(dlg);
            }
        });

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        int outerH = CupertinoUi.dp(act, 28);
        cardLp.setMargins(outerH, 0, outerH, 0);
        scrim.addView(card, cardLp);

        dlg.setContentView(scrim);
        AdsManager.pushAdSuppression();
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface unused) {
                card.animate().cancel();
                AdsManager.popAdSuppression();
                sActiveDialogRef = null;
            }
        });

        sActiveDialogRef = new WeakReference<Dialog>(dlg);
        card.setAlpha(0f);
        card.setScaleX(0.94f);
        card.setScaleY(0.94f);
        try {
            dlg.show();
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180L).start();
        } catch (Throwable t) {
            Log.w(TAG, "Unable to show exit dialog: " + t.getMessage(), t);
            AdsManager.popAdSuppression();
            sActiveDialogRef = null;
        }
    }

    private static Dialog buildDialogShell(Activity act) {
        Dialog dlg = new Dialog(act, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(true);
        dlg.setCanceledOnTouchOutside(true);
        Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(CupertinoUi.TRANSPARENT));
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            win.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN);
        }
        return dlg;
    }

    private static LinearLayout buildDialogCard(Activity act, WatermarkModel model,
                                                final Dialog dlg, final Runnable onConfirmExit) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setClickable(true);
        card.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 22f, CupertinoUi.dp(act, 1), CupertinoUi.BORDER_SUBTLE));
        card.setPadding(CupertinoUi.dp(act, 22), CupertinoUi.dp(act, 24),
                CupertinoUi.dp(act, 22), CupertinoUi.dp(act, 24));
        if (Build.VERSION.SDK_INT >= 21) {
            card.setElevation(CupertinoUi.dp(act, 10));
        }

        View iconBadge = createExitIconBadge(act);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 48), CupertinoUi.dp(act, 48));
        iconLp.setMargins(0, 0, 0, CupertinoUi.dp(act, 14));
        card.addView(iconBadge, iconLp);

        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "exit_title"));
        titleTv.setTextSize(19f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_DARK);
        titleTv.setGravity(Gravity.CENTER);
        card.addView(titleTv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView subTv = new TextView(act);
        subTv.setText(I18n.tr(model, "exit_subtitle"));
        subTv.setTextSize(13.5f);
        subTv.setTextColor(CupertinoUi.INK_MUTED);
        subTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.setMargins(0, CupertinoUi.dp(act, 6), 0, CupertinoUi.dp(act, 22));
        card.addView(subTv, subLp);

        card.addView(buildActionRow(act, model, dlg, onConfirmExit));
        return card;
    }

    private static LinearLayout buildActionRow(Activity act, WatermarkModel model,
                                               final Dialog dlg, final Runnable onConfirmExit) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int gap = CupertinoUi.dp(act, 12);
        int btnH = CupertinoUi.dp(act, 46);

        TextView exitBtn = new TextView(act);
        exitBtn.setText(I18n.tr(model, "exit_confirm"));
        exitBtn.setTextSize(14.5f);
        exitBtn.setTypeface(Typeface.DEFAULT_BOLD);
        exitBtn.setTextColor(CupertinoUi.INK_PRIMARY);
        exitBtn.setGravity(Gravity.CENTER);
        exitBtn.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_SOFT, 12f, CupertinoUi.dp(act, 1), CupertinoUi.BORDER_MUTED));
        exitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSafely(dlg);
                if (onConfirmExit != null) {
                    onConfirmExit.run();
                }
            }
        });
        LinearLayout.LayoutParams exitLp = new LinearLayout.LayoutParams(0, btnH, 1f);
        exitLp.setMargins(0, 0, gap / 2, 0);
        row.addView(exitBtn, exitLp);

        TextView stayBtn = new TextView(act);
        stayBtn.setText(I18n.tr(model, "exit_stay"));
        stayBtn.setTextSize(14.5f);
        stayBtn.setTypeface(Typeface.DEFAULT_BOLD);
        CupertinoUi.stylePrimaryBtn(act, stayBtn);
        stayBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSafely(dlg);
            }
        });
        LinearLayout.LayoutParams stayLp = new LinearLayout.LayoutParams(0, btnH, 1f);
        stayLp.setMargins(gap / 2, 0, 0, 0);
        row.addView(stayBtn, stayLp);
        return row;
    }

    private static View createExitIconBadge(Activity act) {
        return new View(act) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();
            private final Path arrowPath = new Path();

            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float w = getWidth();
                float h = getHeight();
                if (w <= 0f || h <= 0f) return;

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(CupertinoUi.PAYWALL_SEL_BG);
                canvas.drawCircle(w * 0.5f, h * 0.5f, Math.min(w, h) * 0.5f, paint);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setStrokeWidth(Math.max(2f, w * 0.055f));
                paint.setColor(CupertinoUi.BRAND);

                // Door frame on left
                rect.set(w * 0.27f, h * 0.27f, w * 0.56f, h * 0.73f);
                arrowPath.reset();
                arrowPath.moveTo(rect.right, rect.top + h * 0.08f);
                arrowPath.lineTo(rect.right, rect.top);
                arrowPath.lineTo(rect.left, rect.top);
                arrowPath.lineTo(rect.left, rect.bottom);
                arrowPath.lineTo(rect.right, rect.bottom);
                arrowPath.lineTo(rect.right, rect.bottom - h * 0.08f);
                canvas.drawPath(arrowPath, paint);

                // Rightward exit arrow
                float midY = h * 0.5f;
                canvas.drawLine(w * 0.44f, midY, w * 0.75f, midY, paint);
                arrowPath.reset();
                arrowPath.moveTo(w * 0.64f, h * 0.39f);
                arrowPath.lineTo(w * 0.75f, midY);
                arrowPath.lineTo(w * 0.64f, h * 0.61f);
                canvas.drawPath(arrowPath, paint);
            }
        };
    }

    private static void dismissSafely(Dialog dlg) {
        try {
            if (dlg.isShowing()) {
                dlg.dismiss();
            }
        } catch (Throwable t) {
            Log.w(TAG, "Dismiss exit dialog warning: " + t.getMessage(), t);
        }
    }
}
