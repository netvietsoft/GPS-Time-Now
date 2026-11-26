package com.nextai.camera.ui.paywall;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextai.camera.CupertinoUi;
import com.nextai.camera.FirebaseAnalyticsManager;
import com.nextai.camera.I18n;
import com.nextai.camera.WatermarkModel;

/**
 * Retention bottom-sheet ("LIMITED OFFER — 50% OFF TODAY") that routes user taps
 * directly to the real Google Play Billing PaywallDialog (never grants fake offline VIP).
 */
public final class LimitedOfferDialog {

    private static final String TAG = "LimitedOfferDialog";

    private LimitedOfferDialog() {
    }

    public static void show(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            Log.w(TAG, "Cannot show LimitedOfferDialog: invalid activity");
            return;
        }
        FirebaseAnalyticsManager.logScreen("screen_limited_offer");
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = buildSheetContent(act, model, onUpdate, dlg);
        dlg.setContentView(root);
        Window win = dlg.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(CupertinoUi.TRANSPARENT));
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            win.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }

    private static LinearLayout buildSheetContent(final Activity act, final WatermarkModel model,
                                                  final Runnable onUpdate, final Dialog dlg) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(CupertinoUi.topRounded(act, CupertinoUi.BG_WHITE, 18f));
        root.setPadding(dp(act, 20), dp(act, 18), dp(act, 20), dp(act, 24));

        TextView badge = new TextView(act);
        badge.setText(I18n.tr(model, "offer_badge"));
        badge.setTextSize(11.5f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(CupertinoUi.BG_WHITE);
        badge.setBackground(CupertinoUi.rounded(act, CupertinoUi.DANGER, 12f, 0, 0));
        badge.setPadding(dp(act, 12), dp(act, 4), dp(act, 12), dp(act, 4));
        root.addView(badge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView titleTv = new TextView(act);
        titleTv.setText(CupertinoUi.highlightBrandTime(I18n.tr(model, "offer_title"), false));
        titleTv.setTextSize(19f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_DARK);
        titleTv.setPadding(0, dp(act, 10), 0, dp(act, 4));
        root.addView(titleTv);

        TextView subTv = new TextView(act);
        subTv.setText(I18n.tr(model, "offer_desc"));
        subTv.setTextSize(13.5f);
        subTv.setTextColor(CupertinoUi.INK_MUTED);
        subTv.setLineSpacing(dp(act, 3), 1f);
        subTv.setPadding(0, 0, 0, dp(act, 16));
        root.addView(subTv);

        View.OnClickListener openPaywall = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_limited_offer_open_paywall");
                dismissSafely(dlg);
                PaywallDialog.showFromOffer(act, model, onUpdate);
            }
        };

        TextView claimBtn = new TextView(act);
        claimBtn.setText(I18n.tr(model, "offer_claim_btn"));
        claimBtn.setTextSize(15.5f);
        CupertinoUi.stylePrimaryBtn(act, claimBtn);
        claimBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        claimBtn.setOnClickListener(openPaywall);
        root.addView(claimBtn);

        TextView skipTv = new TextView(act);
        skipTv.setText(I18n.tr(model, "offer_maybe_later"));
        skipTv.setTextSize(13.5f);
        skipTv.setTypeface(Typeface.DEFAULT_BOLD);
        skipTv.setTextColor(CupertinoUi.INK_MUTED);
        skipTv.setGravity(Gravity.CENTER);
        skipTv.setPadding(0, dp(act, 12), 0, 0);
        skipTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSafely(dlg);
            }
        });
        root.addView(skipTv);
        return root;
    }

    private static void dismissSafely(Dialog dlg) {
        try {
            if (dlg != null && dlg.isShowing()) {
                dlg.dismiss();
            }
        } catch (Throwable t) {
            Log.w(TAG, "LimitedOfferDialog dismiss warning: " + t.getMessage(), t);
        }
    }

    private static int dp(Activity act, float val) {
        return CupertinoUi.dp(act, val);
    }
}
