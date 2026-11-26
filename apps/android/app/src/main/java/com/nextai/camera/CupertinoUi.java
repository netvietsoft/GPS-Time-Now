package com.nextai.camera;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Shared Apple Cupertino Light design tokens, components, country flag loader,
 * and diagonal light-sheen selectable plan cards synchronized from PROTOTYPE2.
 */
public final class CupertinoUi {

    // Brand & Accent Tokens
    public static final int BRAND = 0xFF0066DC;
    public static final int BRAND_HOVER = 0xFF0052B4;
    public static final int BRAND_INK = 0xFF0058C9;

    // Status & Functional Accents
    public static final int APPLE_GREEN = 0xFF34C759;
    public static final int GREEN_DARK = 0xFF047857;
    public static final int GREEN_DEEP = 0xFF15803D;
    public static final int STATUS_GREEN = 0xFF10B981;
    public static final int GOLD = 0xFFFFC400;
    public static final int AMBER = 0xFFF59E0B;
    public static final int RED = 0xFFFF3B30;
    public static final int DANGER = 0xFFDC2626;
    public static final int PURPLE_TAG = 0xFF5B4CF5;
    public static final int VIP_GRAD_START = 0xFF4F46E5;
    public static final int VIP_GRAD_END = 0xFF6D28D9;

    // Selected Plan Warm Gradient
    public static final int WARM_SEL_START = 0xFFFFFBEB;
    public static final int WARM_SEL_END = 0xFFFEF3C7;

    // Uniform Settings Icon Dark Gray & Paywall Accents
    public static final int ICON_DARK_GRAY = 0xFF374151;
    public static final int PAYWALL_SEL_BG = 0xFFEDF4FC;
    public static final int PAYWALL_TITLE_BLUE = 0xFF0A2E66;
    public static final int PAYWALL_DESC_BLUE = 0xFF1E40AF;
    public static final int PAYWALL_TERMS_BG = 0xFFEBECEF;
    public static final int PAYWALL_CHECK_TINT_BG = 0x1F0066DC;
    public static final int PAYWALL_SELECTED_DESC = 0xFFE0EEFF;
    public static final int PAYWALL_SELECTED_SUBPRICE = 0xFFDBEAFE;
    public static final int TRANSPARENT = 0x00000000;
    public static final int ROKU_GOLD = 0xFFFBBF24;
    public static final int ROKU_GOLD_DARK = 0xFFD97706;
    public static final int ROKU_GOLD_TEXT_DARK = 0xFF150826;
    public static final int ROKU_GOLD_SEL_BG = 0xFFFEF3C7;
    public static final int ROKU_GOLD_TITLE = 0xFF78350F;
    public static final int ROKU_GOLD_DESC = 0xFF92400E;
    public static final int ROKU_GOLD_PRICE = 0xFFB45309;
    public static final int ROKU_GOLD_BADGE_BG = 0xFFFDE68A;

    // Neutral Surfaces
    public static final int BG_WHITE = 0xFFFFFFFF;
    public static final int BG_BODY = 0xFFF5F5F7;
    public static final int BG_IOS_GROUP = 0xFFF2F2F7;
    public static final int BG_TINTED = 0xFFF6F7F9;
    public static final int BG_SOFT = 0xFFF8FAFC;
    public static final int BG_COOL = 0xFFF1F5F9;
    public static final int BG_PILL = 0xFFF3F4F6;
    public static final int BG_SLATE = 0xFFF2F4F8;
    public static final int BG_SPLASH_TOP = 0xFFEDF4FC;
    public static final int BG_DARK_CHIP = 0xFF18181B;
    public static final int AD_LOADING_SCRIM = 0x8C0F172A;
    public static final int INTRO_SCRIM_TOP = 0x000B1220;
    public static final int INTRO_SCRIM_BOTTOM = 0xD60B1220;
    public static final int INTRO_GLASS_DARK = 0xAD0F172A;
    public static final int INTRO_CHIP_GLASS = 0x8C0F172A;
    public static final int INTRO_CARD_BADGE_CYAN = 0xFF0284C7;

    // Authentic Time Now Watermark Template Tokens
    public static final int STAMP_YELLOW = 0xFFFFC233;
    public static final int STAMP_BRAND_BLUE = 0xFF2997FF;
    public static final int STAMP_SHADOW = 0xCC000000;
    public static final int STAMP_VERIFIED_TEXT = 0xB3FFFFFF;
    public static final int STAMP_PHOTO_CODE = 0xCCFFFFFF;
    public static final int STAMP_CLOCKIN_BLUE = 0xFF0070F4;
    public static final int STAMP_NAVY_TEXT = 0xFF0A2246;
    public static final int STAMP_ESPRESSO_BG = 0xFF391A13;
    public static final int STAMP_COMPLETED_GREEN = 0xFF57BE6A;
    public static final int STAMP_PATROL_HEADER = 0xE628356E;
    public static final int STAMP_PATROL_BODY = 0xE63651C9;
    public static final int STAMP_PATROL_YELLOW = 0xFFFFF15C;
    public static final int STAMP_PATROL_CHEVRON = 0xAAFFF15C;
    public static final int STAMP_PATROL_BULLET = 0xFFFF2D20;
    public static final int STAMP_CONST_HEADER = 0xE62E47A0;
    public static final int STAMP_CONST_BODY = 0xE8D9E2EC;
    public static final int STAMP_CONST_LABEL = 0xFF444444;

    // Inks
    public static final int INK_PRIMARY = 0xFF1D1D1F;
    public static final int INK_DARK = 0xFF111827;
    public static final int INK_SLATE_DARK = 0xFF0F172A;
    public static final int INK_NAVY = 0xFF1E293B;
    public static final int INK_SECONDARY = 0xFF52525B;
    public static final int INK_MUTED = 0xFF475569;

    // Borders & Tracks
    public static final int BORDER_HAIRLINE = 0x14000000;
    public static final int BORDER_SUBTLE = 0xFFE2E8F0;
    public static final int BORDER_MUTED = 0xFFCBD5E1;
    public static final int BORDER_EMPHASIZED = 0xFFD1D1D6;
    public static final int BORDER_GRID = 0xFFD4D4D8;
    public static final int BORDER_ROAD = 0xFFE5E7EB;
    public static final int SWITCH_OFF = 0xFFE5E5EA;

    private static final Map<String, Bitmap> FLAG_CACHE = new HashMap<String, Bitmap>();

    private CupertinoUi() {}

    public static int dp(Context ctx, float val) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, val, ctx.getResources().getDisplayMetrics());
    }

    public static GradientDrawable rounded(Context ctx, int fillColor, float radiusDp, int strokePx, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (strokePx > 0) gd.setStroke(strokePx, strokeColor);
        return gd;
    }

    public static GradientDrawable topRounded(Context ctx, int fillColor, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        float r = dp(ctx, radiusDp);
        gd.setCornerRadii(new float[]{r, r, r, r, 0f, 0f, 0f, 0f});
        return gd;
    }

    public static GradientDrawable bottomRounded(Context ctx, int fillColor, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        float r = dp(ctx, radiusDp);
        gd.setCornerRadii(new float[]{0f, 0f, 0f, 0f, r, r, r, r});
        return gd;
    }

    /**
     * Unified "Time Now" brand wordmark with blue "Time" (bright blue on photos/dark surfaces,
     * Brand Blue on light app screens) so photos and in-app UI share one consistent brand identity.
     */
    public static CharSequence formatTimeNowBrand(boolean onDarkSurface) {
        SpannableStringBuilder span = new SpannableStringBuilder("Time Now");
        int timeColor = onDarkSurface ? STAMP_BRAND_BLUE : BRAND;
        int nowColor = onDarkSurface ? BG_WHITE : INK_DARK;
        span.setSpan(new ForegroundColorSpan(timeColor), 0, 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new ForegroundColorSpan(nowColor), 4, 8, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return span;
    }

    /**
     * Highlights the "Time" word in any "Time Now" heading with unified Brand Blue.
     */
    public static CharSequence highlightBrandTime(String text, boolean onDarkSurface) {
        if (text == null) return "";
        SpannableStringBuilder span = new SpannableStringBuilder(text);
        int idx = text.indexOf("Time Now");
        if (idx >= 0) {
            int timeColor = onDarkSurface ? STAMP_BRAND_BLUE : BRAND;
            span.setSpan(new ForegroundColorSpan(timeColor), idx, idx + 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return span;
    }

    public static GradientDrawable gradientRounded(Context ctx, int startColor, int endColor,
                                                   float radiusDp, int strokePx, int strokeColor,
                                                   GradientDrawable.Orientation orientation) {
        GradientDrawable gd = new GradientDrawable(
                orientation != null ? orientation : GradientDrawable.Orientation.TL_BR,
                new int[]{startColor, endColor});
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (strokePx > 0) gd.setStroke(strokePx, strokeColor);
        return gd;
    }

    public static View createSwitch(Context ctx, boolean checked) {
        FrameLayout track = new FrameLayout(ctx);
        int w = dp(ctx, 46);
        int h = dp(ctx, 28);
        track.setLayoutParams(new LinearLayout.LayoutParams(w, h));
        track.setBackground(rounded(ctx, checked ? APPLE_GREEN : SWITCH_OFF, 14f, 0, 0));

        View thumb = new View(ctx);
        thumb.setBackground(rounded(ctx, BG_WHITE, 12f, 0, 0));
        if (Build.VERSION.SDK_INT >= 21) {
            thumb.setElevation(dp(ctx, 2));
        }
        FrameLayout.LayoutParams tLp = new FrameLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24));
        tLp.gravity = Gravity.CENTER_VERTICAL | (checked ? Gravity.END : Gravity.START);
        tLp.setMargins(dp(ctx, 2), 0, dp(ctx, 2), 0);
        thumb.setLayoutParams(tLp);
        track.addView(thumb);
        return track;
    }

    public static void stylePrimaryBtn(Context ctx, TextView tv) {
        tv.setTextColor(BG_WHITE);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(rounded(ctx, BRAND, 12f, 0, 0));
        if (Build.VERSION.SDK_INT >= 21) {
            tv.setElevation(dp(ctx, 2));
        }
    }

    public static void styleMutedBtn(Context ctx, TextView tv) {
        tv.setTextColor(BRAND_INK);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(rounded(ctx, BG_IOS_GROUP, 12f, 0, 0));
    }

    public static void styleOutlineBtn(Context ctx, TextView tv) {
        tv.setTextColor(INK_PRIMARY);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(rounded(ctx, BG_WHITE, 12f, dp(ctx, 1.5f), BORDER_EMPHASIZED));
    }

    public static void styleOkPillBtn(Context ctx, TextView tv) {
        tv.setTextColor(BG_WHITE);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(rounded(ctx, BRAND, 999f, 0, 0));
    }

    public static void styleAppleCard(Context ctx, View v) {
        v.setBackground(rounded(ctx, BG_WHITE, 14f, dp(ctx, 1), BORDER_HAIRLINE));
        if (Build.VERSION.SDK_INT >= 21) {
            v.setElevation(dp(ctx, 1.5f));
        }
    }

    public static View createHairlineDivider(Context ctx) {
        View line = new View(ctx);
        line.setBackgroundColor(BORDER_MUTED);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(ctx, 1), dp(ctx, 11));
        lp.gravity = Gravity.CENTER_VERTICAL;
        lp.setMargins(dp(ctx, 8), 0, dp(ctx, 8), 0);
        line.setLayoutParams(lp);
        return line;
    }

    public static View createCountryFlagView(final Context ctx, final String isoCode) {
        final int w = dp(ctx, 30);
        final int h = dp(ctx, 21);
        final float r = dp(ctx, 4);

        FrameLayout frame = new FrameLayout(ctx);
        frame.setLayoutParams(new LinearLayout.LayoutParams(w, h));
        frame.setBackground(rounded(ctx, BG_SOFT, 4f, dp(ctx, 1), BORDER_MUTED));
        if (Build.VERSION.SDK_INT >= 21) {
            frame.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
                }
            });
            frame.setClipToOutline(true);
            frame.setElevation(dp(ctx, 1));
        }

        Bitmap bmp = loadFlagBitmap(ctx, isoCode);
        if (bmp != null) {
            ImageView iv = new ImageView(ctx);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            frame.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView fallback = new TextView(ctx);
            fallback.setText(isoCode != null ? isoCode.toUpperCase(Locale.US) : "--");
            fallback.setTextSize(9.5f);
            fallback.setTypeface(Typeface.DEFAULT_BOLD);
            fallback.setTextColor(INK_MUTED);
            fallback.setGravity(Gravity.CENTER);
            frame.addView(fallback, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return frame;
    }

    private static synchronized Bitmap loadFlagBitmap(Context ctx, String isoCode) {
        if (isoCode == null || isoCode.trim().isEmpty()) return null;
        String key = isoCode.trim().toLowerCase(Locale.US);
        if (FLAG_CACHE.containsKey(key)) {
            return FLAG_CACHE.get(key);
        }
        Bitmap decoded = null;
        InputStream is = null;
        try {
            is = ctx.getAssets().open("flags/" + key + ".png");
            decoded = BitmapFactory.decodeStream(is);
        } catch (Throwable flagErr) {
            android.util.Log.w("CupertinoUi", "Country flag asset missing (" + key + "): " + flagErr.getMessage());
            decoded = null;
        } finally {
            if (is != null) {
                try {
                    is.close();
                } catch (Throwable closeErr) {
                    android.util.Log.w("CupertinoUi", "Flag stream close warning: " + closeErr.getMessage());
                }
            }
        }
        FLAG_CACHE.put(key, decoded);
        return decoded;
    }

    /**
     * Selectable monetization plan card with Cupertino warm-gold selection state
     * and an 850ms diagonal left-to-right light sheen animation matching PROTOTYPE2.
     */
    public static final class SheenPlanCardLayout extends FrameLayout {
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final RectF clipRect = new RectF();
        private ValueAnimator sheenAnimator;
        private float sheenProgress = -1f;

        public SheenPlanCardLayout(Context context) {
            super(context);
            setWillNotDraw(false);
        }

        public void setSelectedPlanStyle(boolean selected, boolean animateSheen) {
            Context ctx = getContext();
            if (selected) {
                setBackground(gradientRounded(
                        ctx, WARM_SEL_START, WARM_SEL_END, 14f, dp(ctx, 2f), BRAND,
                        GradientDrawable.Orientation.TL_BR));
                if (Build.VERSION.SDK_INT >= 21) {
                    setElevation(dp(ctx, 3));
                }
                if (animateSheen) {
                    startSheenAnimation();
                }
            } else {
                stopSheenAnimation();
                setBackground(rounded(ctx, BG_WHITE, 14f, dp(ctx, 1.5f), BORDER_EMPHASIZED));
                if (Build.VERSION.SDK_INT >= 21) {
                    setElevation(dp(ctx, 0));
                }
            }
        }

        public void startSheenAnimation() {
            if (sheenAnimator != null) {
                sheenAnimator.cancel();
            }
            sheenProgress = 0f;
            sheenAnimator = ValueAnimator.ofFloat(0f, 1f);
            sheenAnimator.setDuration(850L);
            if (Build.VERSION.SDK_INT >= 21) {
                sheenAnimator.setInterpolator(new PathInterpolator(0.22f, 1f, 0.36f, 1f));
            }
            sheenAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    sheenProgress = ((Float) animation.getAnimatedValue()).floatValue();
                    invalidate();
                }
            });
            sheenAnimator.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    sheenProgress = -1f;
                    invalidate();
                }

                @Override
                public void onAnimationCancel(Animator animation) {
                    sheenProgress = -1f;
                    invalidate();
                }
            });
            sheenAnimator.start();
        }

        public void stopSheenAnimation() {
            if (sheenAnimator != null) {
                sheenAnimator.cancel();
                sheenAnimator = null;
            }
            sheenProgress = -1f;
            invalidate();
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (sheenProgress < 0f || sheenProgress > 1f) return;
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float radius = dp(getContext(), 14f);
            float bandW = Math.max(dp(getContext(), 90f), w * 0.42f);
            float startX = -bandW * 0.75f;
            float endX = w + bandW * 0.75f;
            float cx = startX + (endX - startX) * sheenProgress;
            float x0 = cx - bandW * 0.5f;
            float x1 = cx + bandW * 0.5f;

            // Fade smoothly near the end of the sweep (88% -> 100%) matching pwDiagonalSheen keyframes
            int edgeAlpha = sheenProgress > 0.88f
                    ? (int) (255f * (1f - (sheenProgress - 0.88f) / 0.12f))
                    : 255;
            if (edgeAlpha <= 0) return;

            sheenPaint.setShader(new LinearGradient(
                    x0, 0f, x1, h * 0.46f,
                    new int[]{0x00FFFFFF, 0x45FFFFFF, 0xB8FFFFFF, 0x45FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.30f, 0.50f, 0.70f, 1f},
                    Shader.TileMode.CLAMP));
            sheenPaint.setAlpha(edgeAlpha);

            canvas.save();
            clipPath.reset();
            clipRect.set(0f, 0f, w, h);
            clipPath.addRoundRect(clipRect, radius, radius, Path.Direction.CW);
            canvas.clipPath(clipPath);
            canvas.drawRect(clipRect, sheenPaint);
            canvas.restore();
            sheenPaint.setShader(null);
        }

        @Override
        protected void onDetachedFromWindow() {
            if (sheenAnimator != null) {
                sheenAnimator.cancel();
                sheenAnimator = null;
            }
            super.onDetachedFromWindow();
        }
    }

    public static void applyDarkGrayIconTint(ImageView iv) {
        if (iv != null) {
            iv.setColorFilter(ICON_DARK_GRAY, PorterDuff.Mode.SRC_IN);
        }
    }

    public static AnimatorSet startFloatingAuraAnimator(final View view) {
        if (view == null) return null;
        float dy = dp(view.getContext(), 3);
        ObjectAnimator ty = ObjectAnimator.ofFloat(view, "translationY", -dy, dy);
        ty.setDuration(1800L);
        ty.setRepeatCount(ValueAnimator.INFINITE);
        ty.setRepeatMode(ValueAnimator.REVERSE);
        ty.setInterpolator(new AccelerateDecelerateInterpolator());

        ObjectAnimator rot = ObjectAnimator.ofFloat(view, "rotation", -2f, 2f);
        rot.setDuration(1800L);
        rot.setRepeatCount(ValueAnimator.INFINITE);
        rot.setRepeatMode(ValueAnimator.REVERSE);
        rot.setInterpolator(new AccelerateDecelerateInterpolator());

        AnimatorSet set = new AnimatorSet();
        set.playTogether(ty, rot);
        set.start();
        return set;
    }

    public static AnimatorSet startCrownPulseAnimator(final View view) {
        if (view == null) return null;
        ObjectAnimator sx = ObjectAnimator.ofFloat(view, "scaleX", 1.0f, 1.08f);
        sx.setDuration(1200L);
        sx.setRepeatCount(ValueAnimator.INFINITE);
        sx.setRepeatMode(ValueAnimator.REVERSE);
        sx.setInterpolator(new AccelerateDecelerateInterpolator());

        ObjectAnimator sy = ObjectAnimator.ofFloat(view, "scaleY", 1.0f, 1.08f);
        sy.setDuration(1200L);
        sy.setRepeatCount(ValueAnimator.INFINITE);
        sy.setRepeatMode(ValueAnimator.REVERSE);
        sy.setInterpolator(new AccelerateDecelerateInterpolator());

        AnimatorSet set = new AnimatorSet();
        set.playTogether(sx, sy);
        set.start();
        return set;
    }

    /**
     * Roku PaywallPlanCard container with warm gold selected surface (#FEF3C7),
     * continuous 1500ms pulsingGlowBorder, and 3200ms diagonal shimmerSweep.
     */
    public static final class RokuPlanCardLayout extends FrameLayout {
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final RectF cardRect = new RectF();
        private final RectF borderRect = new RectF();
        private ValueAnimator glowAnimator;
        private ValueAnimator shimmerAnimator;
        private float glowPhase = 0f;
        private float shimmerPhase = -1.2f;
        private boolean selectedRoku = false;

        public RokuPlanCardLayout(Context context) {
            super(context);
            setWillNotDraw(false);
            borderPaint.setStyle(Paint.Style.STROKE);
        }

        public void setSelectedRokuStyle(boolean selected) {
            Context ctx = getContext();
            if (selected) {
                boolean wasSelected = selectedRoku;
                selectedRoku = true;
                setBackground(rounded(ctx, BRAND, 14f, 0, 0));
                if (Build.VERSION.SDK_INT >= 21) {
                    setElevation(dp(ctx, 3));
                }
                if (!wasSelected || glowAnimator == null || shimmerAnimator == null) {
                    startAnimations();
                }
            } else {
                stopAnimations();
                selectedRoku = false;
                setBackground(rounded(ctx, BG_WHITE, 14f, dp(ctx, 1), BORDER_SUBTLE));
                if (Build.VERSION.SDK_INT >= 21) {
                    setElevation(dp(ctx, 0));
                }
                invalidate();
            }
        }

        private void startAnimations() {
            stopAnimations();
            selectedRoku = true;

            glowPhase = 0f;
            glowAnimator = ValueAnimator.ofFloat(0f, 1f);
            glowAnimator.setDuration(1500L);
            glowAnimator.setRepeatCount(ValueAnimator.INFINITE);
            glowAnimator.setRepeatMode(ValueAnimator.REVERSE);
            glowAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
            glowAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    glowPhase = ((Float) animation.getAnimatedValue()).floatValue();
                    invalidate();
                }
            });
            glowAnimator.start();

            shimmerPhase = -1.2f;
            shimmerAnimator = ValueAnimator.ofFloat(-1.2f, 2.2f);
            shimmerAnimator.setDuration(3200L);
            shimmerAnimator.setRepeatCount(ValueAnimator.INFINITE);
            shimmerAnimator.setRepeatMode(ValueAnimator.RESTART);
            shimmerAnimator.setInterpolator(new LinearInterpolator());
            shimmerAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    shimmerPhase = ((Float) animation.getAnimatedValue()).floatValue();
                    invalidate();
                }
            });
            shimmerAnimator.start();
        }

        public void stopAnimations() {
            if (glowAnimator != null) {
                glowAnimator.cancel();
                glowAnimator = null;
            }
            if (shimmerAnimator != null) {
                shimmerAnimator.cancel();
                shimmerAnimator = null;
            }
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (!selectedRoku) return;
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            Context ctx = getContext();
            float radius = dp(ctx, 14f);

            // 1. Diagonal luminous white shimmerSweep across solid brand-blue card
            float startX = shimmerPhase * w;
            shimmerPaint.setShader(new LinearGradient(
                    startX, 0f, startX + w * 0.5f, h,
                    new int[]{0x00FFFFFF, 0x45FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP));
            canvas.save();
            clipPath.reset();
            cardRect.set(0f, 0f, w, h);
            clipPath.addRoundRect(cardRect, radius, radius, Path.Direction.CW);
            canvas.clipPath(clipPath);
            canvas.drawRect(cardRect, shimmerPaint);
            canvas.restore();
            shimmerPaint.setShader(null);

            // 2. Pulsing sky-blue border glow (1.2dp <-> 2.2dp, alpha 0.45 <-> 0.95)
            float strokeDp = 1.2f + glowPhase * 1.0f;
            float strokePx = TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP, strokeDp, ctx.getResources().getDisplayMetrics());
            int borderAlpha = (int) ((0.45f + glowPhase * 0.50f) * 255f);
            borderPaint.setColor(0xFF93C5FD);
            borderPaint.setAlpha(borderAlpha);
            borderPaint.setStrokeWidth(strokePx);
            float inset = strokePx * 0.5f;
            borderRect.set(inset, inset, w - inset, h - inset);
            canvas.drawRoundRect(borderRect, Math.max(0f, radius - inset), Math.max(0f, radius - inset), borderPaint);
        }

        @Override
        protected void onDetachedFromWindow() {
            stopAnimations();
            super.onDetachedFromWindow();
        }
    }

    /**
     * Roku Gold Pill CTA button with continuous 2400ms diagonal white shimmerSweep
     * and subtle 1200ms breathing scale (1.0f <-> 1.022f).
     */
    public static final class RokuShimmerCtaButton extends FrameLayout {
        private final TextView labelTv;
        private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final RectF pillRect = new RectF();
        private ValueAnimator shimmerAnimator;
        private AnimatorSet pulseSet;
        private float shimmerPhase = -1.2f;

        public RokuShimmerCtaButton(Context context) {
            super(context);
            setWillNotDraw(false);
            setBackground(rounded(context, BRAND, 24f, 0, 0));
            if (Build.VERSION.SDK_INT >= 21) {
                setElevation(dp(context, 3));
            }
            labelTv = new TextView(context);
            labelTv.setTextColor(BG_WHITE);
            labelTv.setTypeface(Typeface.DEFAULT_BOLD);
            labelTv.setTextSize(13f);
            labelTv.setGravity(Gravity.CENTER);
            labelTv.setSingleLine(true);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            addView(labelTv, lp);
        }

        public void setText(CharSequence text) {
            labelTv.setText(text);
        }

        public void startAnimations() {
            stopAnimations();

            shimmerPhase = -1.2f;
            shimmerAnimator = ValueAnimator.ofFloat(-1.2f, 2.2f);
            shimmerAnimator.setDuration(2400L);
            shimmerAnimator.setRepeatCount(ValueAnimator.INFINITE);
            shimmerAnimator.setRepeatMode(ValueAnimator.RESTART);
            shimmerAnimator.setInterpolator(new LinearInterpolator());
            shimmerAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator animation) {
                    shimmerPhase = ((Float) animation.getAnimatedValue()).floatValue();
                    invalidate();
                }
            });
            shimmerAnimator.start();

            ObjectAnimator sx = ObjectAnimator.ofFloat(this, "scaleX", 1.0f, 1.022f);
            sx.setDuration(1200L);
            sx.setRepeatCount(ValueAnimator.INFINITE);
            sx.setRepeatMode(ValueAnimator.REVERSE);
            sx.setInterpolator(new AccelerateDecelerateInterpolator());

            ObjectAnimator sy = ObjectAnimator.ofFloat(this, "scaleY", 1.0f, 1.022f);
            sy.setDuration(1200L);
            sy.setRepeatCount(ValueAnimator.INFINITE);
            sy.setRepeatMode(ValueAnimator.REVERSE);
            sy.setInterpolator(new AccelerateDecelerateInterpolator());

            pulseSet = new AnimatorSet();
            pulseSet.playTogether(sx, sy);
            pulseSet.start();
        }

        public void stopAnimations() {
            if (shimmerAnimator != null) {
                shimmerAnimator.cancel();
                shimmerAnimator = null;
            }
            if (pulseSet != null) {
                pulseSet.cancel();
                pulseSet = null;
            }
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float radius = dp(getContext(), 24f);
            float startX = shimmerPhase * w;
            shimmerPaint.setShader(new LinearGradient(
                    startX, 0f, startX + w * 0.5f, h,
                    new int[]{0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP));
            canvas.save();
            clipPath.reset();
            pillRect.set(0f, 0f, w, h);
            clipPath.addRoundRect(pillRect, radius, radius, Path.Direction.CW);
            canvas.clipPath(clipPath);
            canvas.drawRect(pillRect, shimmerPaint);
            canvas.restore();
            shimmerPaint.setShader(null);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            startAnimations();
        }

        @Override
        protected void onDetachedFromWindow() {
            stopAnimations();
            super.onDetachedFromWindow();
        }
    }
}
