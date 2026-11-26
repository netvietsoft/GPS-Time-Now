package com.nextai.camera.ui.onboarding;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextai.camera.CupertinoUi;
import com.nextai.camera.WatermarkModel;
import com.photo.gps.timenow.R;

/**
 * Builds photorealistic field-demo onboarding cards overlaid with authentic
 * Time Now watermark templates from IntroAuthenticStamps.
 */
final class IntroArtViews {

    private IntroArtViews() {
    }

    static View buildHeroWatermarkSlide(Activity act, WatermarkModel model) {
        Typeface bebas = IntroHeroStampBuilder.loadBebasFont(act);
        FrameLayout outerFrame = new FrameLayout(act);
        outerFrame.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 22f, CupertinoUi.dp(act, 1), CupertinoUi.BORDER_SUBTLE));
        int framePad = CupertinoUi.dp(act, 7);
        outerFrame.setPadding(framePad, framePad, framePad, framePad);
        if (Build.VERSION.SDK_INT >= 21) {
            outerFrame.setElevation(CupertinoUi.dp(act, 4));
        }

        FrameLayout photoCard = createRoundedClippedBox(act, 16f);
        addPhotoAndScrim(act, photoCard, R.drawable.intro_demo_site);
        photoCard.addView(buildHeroTopBadges(act), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        String photoCode = (model != null && model.currentPhotoCode != null && !model.currentPhotoCode.isEmpty())
                ? model.currentPhotoCode : "TN9K2M7P4Q";
        FrameLayout.LayoutParams codeLp = new FrameLayout.LayoutParams(
                CupertinoUi.dp(act, 16), CupertinoUi.dp(act, 148),
                Gravity.END | Gravity.CENTER_VERTICAL);
        codeLp.setMargins(0, 0, CupertinoUi.dp(act, 3), CupertinoUi.dp(act, 18));
        photoCard.addView(createVerticalPhotoCodeView(act, "Photo Code: " + photoCode), codeLp);

        photoCard.addView(IntroHeroStampBuilder.buildHeroTemplate34(act, model, bebas),
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        outerFrame.addView(photoCard, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return outerFrame;
    }

    static View buildIndustryGridSlide(Activity act, String featurePillText) {
        Typeface bebas = IntroHeroStampBuilder.loadBebasFont(act);
        LinearLayout container = new LinearLayout(act);
        container.setOrientation(LinearLayout.VERTICAL);

        IntroSlideSpec.IndustryCardSpec[] cards = IntroSlideSpec.industryCards();
        int gap = CupertinoUi.dp(act, 10);
        container.addView(buildIndustryRow(act, cards[0], cards[1], bebas, gap, true));
        container.addView(buildIndustryRow(act, cards[2], cards[3], bebas, gap, false));
        container.addView(buildVideoAudioFeaturePill(act, featurePillText));
        return container;
    }

    private static View buildIndustryRow(Activity act, IntroSlideSpec.IndustryCardSpec left,
                                         IntroSlideSpec.IndustryCardSpec right, Typeface bebas,
                                         int gap, boolean bottomGap) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        if (bottomGap) {
            rowLp.setMargins(0, 0, 0, gap);
        }
        row.setLayoutParams(rowLp);

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        leftLp.setMargins(0, 0, gap, 0);
        row.addView(buildIndustryCard(act, left, bebas), leftLp);
        row.addView(buildIndustryCard(act, right, bebas), new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        return row;
    }

    private static View buildHeroTopBadges(Activity act) {
        LinearLayout topRow = new LinearLayout(act);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        int pad = CupertinoUi.dp(act, 12);
        topRow.setPadding(pad, pad, pad, 0);

        LinearLayout pill = new LinearLayout(act);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(CupertinoUi.rounded(act, CupertinoUi.INTRO_GLASS_DARK, 14f, 0, 0));
        pill.setPadding(CupertinoUi.dp(act, 10), CupertinoUi.dp(act, 5),
                CupertinoUi.dp(act, 10), CupertinoUi.dp(act, 5));

        ImageView shieldIv = new ImageView(act);
        shieldIv.setImageResource(R.drawable.watermark_shield);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 12), CupertinoUi.dp(act, 12));
        sLp.setMargins(0, 0, CupertinoUi.dp(act, 5), 0);
        pill.addView(shieldIv, sLp);
        pill.addView(createBadgeLabel(act, "100% True Time • GPS", 11f));
        topRow.addView(pill);

        topRow.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));

        TextView chipTv = createBadgeLabel(act, "Map + QR + Code", 10.5f);
        chipTv.setBackground(CupertinoUi.rounded(act, CupertinoUi.INTRO_CHIP_GLASS, 14f, 0, 0));
        chipTv.setPadding(CupertinoUi.dp(act, 10), CupertinoUi.dp(act, 5),
                CupertinoUi.dp(act, 10), CupertinoUi.dp(act, 5));
        topRow.addView(chipTv);
        return topRow;
    }

    private static View buildIndustryCard(Activity act, IntroSlideSpec.IndustryCardSpec spec, Typeface bebas) {
        FrameLayout card = createRoundedClippedBox(act, 16f);
        if (Build.VERSION.SDK_INT >= 21) {
            card.setElevation(CupertinoUi.dp(act, 3));
        }
        addPhotoAndScrim(act, card, resolveCardDrawable(spec.drawableKey));

        TextView pill = createBadgeLabel(act, spec.badgeText, 9f);
        pill.setBackground(CupertinoUi.rounded(act, resolveBadgeColor(spec.badgeToneKey), 10f, 0, 0));
        pill.setPadding(CupertinoUi.dp(act, 7), CupertinoUi.dp(act, 3f),
                CupertinoUi.dp(act, 7), CupertinoUi.dp(act, 3f));
        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        pillLp.setMargins(CupertinoUi.dp(act, 8), CupertinoUi.dp(act, 8), 0, 0);
        card.addView(pill, pillLp);

        card.addView(IntroIndustryStampBuilder.buildIndustryStamp(act, spec, bebas),
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        return card;
    }

    private static View buildVideoAudioFeaturePill(Activity act, String pillText) {
        LinearLayout strip = new LinearLayout(act);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER);
        strip.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 14f, CupertinoUi.dp(act, 1), CupertinoUi.BORDER_SUBTLE));
        strip.setPadding(CupertinoUi.dp(act, 12), CupertinoUi.dp(act, 10),
                CupertinoUi.dp(act, 12), CupertinoUi.dp(act, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, CupertinoUi.dp(act, 10), 0, 0);
        strip.setLayoutParams(lp);

        View recDot = new View(act);
        recDot.setBackground(CupertinoUi.rounded(act, CupertinoUi.DANGER, 4f, 0, 0));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 8), CupertinoUi.dp(act, 8));
        dotLp.setMargins(0, 0, CupertinoUi.dp(act, 8), 0);
        strip.addView(recDot, dotLp);

        TextView lbl = new TextView(act);
        lbl.setText(pillText);
        lbl.setTextSize(12f);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setTextColor(CupertinoUi.INK_PRIMARY);
        lbl.setSingleLine(true);
        strip.addView(lbl);
        return strip;
    }

    private static View createVerticalPhotoCodeView(final Activity act, final String codeText) {
        return new View(act) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            {
                paint.setColor(CupertinoUi.STAMP_PHOTO_CODE);
                paint.setTextSize(CupertinoUi.dp(act, 9f));
                paint.setTypeface(Typeface.MONOSPACE);
                paint.setFakeBoldText(true);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setShadowLayer(3f, 0f, 1f, CupertinoUi.STAMP_SHADOW);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                c.save();
                c.translate(getWidth() * 0.72f, getHeight() * 0.5f);
                c.rotate(-90f);
                c.drawText(codeText, 0f, 0f, paint);
                c.restore();
            }
        };
    }

    private static void addPhotoAndScrim(Activity act, FrameLayout host, int drawableResId) {
        ImageView photoIv = new ImageView(act);
        photoIv.setImageResource(drawableResId);
        photoIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        FrameLayout.LayoutParams fill = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        host.addView(photoIv, fill);

        View scrim = new View(act);
        scrim.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {
                    CupertinoUi.INTRO_SCRIM_TOP,
                    CupertinoUi.INTRO_SCRIM_TOP,
                    CupertinoUi.INTRO_SCRIM_BOTTOM
                }));
        host.addView(scrim, fill);
    }

    private static TextView createBadgeLabel(Activity act, String text, float sp) {
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(CupertinoUi.BG_WHITE);
        tv.setSingleLine(true);
        return tv;
    }

    private static FrameLayout createRoundedClippedBox(final Activity act, final float radiusDp) {
        FrameLayout box = new FrameLayout(act);
        if (Build.VERSION.SDK_INT >= 21) {
            box.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), CupertinoUi.dp(act, radiusDp));
                }
            });
            box.setClipToOutline(true);
        }
        return box;
    }

    private static int resolveCardDrawable(String key) {
        if ("intro_demo_checkin".equals(key)) return R.drawable.intro_demo_checkin;
        if ("intro_demo_delivery".equals(key)) return R.drawable.intro_demo_delivery;
        if ("intro_demo_patrol".equals(key)) return R.drawable.intro_demo_patrol;
        return R.drawable.intro_demo_site;
    }

    private static int resolveBadgeColor(String toneKey) {
        if ("green".equals(toneKey)) return CupertinoUi.GREEN_DARK;
        if ("amber".equals(toneKey)) return CupertinoUi.AMBER;
        if ("cyan".equals(toneKey)) return CupertinoUi.INTRO_CARD_BADGE_CYAN;
        return CupertinoUi.BRAND;
    }
}
