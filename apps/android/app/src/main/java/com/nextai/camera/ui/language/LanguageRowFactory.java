package com.nextai.camera.ui.language;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextai.camera.CupertinoUi;
import com.nextai.camera.I18n;
import com.nextai.camera.WatermarkModel;
import com.photo.gps.timenow.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Reusable Cupertino Light view builders and filtering helpers for the 50-language pickers.
 * Enforces explicit LTR gravity on native language names so RTL scripts stay flush-left beside flags.
 */
final class LanguageRowFactory {

    interface OnLanguageSelected {
        void onSelected(I18n.LangItem item);
    }

    private LanguageRowFactory() {}

    static EditText createSearchBar(Activity act) {
        EditText et = new EditText(act);
        et.setTextSize(14f);
        et.setTextColor(CupertinoUi.INK_DARK);
        et.setHintTextColor(0xFF94A3B8);
        et.setBackground(CupertinoUi.rounded(act, CupertinoUi.BG_PILL, 10f, 0, 0));
        et.setPadding(dp(act, 14), dp(act, 8), dp(act, 14), dp(act, 8));
        et.setSingleLine(true);
        return et;
    }

    static void bindSearchWatcher(EditText searchEt, final String[] queryRef,
                                  final Runnable[] rebuildRef) {
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                queryRef[0] = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                if (rebuildRef[0] != null) rebuildRef[0].run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    static void populateList(Activity act, WatermarkModel model, LinearLayout listCol,
                             String query, boolean isOnboarding, final OnLanguageSelected handler) {
        listCol.removeAllViews();
        List<I18n.LangItem> items = isOnboarding ? buildOnboardingOrder() : buildStandardOrder();
        String defTag = I18n.tr(model, "default_tag");
        for (int i = 0; i < items.size(); i++) {
            final I18n.LangItem opt = items.get(i);
            if (!matchesQuery(opt, query)) continue;
            boolean sel = model != null && opt.code.equalsIgnoreCase(model.languageCode);
            LinearLayout row = buildLanguageRow(act, opt, sel, defTag, isOnboarding ? -1 : (i + 1));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    handler.onSelected(opt);
                }
            });
            listCol.addView(row);
            if (!isOnboarding) {
                View div = new View(act);
                div.setBackgroundColor(CupertinoUi.BORDER_SUBTLE);
                listCol.addView(div, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 1));
            }
        }
    }

    static LinearLayout buildStepDotsRow(Activity act, int activeIdx, int total) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < total; i++) {
            boolean active = (i == activeIdx);
            View dot = new View(act);
            dot.setBackground(CupertinoUi.rounded(
                    act, active ? CupertinoUi.BRAND : CupertinoUi.BORDER_EMPHASIZED, 4f, 0, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(act, active ? 22 : 7), dp(act, 7));
            lp.setMargins(dp(act, 3.5f), 0, dp(act, 3.5f), 0);
            row.addView(dot, lp);
        }
        return row;
    }

    static View buildBrandBadge(final Activity act, int sizeDp) {
        ImageView iv = new ImageView(act);
        iv.setImageResource(R.drawable.ic_nextai_launcher);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        com.nextai.camera.ui.share.MessagingShareHelper.applyFivePercentCornerClip(iv);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(act, sizeDp), dp(act, sizeDp)));
        return iv;
    }

    private static LinearLayout buildLanguageRow(Activity act, I18n.LangItem opt, boolean sel,
                                                 String defaultTag, int numberPrefix) {
        boolean isOnboarding = (numberPrefix < 0);
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        styleRowContainer(act, row, sel, isOnboarding, numberPrefix);

        View flagView = CupertinoUi.createCountryFlagView(act, opt.countryCode);
        LinearLayout.LayoutParams flLp = (LinearLayout.LayoutParams) flagView.getLayoutParams();
        flLp.setMargins(0, 0, dp(act, 10), 0);
        row.addView(flagView, flLp);

        row.addView(buildNameColumn(act, opt, sel, defaultTag, isOnboarding));
        addTrailingIndicator(act, row, sel, isOnboarding);
        return row;
    }

    private static void styleRowContainer(Activity act, LinearLayout row, boolean sel,
                                          boolean isOnboarding, int numberPrefix) {
        if (isOnboarding) {
            row.setPadding(dp(act, 14), dp(act, 12), dp(act, 14), dp(act, 12));
            row.setBackground(CupertinoUi.rounded(
                    act, sel ? CupertinoUi.BG_COOL : CupertinoUi.BG_WHITE, 12f,
                    dp(act, sel ? 1.5f : 1f),
                    sel ? CupertinoUi.BRAND : CupertinoUi.BORDER_SUBTLE));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.setMargins(0, 0, 0, dp(act, 8));
            row.setLayoutParams(rLp);
            return;
        }
        row.setPadding(dp(act, 10), dp(act, 12), dp(act, 10), dp(act, 12));
        row.setBackground(CupertinoUi.rounded(
                act, sel ? CupertinoUi.BG_COOL : CupertinoUi.BG_WHITE, 10f, 0, 0));
        TextView numTv = new TextView(act);
        numTv.setText(numberPrefix + ".");
        numTv.setTextSize(13f);
        numTv.setTextColor(CupertinoUi.INK_MUTED);
        row.addView(numTv, new LinearLayout.LayoutParams(
                dp(act, 28), ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static LinearLayout buildNameColumn(Activity act, I18n.LangItem opt, boolean sel,
                                                String defaultTag, boolean isOnboarding) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView n1 = new TextView(act);
        String suffix = "en".equalsIgnoreCase(opt.code) ? (" (" + defaultTag + ")") : "";
        n1.setText(opt.nativeName + suffix);
        n1.setTextSize(15.5f);
        n1.setTypeface((isOnboarding || sel) ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        n1.setTextColor(sel ? CupertinoUi.BRAND_INK : CupertinoUi.INK_DARK);
        applyLeftAlignment(n1);
        col.addView(n1, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView n2 = new TextView(act);
        n2.setText(opt.englishName + " • [" + opt.code.toUpperCase(Locale.US) + "]");
        n2.setTextSize(12f);
        n2.setTextColor(CupertinoUi.INK_MUTED);
        applyLeftAlignment(n2);
        col.addView(n2, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return col;
    }

    private static void applyLeftAlignment(TextView tv) {
        tv.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        if (Build.VERSION.SDK_INT >= 17) {
            tv.setTextDirection(View.TEXT_DIRECTION_LTR);
        }
    }

    private static void addTrailingIndicator(Activity act, LinearLayout row,
                                             boolean sel, boolean isOnboarding) {
        if (isOnboarding) {
            View radio = new View(act);
            radio.setBackground(CupertinoUi.rounded(
                    act, CupertinoUi.BG_WHITE, 12f,
                    dp(act, sel ? 6f : 1.5f),
                    sel ? CupertinoUi.BRAND : CupertinoUi.BORDER_EMPHASIZED));
            row.addView(radio, new LinearLayout.LayoutParams(dp(act, 22), dp(act, 22)));
        } else if (sel) {
            TextView chk = new TextView(act);
            chk.setText("✓");
            chk.setTextSize(18f);
            chk.setTypeface(Typeface.DEFAULT_BOLD);
            chk.setTextColor(CupertinoUi.BRAND_INK);
            row.addView(chk);
        }
    }

    private static List<I18n.LangItem> buildStandardOrder() {
        List<I18n.LangItem> list = new ArrayList<I18n.LangItem>(I18n.LANGUAGES.length);
        for (I18n.LangItem item : I18n.LANGUAGES) list.add(item);
        return list;
    }

    private static List<I18n.LangItem> buildOnboardingOrder() {
        List<I18n.LangItem> ordered = new ArrayList<I18n.LangItem>(I18n.LANGUAGES.length);
        for (I18n.LangItem item : I18n.LANGUAGES) {
            if ("en".equalsIgnoreCase(item.code) || "vi".equalsIgnoreCase(item.code)) {
                ordered.add(item);
            }
        }
        for (I18n.LangItem item : I18n.LANGUAGES) {
            if (!"en".equalsIgnoreCase(item.code) && !"vi".equalsIgnoreCase(item.code)) {
                ordered.add(item);
            }
        }
        return ordered;
    }

    private static boolean matchesQuery(I18n.LangItem opt, String query) {
        if (query == null || query.isEmpty()) return true;
        return opt.englishName.toLowerCase(Locale.US).contains(query)
                || opt.nativeName.toLowerCase(Locale.US).contains(query)
                || opt.code.toLowerCase(Locale.US).contains(query);
    }

    private static int dp(Activity act, float val) {
        return CupertinoUi.dp(act, val);
    }
}
