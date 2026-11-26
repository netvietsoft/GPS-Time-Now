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

/**
 * Single selectable subscription card for PaywallDialog using CupertinoUi.RokuPlanCardLayout
 * animations and live localized Google Play Billing pricing updates.
 */
final class PaywallPlanCardView {

    final CupertinoUi.RokuPlanCardLayout rootCard;
    private final Activity act;
    private TextView titleTv;
    private TextView badgeTv;
    private TextView descTv;
    private TextView priceTv;
    private TextView subPriceTv;
    private TextView checkTv;

    PaywallPlanCardView(Activity act, PaywallPlan plan, View.OnClickListener onClick) {
        this.act = act;
        this.rootCard = new CupertinoUi.RokuPlanCardLayout(act);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(0, 0, 0, dp(12));
        rootCard.setLayoutParams(cardLp);
        rootCard.addView(buildRow(plan));
        rootCard.setOnClickListener(onClick);
    }

    void bindPlan(PaywallPlan plan) {
        if (plan == null) return;
        boolean longTitle = plan.title != null && plan.title.length() > 12;
        titleTv.setText(plan.title);
        titleTv.setTextSize(longTitle ? 12.5f : 14f);
        descTv.setText(plan.description);
        priceTv.setText(plan.priceLabel);
        priceTv.setTextSize(plan.priceLabel != null && plan.priceLabel.length() > 12 ? 12.5f : 14.5f);
        if (plan.subPriceLabel != null && !plan.subPriceLabel.isEmpty()) {
            subPriceTv.setText(plan.subPriceLabel);
            subPriceTv.setVisibility(View.VISIBLE);
        } else {
            subPriceTv.setVisibility(View.GONE);
        }
        if (badgeTv != null) {
            if (!longTitle && plan.badge != null && !plan.badge.isEmpty()) {
                badgeTv.setText(plan.badge);
                badgeTv.setVisibility(View.VISIBLE);
            } else {
                badgeTv.setVisibility(View.GONE);
            }
        }
    }

    private LinearLayout buildRow(PaywallPlan plan) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(11), dp(11), dp(11));
        row.addView(buildLeftColumn(plan),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout priceCol = buildPriceColumn(plan);
        LinearLayout.LayoutParams pcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pcLp.setMargins(dp(6), 0, 0, 0);
        row.addView(priceCol, pcLp);
        row.addView(buildCheckCircle());
        return row;
    }

    private LinearLayout buildLeftColumn(PaywallPlan plan) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(act);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        titleTv = new TextView(act);
        titleTv.setText(plan.title);
        titleTv.setTextSize(14f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleRow.addView(titleTv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (plan.badge != null) {
            badgeTv = new TextView(act);
            badgeTv.setText(plan.badge);
            badgeTv.setTextSize(9f);
            badgeTv.setTypeface(Typeface.DEFAULT_BOLD);
            badgeTv.setSingleLine(true);
            badgeTv.setPadding(dp(6), dp(1.5f), dp(6), dp(1.5f));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bLp.setMargins(dp(6), 0, 0, 0);
            badgeTv.setLayoutParams(bLp);
            titleRow.addView(badgeTv);
        }
        col.addView(titleRow);

        descTv = new TextView(act);
        descTv.setText(plan.description);
        descTv.setTextSize(10.5f);
        descTv.setSingleLine(false);
        descTv.setMaxLines(2);
        descTv.setEllipsize(TextUtils.TruncateAt.END);
        descTv.setPadding(0, dp(1.5f), 0, 0);
        col.addView(descTv);
        return col;
    }

    private LinearLayout buildPriceColumn(PaywallPlan plan) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.END);

        priceTv = new TextView(act);
        priceTv.setText(plan.priceLabel);
        priceTv.setTextSize(plan.priceLabel != null && plan.priceLabel.length() > 12 ? 12.5f : 14.5f);
        priceTv.setTypeface(Typeface.DEFAULT_BOLD);
        priceTv.setSingleLine(true);
        col.addView(priceTv);

        subPriceTv = new TextView(act);
        subPriceTv.setTextSize(9.5f);
        subPriceTv.setSingleLine(true);
        if (plan.subPriceLabel != null && !plan.subPriceLabel.isEmpty()) {
            subPriceTv.setText(plan.subPriceLabel);
        } else {
            subPriceTv.setVisibility(View.GONE);
        }
        col.addView(subPriceTv);
        return col;
    }

    private TextView buildCheckCircle() {
        checkTv = new TextView(act);
        checkTv.setTextSize(11f);
        checkTv.setTypeface(Typeface.DEFAULT_BOLD);
        checkTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(20), dp(20));
        lp.setMargins(dp(8), 0, 0, 0);
        checkTv.setLayoutParams(lp);
        return checkTv;
    }

    void setSelected(boolean selected) {
        rootCard.setSelectedRokuStyle(selected);
        titleTv.setTextColor(selected ? CupertinoUi.BG_WHITE : CupertinoUi.INK_PRIMARY);
        descTv.setTextColor(selected ? CupertinoUi.PAYWALL_SELECTED_DESC : CupertinoUi.INK_SECONDARY);
        priceTv.setTextColor(selected ? CupertinoUi.BG_WHITE : CupertinoUi.INK_PRIMARY);
        subPriceTv.setTextColor(selected ? CupertinoUi.PAYWALL_SELECTED_SUBPRICE : CupertinoUi.INK_MUTED);
        if (badgeTv != null) {
            badgeTv.setBackground(CupertinoUi.rounded(
                    act, selected ? CupertinoUi.BG_WHITE : CupertinoUi.BRAND, 4f, 0, 0));
            badgeTv.setTextColor(selected ? CupertinoUi.BRAND_INK : CupertinoUi.BG_WHITE);
        }
        if (selected) {
            checkTv.setBackground(CupertinoUi.rounded(act, CupertinoUi.BG_WHITE, 10f, 0, 0));
            checkTv.setText("✓");
            checkTv.setTextColor(CupertinoUi.BRAND);
            return;
        }
        checkTv.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.TRANSPARENT, 10f, dp(1.5f), CupertinoUi.BORDER_MUTED));
        checkTv.setText("");
    }

    void stopAnimations() {
        rootCard.stopAnimations();
    }

    private int dp(float val) {
        return CupertinoUi.dp(act, val);
    }
}
