package com.nextai.camera.ui.language;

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
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.nextai.camera.CupertinoUi;
import com.nextai.camera.I18n;
import com.nextai.camera.MainActivity;
import com.nextai.camera.WatermarkModel;
import com.nextai.camera.ui.common.DialogInsetsHelper;
import com.photo.gps.timenow.R;

/**
 * Modular Cupertino Light language picker for both Onboarding Step 3 and Settings.
 * Updates visible dialog strings, MainActivity UI, and SharedPreferences immediately on selection.
 */
public final class LanguagePickerDialog {

    private static final String TAG = "LanguagePickerDialog";

    private LanguagePickerDialog() {}

    public static void showOnboarding(final Activity act, final WatermarkModel model,
                                      final Runnable onUpdate, final Runnable onBack,
                                      final Runnable onNext) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            Log.w(TAG, "Cannot show onboarding language picker: invalid activity");
            return;
        }
        I18n.init(act);
        final Dialog dlg = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(false);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_WHITE);
        root.setPadding(dp(act, 16), dp(act, 8), dp(act, 16), dp(act, 12));

        final TextView titleTv = new TextView(act);
        final TextView stepBadgeTv = new TextView(act);
        root.addView(buildOnboardingHeader(act, titleTv, stepBadgeTv));

        final TextView subTitleTv = new TextView(act);
        subTitleTv.setTextSize(13.5f);
        subTitleTv.setTextColor(CupertinoUi.INK_MUTED);
        subTitleTv.setPadding(0, dp(act, 6), 0, dp(act, 10));
        root.addView(subTitleTv);

        final EditText searchEt = LanguageRowFactory.createSearchBar(act);
        LinearLayout.LayoutParams seLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 42));
        seLp.setMargins(0, 0, 0, dp(act, 10));
        root.addView(searchEt, seLp);

        ScrollView scroll = new ScrollView(act);
        final LinearLayout listCol = new LinearLayout(act);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding(0, dp(act, 2), 0, dp(act, 8));
        scroll.addView(listCol);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scLp.setMargins(0, 0, 0, dp(act, 10));
        root.addView(scroll, scLp);

        final TextView continueBtn = new TextView(act);
        final Runnable refreshChrome = new Runnable() {
            @Override
            public void run() {
                titleTv.setText("  " + I18n.tr(model, "select_language"));
                stepBadgeTv.setText(I18n.tr(model, "step_3_of_4"));
                subTitleTv.setText(I18n.tr(model, "select_language_sub"));
                searchEt.setHint(I18n.tr(model, "search_language_hint"));
                continueBtn.setText(I18n.tr(model, "intro_continue"));
            }
        };

        final String[] queryRef = new String[]{""};
        final Runnable[] rebuildRef = new Runnable[1];
        rebuildRef[0] = new Runnable() {
            @Override
            public void run() {
                LanguageRowFactory.populateList(act, model, listCol, queryRef[0], true,
                        new LanguageRowFactory.OnLanguageSelected() {
                            @Override
                            public void onSelected(I18n.LangItem item) {
                                applySelection(act, model, item, onUpdate);
                                refreshChrome.run();
                                rebuildRef[0].run();
                            }
                        });
            }
        };

        LanguageRowFactory.bindSearchWatcher(searchEt, queryRef, rebuildRef);
        root.addView(buildOnboardingBottomCard(act, model, continueBtn, dlg, onUpdate, onNext));
        bindBackKey(dlg, onBack);

        refreshChrome.run();
        rebuildRef[0].run();
        dlg.setContentView(root);
        DialogInsetsHelper.applySystemBarInsets(act, dlg, root, CupertinoUi.BG_WHITE, true);
        dlg.show();
    }

    public static void showSelector(final Activity act, final WatermarkModel model,
                                    final Runnable onUpdate) {
        if (act == null || act.isFinishing() || act.isDestroyed()) {
            Log.w(TAG, "Cannot show language selector: invalid activity");
            return;
        }
        I18n.init(act);
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_WHITE);
        root.addView(buildSelectorHeader(act, model, dlg));

        final EditText searchEt = LanguageRowFactory.createSearchBar(act);
        searchEt.setHint(I18n.tr(model, "search_language_hint"));
        LinearLayout.LayoutParams seLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 40));
        seLp.setMargins(dp(act, 16), dp(act, 6), dp(act, 16), dp(act, 8));
        root.addView(searchEt, seLp);

        ScrollView scroll = new ScrollView(act);
        final LinearLayout listCol = new LinearLayout(act);
        listCol.setOrientation(LinearLayout.VERTICAL);
        listCol.setPadding(dp(act, 16), 0, dp(act, 16), dp(act, 24));
        scroll.addView(listCol);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final String[] queryRef = new String[]{""};
        final Runnable[] rebuildRef = new Runnable[1];
        rebuildRef[0] = new Runnable() {
            @Override
            public void run() {
                LanguageRowFactory.populateList(act, model, listCol, queryRef[0], false,
                        new LanguageRowFactory.OnLanguageSelected() {
                            @Override
                            public void onSelected(I18n.LangItem item) {
                                applySelection(act, model, item, onUpdate);
                                String msg = I18n.tr(model, "language") + ": " + item.nativeName;
                                Toast.makeText(act, msg, Toast.LENGTH_SHORT).show();
                                dlg.dismiss();
                            }
                        });
            }
        };

        LanguageRowFactory.bindSearchWatcher(searchEt, queryRef, rebuildRef);
        rebuildRef[0].run();

        dlg.setContentView(root);
        DialogInsetsHelper.applySystemBarInsets(act, dlg, root, CupertinoUi.BG_WHITE, true);
        dlg.show();
    }

    private static void applySelection(Activity act, WatermarkModel model,
                                       I18n.LangItem item, Runnable onUpdate) {
        if (model != null) {
            model.languageCode = item.code;
            model.saveState(act);
        }
        if (act instanceof MainActivity) {
            ((MainActivity) act).refreshLanguageUI();
        }
        if (onUpdate != null) {
            onUpdate.run();
        }
    }

    private static View buildOnboardingHeader(Activity act, TextView titleTv, TextView stepBadgeTv) {
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 44)));

        LinearLayout brandRow = new LinearLayout(act);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        brandRow.addView(LanguageRowFactory.buildBrandBadge(act, 30));

        titleTv.setTextSize(19f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_DARK);
        brandRow.addView(titleTv);

        RelativeLayout.LayoutParams brLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        brLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(brandRow, brLp);

        stepBadgeTv.setTextSize(12.5f);
        stepBadgeTv.setTypeface(Typeface.DEFAULT_BOLD);
        stepBadgeTv.setTextColor(CupertinoUi.INK_MUTED);
        stepBadgeTv.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_COOL, 14f, dp(act, 1), CupertinoUi.BORDER_SUBTLE));
        stepBadgeTv.setPadding(dp(act, 12), dp(act, 4), dp(act, 12), dp(act, 4));
        RelativeLayout.LayoutParams sbLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        sbLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(stepBadgeTv, sbLp);
        return topBar;
    }

    private static View buildSelectorHeader(Activity act, WatermarkModel model, final Dialog dlg) {
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setBackgroundColor(CupertinoUi.BG_WHITE);
        topBar.setPadding(dp(act, 14), 0, dp(act, 14), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52)));

        ImageView backIv = new ImageView(act);
        backIv.setImageResource(R.drawable.ic_back_ltr);
        CupertinoUi.applyDarkGrayIconTint(backIv);
        RelativeLayout.LayoutParams bLp = new RelativeLayout.LayoutParams(dp(act, 28), dp(act, 28));
        bLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        bLp.addRule(RelativeLayout.CENTER_VERTICAL);
        backIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(backIv, bLp);

        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "language") + " (" + I18n.LANGUAGES.length + ")");
        titleTv.setTextSize(17.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_PRIMARY);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        topBar.addView(titleTv, tLp);
        return topBar;
    }

    private static View buildOnboardingBottomCard(final Activity act, final WatermarkModel model,
                                                  TextView continueBtn, final Dialog dlg,
                                                  final Runnable onUpdate, final Runnable onNext) {
        LinearLayout bottomCard = new LinearLayout(act);
        bottomCard.setOrientation(LinearLayout.VERTICAL);
        bottomCard.setBackground(CupertinoUi.rounded(
                act, CupertinoUi.BG_WHITE, 18f, dp(act, 1), CupertinoUi.BORDER_SUBTLE));
        bottomCard.setPadding(dp(act, 16), dp(act, 12), dp(act, 16), dp(act, 14));
        bottomCard.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout dotsRow = LanguageRowFactory.buildStepDotsRow(act, 2, 4);
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drLp.setMargins(0, 0, 0, dp(act, 10));
        bottomCard.addView(dotsRow, drLp);

        continueBtn.setTextSize(16f);
        CupertinoUi.stylePrimaryBtn(act, continueBtn);
        continueBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        continueBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (model != null) model.saveState(act);
                if (act instanceof MainActivity) ((MainActivity) act).refreshLanguageUI();
                if (onUpdate != null) onUpdate.run();
                dlg.dismiss();
                if (onNext != null) onNext.run();
            }
        });
        bottomCard.addView(continueBtn);
        return bottomCard;
    }

    private static void bindBackKey(final Dialog dlg, final Runnable onBack) {
        dlg.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface dialog, int keyCode, KeyEvent event) {
                if (keyCode != KeyEvent.KEYCODE_BACK) return false;
                if (event.getAction() == KeyEvent.ACTION_UP && onBack != null) {
                    dlg.dismiss();
                    onBack.run();
                }
                return true;
            }
        });
    }

    private static int dp(Activity act, float val) {
        return CupertinoUi.dp(act, val);
    }
}
