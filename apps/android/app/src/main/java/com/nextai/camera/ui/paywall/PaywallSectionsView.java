package com.nextai.camera.ui.paywall;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextai.camera.CupertinoUi;
import com.nextai.camera.I18n;
import com.nextai.camera.WatermarkModel;

/**
 * Reusable Cupertino Light section builders for PaywallDialog
 * (header, VIP perks card, fixed-height terms disclosure box, and legal links row).
 */
final class PaywallSectionsView {

    private PaywallSectionsView() {
    }

    static void addHeaderSection(Activity act, WatermarkModel model, LinearLayout parent) {
        TextView titleTv = new TextView(act);
        titleTv.setText(CupertinoUi.highlightBrandTime(I18n.tr(model, "paywall_title"), false));
        titleTv.setTextSize(21f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.BRAND_INK);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setPadding(0, dp(act, 4), 0, dp(act, 2));
        parent.addView(titleTv);

        TextView subTv = new TextView(act);
        subTv.setText(I18n.tr(model, "paywall_subtitle"));
        subTv.setTextSize(12.5f);
        subTv.setTextColor(CupertinoUi.INK_SECONDARY);
        subTv.setGravity(Gravity.CENTER);
        subTv.setPadding(0, dp(act, 3), 0, dp(act, 4));
        parent.addView(subTv);

        TextView optionalNotice = new TextView(act);
        optionalNotice.setText(I18n.tr(model, "paywall_optional_notice"));
        optionalNotice.setTextSize(10.5f);
        optionalNotice.setTypeface(Typeface.DEFAULT_BOLD);
        optionalNotice.setTextColor(CupertinoUi.GREEN_DARK);
        optionalNotice.setGravity(Gravity.CENTER);
        optionalNotice.setPadding(0, 0, 0, dp(act, 12));
        parent.addView(optionalNotice);
    }

    static View buildFeaturesCard(Activity act, WatermarkModel model) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, card);
        card.setPadding(dp(act, 14), dp(act, 10), dp(act, 14), dp(act, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(act, 2), 0, dp(act, 10));
        card.setLayoutParams(lp);

        String[] perks = new String[]{
            I18n.tr(model, "paywall_perk_1"),
            I18n.tr(model, "paywall_perk_2"),
            I18n.tr(model, "paywall_perk_3"),
            I18n.tr(model, "paywall_perk_4")
        };
        for (String perk : perks) {
            card.addView(buildPerkRow(act, perk));
        }
        return card;
    }

    static TextView createTermsBox(Activity act) {
        TextView tv = new TextView(act);
        tv.setTextSize(9.5f);
        tv.setTextColor(CupertinoUi.INK_SECONDARY);
        tv.setLineSpacing(0f, 1.22f);
        tv.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        tv.setMaxLines(4);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setBackground(CupertinoUi.rounded(act, CupertinoUi.PAYWALL_TERMS_BG, 10f, 0, 0));
        tv.setPadding(dp(act, 12), dp(act, 8), dp(act, 12), dp(act, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 68));
        lp.setMargins(0, 0, 0, dp(act, 12));
        tv.setLayoutParams(lp);
        return tv;
    }

    static View buildLegalFooter(Activity act, WatermarkModel model,
                                 final Runnable onPolicy, final Runnable onRestore) {
        LinearLayout linksRow = new LinearLayout(act);
        linksRow.setOrientation(LinearLayout.HORIZONTAL);
        linksRow.setGravity(Gravity.CENTER);
        linksRow.setPadding(0, dp(act, 2), 0, dp(act, 4));
        linksRow.addView(buildLegalLink(act, I18n.tr(model, "paywall_terms"), onPolicy));
        linksRow.addView(CupertinoUi.createHairlineDivider(act));
        linksRow.addView(buildLegalLink(act, I18n.tr(model, "paywall_privacy"), onPolicy));
        linksRow.addView(CupertinoUi.createHairlineDivider(act));
        linksRow.addView(buildLegalLink(act, I18n.tr(model, "paywall_restore"), onRestore));
        return linksRow;
    }

    private static View buildPerkRow(Activity act, String text) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(act, 3.5f), 0, dp(act, 3.5f));

        TextView bullet = new TextView(act);
        bullet.setText("✓");
        bullet.setTextSize(10f);
        bullet.setTypeface(Typeface.DEFAULT_BOLD);
        bullet.setTextColor(CupertinoUi.BRAND);
        bullet.setGravity(Gravity.CENTER);
        bullet.setBackground(CupertinoUi.rounded(act, CupertinoUi.PAYWALL_CHECK_TINT_BG, 9f, 0, 0));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(act, 18), dp(act, 18));
        bLp.setMargins(0, 0, dp(act, 10), 0);
        row.addView(bullet, bLp);

        TextView label = new TextView(act);
        label.setText(text);
        label.setTextSize(12f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(CupertinoUi.INK_PRIMARY);
        row.addView(label);
        return row;
    }

    private static TextView buildLegalLink(Activity act, String text, final Runnable action) {
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextSize(11f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(CupertinoUi.BRAND_INK);
        tv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (action != null) action.run();
            }
        });
        return tv;
    }

    private static int dp(Activity act, float val) {
        return CupertinoUi.dp(act, val);
    }
}
