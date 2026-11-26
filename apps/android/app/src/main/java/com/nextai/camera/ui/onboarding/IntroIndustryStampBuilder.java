package com.nextai.camera.ui.onboarding;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextai.camera.CupertinoUi;
import com.photo.gps.timenow.R;

/**
 * Renders the 4 authentic industry watermark templates showcased on Onboarding Slide 2:
 * Template 120 (Construction Record), Template 21 (Clock in),
 * Template 80 (Completed), and Template 43 (Security Patrol).
 */
final class IntroIndustryStampBuilder {

    private IntroIndustryStampBuilder() {
    }

    static View buildIndustryStamp(Activity act, IntroSlideSpec.IndustryCardSpec spec, Typeface bebas) {
        if ("120".equals(spec.templateId)) return buildTemplate120Construction(act, spec);
        if ("21".equals(spec.templateId)) return buildTemplate21ClockIn(act, spec, bebas);
        if ("80".equals(spec.templateId)) return buildTemplate80Completed(act, spec, bebas);
        return buildTemplate43SecurityPatrol(act, spec, bebas);
    }

    private static View buildTemplate120Construction(Activity act, IntroSlideSpec.IndustryCardSpec spec) {
        LinearLayout wrap = createStampContainer(act);

        TextView hdr = new TextView(act);
        hdr.setText(spec.stampTitle);
        hdr.setTextSize(8.5f);
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        hdr.setTextColor(CupertinoUi.BG_WHITE);
        hdr.setGravity(Gravity.CENTER);
        hdr.setSingleLine(true);
        hdr.setBackground(CupertinoUi.topRounded(act, CupertinoUi.STAMP_CONST_HEADER, 4f));
        hdr.setPadding(CupertinoUi.dp(act, 6), CupertinoUi.dp(act, 3),
                CupertinoUi.dp(act, 6), CupertinoUi.dp(act, 3));
        wrap.addView(hdr, matchWrapLp());

        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(CupertinoUi.bottomRounded(act, CupertinoUi.STAMP_CONST_BODY, 4f));
        body.setPadding(CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 3),
                CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 3));
        addTableRow(act, body, "Project", spec.addressText);
        addTableRow(act, body, "Time", spec.dateWeatherText);
        addTableRow(act, body, "GPS", spec.coordsText);
        wrap.addView(body, matchWrapLp());

        wrap.addView(IntroHeroStampBuilder.buildVerifiedFooter(act, 8, 7.5f, 2), IntroHeroStampBuilder.wrapLp());
        return wrap;
    }

    private static View buildTemplate21ClockIn(Activity act, IntroSlideSpec.IndustryCardSpec spec, Typeface bebas) {
        LinearLayout wrap = createStampContainer(act);

        LinearLayout pill = new LinearLayout(act);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(CupertinoUi.rounded(act, CupertinoUi.BG_WHITE, 3.5f, 0, 0));
        pill.setPadding(CupertinoUi.dp(act, 2.5f), CupertinoUi.dp(act, 2f),
                CupertinoUi.dp(act, 6f), CupertinoUi.dp(act, 2f));

        TextView badge = new TextView(act);
        badge.setText(spec.stampTitle);
        badge.setTextSize(8.5f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(CupertinoUi.BG_WHITE);
        badge.setBackground(CupertinoUi.rounded(act, CupertinoUi.STAMP_CLOCKIN_BLUE, 2.5f, 0, 0));
        badge.setPadding(CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 1.5f),
                CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 1.5f));
        pill.addView(badge, IntroHeroStampBuilder.wrapLp());

        TextView clk = new TextView(act);
        clk.setText(spec.timeText);
        clk.setTextSize(15f);
        clk.setTypeface(bebas, Typeface.BOLD);
        clk.setTextColor(CupertinoUi.STAMP_NAVY_TEXT);
        clk.setIncludeFontPadding(false);
        clk.setPadding(CupertinoUi.dp(act, 5), 0, 0, 0);
        pill.addView(clk, IntroHeroStampBuilder.wrapLp());
        wrap.addView(pill, IntroHeroStampBuilder.wrapLp());

        wrap.addView(buildLeftBarDetails(act, CupertinoUi.STAMP_CLOCKIN_BLUE, null, spec));
        wrap.addView(IntroHeroStampBuilder.buildVerifiedFooter(act, 8, 7.5f, 2), IntroHeroStampBuilder.wrapLp());
        return wrap;
    }

    private static View buildTemplate80Completed(Activity act, IntroSlideSpec.IndustryCardSpec spec, Typeface bebas) {
        LinearLayout wrap = createStampContainer(act);

        LinearLayout pill = new LinearLayout(act);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(CupertinoUi.rounded(act, CupertinoUi.STAMP_ESPRESSO_BG, 4.5f, 0, 0));
        pill.setPadding(CupertinoUi.dp(act, 7), CupertinoUi.dp(act, 2.5f),
                CupertinoUi.dp(act, 6), CupertinoUi.dp(act, 2.5f));

        TextView clk = new TextView(act);
        clk.setText(spec.timeText);
        clk.setTextSize(15.5f);
        clk.setTypeface(bebas, Typeface.BOLD);
        clk.setTextColor(CupertinoUi.BG_WHITE);
        clk.setIncludeFontPadding(false);
        pill.addView(clk, IntroHeroStampBuilder.wrapLp());

        TextView chk = new TextView(act);
        chk.setText("✓");
        chk.setTextSize(8.5f);
        chk.setTypeface(Typeface.DEFAULT_BOLD);
        chk.setGravity(Gravity.CENTER);
        chk.setTextColor(CupertinoUi.BG_WHITE);
        chk.setBackground(CupertinoUi.rounded(act, CupertinoUi.STAMP_COMPLETED_GREEN, 7f, 0, 0));
        LinearLayout.LayoutParams chkLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 14), CupertinoUi.dp(act, 14));
        chkLp.setMargins(CupertinoUi.dp(act, 5), 0, 0, 0);
        pill.addView(chk, chkLp);
        wrap.addView(pill, IntroHeroStampBuilder.wrapLp());

        wrap.addView(buildLeftBarDetails(act, CupertinoUi.STAMP_COMPLETED_GREEN, spec.stampTitle, spec));
        wrap.addView(IntroHeroStampBuilder.buildVerifiedFooter(act, 8, 7.5f, 2), IntroHeroStampBuilder.wrapLp());
        return wrap;
    }

    private static View buildTemplate43SecurityPatrol(Activity act, IntroSlideSpec.IndustryCardSpec spec,
                                                      Typeface bebas) {
        LinearLayout wrap = createStampContainer(act);

        LinearLayout hdr = new LinearLayout(act);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackground(CupertinoUi.topRounded(act, CupertinoUi.STAMP_PATROL_HEADER, 4f));
        hdr.setPadding(CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 3),
                CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 3));

        ImageView shield = new ImageView(act);
        shield.setImageResource(R.drawable.tool_border_safe_green);
        hdr.addView(shield, new LinearLayout.LayoutParams(CupertinoUi.dp(act, 12), CupertinoUi.dp(act, 12)));

        TextView titleTv = new TextView(act);
        titleTv.setText(spec.stampTitle);
        titleTv.setTextSize(8.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.STAMP_PATROL_YELLOW);
        titleTv.setSingleLine(true);
        titleTv.setPadding(CupertinoUi.dp(act, 4), 0, 0, 0);
        hdr.addView(titleTv, IntroHeroStampBuilder.wrapLp());
        wrap.addView(hdr, matchWrapLp());

        View divider = new View(act);
        divider.setBackgroundColor(CupertinoUi.STAMP_YELLOW);
        wrap.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, CupertinoUi.dp(act, 1.5f)));

        wrap.addView(buildPatrolCardBody(act, spec, bebas));
        wrap.addView(IntroHeroStampBuilder.buildVerifiedFooter(act, 8, 7.5f, 2), IntroHeroStampBuilder.wrapLp());
        return wrap;
    }

    private static LinearLayout buildPatrolCardBody(Activity act, IntroSlideSpec.IndustryCardSpec spec,
                                                    Typeface bebas) {
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setBackground(CupertinoUi.bottomRounded(act, CupertinoUi.STAMP_PATROL_BODY, 4f));
        body.setPadding(CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 2),
                CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 4));
        body.setLayoutParams(matchWrapLp());

        TextView chev = new TextView(act);
        chev.setText(">>>>>>>>>>>>>>>>>>>>>>>>>>>>");
        chev.setTextSize(5.5f);
        chev.setSingleLine(true);
        chev.setTextColor(CupertinoUi.STAMP_PATROL_CHEVRON);
        body.addView(chev, matchWrapLp());

        LinearLayout tRow = new LinearLayout(act);
        tRow.setOrientation(LinearLayout.HORIZONTAL);
        tRow.setGravity(Gravity.BOTTOM);
        TextView clk = new TextView(act);
        clk.setText(spec.timeText);
        clk.setTextSize(15f);
        clk.setTypeface(bebas, Typeface.BOLD);
        clk.setTextColor(CupertinoUi.STAMP_PATROL_YELLOW);
        clk.setIncludeFontPadding(false);
        tRow.addView(clk, IntroHeroStampBuilder.wrapLp());

        TextView dt = new TextView(act);
        dt.setText(spec.dateWeatherText);
        dt.setTextSize(7.5f);
        dt.setTextColor(CupertinoUi.BG_WHITE);
        dt.setPadding(CupertinoUi.dp(act, 5), 0, 0, CupertinoUi.dp(act, 1));
        tRow.addView(dt, IntroHeroStampBuilder.wrapLp());
        body.addView(tRow, matchWrapLp());

        body.addView(createPatrolBulletRow(act, spec.addressText), matchWrapLp());
        body.addView(createPatrolBulletRow(act, spec.coordsText), matchWrapLp());
        return body;
    }

    private static LinearLayout buildLeftBarDetails(Activity act, int barColor, String boldHeading,
                                                    IntroSlideSpec.IndustryCardSpec spec) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = matchWrapLp();
        rowLp.setMargins(0, CupertinoUi.dp(act, 4), 0, 0);
        row.setLayoutParams(rowLp);

        View bar = new View(act);
        bar.setBackground(CupertinoUi.rounded(act, barColor, 1.5f, 0, 0));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 2.5f), ViewGroup.LayoutParams.MATCH_PARENT);
        barLp.setMargins(0, CupertinoUi.dp(act, 1), CupertinoUi.dp(act, 5), CupertinoUi.dp(act, 1));
        row.addView(bar, barLp);

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        if (boldHeading != null) {
            col.addView(IntroHeroStampBuilder.createShadowLine(act, boldHeading, 9f, true, 1, 0), matchWrapLp());
        }
        col.addView(IntroHeroStampBuilder.createShadowLine(
                act, spec.dateWeatherText, 7.5f, boldHeading == null, 1, 0), matchWrapLp());
        col.addView(IntroHeroStampBuilder.createShadowLine(act, spec.addressText, 7f, false, 1, 1), matchWrapLp());
        col.addView(IntroHeroStampBuilder.createShadowLine(act, spec.coordsText, 6.8f, false, 1, 1), matchWrapLp());
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private static void addTableRow(Activity act, LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, CupertinoUi.dp(act, 0.8f), 0, CupertinoUi.dp(act, 0.8f));

        TextView lTv = new TextView(act);
        lTv.setText(label + ":");
        lTv.setTextSize(7f);
        lTv.setTextColor(CupertinoUi.STAMP_CONST_LABEL);
        lTv.setSingleLine(true);
        row.addView(lTv, new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 34), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView vTv = new TextView(act);
        vTv.setText(value);
        vTv.setTextSize(7f);
        vTv.setTypeface(Typeface.DEFAULT_BOLD);
        vTv.setTextColor(CupertinoUi.INK_DARK);
        vTv.setSingleLine(true);
        vTv.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(vTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(row, matchWrapLp());
    }

    private static LinearLayout createPatrolBulletRow(Activity act, String text) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, CupertinoUi.dp(act, 1.5f), 0, 0);

        View bullet = new View(act);
        bullet.setBackgroundColor(CupertinoUi.STAMP_PATROL_BULLET);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 3), CupertinoUi.dp(act, 7));
        bLp.setMargins(0, 0, CupertinoUi.dp(act, 4), 0);
        row.addView(bullet, bLp);

        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextSize(6.8f);
        tv.setTextColor(CupertinoUi.BG_WHITE);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private static LinearLayout createStampContainer(Activity act) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = CupertinoUi.dp(act, 7);
        col.setPadding(pad, 0, pad, pad);
        return col;
    }

    private static LinearLayout.LayoutParams matchWrapLp() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
