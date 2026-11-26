package com.nextai.camera.ui.ads;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.nextai.camera.AdsManager;
import com.nextai.camera.CupertinoUi;
import com.nextai.camera.FirebaseAnalyticsManager;
import com.nextai.camera.I18n;
import com.nextai.camera.WatermarkModel;
import com.nextai.camera.ads.NativeAdCardHost;
import com.nextai.camera.ui.common.DialogInsetsHelper;
import com.photo.gps.timenow.R;

/**
 * Modular Time Now Ads Policy screen:
 * Top-anchored Policy card -> Native Ad card -> Remove Ads CTA -> clear separator -> Collapsible Banner.
 */
public final class AdsPolicyDialog {

    private static final String TAG = "AdsPolicyDialog";

    private final Activity act;
    private final WatermarkModel model;
    private final Runnable onContinueToPaywall;
    private final Runnable onSkip;
    private Dialog dialog;
    private NativeAdCardHost nativeAdHost;

    private AdsPolicyDialog(Activity act, WatermarkModel model,
                            Runnable onContinueToPaywall, Runnable onSkip) {
        this.act = act;
        this.model = model;
        this.onContinueToPaywall = onContinueToPaywall;
        this.onSkip = onSkip;
    }

    public static void show(Activity act, WatermarkModel model,
                            Runnable onContinueToPaywall, Runnable onSkip) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            Log.w(TAG, "Cannot show AdsPolicyDialog: invalid activity");
            return;
        }
        new AdsPolicyDialog(act, model, onContinueToPaywall, onSkip).present();
    }

    private void present() {
        FirebaseAnalyticsManager.logScreen("screen_pre_paywall_notice");
        dialog = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_PILL);

        root.addView(buildTopNavBar());
        View hairline = new View(act);
        hairline.setBackgroundColor(CupertinoUi.BORDER_HAIRLINE);
        root.addView(hairline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        root.addView(buildScrollableContent(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(buildPinnedBottomCtaAndBannerDock());

        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface unused) {
                if (nativeAdHost != null) {
                    nativeAdHost.destroy();
                    nativeAdHost = null;
                }
            }
        });

        dialog.setContentView(root);
        DialogInsetsHelper.applySystemBarInsets(act, dialog, root, CupertinoUi.BG_WHITE, true);
        dialog.show();
        if (nativeAdHost != null) {
            nativeAdHost.load();
        }
    }

    private View buildTopNavBar() {
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setBackgroundColor(CupertinoUi.BG_WHITE);
        topBar.setPadding(dp(14), 0, dp(12), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        LinearLayout brandRow = new LinearLayout(act);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        brandRow.addView(buildRoundedIcon(), new LinearLayout.LayoutParams(dp(26), dp(26)));

        TextView brandTv = new TextView(act);
        brandTv.setText(CupertinoUi.highlightBrandTime(I18n.tr(model, "ads_policy_title"), false));
        brandTv.setTextSize(16.5f);
        brandTv.setTypeface(Typeface.DEFAULT_BOLD);
        brandTv.setTextColor(CupertinoUi.INK_PRIMARY);
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btLp.setMargins(dp(8), 0, 0, 0);
        brandRow.addView(brandTv, btLp);

        RelativeLayout.LayoutParams brLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        brLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(brandRow, brLp);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        closeIv.setPadding(dp(8), dp(8), dp(8), dp(8));
        RelativeLayout.LayoutParams clLp = new RelativeLayout.LayoutParams(dp(40), dp(40));
        clLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        clLp.addRule(RelativeLayout.CENTER_VERTICAL);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSafely();
                if (onSkip != null) onSkip.run();
            }
        });
        topBar.addView(closeIv, clLp);
        return topBar;
    }

    private View buildScrollableContent() {
        ScrollView scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout contentCol = new LinearLayout(act);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setGravity(Gravity.TOP);
        contentCol.setPadding(dp(14), dp(8), dp(14), dp(10));

        contentCol.addView(buildPolicyCard());

        nativeAdHost = new NativeAdCardHost(act);
        LinearLayout.LayoutParams adLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        adLp.setMargins(0, dp(8), 0, 0);
        contentCol.addView(nativeAdHost.getView(), adLp);

        scroll.addView(contentCol);
        return scroll;
    }

    private View buildRemoveAdsButton() {
        TextView removeBtn = new TextView(act);
        removeBtn.setText(I18n.tr(model, "ads_remove_btn"));
        removeBtn.setTextSize(15f);
        CupertinoUi.stylePrimaryBtn(act, removeBtn);
        removeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSafely();
                if (onContinueToPaywall != null) onContinueToPaywall.run();
            }
        });
        return removeBtn;
    }

    private View buildPinnedBottomCtaAndBannerDock() {
        LinearLayout dock = new LinearLayout(act);
        dock.setOrientation(LinearLayout.VERTICAL);
        dock.setBackgroundColor(CupertinoUi.BG_PILL);
        dock.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Pinned Remove Ads button directly below the Native Ad viewport so it is never clipped
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        btnLp.setMargins(dp(14), dp(8), dp(14), 0);
        dock.addView(buildRemoveAdsButton(), btnLp);

        if (AdsManager.isAdFreeActive()) {
            View bottomPad = new View(act);
            dock.addView(bottomPad, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));
            return dock;
        }

        // Guaranteed non-clickable spacing buffer separating the Remove Ads CTA from the collapsible banner
        View safetyGap = new View(act);
        safetyGap.setBackgroundColor(CupertinoUi.BG_PILL);
        dock.addView(safetyGap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));

        dock.addView(AdsManager.createCollapsibleBannerAdView(act));
        return dock;
    }

    private View buildPolicyCard() {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, card);
        card.setPadding(dp(14), dp(11), dp(14), dp(11));
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView aboutPill = new TextView(act);
        aboutPill.setText(I18n.tr(model, "ads_about_pill"));
        aboutPill.setTextSize(11f);
        aboutPill.setTypeface(Typeface.DEFAULT_BOLD);
        aboutPill.setTextColor(CupertinoUi.BRAND_INK);
        aboutPill.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 14f, dp(1), CupertinoUi.BRAND_INK));
        aboutPill.setPadding(dp(10), dp(3f), dp(10), dp(3f));
        card.addView(aboutPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        card.addView(buildInnerAdToggleBox());

        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "ads_one_per_day_title"));
        titleTv.setTextSize(17.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_PRIMARY);
        card.addView(titleTv);

        TextView descTv = new TextView(act);
        descTv.setText(CupertinoUi.highlightBrandTime(
                I18n.tr(model, "ads_one_per_day_desc"), false));
        descTv.setTextSize(12.5f);
        descTv.setTextColor(CupertinoUi.INK_MUTED);
        descTv.setLineSpacing(dp(2f), 1f);
        descTv.setPadding(0, dp(3), 0, dp(1));
        card.addView(descTv);
        return card;
    }

    private View buildInnerAdToggleBox() {
        LinearLayout greyBox = new LinearLayout(act);
        greyBox.setOrientation(LinearLayout.VERTICAL);
        greyBox.setBackground(CupertinoUi.rounded(act, CupertinoUi.BG_TINTED, 12f, 0, 0));
        greyBox.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams gbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gbLp.setMargins(0, dp(8), 0, dp(9));
        greyBox.setLayoutParams(gbLp);

        LinearLayout inner = new LinearLayout(act);
        inner.setOrientation(LinearLayout.HORIZONTAL);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        inner.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 10f, dp(1), CupertinoUi.BORDER_ROAD));
        inner.setPadding(dp(12), dp(8), dp(12), dp(8));

        LinearLayout leftCol = new LinearLayout(act);
        leftCol.setOrientation(LinearLayout.VERTICAL);

        TextView adBadge = new TextView(act);
        adBadge.setText("AD");
        adBadge.setTextSize(10f);
        adBadge.setTypeface(Typeface.DEFAULT_BOLD);
        adBadge.setTextColor(CupertinoUi.INK_PRIMARY);
        adBadge.setBackground(CupertinoUi.rounded(act, CupertinoUi.AMBER, 4f, 0, 0));
        adBadge.setPadding(dp(6), dp(1.5f), dp(6), dp(1.5f));
        leftCol.addView(adBadge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView perDayTv = new TextView(act);
        perDayTv.setText(I18n.tr(model, "ads_per_day_badge"));
        perDayTv.setTextSize(16.5f);
        perDayTv.setTypeface(Typeface.DEFAULT_BOLD);
        perDayTv.setTextColor(CupertinoUi.INK_PRIMARY);
        perDayTv.setPadding(0, dp(3), 0, 0);
        leftCol.addView(perDayTv);
        inner.addView(leftCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean adFree = (model != null && model.isVipPlus);
        inner.addView(buildCupertinoToggle(!adFree));
        inner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissSafely();
                if (onContinueToPaywall != null) onContinueToPaywall.run();
            }
        });
        greyBox.addView(inner);
        return greyBox;
    }

    private View buildCupertinoToggle(boolean checked) {
        FrameLayout track = new FrameLayout(act);
        track.setBackground(CupertinoUi.rounded(
                act, checked ? CupertinoUi.APPLE_GREEN : CupertinoUi.BORDER_MUTED, 15f, 0, 0));
        track.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(28)));

        View thumb = new View(act);
        thumb.setBackground(CupertinoUi.rounded(act, CupertinoUi.BG_WHITE, 12f, 0, 0));
        FrameLayout.LayoutParams tLp = new FrameLayout.LayoutParams(
                dp(24), dp(24), Gravity.CENTER_VERTICAL | (checked ? Gravity.END : Gravity.START));
        tLp.setMargins(dp(2), 0, dp(2), 0);
        track.addView(thumb, tLp);
        return track;
    }

    private View buildRoundedIcon() {
        ImageView iconIv = new ImageView(act);
        iconIv.setImageResource(R.drawable.ic_nextai_launcher);
        iconIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (Build.VERSION.SDK_INT >= 21) {
            iconIv.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(7));
                }
            });
            iconIv.setClipToOutline(true);
        }
        return iconIv;
    }

    private void dismissSafely() {
        try {
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }
        } catch (Throwable t) {
            Log.w(TAG, "AdsPolicyDialog dismiss warning: " + t.getMessage(), t);
        }
    }

    private int dp(float val) {
        return CupertinoUi.dp(act, val);
    }
}
