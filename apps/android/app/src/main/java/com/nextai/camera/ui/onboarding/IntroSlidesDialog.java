package com.nextai.camera.ui.onboarding;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import com.nextai.camera.AdsManager;
import com.nextai.camera.CupertinoUi;
import com.nextai.camera.I18n;
import com.nextai.camera.WatermarkModel;
import com.nextai.camera.ui.common.DialogInsetsHelper;
import com.photo.gps.timenow.R;

/**
 * Modular onboarding Intro (Steps 1 & 2) using real field photographs with live
 * Time Now watermark overlays, fullscreen AdMob interstitials between steps,
 * smooth crossfade transitions, and reversible hardware Back.
 */
public final class IntroSlidesDialog {

    private static final String TAG = "IntroSlidesDialog";

    private final Activity act;
    private final WatermarkModel model;
    private final Runnable onFinished;
    private final IntroSlideSpec.SlideContent[] slides = IntroSlideSpec.introSlides();

    private Dialog dialog;
    private int currentStep;
    private boolean transitioning;
    private TextView stepBadgeTv;
    private TextView headlineTv;
    private TextView subtitleTv;
    private FrameLayout dotsContainer;
    private View slide1View;
    private View slide2View;

    private IntroSlidesDialog(Activity act, WatermarkModel model, int initialStep, Runnable onFinished) {
        this.act = act;
        this.model = model;
        this.currentStep = (initialStep == 1) ? 1 : 0;
        this.onFinished = onFinished;
    }

    public static void show(Activity act, WatermarkModel model, int initialStep, Runnable onFinished) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            Log.w(TAG, "Cannot show intro dialog: invalid activity");
            return;
        }
        new IntroSlidesDialog(act, model, initialStep, onFinished).present();
    }

    private void present() {
        dialog = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(false);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_SOFT);
        root.setPadding(dp(16), dp(8), dp(16), dp(12));

        root.addView(buildTopBar());
        root.addView(buildArtStage(), buildArtStageLp());
        root.addView(buildBottomCard());

        attachHardwareBackHandler();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface unused) {
                cancelAnimations();
            }
        });

        applyCurrentStep(false);
        dialog.setContentView(root);
        DialogInsetsHelper.applySystemBarInsets(act, dialog, root, CupertinoUi.BG_SOFT, true);
        dialog.show();
    }

    private View buildTopBar() {
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        RelativeLayout.LayoutParams brLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        brLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(buildBrandGroup(), brLp);

        RelativeLayout.LayoutParams rtLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rtLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        rtLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(buildTopActions(), rtLp);
        return topBar;
    }

    private View buildBrandGroup() {
        LinearLayout brandRow = new LinearLayout(act);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        brandRow.addView(buildRoundedBrandIcon(), new LinearLayout.LayoutParams(dp(30), dp(30)));

        TextView brandTv = new TextView(act);
        brandTv.setText(CupertinoUi.formatTimeNowBrand(false));
        brandTv.setTextSize(18.5f);
        brandTv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams btLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btLp.setMargins(dp(8), 0, 0, 0);
        brandRow.addView(brandTv, btLp);
        return brandRow;
    }

    private View buildTopActions() {
        LinearLayout rightRow = new LinearLayout(act);
        rightRow.setOrientation(LinearLayout.HORIZONTAL);
        rightRow.setGravity(Gravity.CENTER_VERTICAL);

        stepBadgeTv = new TextView(act);
        stepBadgeTv.setTextSize(12f);
        stepBadgeTv.setTypeface(Typeface.DEFAULT_BOLD);
        stepBadgeTv.setTextColor(CupertinoUi.INK_MUTED);
        stepBadgeTv.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 14f, dp(1), CupertinoUi.BORDER_MUTED));
        stepBadgeTv.setPadding(dp(10), dp(4), dp(10), dp(4));
        rightRow.addView(stepBadgeTv);

        TextView skipBtn = new TextView(act);
        skipBtn.setText(I18n.tr(model, "intro_skip"));
        skipBtn.setTextSize(13f);
        skipBtn.setTypeface(Typeface.DEFAULT_BOLD);
        skipBtn.setTextColor(CupertinoUi.BRAND_INK);
        skipBtn.setBackground(CupertinoUi.rounded(act, CupertinoUi.BG_IOS_GROUP, 14f, 0, 0));
        skipBtn.setPadding(dp(14), dp(4), dp(14), dp(4));
        LinearLayout.LayoutParams skLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        skLp.setMargins(dp(8), 0, 0, 0);
        skipBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                transitionToFinishWithInterstitial("intro_skip_to_language");
            }
        });
        rightRow.addView(skipBtn, skLp);
        return rightRow;
    }

    private View buildRoundedBrandIcon() {
        ImageView iconIv = new ImageView(act);
        iconIv.setImageResource(R.drawable.ic_nextai_launcher);
        iconIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        com.nextai.camera.ui.share.MessagingShareHelper.applyFivePercentCornerClip(iconIv);
        return iconIv;
    }

    private View buildArtStage() {
        FrameLayout stage = new FrameLayout(act);
        slide1View = IntroArtViews.buildHeroWatermarkSlide(act, model);
        slide2View = IntroArtViews.buildIndustryGridSlide(act, I18n.tr(model, "intro_slide2_pill"));
        FrameLayout.LayoutParams fill = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        stage.addView(slide1View, fill);
        stage.addView(slide2View, fill);
        return stage;
    }

    private LinearLayout.LayoutParams buildArtStageLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.setMargins(0, dp(8), 0, dp(10));
        return lp;
    }

    private View buildBottomCard() {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 18f, dp(1), CupertinoUi.BORDER_SUBTLE));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        headlineTv = new TextView(act);
        headlineTv.setTextSize(20f);
        headlineTv.setTypeface(Typeface.DEFAULT_BOLD);
        headlineTv.setTextColor(CupertinoUi.INK_DARK);
        card.addView(headlineTv);

        subtitleTv = new TextView(act);
        subtitleTv.setTextSize(13f);
        subtitleTv.setTextColor(CupertinoUi.INK_MUTED);
        subtitleTv.setLineSpacing(dp(2), 1f);
        subtitleTv.setPadding(0, dp(4), 0, dp(10));
        card.addView(subtitleTv);

        dotsContainer = new FrameLayout(act);
        LinearLayout.LayoutParams dcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dcLp.setMargins(0, 0, 0, dp(10));
        card.addView(dotsContainer, dcLp);

        TextView nextBtn = new TextView(act);
        nextBtn.setText(I18n.tr(model, "intro_continue"));
        nextBtn.setTextSize(16f);
        CupertinoUi.stylePrimaryBtn(act, nextBtn);
        nextBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (transitioning) {
                    return;
                }
                if (currentStep == 0) {
                    transitionToStep2WithInterstitial();
                } else {
                    transitionToFinishWithInterstitial("intro_2_to_language");
                }
            }
        });
        card.addView(nextBtn);
        return card;
    }

    private void applyCurrentStep(boolean animate) {
        IntroSlideSpec.SlideContent spec = slides[currentStep];
        stepBadgeTv.setText(spec.stepBadge);
        headlineTv.setText(I18n.tr(model, spec.titleKey));
        subtitleTv.setText(I18n.tr(model, spec.subtitleKey));
        dotsContainer.removeAllViews();
        dotsContainer.addView(buildStepDotsRow(currentStep, IntroSlideSpec.TOTAL_ONBOARDING_STEPS));

        View incoming = (currentStep == 0) ? slide1View : slide2View;
        View outgoing = (currentStep == 0) ? slide2View : slide1View;
        outgoing.animate().cancel();
        incoming.animate().cancel();

        outgoing.setVisibility(View.GONE);
        incoming.setVisibility(View.VISIBLE);
        if (animate) {
            incoming.setAlpha(0f);
            incoming.setTranslationX(currentStep == 1 ? dp(14) : -dp(14));
            incoming.animate().alpha(1f).translationX(0f).setDuration(190L).start();
        } else {
            incoming.setAlpha(1f);
            incoming.setTranslationX(0f);
        }
    }

    private View buildStepDotsRow(int activeIndex, int totalCount) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < totalCount; i++) {
            View dot = new View(act);
            boolean active = (i == activeIndex);
            dot.setBackground(CupertinoUi.rounded(
                    act, active ? CupertinoUi.BRAND : CupertinoUi.BORDER_MUTED, 3f, 0, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(active ? 22 : 6), dp(6));
            if (i > 0) lp.setMargins(dp(6), 0, 0, 0);
            row.addView(dot, lp);
        }
        return row;
    }

    private void attachHardwareBackHandler() {
        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.getAction() == KeyEvent.ACTION_UP && currentStep == 1) {
                        currentStep = 0;
                        applyCurrentStep(true);
                    }
                    return true;
                }
                return false;
            }
        });
    }

    private void transitionToStep2WithInterstitial() {
        if (transitioning) {
            return;
        }
        transitioning = true;
        AdsManager.showIntroInterstitial(act, "intro_1_to_2", new Runnable() {
            @Override
            public void run() {
                transitioning = false;
                if (dialog == null || !dialog.isShowing() || act.isFinishing() || act.isDestroyed()) {
                    return;
                }
                currentStep = 1;
                applyCurrentStep(true);
            }
        });
    }

    private void transitionToFinishWithInterstitial(String placement) {
        if (transitioning) {
            return;
        }
        transitioning = true;
        AdsManager.showIntroInterstitial(act, placement, new Runnable() {
            @Override
            public void run() {
                transitioning = false;
                finishOnboardingStep();
            }
        });
    }

    private void finishOnboardingStep() {
        try {
            if (dialog != null && dialog.isShowing()) {
                dialog.dismiss();
            }
        } catch (Throwable t) {
            Log.w(TAG, "Intro dismiss warning: " + t.getMessage(), t);
        }
        if (onFinished != null) {
            onFinished.run();
        }
    }

    private void cancelAnimations() {
        if (slide1View != null) slide1View.animate().cancel();
        if (slide2View != null) slide2View.animate().cancel();
    }

    private int dp(float val) {
        return CupertinoUi.dp(act, val);
    }
}
