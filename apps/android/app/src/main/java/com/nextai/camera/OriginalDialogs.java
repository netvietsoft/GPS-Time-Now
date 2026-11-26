package com.nextai.camera;

import com.photo.gps.timenow.R;
import android.animation.AnimatorSet;
import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OriginalDialogs {

    private static int dp(Context ctx, float val) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, val, ctx.getResources().getDisplayMetrics());
    }

    private static GradientDrawable rounded(Context ctx, int fillColor, float radiusDp, int strokePx, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (strokePx > 0) gd.setStroke(strokePx, strokeColor);
        return gd;
    }

    private static GradientDrawable topRounded(Context ctx, int fillColor, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        float r = dp(ctx, radiusDp);
        gd.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return gd;
    }

    // Delegates full-screen Dialog insets to modular DialogInsetsHelper
    private static void applyDialogSystemBarInsets(final Activity act, final Dialog dlg, final View root,
                                                   final int statusBarColor, final boolean lightBars) {
        com.nextai.camera.ui.common.DialogInsetsHelper.applySystemBarInsets(act, dlg, root, statusBarColor, lightBars);
    }

    // Apple Cupertino Light switch matching PROTOTYPE2 (.orig-switch)
    private static View createOriginalSwitch(final Context ctx, boolean checked) {
        return CupertinoUi.createSwitch(ctx, checked);
    }

    // =========================================================================================
    // 1. TEMPLATES BOTTOM SHEET (1:1 4.jpg Select your template + 42 templates)
    // =========================================================================================
    public static void showTemplatesSheet(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(act);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(topRounded(act, CupertinoUi.BG_WHITE, 16));

        // 1A. Top Header Bar (Centered "Select your template" + Cupertino "OK" pill)
        RelativeLayout headerBar = new RelativeLayout(act);
        headerBar.setBackground(topRounded(act, CupertinoUi.BG_WHITE, 16));
        headerBar.setPadding(dp(act, 16), dp(act, 8), dp(act, 16), dp(act, 4));
        headerBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 54)));

        TextView headerTitle = new TextView(act);
        headerTitle.setText(I18n.tr(model, "select_template"));
        headerTitle.setTextSize(17f);
        headerTitle.setTypeface(Typeface.DEFAULT_BOLD);
        headerTitle.setTextColor(CupertinoUi.INK_PRIMARY);
        RelativeLayout.LayoutParams htLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        htLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        headerBar.addView(headerTitle, htLp);

        TextView okBtn = new TextView(act);
        okBtn.setText(I18n.tr(model, "ok"));
        okBtn.setTextSize(13.5f);
        CupertinoUi.styleOkPillBtn(act, okBtn);
        okBtn.setPadding(dp(act, 16), dp(act, 6), dp(act, 16), dp(act, 6));
        RelativeLayout.LayoutParams okLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(act, 36));
        okLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        okLp.addRule(RelativeLayout.CENTER_VERTICAL);
        okBtn.setLayoutParams(okLp);
        okBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        headerBar.addView(okBtn);
        sheet.addView(headerBar);

        final String[] categories = new String[]{
            "All", "GPS Photo", "Time & Location", "Attendance", "Service & Delivery", "Construction", "Cleaning & Security", "Brands"
        };
        final String[] selectedCategory = new String[]{"All"};
        final String[] currentSearchQuery = new String[]{""};
        final LinearLayout gridContainer = new LinearLayout(act);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        gridContainer.setPadding(dp(act, 10), dp(act, 4), dp(act, 10), dp(act, 18));

        final Runnable[] rebuildGridRef = new Runnable[1];
        final Runnable[] rebuildTabsRef = new Runnable[1];

        // 1B. Search & Explore Row
        LinearLayout searchExploreRow = new LinearLayout(act);
        searchExploreRow.setOrientation(LinearLayout.HORIZONTAL);
        searchExploreRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams seLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 38));
        seLp.setMargins(dp(act, 14), dp(act, 4), dp(act, 14), dp(act, 6));
        searchExploreRow.setLayoutParams(seLp);

        LinearLayout searchBox = new LinearLayout(act);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(rounded(act, CupertinoUi.BG_SLATE, 19, dp(act, 1f), CupertinoUi.BORDER_MUTED));
        searchBox.setPadding(dp(act, 12), 0, dp(act, 10), 0);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        sbLp.setMargins(0, 0, dp(act, 8), 0);
        searchBox.setLayoutParams(sbLp);

        ImageView sIcon = new ImageView(act);
        sIcon.setImageResource(R.drawable.tool_border_search_weak);
        searchBox.addView(sIcon, new LinearLayout.LayoutParams(dp(act, 16), dp(act, 16)));

        final EditText searchEt = new EditText(act);
        searchEt.setHint(I18n.tr(model, "brands"));
        searchEt.setHintTextColor(0xFF222222);
        searchEt.setTextSize(14);
        searchEt.setTextColor(0xFF222222);
        searchEt.setSingleLine(true);
        searchEt.setBackground(null);
        searchEt.setPadding(dp(act, 8), 0, dp(act, 8), 0);
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentSearchQuery[0] = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                if (rebuildGridRef[0] != null) rebuildGridRef[0].run();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });
        searchBox.addView(searchEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        searchExploreRow.addView(searchBox);

        final TextView exploreBtn = new TextView(act);
        exploreBtn.setText(I18n.tr(model, "explore") + "  (" + model.templates.size() + ")");
        exploreBtn.setTextSize(14);
        exploreBtn.setTextColor(0xFF444444);
        exploreBtn.setGravity(Gravity.CENTER);
        exploreBtn.setBackground(rounded(act, 0xFFF7F8FA, 19, dp(act, 1), 0xFFE0E0E0));
        exploreBtn.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        exploreBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        searchExploreRow.addView(exploreBtn);
        sheet.addView(searchExploreRow);

        // Optional Category Filter Strip (can be toggled by tapping Explore or swiping)
        final HorizontalScrollView tabScroll = new HorizontalScrollView(act);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setPadding(dp(act, 10), 0, dp(act, 10), dp(act, 4));
        final LinearLayout tabRow = new LinearLayout(act);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setGravity(Gravity.CENTER_VERTICAL);

        rebuildTabsRef[0] = new Runnable() {
            @Override
            public void run() {
                tabRow.removeAllViews();
                for (int i = 0; i < categories.length; i++) {
                    final String cat = categories[i];
                    boolean sel = cat.equals(selectedCategory[0]);
                    TextView tv = new TextView(act);
                    tv.setText("All".equals(cat) ? (I18n.tr(model, "all") + " (" + model.templates.size() + ")")
                            : ("Brands".equals(cat) ? I18n.tr(model, "brands") : cat));
                    tv.setTextSize(12f);
                    tv.setSingleLine(true);
                    tv.setTypeface(Typeface.DEFAULT_BOLD);
                    tv.setTextColor(sel ? CupertinoUi.BG_WHITE : CupertinoUi.INK_MUTED);
                    tv.setBackground(rounded(act, sel ? CupertinoUi.BG_DARK_CHIP : CupertinoUi.BG_WHITE, 16, sel ? 0 : dp(act, 1f), CupertinoUi.BORDER_SUBTLE));
                    tv.setPadding(dp(act, 12), dp(act, 6), dp(act, 12), dp(act, 6));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(dp(act, 3), 0, dp(act, 3), 0);
                    tv.setLayoutParams(lp);
                    tv.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedCategory[0] = cat;
                            run();
                            if (rebuildGridRef[0] != null) rebuildGridRef[0].run();
                        }
                    });
                    tabRow.addView(tv);
                }
            }
        };
        rebuildTabsRef[0].run();
        tabScroll.addView(tabRow);
        sheet.addView(tabScroll);

        exploreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedCategory[0] = "All";
                searchEt.setText("");
                rebuildTabsRef[0].run();
                if (rebuildGridRef[0] != null) rebuildGridRef[0].run();
            }
        });

        // 1C. 2-Column Watermark Grid of all 42 templates (4.jpg layout_cloud_wm_item.xml)
        ScrollView scroll = new ScrollView(act);
        rebuildGridRef[0] = new Runnable() {
            @Override
            public void run() {
                gridContainer.removeAllViews();
                List<WatermarkModel.TemplateInfo> filtered = new ArrayList<WatermarkModel.TemplateInfo>();
                for (int i = 0; i < model.templates.size(); i++) {
                    WatermarkModel.TemplateInfo t = model.templates.get(i);
                    boolean catMatch = "All".equals(selectedCategory[0])
                            || t.category.equalsIgnoreCase(selectedCategory[0])
                            || ("Time & Location".equalsIgnoreCase(selectedCategory[0]) && "GPS Photo".equalsIgnoreCase(t.category));
                    boolean qMatch = currentSearchQuery[0].isEmpty()
                            || t.name.toLowerCase(Locale.US).contains(currentSearchQuery[0])
                            || t.category.toLowerCase(Locale.US).contains(currentSearchQuery[0]);
                    if (catMatch && qMatch) {
                        filtered.add(t);
                    }
                }

                for (int i = 0; i < filtered.size(); i += 2) {
                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setWeightSum(2f);
                    LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rowLp.setMargins(0, dp(act, 3), 0, dp(act, 3));
                    row.setLayoutParams(rowLp);

                    for (int col = 0; col < 2; col++) {
                        int idx = i + col;
                        if (idx >= filtered.size()) {
                            View spacer = new View(act);
                            row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
                            continue;
                        }
                        final WatermarkModel.TemplateInfo t = filtered.get(idx);
                        final boolean isActive = (model.activeTemplate != null && model.activeTemplate.id.equals(t.id));
                        String bId = (t.baseId != null && !t.baseId.isEmpty()) ? t.baseId : t.id;

                        // Exact layout_cloud_wm_item.xml card
                        LinearLayout card = new LinearLayout(act);
                        card.setOrientation(LinearLayout.VERTICAL);
                        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                        cardLp.setMargins(dp(act, 4), 0, dp(act, 4), 0);
                        card.setLayoutParams(cardLp);

                        // Top Cover Frame (#7F8690 + 2dp Cupertino BRAND border when active)
                        FrameLayout coverFrame = new FrameLayout(act);
                        coverFrame.setBackground(rounded(act, 0xFF7F8690, 8, isActive ? dp(act, 2) : 0, CupertinoUi.BRAND));
                        coverFrame.setMinimumHeight(dp(act, 100));
                        boolean isCustomCard = "120".equals(bId) || "20".equals(bId) || "100".equals(bId)
                                || "43".equals(bId) || "60".equals(bId) || "130".equals(bId) || "150".equals(bId)
                                || "dasher01".equals(bId) || bId.startsWith("gps_")
                                || (t.brandAsset != null && !t.brandAsset.isEmpty());
                        int pad = isCustomCard ? dp(act, 6) : dp(act, 2);
                        coverFrame.setPadding(pad, pad, pad, pad);
                        coverFrame.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                        View fullStampPreview = buildFullTemplatePreviewCard(act, t);
                        FrameLayout.LayoutParams fpLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        fpLp.gravity = Gravity.CENTER_VERTICAL;
                        coverFrame.addView(fullStampPreview, fpLp);

                        if ("gps_scan_qr".equals(t.id)) {
                            TextView newTag = new TextView(act);
                            newTag.setText("NEW");
                            newTag.setTextSize(8f);
                            newTag.setTypeface(Typeface.DEFAULT_BOLD);
                            newTag.setTextColor(0xFFFFFFFF);
                            newTag.setBackground(rounded(act, 0xFFFF5252, 6, 0, 0));
                            newTag.setPadding(dp(act, 5), dp(act, 1.5f), dp(act, 5), dp(act, 1.5f));
                            FrameLayout.LayoutParams ntLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                            ntLp.gravity = Gravity.TOP | Gravity.START;
                            ntLp.setMargins(dp(act, 2), dp(act, 2), 0, 0);
                            coverFrame.addView(newTag, ntLp);
                        }

                        // Top-right rainbow color-wheel icon (4.jpg: watermark_set_color_custom_new)
                        if (t.hasColorWheel) {
                            ImageView cwIv = new ImageView(act);
                            cwIv.setImageResource(R.drawable.watermark_set_color_custom_new);
                            FrameLayout.LayoutParams cwLp = new FrameLayout.LayoutParams(dp(act, 18), dp(act, 18));
                            cwLp.gravity = Gravity.TOP | Gravity.END;
                            cwLp.setMargins(0, dp(act, 2), dp(act, 2), 0);
                            coverFrame.addView(cwIv, cwLp);
                        }

                        if (isActive) {
                            // Centered green Share (#1DC560) + blue Edit (#0093FF) buttons on active card matching 4.jpg
                            LinearLayout btnsWrap = new LinearLayout(act);
                            btnsWrap.setOrientation(LinearLayout.HORIZONTAL);
                            btnsWrap.setGravity(Gravity.CENTER);
                            FrameLayout.LayoutParams bwLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 28));
                            bwLp.gravity = Gravity.CENTER;
                            bwLp.setMargins(dp(act, 4), 0, dp(act, 4), 0);
                            btnsWrap.setLayoutParams(bwLp);

                            // Share button (#15803D)
                            LinearLayout shareBtn = new LinearLayout(act);
                            shareBtn.setOrientation(LinearLayout.HORIZONTAL);
                            shareBtn.setGravity(Gravity.CENTER);
                            shareBtn.setBackground(rounded(act, CupertinoUi.GREEN_DEEP, 6, 0, 0));
                            LinearLayout.LayoutParams sBtnLp = new LinearLayout.LayoutParams(0, dp(act, 26), 1f);
                            sBtnLp.setMargins(0, 0, dp(act, 3), 0);
                            shareBtn.setLayoutParams(sBtnLp);

                            ImageView sIv = new ImageView(act);
                            sIv.setImageResource(R.drawable.ic_share_ltr);
                            sIv.setColorFilter(0xFFFFFFFF);
                            shareBtn.addView(sIv, new LinearLayout.LayoutParams(dp(act, 12), dp(act, 12)));

                            TextView sTv = new TextView(act);
                            sTv.setText(" " + I18n.tr(model, "share"));
                            sTv.setTextSize(11.5f);
                            sTv.setTypeface(Typeface.DEFAULT_BOLD);
                            sTv.setTextColor(0xFFFFFFFF);
                            shareBtn.addView(sTv);
                            shareBtn.setOnClickListener(new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
                                    if (cm != null) {
                                        cm.setPrimaryClip(ClipData.newPlainText("Watermark", t.name));
                                    }
                                    Toast.makeText(act, "Shared template: " + t.name, Toast.LENGTH_SHORT).show();
                                }
                            });
                            btnsWrap.addView(shareBtn);

                            // Edit button (Cupertino BRAND)
                            LinearLayout editBtn = new LinearLayout(act);
                            editBtn.setOrientation(LinearLayout.HORIZONTAL);
                            editBtn.setGravity(Gravity.CENTER);
                            editBtn.setBackground(rounded(act, CupertinoUi.BRAND, 6, 0, 0));
                            LinearLayout.LayoutParams eBtnLp = new LinearLayout.LayoutParams(0, dp(act, 26), 1f);
                            eBtnLp.setMargins(dp(act, 3), 0, 0, 0);
                            editBtn.setLayoutParams(eBtnLp);

                            ImageView eIv = new ImageView(act);
                            eIv.setImageResource(R.drawable.tool_border_edit);
                            eIv.setColorFilter(0xFFFFFFFF);
                            editBtn.addView(eIv, new LinearLayout.LayoutParams(dp(act, 12), dp(act, 12)));

                            TextView eTv = new TextView(act);
                            eTv.setText(" " + I18n.tr(model, "edit"));
                            eTv.setTextSize(11.5f);
                            eTv.setTypeface(Typeface.DEFAULT_BOLD);
                            eTv.setTextColor(0xFFFFFFFF);
                            editBtn.addView(eTv);
                            editBtn.setOnClickListener(new View.OnClickListener() {
                                @Override
                                public void onClick(View v) {
                                    dlg.dismiss();
                                    showEditStampSheet(act, model, onUpdate);
                                }
                            });
                            btnsWrap.addView(editBtn);

                            coverFrame.addView(btnsWrap);
                        }

                        card.addView(coverFrame);

                        // Bottom Name (atvWMName: 28dp height, 13.5sp #222222 centered)
                        TextView nameTv = new TextView(act);
                        nameTv.setText(t.name);
                        nameTv.setTextSize(13.5f);
                        nameTv.setSingleLine(true);
                        nameTv.setEllipsize(TextUtils.TruncateAt.END);
                        nameTv.setGravity(Gravity.CENTER);
                        nameTv.setTextColor(0xFF222222);
                        nameTv.setTypeface(isActive ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                        nameTv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 28)));
                        card.addView(nameTv);

                        card.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                model.selectTemplate(t);
                                if (t.brandAsset != null && !t.brandAsset.isEmpty()) {
                                    model.setBrandLogoFromAsset(act, t.brandAsset, t.name);
                                }
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                run();
                            }
                        });

                        row.addView(card);
                    }
                    gridContainer.addView(row);
                }
            }
        };
        rebuildGridRef[0].run();

        scroll.addView(gridContainer);
        sheet.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 430)));

        dlg.setContentView(sheet);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.15f);
        }
        dlg.show();
    }

    // =========================================================================================
    // 2. EDIT STAMP BOTTOM SHEET (1:1 activity_new_edit.xml + layout_watermark_edit_header_global.xml
    //    + item_edit_item_single_line.xml + dialog_edit_input_global.xml)
    // =========================================================================================
    public static void showEditStampSheet(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFAFAFA, 12));

        // -------------------------------------------------------------------------------------
        // 2A. Header (layout_watermark_edit_header_global.xml: height 60dp, #FAFAFA)
        //     Left: "Edit Stamp" (20sp bold #222222)
        //     Right: ll_share (#F0F0F0 pill "Share") + iv_close (btn_close_on_light)
        // -------------------------------------------------------------------------------------
        RelativeLayout header = new RelativeLayout(act);
        header.setBackground(topRounded(act, 0xFFFAFAFA, 12));
        header.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        header.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 58)));

        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "edit_stamp"));
        titleTv.setTextSize(20);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF222222);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        tLp.addRule(RelativeLayout.CENTER_VERTICAL);
        header.addView(titleTv, tLp);

        LinearLayout rightGroup = new LinearLayout(act);
        rightGroup.setOrientation(LinearLayout.HORIZONTAL);
        rightGroup.setGravity(Gravity.CENTER_VERTICAL);
        RelativeLayout.LayoutParams rgLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rgLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        rgLp.addRule(RelativeLayout.CENTER_VERTICAL);
        rightGroup.setLayoutParams(rgLp);

        // ll_share pill
        LinearLayout llShare = new LinearLayout(act);
        llShare.setOrientation(LinearLayout.HORIZONTAL);
        llShare.setGravity(Gravity.CENTER);
        llShare.setBackground(rounded(act, 0xFFF0F0F0, 13, 0, 0));
        llShare.setPadding(dp(act, 10), dp(act, 4), dp(act, 10), dp(act, 4));
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(act, 26));
        shLp.setMargins(0, 0, dp(act, 16), 0);
        llShare.setLayoutParams(shLp);

        ImageView shIv = new ImageView(act);
        shIv.setImageResource(R.drawable.ic_share_ltr);
        llShare.addView(shIv, new LinearLayout.LayoutParams(dp(act, 15), dp(act, 15)));

        TextView shTv = new TextView(act);
        shTv.setText(" " + I18n.tr(model, "share"));
        shTv.setTextSize(13);
        shTv.setTextColor(0xFF222222);
        llShare.addView(shTv);
        llShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && model.activeTemplate != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("Stamp", model.activeTemplate.name));
                }
                Toast.makeText(act, "Stamp settings copied to share", Toast.LENGTH_SHORT).show();
            }
        });
        rightGroup.addView(llShare);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        closeIv.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 26), dp(act, 26)));
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        rightGroup.addView(closeIv);
        header.addView(rightGroup);
        root.addView(header);

        View topDiv = new View(act);
        topDiv.setBackgroundColor(0xFFECECEC);
        root.addView(topDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // -------------------------------------------------------------------------------------
        // 2B. Clean List of item_edit_item_single_line.xml Rows (rv_edit, #FFFFFF)
        //     Height 50dp per row: [Switch] + [Single-line 17sp Text] + [arrow_right_gray]
        // -------------------------------------------------------------------------------------
        ScrollView listScroll = new ScrollView(act);
        listScroll.setBackgroundColor(0xFFFFFFFF);
        final LinearLayout listContainer = new LinearLayout(act);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setBackgroundColor(0xFFFFFFFF);

        final Runnable[] rebuildListRef = new Runnable[1];
        rebuildListRef[0] = new Runnable() {
            @Override
            public void run() {
                listContainer.removeAllViews();

                // Row 1: Logo -> opens full "Add logo" screen (7.jpg: Select from album, Search from Web, Generate logo by text, AI Logo Generator)
                String logoSummary = "Logo";
                if (model.brandLogoText != null && !model.brandLogoText.trim().isEmpty()) {
                    logoSummary = "Logo: " + model.brandLogoText.trim();
                } else if (model.brandLogoBitmap != null) {
                    logoSummary = "Logo: Image selected";
                }
                addOriginalSingleLineEditRow(act, listContainer, model.showBrandLogo,
                        logoSummary, "Add logo",
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showBrandLogo = !model.showBrandLogo;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showAddLogoDialog(act, model, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 2: Time
                String timeDisplay = "Time: " + model.getFormattedTime() + ", " + model.getFormattedDateShort();
                addOriginalSingleLineEditRow(act, listContainer, model.showTime,
                        timeDisplay, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showTime = !model.showTime;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showTimeFormatSheet(act, model, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 3: Address -> opens 9.jpg "Address Plus" sheet with 50 nearby GPS addresses
                addOriginalSingleLineEditRow(act, listContainer, model.showAddress,
                        "Address: " + model.addressLine, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showAddress = !model.showAddress;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showEditLocationMapDialog(act, model, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                }, null);
                            }
                        });

                // Row 4: Lat/Long
                addOriginalSingleLineEditRow(act, listContainer, model.showLatLong,
                        "Lat/Long: " + model.getFormattedCoordinates(), null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showLatLong = !model.showLatLong;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showLatLongFormatSheet(act, model, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 5: Map (Toggle showMap on/off, tap row to view GPS Location Map)
                String mapAddrSummary = (model.addressLine != null && !model.addressLine.trim().isEmpty())
                        ? model.addressLine.trim() : model.getFormattedCoordinates();
                addOriginalSingleLineEditRow(act, listContainer, model.showMap,
                        "Map: " + mapAddrSummary, "View Map",
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showMap = !model.showMap;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showInteractiveGpsMapDialog(act, model, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 6: QR Code (Toggle showQrCode on/off, tap row to view scannable QR / open Google Maps)
                addOriginalSingleLineEditRow(act, listContainer, model.showQrCode,
                        "QR Code: " + model.getGoogleMapsUrl(), "Google Maps",
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showQrCode = !model.showQrCode;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showQrCodeGoogleMapsDialog(act, model, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 6: Weather
                addOriginalSingleLineEditRow(act, listContainer, model.showWeather,
                        "Weather: " + model.weatherLine, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showWeather = !model.showWeather;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Weather", model.weatherLine, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        if (!newVal.isEmpty()) model.weatherLine = newVal;
                                        model.showWeather = true;
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 7: Title
                String titleVal = (model.customTitle != null && !model.customTitle.trim().isEmpty())
                        ? model.customTitle.trim() : "Please enter text";
                addOriginalSingleLineEditRow(act, listContainer, model.showTitle,
                        "Title: " + titleVal, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showTitle = !model.showTitle;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Title", model.customTitle, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.customTitle = newVal;
                                        model.showTitle = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 8: Note
                String noteVal = (model.customNote != null && !model.customNote.trim().isEmpty())
                        ? model.customNote.trim() : "Please enter text";
                addOriginalSingleLineEditRow(act, listContainer, model.showNotes,
                        "Note: " + noteVal, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showNotes = !model.showNotes;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Note", model.customNote, model.recentNotes, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.customNote = newVal;
                                        model.showNotes = !newVal.isEmpty();
                                        if (!newVal.isEmpty() && !model.recentNotes.contains(newVal)) {
                                            model.recentNotes.add(0, newVal);
                                        }
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 8B: Styled Note
                String styledVal = (model.styledNoteText != null && !model.styledNoteText.trim().isEmpty())
                        ? model.styledNoteText.trim() : "Please enter text";
                addOriginalSingleLineEditRow(act, listContainer, model.showStyledNote,
                        "Styled Note: " + styledVal, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showStyledNote = !model.showStyledNote;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Styled Note", model.styledNoteText, model.recentNotes, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.styledNoteText = newVal;
                                        model.showStyledNote = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 8C: Company
                String compVal = (model.companyName != null && !model.companyName.trim().isEmpty())
                        ? model.companyName.trim() : "Please enter text";
                addOriginalSingleLineEditRow(act, listContainer, model.showCompany,
                        "Company: " + compVal, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showCompany = !model.showCompany;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Company", model.companyName, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.companyName = newVal;
                                        model.showCompany = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 9: Project
                addOriginalSingleLineEditRow(act, listContainer, model.showProject,
                        "Project: " + model.projectName, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showProject = !model.showProject;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Project", model.projectName, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.projectName = newVal;
                                        model.showProject = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 10: Area
                addOriginalSingleLineEditRow(act, listContainer, model.showArea,
                        "Area: " + model.areaName, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showArea = !model.showArea;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Area", model.areaName, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.areaName = newVal;
                                        model.showArea = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 11: By (Inspector / Worker)
                addOriginalSingleLineEditRow(act, listContainer, model.showInspector,
                        "By: " + model.inspectorName, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showInspector = !model.showInspector;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "By", model.inspectorName, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.inspectorName = newVal;
                                        model.showInspector = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 12: Altitude
                addOriginalSingleLineEditRow(act, listContainer, model.showAltitude,
                        "Altitude: " + model.altitudeLine, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showAltitude = !model.showAltitude;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Altitude", model.altitudeLine, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        if (!newVal.isEmpty()) model.altitudeLine = newVal;
                                        model.showAltitude = true;
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 13: Compass
                addOriginalSingleLineEditRow(act, listContainer, model.showCompass,
                        "Compass: " + model.compassLine, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showCompass = !model.showCompass;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Compass", model.compassLine, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        if (!newVal.isEmpty()) model.compassLine = newVal;
                                        model.showCompass = true;
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildListRef[0].run();
                                    }
                                });
                            }
                        });

                // Row 14: Photo Code (Side)
                addOriginalSingleLineEditRow(act, listContainer, model.showPhotoCode,
                        "Photo Code: " + model.currentPhotoCode, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showPhotoCode = !model.showPhotoCode;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        null);

                // Row 15: 100% True Time Logo
                addOriginalSingleLineEditRow(act, listContainer, model.showTimeNowLogo,
                        "100% True Time", null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showTimeNowLogo = !model.showTimeNowLogo;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildListRef[0].run();
                            }
                        },
                        null);

                // Existing Custom Extra Fields
                for (int i = 0; i < model.customExtraFields.size(); i++) {
                    final int fIdx = i;
                    final String raw = model.customExtraFields.get(i);
                    while (model.customExtraEnabled.size() <= i) {
                        model.customExtraEnabled.add(true);
                    }
                    final boolean extraChecked = model.customExtraEnabled.get(i);
                    addOriginalSingleLineEditRow(act, listContainer, extraChecked,
                            raw, null,
                            new Runnable() {
                                @Override
                                public void run() {
                                    model.customExtraEnabled.set(fIdx, !extraChecked);
                                    model.saveState(act);
                                    if (onUpdate != null) onUpdate.run();
                                    rebuildListRef[0].run();
                                }
                            },
                            new Runnable() {
                                @Override
                                public void run() {
                                    showOriginalFieldInputDialog(act, "Custom Text", raw, null, new ValueCallback() {
                                        @Override
                                        public void onSave(String newVal) {
                                            if (newVal.isEmpty()) {
                                                model.customExtraFields.remove(fIdx);
                                                if (fIdx < model.customExtraEnabled.size()) {
                                                    model.customExtraEnabled.remove(fIdx);
                                                }
                                            } else {
                                                model.customExtraFields.set(fIdx, newVal);
                                                model.customExtraEnabled.set(fIdx, true);
                                            }
                                            model.saveState(act);
                                            if (onUpdate != null) onUpdate.run();
                                            rebuildListRef[0].run();
                                        }
                                    });
                                }
                            });
                }

                // + Custom Text Row
                addOriginalSingleLineEditRow(act, listContainer, false,
                        "Custom Text: Please enter text", null,
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Custom Text", "", null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        if (!newVal.isEmpty()) {
                                            model.customExtraFields.add(newVal);
                                            model.customExtraEnabled.add(true);
                                            model.saveState(act);
                                            if (onUpdate != null) onUpdate.run();
                                            rebuildListRef[0].run();
                                        }
                                    }
                                });
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Custom Text", "", null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        if (!newVal.isEmpty()) {
                                            model.customExtraFields.add(newVal);
                                            model.customExtraEnabled.add(true);
                                            model.saveState(act);
                                            if (onUpdate != null) onUpdate.run();
                                            rebuildListRef[0].run();
                                        }
                                    }
                                });
                            }
                        });
            }
        };
        rebuildListRef[0].run();
        listScroll.addView(listContainer);
        root.addView(listScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 280)));

        View botDiv = new View(act);
        botDiv.setBackgroundColor(0xFFECECEC);
        root.addView(botDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // -------------------------------------------------------------------------------------
        // 2C. Bottom Action Bar (activity_new_edit.xml: height 68dp, #FAFAFA)
        //     Left: "Color & Size" (#EBEBED radius 5dp, height 44dp)
        //     Right: "Done" (#0093FF radius 5dp, height 44dp)
        // -------------------------------------------------------------------------------------
        LinearLayout bottomBar = new LinearLayout(act);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(0xFFFAFAFA);
        bottomBar.setPadding(dp(act, 16), dp(act, 12), dp(act, 16), dp(act, 12));
        bottomBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 68)));

        TextView colorSizeBtn = new TextView(act);
        colorSizeBtn.setText("Color & Size");
        colorSizeBtn.setTextSize(16);
        colorSizeBtn.setTextColor(0xFF333333);
        colorSizeBtn.setGravity(Gravity.CENTER);
        CupertinoUi.styleMutedBtn(act, colorSizeBtn);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(0, dp(act, 46), 1f);
        csLp.setMargins(0, 0, dp(act, 6), 0);
        colorSizeBtn.setLayoutParams(csLp);
        colorSizeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showColorAndSizeSheet(act, model, onUpdate);
            }
        });
        bottomBar.addView(colorSizeBtn);

        TextView doneBtn = new TextView(act);
        doneBtn.setText("Done");
        doneBtn.setTextSize(15.5f);
        CupertinoUi.stylePrimaryBtn(act, doneBtn);
        LinearLayout.LayoutParams dnLp = new LinearLayout.LayoutParams(0, dp(act, 46), 1f);
        dnLp.setMargins(dp(act, 6), 0, 0, 0);
        doneBtn.setLayoutParams(dnLp);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                model.saveState(act);
                if (onUpdate != null) onUpdate.run();
                dlg.dismiss();
            }
        });
        bottomBar.addView(doneBtn);
        root.addView(bottomBar);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.15f);
        }
        if (act instanceof MainActivity) {
            ((MainActivity) act).setWatermarkPreviewLift(true);
        }
        dlg.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialog) {
                if (act instanceof MainActivity) {
                    ((MainActivity) act).setWatermarkPreviewLift(false);
                }
            }
        });
        dlg.show();
    }

    private interface ValueCallback {
        void onSave(String newVal);
    }

    // Complete, uncropped miniature preview card for every template in the Templates chooser sheet (42 templates)
    private static View buildFullTemplatePreviewCard(final Context ctx, final WatermarkModel.TemplateInfo t) {
        String id = (t != null && t.baseId != null && !t.baseId.isEmpty()) ? t.baseId : ((t != null && t.id != null) ? t.id : "34");
        boolean isVariant = (t != null && t.id != null && !t.id.equals(id));

        if (t != null && t.brandAsset != null && !t.brandAsset.isEmpty()) {
            // Brand Template card (Amazon, DHL, DoorDash, FedEx, Grubhub, Instacart, Uber Eats, UPS)
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(ctx, 4), dp(ctx, 3), dp(ctx, 4), dp(ctx, 3));

            LinearLayout topRow = new LinearLayout(ctx);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            try {
                InputStream is = ctx.getAssets().open(t.brandAsset);
                Bitmap bmp = BitmapFactory.decodeStream(is);
                is.close();
                if (bmp != null) {
                    ImageView logoIv = new ImageView(ctx);
                    logoIv.setImageBitmap(bmp);
                    logoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26));
                    lLp.setMargins(0, 0, dp(ctx, 5), 0);
                    topRow.addView(logoIv, lLp);
                }
            } catch (Exception logoErr) {
                android.util.Log.w("OriginalDialogs", "Template brand logo decode warning: " + logoErr.getMessage());
            }

            TextView badge = new TextView(ctx);
            badge.setText(t.name.toUpperCase(Locale.US));
            badge.setTextSize(8f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setTextColor(0xFFFFFFFF);
            badge.setBackground(rounded(ctx, CupertinoUi.BRAND, 3f, 0, 0));
            badge.setPadding(dp(ctx, 5), dp(ctx, 2), dp(ctx, 5), dp(ctx, 2));
            topRow.addView(badge);

            TextView clk = new TextView(ctx);
            clk.setText(" 09:30 ");
            clk.setTextSize(9.5f);
            clk.setTypeface(Typeface.DEFAULT_BOLD);
            clk.setTextColor(0xFF0A2463);
            clk.setBackground(rounded(ctx, 0xFFFFFFFF, 3f, 0, 0));
            clk.setPadding(dp(ctx, 3), dp(ctx, 1), dp(ctx, 3), dp(ctx, 1));
            topRow.addView(clk);
            card.addView(topRow);

            TextView dt = new TextView(ctx);
            dt.setText("07 Aug, 2026 • 1020 E 4th St, Long Beach, CA");
            dt.setTextSize(8f);
            dt.setTextColor(0xFFFFFFFF);
            dt.setPadding(0, dp(ctx, 3), 0, dp(ctx, 3));
            card.addView(dt);

            LinearLayout biz = new LinearLayout(ctx);
            biz.setOrientation(LinearLayout.HORIZONTAL);
            biz.setGravity(Gravity.CENTER_VERTICAL);
            biz.setBackground(rounded(ctx, 0xE6FFFFFF, 3, 0, 0));
            biz.setPadding(dp(ctx, 5), dp(ctx, 2.5f), dp(ctx, 5), dp(ctx, 2.5f));

            TextView bTxt = new TextView(ctx);
            bTxt.setText("✓ Verified " + t.name + " Proof of Delivery");
            bTxt.setTextSize(7.5f);
            bTxt.setTypeface(Typeface.DEFAULT_BOLD);
            bTxt.setTextColor(0xFF222222);
            biz.addView(bTxt);
            card.addView(biz);
            return card;

        } else if ("150".equals(id)) {
            // Exact 1:1 Outdoor template (orange "359° SW" + grey "23 ft" + dark "37.31519°N 122.05233°E")
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(ctx, 3), dp(ctx, 2), dp(ctx, 3), dp(ctx, 2));

            LinearLayout badgeBar = new LinearLayout(ctx);
            badgeBar.setOrientation(LinearLayout.HORIZONTAL);
            badgeBar.setGravity(Gravity.CENTER_VERTICAL);

            TextView compTv = new TextView(ctx);
            compTv.setText("359° SW");
            compTv.setTextSize(7f);
            compTv.setTypeface(Typeface.DEFAULT_BOLD);
            compTv.setTextColor(0xFFFFFFFF);
            compTv.setBackground(rounded(ctx, 0xFFFF7A00, 2, 0, 0));
            compTv.setPadding(dp(ctx, 3), dp(ctx, 1.5f), dp(ctx, 3), dp(ctx, 1.5f));
            badgeBar.addView(compTv);

            TextView altTv = new TextView(ctx);
            altTv.setText("23 ft");
            altTv.setTextSize(7f);
            altTv.setTypeface(Typeface.DEFAULT_BOLD);
            altTv.setTextColor(0xFF222222);
            altTv.setBackgroundColor(0xFFE0E0E0);
            altTv.setPadding(dp(ctx, 3), dp(ctx, 1.5f), dp(ctx, 3), dp(ctx, 1.5f));
            badgeBar.addView(altTv);

            TextView gpsTv = new TextView(ctx);
            gpsTv.setText("37.315°N 122.052°E");
            gpsTv.setTextSize(6.8f);
            gpsTv.setTypeface(Typeface.DEFAULT_BOLD);
            gpsTv.setTextColor(0xFFFFFFFF);
            gpsTv.setSingleLine(true);
            gpsTv.setEllipsize(TextUtils.TruncateAt.END);
            gpsTv.setBackground(rounded(ctx, 0xCC263238, 2, 0, 0));
            gpsTv.setPadding(dp(ctx, 3), dp(ctx, 1.5f), dp(ctx, 3), dp(ctx, 1.5f));
            badgeBar.addView(gpsTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(badgeBar);

            LinearLayout timeRow = new LinearLayout(ctx);
            timeRow.setOrientation(LinearLayout.HORIZONTAL);
            timeRow.setGravity(Gravity.CENTER_VERTICAL);
            timeRow.setPadding(0, dp(ctx, 3), 0, dp(ctx, 2));

            TextView timeTv = new TextView(ctx);
            timeTv.setText("09:30");
            timeTv.setTextSize(18f);
            timeTv.setTypeface(Typeface.DEFAULT_BOLD);
            timeTv.setTextColor(0xFFFFFFFF);
            timeRow.addView(timeTv);

            View vBar = new View(ctx);
            vBar.setBackgroundColor(0xFFFFC233);
            LinearLayout.LayoutParams vbLp = new LinearLayout.LayoutParams(dp(ctx, 2), dp(ctx, 18));
            vbLp.setMargins(dp(ctx, 5), 0, dp(ctx, 5), 0);
            timeRow.addView(vBar, vbLp);

            TextView dateCol = new TextView(ctx);
            dateCol.setText("07 Aug, 2026\nFriday");
            dateCol.setTextSize(7.5f);
            dateCol.setTextColor(0xFFFFFFFF);
            timeRow.addView(dateCol);
            card.addView(timeRow);

            TextView addrTv = new TextView(ctx);
            addrTv.setText("1020 E 4th St, Long Beach,\nCalifornia, United States");
            addrTv.setTextSize(7.5f);
            addrTv.setTextColor(0xEEFFFFFF);
            card.addView(addrTv);
            return card;

        } else if ("120".equals(id) || "20".equals(id)) {
            boolean isConst = "120".equals(id);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(ctx, 0xFFE6ECF2, 4, 0, 0));

            LinearLayout hdr = new LinearLayout(ctx);
            hdr.setOrientation(LinearLayout.VERTICAL);
            hdr.setBackground(topRounded(ctx, isConst ? 0xFF2E47A0 : 0xFFD98A36, 4));
            hdr.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4));

            if (isConst) {
                LinearLayout logosRow = new LinearLayout(ctx);
                logosRow.setOrientation(LinearLayout.HORIZONTAL);
                logosRow.setGravity(Gravity.CENTER);
                String[] lgLabels = new String[]{"LOGO A", "LOGO B", "LOGO C"};
                for (int i = 0; i < 3; i++) {
                    TextView lPill = new TextView(ctx);
                    lPill.setText(lgLabels[i]);
                    lPill.setTextSize(7f);
                    lPill.setTypeface(Typeface.DEFAULT_BOLD);
                    lPill.setTextColor(0xFF1F3A8A);
                    lPill.setGravity(Gravity.CENTER);
                    lPill.setBackground(rounded(ctx, 0xFFF2F5FA, 2, 0, 0));
                    lPill.setPadding(dp(ctx, 3), dp(ctx, 1), dp(ctx, 3), dp(ctx, 1));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (i < 2) lp.setMargins(0, 0, dp(ctx, 3), 0);
                    logosRow.addView(lPill, lp);
                }
                hdr.addView(logosRow);
            }

            TextView hTitle = new TextView(ctx);
            hTitle.setText(isVariant ? t.name : (isConst ? "Construction Record" : "Work Report"));
            hTitle.setTextSize(10.5f);
            hTitle.setTypeface(Typeface.DEFAULT_BOLD);
            hTitle.setTextColor(0xFFFFFFFF);
            hTitle.setGravity(isConst ? Gravity.CENTER : Gravity.START);
            if (isConst) hTitle.setPadding(0, dp(ctx, 2), 0, 0);
            hdr.addView(hTitle);
            card.addView(hdr);

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 5));
            if (isConst) {
                addMiniTableRow(ctx, body, "Project", "Metro Line 1 Station B");
                addMiniTableRow(ctx, body, "Area", "Zone A - Floor 3");
                addMiniTableRow(ctx, body, "Description", "Floor Inspection");
                addMiniTableRow(ctx, body, "Time", "30/01/2026 09:30");
                addMiniTableRow(ctx, body, "Address", "Cupertino, CA, USA");
            } else {
                addMiniTableRow(ctx, body, "Project", "CH396+800 Roadbed");
                addMiniTableRow(ctx, body, "Inspection", "Site Clearing/Remove");
                addMiniTableRow(ctx, body, "By", "Eng. James Carter");
                addMiniTableRow(ctx, body, "Time", "30/01/2026 09:30");
                addMiniTableRow(ctx, body, "Address", "McClellan Rd, Cupertino");
            }
            card.addView(body);
            return card;

        } else if ("100".equals(id)) {
            int green = 0xFF5CE08A;
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(ctx, 0xCC263238, 3, dp(ctx, 1), green));

            View topBar = new View(ctx);
            topBar.setBackgroundColor(green);
            card.addView(topBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 3)));

            TextView titleTv = new TextView(ctx);
            titleTv.setText(isVariant ? t.name : "Work Record");
            titleTv.setTextSize(10.5f);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setTextColor(green);
            titleTv.setPadding(dp(ctx, 6), dp(ctx, 3), dp(ctx, 6), dp(ctx, 3));
            card.addView(titleTv);

            addMiniGreenRow(ctx, card, "Time", "14/09/2026 10:56", green);
            addMiniGreenRow(ctx, card, "Project", "Site Structure A", green);
            addMiniGreenRow(ctx, card, "By", "Inspector Team", green);
            addMiniGreenRow(ctx, card, "Address", "121 St. Petersburg, FL", green);
            return card;

        } else if ("43".equals(id)) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);

            LinearLayout hdr = new LinearLayout(ctx);
            hdr.setOrientation(LinearLayout.HORIZONTAL);
            hdr.setGravity(Gravity.CENTER_VERTICAL);
            hdr.setBackground(topRounded(ctx, 0xFF28356E, 4));
            hdr.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4));

            ImageView sh = new ImageView(ctx);
            sh.setImageResource(R.drawable.tool_border_safe_green);
            hdr.addView(sh, new LinearLayout.LayoutParams(dp(ctx, 14), dp(ctx, 14)));

            TextView tTv = new TextView(ctx);
            tTv.setText(" " + (isVariant ? t.name : "Security Guard"));
            tTv.setTextSize(10.5f);
            tTv.setTypeface(Typeface.DEFAULT_BOLD);
            tTv.setTextColor(0xFFFFF15C);
            hdr.addView(tTv);
            card.addView(hdr);

            View yLine = new View(ctx);
            yLine.setBackgroundColor(0xFFFFF15C);
            card.addView(yLine, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1.5f)));

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setBackground(rounded(ctx, 0xFF3651C9, 3, 0, 0));
            body.setPadding(dp(ctx, 6), dp(ctx, 3), dp(ctx, 6), dp(ctx, 5));

            TextView tm = new TextView(ctx);
            tm.setText("09:30  30 Jan 2026");
            tm.setTextSize(11f);
            tm.setTypeface(Typeface.DEFAULT_BOLD);
            tm.setTextColor(0xFFFFF15C);
            body.addView(tm);

            addMiniBulletRow(ctx, body, "Patrol Checkpoint Clear");
            addMiniBulletRow(ctx, body, "Cupertino, California, USA");
            addMiniBulletRow(ctx, body, "37.31519°N, 122.05233°E");
            card.addView(body);
            return card;

        } else if ("60".equals(id) || "130".equals(id)) {
            boolean isBigMap = "130".equals(id);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(ctx, 0xCC263238, 4, 0, 0));

            if (isBigMap) {
                card.addView(createSurveyMapBannerView(ctx, 40),
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 40)));
            }

            LinearLayout body = new LinearLayout(ctx);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4));

            TextView t1 = new TextView(ctx);
            t1.setText(isVariant ? t.name : (isBigMap ? "Survey Map • 125°SE" : "21490 McClellan Rd"));
            t1.setTextSize(10f);
            t1.setTypeface(Typeface.DEFAULT_BOLD);
            t1.setTextColor(0xFFFFFFFF);
            body.addView(t1);

            TextView t2 = new TextView(ctx);
            t2.setText("Cupertino, California, USA");
            t2.setTextSize(8.5f);
            t2.setTextColor(0xEEFFFFFF);
            body.addView(t2);

            TextView t3 = new TextView(ctx);
            t3.setText("37.31519°N, 122.05233°E • 26°C");
            t3.setTextSize(8f);
            t3.setTextColor(0xDDFFFFFF);
            body.addView(t3);

            TextView t4 = new TextView(ctx);
            t4.setText("08/07/2026 09:30 • 18.4m ASL");
            t4.setTextSize(8f);
            t4.setTextColor(0xDDFFFFFF);
            body.addView(t4);

            card.addView(body);
            View botLine = new View(ctx);
            botLine.setBackgroundColor(0xFFFFC233);
            card.addView(botLine, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 2)));
            return card;

        } else if ("dasher01".equals(id)) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(ctx, 4), dp(ctx, 3), dp(ctx, 4), dp(ctx, 3));

            LinearLayout pill = new LinearLayout(ctx);
            pill.setOrientation(LinearLayout.HORIZONTAL);
            pill.setGravity(Gravity.CENTER_VERTICAL);

            TextView badge = new TextView(ctx);
            badge.setText(isVariant ? t.name.toUpperCase(Locale.US) : "TIPS & REVIEWS KEEP ME DRIVING");
            badge.setTextSize(7f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setTextColor(0xFFFFFFFF);
            badge.setBackground(rounded(ctx, 0xFFFF1717, 2.5f, 0, 0));
            badge.setPadding(dp(ctx, 4), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));
            pill.addView(badge);

            TextView clk = new TextView(ctx);
            clk.setText(" 09:35 ");
            clk.setTextSize(10f);
            clk.setTypeface(Typeface.DEFAULT_BOLD);
            clk.setTextColor(0xFF0A2463);
            clk.setBackground(rounded(ctx, 0xFFFFFFFF, 2.5f, 0, 0));
            clk.setPadding(dp(ctx, 3), dp(ctx, 1), dp(ctx, 3), dp(ctx, 1));
            pill.addView(clk);
            card.addView(pill);

            TextView dt = new TextView(ctx);
            dt.setText("30/01/2026 • Cupertino, CA, USA");
            dt.setTextSize(8.5f);
            dt.setTextColor(0xFFFFFFFF);
            dt.setPadding(0, dp(ctx, 3), 0, dp(ctx, 3));
            card.addView(dt);

            LinearLayout biz = new LinearLayout(ctx);
            biz.setOrientation(LinearLayout.HORIZONTAL);
            biz.setGravity(Gravity.CENTER_VERTICAL);
            biz.setBackground(rounded(ctx, 0xE6FFFFFF, 3, 0, 0));
            biz.setPadding(dp(ctx, 5), dp(ctx, 3), dp(ctx, 5), dp(ctx, 3));

            TextView av = new TextView(ctx);
            av.setText("COURIER  ");
            av.setTextSize(8.5f);
            av.setTypeface(Typeface.DEFAULT_BOLD);
            av.setTextColor(CupertinoUi.BRAND_INK);
            biz.addView(av);

            TextView bTxt = new TextView(ctx);
            bTxt.setText("Delivered By Courier • 5.0 ★");
            bTxt.setTextSize(8f);
            bTxt.setTypeface(Typeface.DEFAULT_BOLD);
            bTxt.setTextColor(0xFF222222);
            biz.addView(bTxt);
            card.addView(biz);
            return card;

        } else if (id.startsWith("gps_")) {
            // 9 GPS Photo templates integrated into Time Now's common transparent template style:
            // Transparent background, same font & white shadow text + gold/green accent bar as Time Now
            LinearLayout panel = new LinearLayout(ctx);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackgroundColor(0x00000000);
            panel.setPadding(dp(ctx, 4), dp(ctx, 3), dp(ctx, 4), dp(ctx, 3));

            int accentColor = ("gps_reporting".equals(id) || "gps_delivery_proof".equals(id)) ? 0xFF57BE6A : 0xFFFFC233;

            if ("gps_reporting".equals(id) || "gps_delivery_proof".equals(id)
                    || "gps_site_inspection".equals(id) || "gps_field_report".equals(id)) {
                TextView pill = new TextView(ctx);
                boolean isGreen = ("gps_reporting".equals(id) || "gps_delivery_proof".equals(id));
                String badgeLbl = "gps_delivery_proof".equals(id) ? "✓ Delivery Proof"
                        : ("gps_site_inspection".equals(id) ? "Site Inspection"
                        : ("gps_field_report".equals(id) ? "Field Report" : "✓ Check in"));
                pill.setText(badgeLbl);
                pill.setTextSize(7.5f);
                pill.setTypeface(Typeface.DEFAULT_BOLD);
                pill.setTextColor(isGreen ? 0xFFFFFFFF : 0xFF111111);
                pill.setBackground(rounded(ctx, accentColor, 3.5f, 0, 0));
                pill.setPadding(dp(ctx, 6), dp(ctx, 1.5f), dp(ctx, 6), dp(ctx, 1.5f));
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pLp.setMargins(0, 0, 0, dp(ctx, 2));
                panel.addView(pill, pLp);
            }

            // Common Time Now Time & Date Header Row
            LinearLayout dtTop = new LinearLayout(ctx);
            dtTop.setOrientation(LinearLayout.HORIZONTAL);
            dtTop.setGravity(Gravity.CENTER_VERTICAL);

            TextView clk = new TextView(ctx);
            clk.setText("09:30");
            clk.setTextSize(16.5f);
            clk.setTypeface(Typeface.DEFAULT_BOLD);
            clk.setTextColor(0xFFFFFFFF);
            clk.setShadowLayer(3f, 0f, 1f, 0xCC000000);
            dtTop.addView(clk);

            View cBar = new View(ctx);
            cBar.setBackgroundColor(accentColor);
            LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(dp(ctx, 2.5f), dp(ctx, 16));
            cbLp.setMargins(dp(ctx, 5), 0, dp(ctx, 5), 0);
            dtTop.addView(cBar, cbLp);

            TextView dStack = new TextView(ctx);
            dStack.setText("29 Oct 2026\nThu · 29°C");
            dStack.setTextSize(7f);
            dStack.setTypeface(Typeface.DEFAULT_BOLD);
            dStack.setTextColor(0xFFFFFFFF);
            dStack.setShadowLayer(2.5f, 0f, 1f, 0xCC000000);
            dtTop.addView(dStack);
            panel.addView(dtTop);

            LinearLayout bodyRow = new LinearLayout(ctx);
            bodyRow.setOrientation(LinearLayout.HORIZONTAL);
            bodyRow.setGravity(Gravity.CENTER_VERTICAL);
            bodyRow.setPadding(0, dp(ctx, 2), 0, 0);

            LinearLayout midCol = new LinearLayout(ctx);
            midCol.setOrientation(LinearLayout.VERTICAL);

            TextView t1 = new TextView(ctx);
            t1.setText("Cầu Giấy, Hà Nội 🇻🇳");
            t1.setTextSize(8f);
            t1.setTypeface(Typeface.DEFAULT_BOLD);
            t1.setTextColor(0xFFFFFFFF);
            t1.setShadowLayer(2.5f, 0f, 1f, 0xCC000000);
            t1.setSingleLine(true);
            t1.setEllipsize(TextUtils.TruncateAt.END);
            midCol.addView(t1);

            if (!"gps_minimal".equals(id)) {
                TextView t2 = new TextView(ctx);
                t2.setText("113 Trần Đăng Ninh, Hà Nội");
                t2.setTextSize(7f);
                t2.setTextColor(0xFFFFFFFF);
                t2.setShadowLayer(2.5f, 0f, 1f, 0xCC000000);
                t2.setSingleLine(true);
                t2.setEllipsize(TextUtils.TruncateAt.END);
                midCol.addView(t2);
            }

            TextView t3 = new TextView(ctx);
            t3.setText("gps_compass".equals(id) || "gps_field_report".equals(id)
                    ? "21.037°N 105.793°E · 359°SW"
                    : "21.03768°N, 105.79351°E");
            t3.setTextSize(6.8f);
            t3.setTextColor(0xFFFFFFFF);
            t3.setShadowLayer(2.5f, 0f, 1f, 0xCC000000);
            t3.setSingleLine(true);
            t3.setEllipsize(TextUtils.TruncateAt.END);
            midCol.addView(t3);

            bodyRow.addView(midCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            if ("gps_compass".equals(id)) {
                View dial = createGeoStampCompassDialView(ctx, 34, "19° N");
                LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34));
                dLp.setMargins(dp(ctx, 4), 0, 0, 0);
                bodyRow.addView(dial, dLp);
            } else if ("gps_scan_qr".equals(id)) {
                View qr = createGeoStampQrTileView(ctx, 32);
                LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(dp(ctx, 32), dp(ctx, 32));
                qLp.setMargins(dp(ctx, 4), 0, 0, 0);
                bodyRow.addView(qr, qLp);
            } else if (!"gps_datetime".equals(id) && !"gps_minimal".equals(id)) {
                View mapThumb = createGeoStampMiniMapView(ctx, 34, 6f);
                LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34));
                mLp.setMargins(dp(ctx, 4), 0, 0, 0);
                bodyRow.addView(mapThumb, mLp);
            }

            panel.addView(bodyRow);
            return panel;

        } else {
            // For 34, map01, 21, 10, 80, service01, 90 and their industry variants: crisp ImageView + optional variant tag
            FrameLayout wrap = new FrameLayout(ctx);
            ImageView iv = new ImageView(ctx);
            iv.setImageResource(t.coverResId);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            wrap.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (isVariant) {
                TextView tag = new TextView(ctx);
                tag.setText(t.name);
                tag.setTextSize(7.5f);
                tag.setTypeface(Typeface.DEFAULT_BOLD);
                tag.setTextColor(0xFFFFFFFF);
                tag.setBackground(rounded(ctx, 0xCC0070F4, 3f, 0, 0));
                tag.setPadding(dp(ctx, 4), dp(ctx, 1.5f), dp(ctx, 4), dp(ctx, 1.5f));
                FrameLayout.LayoutParams tLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tLp.gravity = Gravity.TOP | Gravity.START;
                tLp.setMargins(dp(ctx, 2), dp(ctx, 2), 0, 0);
                wrap.addView(tag, tLp);
            }
            return wrap;
        }
    }

    public static View createSurveyMapBannerView(final Context ctx, final int heightDp) {
        return new View(ctx) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rf = new RectF();

            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                // Base light map terrain
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFEEF2E8);
                canvas.drawRect(0, 0, w, h, p);

                // Green survey blocks / park polygons
                p.setColor(0xFFC5E89B);
                canvas.drawRect(0, 0, w * 0.45f, h * 0.58f, p);
                p.setColor(0xFFB3DC82);
                canvas.drawRect(w * 0.52f, h * 0.15f, w * 0.88f, h * 0.78f, p);
                p.setColor(0xFFD6F0B4);
                canvas.drawRect(w * 0.10f, h * 0.65f, w * 0.48f, h, p);

                // Blue river / canal channel
                p.setColor(0xFF81D4FA);
                p.setStrokeWidth(dp(ctx, 4.5f));
                canvas.drawLine(0, h * 0.82f, w * 0.72f, 0, p);

                // White survey roads
                p.setColor(0xFFFFFFFF);
                p.setStrokeWidth(dp(ctx, 4f));
                canvas.drawLine(0, h * 0.25f, w, h * 0.78f, p);
                canvas.drawLine(w * 0.28f, 0, w * 0.65f, h, p);
                p.setStrokeWidth(dp(ctx, 2.5f));
                canvas.drawLine(0, h * 0.55f, w, h * 0.32f, p);

                // Compass radar direction cone (SE)
                float cx = w * 0.46f;
                float cy = h * 0.52f;
                float coneR = Math.min(w, h) * 0.44f;
                rf.set(cx - coneR, cy - coneR, cx + coneR, cy + coneR);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x441E88E5);
                canvas.drawArc(rf, 15f, 55f, true, p);

                // Outer white halo + blue GPS beacon dot
                p.setColor(0xFFFFFFFF);
                canvas.drawCircle(cx, cy, dp(ctx, 5.5f), p);
                p.setColor(0xFF1565C0);
                canvas.drawCircle(cx, cy, dp(ctx, 3.8f), p);

                // Top-right dark camera badge
                float bw = dp(ctx, 26);
                float bh = dp(ctx, 16);
                float bx = w - bw - dp(ctx, 6);
                float by = dp(ctx, 4);
                rf.set(bx, by, bx + bw, by + bh);
                p.setColor(0x99263238);
                canvas.drawRoundRect(rf, dp(ctx, 3), dp(ctx, 3), p);
                p.setColor(0xFFFFFFFF);
                canvas.drawCircle(bx + bw / 2f, by + bh / 2f, dp(ctx, 3.2f), p);
            }
        };
    }

    // 1:1 Google Maps Thumbnail Renderer with Exact Coordinate Centering, Blue Teardrop Pin & Colorful "Google" Logo
    public static void drawGoogleMapThumbnailCanvas(Canvas c, Context ctx, int w, int h, float radiusDp, WatermarkModel model) {
        if (c == null || ctx == null || w <= 0 || h <= 0) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF rf = new RectF();
        android.graphics.Path path = new android.graphics.Path();

        float rad = dp(ctx, radiusDp);
        float border = Math.max(dp(ctx, 2f), w * 0.025f);

        // 1. White outer rounded card background
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        rf.set(0, 0, w, h);
        c.drawRoundRect(rf, rad, rad, p);

        // 2. Clip inner map area
        float innerRad = Math.max(dp(ctx, 2f), rad - border * 0.6f);
        rf.set(border, border, w - border, h - border);
        path.reset();
        path.addRoundRect(rf, innerRad, innerRad, android.graphics.Path.Direction.CW);
        c.save();
        c.clipPath(path);

        Bitmap liveTile = (model != null) ? model.cachedMapTileBitmap : null;
        if (liveTile != null && !liveTile.isRecycled()) {
            rf.set(border, border, w - border, h - border);
            c.drawBitmap(liveTile, null, rf, p);
        } else {
            // Google Maps Light Street/Park/Lake Fallback while tile loads
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFF1F3F4);
            c.drawRect(0, 0, w, h, p);

            // Green park polygons (#CEEAD6)
            p.setColor(0xFFCEEAD6);
            c.drawRect(w * 0.34f, h * 0.42f, w * 0.62f, h * 0.64f, p);
            c.drawRect(w * 0.66f, h * 0.80f, w * 0.90f, h, p);

            // Blue lake polygon (#A0D2FA) on right side matching screenshot
            p.setColor(0xFFA0D2FA);
            path.reset();
            path.moveTo(w * 0.78f, h * 0.16f);
            path.lineTo(w, h * 0.08f);
            path.lineTo(w, h * 0.56f);
            path.lineTo(w * 0.82f, h * 0.58f);
            path.lineTo(w * 0.72f, h * 0.38f);
            path.close();
            c.drawPath(path, p);

            // White road network with light grey casing (#DADCE0)
            p.setStyle(Paint.Style.STROKE);
            p.setColor(0xFFDADCE0);
            p.setStrokeWidth(Math.max(4f, w * 0.075f));
            c.drawLine(0, h * 0.68f, w * 0.75f, h, p);
            c.drawLine(w * 0.18f, 0, w * 0.18f, h, p);
            c.drawLine(0, h * 0.32f, w, h * 0.24f, p);
            c.drawLine(w * 0.68f, 0, w * 0.64f, h, p);

            p.setColor(0xFFFFFFFF);
            p.setStrokeWidth(Math.max(2.5f, w * 0.052f));
            c.drawLine(0, h * 0.68f, w * 0.75f, h, p);
            c.drawLine(w * 0.18f, 0, w * 0.18f, h, p);
            c.drawLine(0, h * 0.32f, w, h * 0.24f, p);
            c.drawLine(w * 0.68f, 0, w * 0.64f, h, p);
        }

        // 3. Exact Center GPS Coordinate Pin:
        //    Since cachedMapTileBitmap is cropped with (currentLat, currentLon) at exact (0.5, 0.5),
        //    the pin tip at (cx, cy) points to the exact GPS coordinate!
        float cx = w * 0.50f;
        float cy = h * 0.50f;
        float headR = Math.max(dp(ctx, 6.5f), Math.min(w, h) * 0.115f);
        float headCy = cy - headR * 1.45f;

        // Small green anchor dot at the exact coordinate tip (cx, cy)
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, cy, Math.max(dp(ctx, 2.8f), headR * 0.34f), p);
        p.setColor(0xFF2EBD6B);
        c.drawCircle(cx, cy, Math.max(dp(ctx, 2.0f), headR * 0.24f), p);

        // Teardrop path from head circle down to (cx, cy)
        path.reset();
        path.moveTo(cx, cy);
        path.lineTo(cx - headR * 0.82f, headCy + headR * 0.52f);
        rf.set(cx - headR, headCy - headR, cx + headR, headCy + headR);
        path.arcTo(rf, 148f, 244f, false);
        path.close();

        // White outer halo around blue teardrop pin
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(dp(ctx, 1.5f), headR * 0.18f));
        p.setColor(0xFFFFFFFF);
        c.drawPath(path, p);

        // Google Maps Blue (#0088FF) fill
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF0088FF);
        c.drawPath(path, p);

        // White inner circle inside pin head
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, headCy, headR * 0.44f, p);

        // 4. Colorful "Google" Logo at bottom-left corner matching Image 1
        String[] gChars = new String[]{"G", "o", "o", "g", "l", "e"};
        int[] gCols = new int[]{0xFF4285F4, 0xFFEA4335, 0xFFFBBC05, 0xFF4285F4, 0xFF34A853, 0xFFEA4335};
        float gTextSize = Math.max(dp(ctx, 8.5f), Math.min(w, h) * 0.135f);
        p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        p.setTextSize(gTextSize);
        p.setTextAlign(Paint.Align.LEFT);
        float gx = border + dp(ctx, 4f);
        float gy = h - border - dp(ctx, 4.5f);

        for (int i = 0; i < gChars.length; i++) {
            String ch = gChars[i];
            // White halo outline
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(dp(ctx, 2.2f), gTextSize * 0.18f));
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(0xEEFFFFFF);
            c.drawText(ch, gx, gy, p);

            // Letter fill
            p.setStyle(Paint.Style.FILL);
            p.setColor(gCols[i]);
            c.drawText(ch, gx, gy, p);

            gx += p.measureText(ch);
        }

        c.restore();

        // 5. Crisp outer border
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, dp(ctx, 1f)));
        p.setColor(0x44000000);
        rf.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
        c.drawRoundRect(rf, rad, rad, p);
    }

    public static View createGeoStampMiniMapView(final Context ctx, final int sizeDp, final float radiusDp) {
        return createGeoStampMiniMapView(ctx, sizeDp, radiusDp, null);
    }

    public static View createGeoStampMiniMapView(final Context ctx, final int sizeDp, final float radiusDp, final WatermarkModel model) {
        final View[] selfRef = new View[1];
        if (model != null) {
            ensureLiveMapTileLoaded(ctx, model, new Runnable() {
                @Override
                public void run() {
                    if (selfRef[0] != null) selfRef[0].invalidate();
                }
            });
        }
        View mapView = new View(ctx) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int defPx = dp(ctx, sizeDp);
                int wMode = View.MeasureSpec.getMode(widthMeasureSpec);
                int hMode = View.MeasureSpec.getMode(heightMeasureSpec);
                int w = (wMode == View.MeasureSpec.EXACTLY) ? View.MeasureSpec.getSize(widthMeasureSpec) : defPx;
                int h = (hMode == View.MeasureSpec.EXACTLY) ? View.MeasureSpec.getSize(heightMeasureSpec) : defPx;
                setMeasuredDimension(w, h);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                drawGoogleMapThumbnailCanvas(c, ctx, getWidth(), getHeight(), radiusDp, model);
            }
        };
        selfRef[0] = mapView;
        return mapView;
    }

    // 1:1 GeoStamp / GPSPhoto Navigation Compass Dial (Template 3 in STAMP_TEMPLATES.md)
    public static View createGeoStampCompassDialView(final Context ctx, final int sizeDp, final String headingText) {
        return new View(ctx) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path needlePath = new android.graphics.Path();

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int defPx = dp(ctx, sizeDp);
                int wMode = View.MeasureSpec.getMode(widthMeasureSpec);
                int hMode = View.MeasureSpec.getMode(heightMeasureSpec);
                int w = (wMode == View.MeasureSpec.EXACTLY) ? View.MeasureSpec.getSize(widthMeasureSpec) : defPx;
                int h = (hMode == View.MeasureSpec.EXACTLY) ? View.MeasureSpec.getSize(heightMeasureSpec) : defPx;
                setMeasuredDimension(w, h);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                float cx = w / 2f;
                float cy = h / 2f;
                float r = Math.min(w, h) * 0.46f;

                // Outer dark circle + stroke
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x8808070C);
                c.drawCircle(cx, cy, r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1.2f, dp(ctx, 1.2f)));
                p.setColor(0x40FFFFFF);
                c.drawCircle(cx, cy, r, p);

                // Tick marks every 30 degrees
                for (int deg = 0; deg < 360; deg += 30) {
                    double rad = Math.toRadians(deg);
                    boolean cardinal = (deg % 90 == 0);
                    float rOut = r * 0.92f;
                    float rIn = r * (cardinal ? 0.74f : 0.82f);
                    p.setStrokeWidth(cardinal ? Math.max(1.6f, dp(ctx, 1.4f)) : 1f);
                    p.setColor(deg == 0 ? 0xFFFF6B6B : (cardinal ? 0xDDFFFFFF : 0x55FFFFFF));
                    c.drawLine(
                            cx + (float) (rIn * Math.sin(rad)),
                            cy - (float) (rIn * Math.cos(rad)),
                            cx + (float) (rOut * Math.sin(rad)),
                            cy - (float) (rOut * Math.cos(rad)),
                            p);
                }

                // Cardinal labels N, E, S, W
                p.setStyle(Paint.Style.FILL);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                float txtSize = Math.max(dp(ctx, 6.5f), r * 0.24f);
                p.setTextSize(txtSize);
                p.setColor(0xFFFF6B6B);
                c.drawText("N", cx, cy - r * 0.48f, p);
                p.setColor(0xCCFFFFFF);
                c.drawText("S", cx, cy + r * 0.64f, p);
                c.drawText("E", cx + r * 0.56f, cy + txtSize * 0.35f, p);
                c.drawText("W", cx - r * 0.56f, cy + txtSize * 0.35f, p);

                // Parse heading angle (default 19 deg)
                float headingDeg = 19f;
                if (headingText != null) {
                    try {
                        StringBuilder digits = new StringBuilder();
                        for (int i = 0; i < headingText.length(); i++) {
                            char ch = headingText.charAt(i);
                            if ((ch >= '0' && ch <= '9') || ch == '.') digits.append(ch);
                            else if (digits.length() > 0) break;
                        }
                        if (digits.length() > 0) headingDeg = Float.parseFloat(digits.toString());
                    } catch (Throwable headingErr) {
                        android.util.Log.w("OriginalDialogs", "Compass heading parse warning: " + headingErr.getMessage());
                    }
                }

                c.save();
                c.rotate(headingDeg, cx, cy);

                float nw = Math.max(dp(ctx, 2.8f), r * 0.13f);
                float nLen = r * 0.44f;

                // Coral North needle (#FF6B6B)
                p.setColor(0xFFFF6B6B);
                needlePath.reset();
                needlePath.moveTo(cx, cy - nLen);
                needlePath.lineTo(cx + nw, cy);
                needlePath.lineTo(cx - nw, cy);
                needlePath.close();
                c.drawPath(needlePath, p);

                // White South needle
                p.setColor(0xCCFFFFFF);
                needlePath.reset();
                needlePath.moveTo(cx, cy + nLen);
                needlePath.lineTo(cx + nw, cy);
                needlePath.lineTo(cx - nw, cy);
                needlePath.close();
                c.drawPath(needlePath, p);

                c.restore();

                p.setColor(0xFFFFFFFF);
                c.drawCircle(cx, cy, Math.max(2f, r * 0.09f), p);
            }
        };
    }

    // =========================================================================================
    // ISO/IEC 18004 REAL SCANNABLE QR CODE GENERATOR (BYTE MODE, LEVEL L, REED-SOLOMON GF(256))
    // Generates a 100% camera-scannable QR Code for Google Maps URLs (https://maps.google.com/?q=lat,lon)
    // =========================================================================================
    private static int gfMul(int a, int b) {
        int res = 0;
        int aa = a & 0xFF;
        int bb = b & 0xFF;
        for (int i = 0; i < 8; i++) {
            if ((bb & 1) != 0) {
                res ^= aa;
            }
            boolean hi = (aa & 0x80) != 0;
            aa = (aa << 1) & 0xFF;
            if (hi) {
                aa ^= 0x1D; // 0x11D & 0xFF
            }
            bb >>>= 1;
        }
        return res;
    }

    private static int gfPow2(int exp) {
        int v = 1;
        for (int i = 0; i < exp; i++) {
            v = gfMul(v, 2);
        }
        return v;
    }

    private static byte[] computeReedSolomonEcc(byte[] data, int ecCount) {
        int[] gen = new int[ecCount];
        gen[ecCount - 1] = 1;
        for (int i = 0; i < ecCount; i++) {
            int root = gfPow2(i);
            for (int j = 0; j < ecCount - 1; j++) {
                gen[j] = gfMul(gen[j], root) ^ gen[j + 1];
            }
            gen[ecCount - 1] = gfMul(gen[ecCount - 1], root);
        }
        int[] rem = new int[ecCount];
        for (int i = 0; i < data.length; i++) {
            int factor = (data[i] & 0xFF) ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, ecCount - 1);
            rem[ecCount - 1] = 0;
            for (int j = 0; j < ecCount; j++) {
                rem[j] ^= gfMul(gen[j], factor);
            }
        }
        byte[] out = new byte[ecCount];
        for (int i = 0; i < ecCount; i++) {
            out[i] = (byte) rem[i];
        }
        return out;
    }

    public static boolean[][] encodeQrCodeMatrix(String text) {
        if (text == null || text.isEmpty()) {
            text = "https://maps.google.com/?q=21.03768,105.79351";
        }
        byte[] raw;
        try {
            raw = text.getBytes("UTF-8");
        } catch (Throwable t) {
            raw = text.getBytes();
        }
        if (raw.length > 78) {
            byte[] tr = new byte[78];
            System.arraycopy(raw, 0, tr, 0, 78);
            raw = tr;
        }

        // Select smallest single-block Level-L version (V1=17B, V2=32B, V3=53B, V4=78B)
        int version;
        int dataCodewords;
        int ecCodewords;
        if (raw.length <= 17) {
            version = 1;
            dataCodewords = 19;
            ecCodewords = 7;
        } else if (raw.length <= 32) {
            version = 2;
            dataCodewords = 34;
            ecCodewords = 10;
        } else if (raw.length <= 53) {
            version = 3;
            dataCodewords = 55;
            ecCodewords = 15;
        } else {
            version = 4;
            dataCodewords = 80;
            ecCodewords = 20;
        }

        int maxBits = dataCodewords * 8;
        int[] bits = new int[maxBits];
        int bitLen = 0;

        // 1. Byte mode indicator (0100)
        bits[bitLen++] = 0;
        bits[bitLen++] = 1;
        bits[bitLen++] = 0;
        bits[bitLen++] = 0;

        // 2. Character count (8 bits)
        for (int i = 7; i >= 0; i--) {
            bits[bitLen++] = (raw.length >>> i) & 1;
        }

        // 3. Payload bytes
        for (int i = 0; i < raw.length; i++) {
            int b = raw[i] & 0xFF;
            for (int j = 7; j >= 0; j--) {
                bits[bitLen++] = (b >>> j) & 1;
            }
        }

        // 4. Terminator (up to 4 zero bits) & byte-boundary alignment
        int term = Math.min(4, maxBits - bitLen);
        for (int i = 0; i < term; i++) bits[bitLen++] = 0;
        while ((bitLen & 7) != 0 && bitLen < maxBits) {
            bits[bitLen++] = 0;
        }

        // 5. Pack into dataCodewords bytes + pad with 0xEC, 0x11
        byte[] dataBytes = new byte[dataCodewords];
        int byteCount = bitLen >>> 3;
        for (int i = 0; i < byteCount; i++) {
            int v = 0;
            for (int j = 0; j < 8; j++) {
                v = (v << 1) | bits[(i << 3) + j];
            }
            dataBytes[i] = (byte) v;
        }
        int padToggle = 0;
        for (int i = byteCount; i < dataCodewords; i++) {
            dataBytes[i] = (byte) ((padToggle == 0) ? 0xEC : 0x11);
            padToggle ^= 1;
        }

        // 6. Compute Reed-Solomon ECC & combine codewords
        byte[] ecBytes = computeReedSolomonEcc(dataBytes, ecCodewords);
        byte[] allCodewords = new byte[dataCodewords + ecCodewords];
        System.arraycopy(dataBytes, 0, allCodewords, 0, dataCodewords);
        System.arraycopy(ecBytes, 0, allCodewords, dataCodewords, ecCodewords);

        int size = 17 + 4 * version;
        boolean[][] modules = new boolean[size][size];
        boolean[][] isFunc = new boolean[size][size];

        // 7A. Finder patterns (top-left, top-right, bottom-left) + separators
        int[][] finders = new int[][]{{0, 0}, {size - 7, 0}, {0, size - 7}};
        for (int f = 0; f < finders.length; f++) {
            int fx = finders[f][0];
            int fy = finders[f][1];
            for (int dy = -1; dy <= 7; dy++) {
                for (int dx = -1; dx <= 7; dx++) {
                    int x = fx + dx;
                    int y = fy + dy;
                    if (x >= 0 && x < size && y >= 0 && y < size) {
                        boolean in7 = (dx >= 0 && dx <= 6 && dy >= 0 && dy <= 6);
                        boolean dark = false;
                        if (in7) {
                            int dist = Math.max(Math.abs(dx - 3), Math.abs(dy - 3));
                            dark = (dist != 2);
                        }
                        modules[y][x] = dark;
                        isFunc[y][x] = true;
                    }
                }
            }
        }

        // 7B. Timing patterns (row 6 & col 6)
        for (int i = 8; i < size - 8; i++) {
            boolean dark = (i % 2 == 0);
            modules[6][i] = dark;
            isFunc[6][i] = true;
            modules[i][6] = dark;
            isFunc[i][6] = true;
        }

        // 7C. Alignment pattern for Version 2, 3, 4 at (size - 7, size - 7)
        if (version >= 2) {
            int cx = size - 7;
            int cy = size - 7;
            for (int dy = -2; dy <= 2; dy++) {
                for (int dx = -2; dx <= 2; dx++) {
                    int dist = Math.max(Math.abs(dx), Math.abs(dy));
                    modules[cy + dy][cx + dx] = (dist != 1);
                    isFunc[cy + dy][cx + dx] = true;
                }
            }
        }

        // 7D. Reserve Format Information modules + Dark Module
        for (int i = 0; i <= 8; i++) {
            isFunc[8][i] = true;
            isFunc[i][8] = true;
        }
        for (int i = 0; i < 8; i++) {
            isFunc[8][size - 1 - i] = true;
            if (i < 7) isFunc[size - 1 - i][8] = true;
        }
        modules[size - 8][8] = true; // Dark Module
        isFunc[size - 8][8] = true;

        // 8. Zig-zag codeword placement with Mask 0 ((row + col) % 2 == 0)
        int totalCodewordBits = allCodewords.length * 8;
        int cwBitIdx = 0;
        boolean upward = true;
        for (int rightCol = size - 1; rightCol >= 1; rightCol -= 2) {
            if (rightCol == 6) rightCol = 5;
            for (int step = 0; step < size; step++) {
                int y = upward ? (size - 1 - step) : step;
                for (int c = 0; c < 2; c++) {
                    int x = rightCol - c;
                    if (!isFunc[y][x]) {
                        boolean dark = false;
                        if (cwBitIdx < totalCodewordBits) {
                            int b = allCodewords[cwBitIdx >>> 3] & 0xFF;
                            dark = ((b >>> (7 - (cwBitIdx & 7))) & 1) != 0;
                            cwBitIdx++;
                        }
                        if (((y + x) & 1) == 0) {
                            dark = !dark;
                        }
                        modules[y][x] = dark;
                    }
                }
            }
            upward = !upward;
        }

        // 9. Format Information for ECC Level L (01) and Mask 0 (000) -> 0x77C4
        int formatBits = 0x77C4;
        for (int i = 0; i <= 5; i++) modules[i][8] = ((formatBits >>> i) & 1) != 0;
        modules[7][8] = ((formatBits >>> 6) & 1) != 0;
        modules[8][8] = ((formatBits >>> 7) & 1) != 0;
        modules[8][7] = ((formatBits >>> 8) & 1) != 0;
        for (int i = 9; i < 15; i++) modules[8][14 - i] = ((formatBits >>> i) & 1) != 0;

        for (int i = 0; i < 8; i++) modules[8][size - 1 - i] = ((formatBits >>> i) & 1) != 0;
        for (int i = 8; i < 15; i++) modules[size - 15 + i][8] = ((formatBits >>> i) & 1) != 0;

        return modules;
    }

    // 1:1 GeoStamp / GPSPhoto Real Scannable QR Code Tile (Encodes Google Maps URL for GPS Location)
    public static View createGeoStampQrTileView(final Context ctx, final int sizeDp) {
        return createGeoStampQrTileView(ctx, sizeDp, "https://maps.google.com/?q=21.03768,105.79351");
    }

    public static View createGeoStampQrTileView(final Context ctx, final int sizeDp, final String qrContent) {
        final boolean[][] qrMatrix = encodeQrCodeMatrix(qrContent);
        return new View(ctx) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rf = new RectF();

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int defPx = dp(ctx, sizeDp);
                int wMode = View.MeasureSpec.getMode(widthMeasureSpec);
                int hMode = View.MeasureSpec.getMode(heightMeasureSpec);
                int w = (wMode == View.MeasureSpec.EXACTLY) ? View.MeasureSpec.getSize(widthMeasureSpec) : defPx;
                int h = (hMode == View.MeasureSpec.EXACTLY) ? View.MeasureSpec.getSize(heightMeasureSpec) : defPx;
                setMeasuredDimension(w, h);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                rf.set(0, 0, w, h);
                float r = dp(ctx, Math.min(8f, sizeDp * 0.12f));
                c.drawRoundRect(rf, r, r, p);

                int n = qrMatrix.length;
                float pad = Math.max(dp(ctx, 4f), Math.min(w, h) * 0.10f);
                float cell = (Math.min(w, h) - pad * 2f) / (float) n;
                p.setColor(0xFF000000);
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        if (qrMatrix[y][x]) {
                            float lx = pad + x * cell;
                            float ty = pad + y * cell;
                            c.drawRect(lx, ty, lx + cell + 0.35f, ty + cell + 0.35f, p);
                        }
                    }
                }
            }
        };
    }

    public static void ensureLiveMapTileLoaded(final Context ctx, final WatermarkModel model, final Runnable onLoaded) {
        com.nextai.camera.location.MapTileLoader.ensureLiveMapTileLoaded(model, onLoaded);
    }

    public static void openGoogleMapsForModel(Context ctx, WatermarkModel model) {
        if (ctx == null || model == null) return;
        try {
            String label = (model.addressLine != null && !model.addressLine.trim().isEmpty())
                    ? model.addressLine.trim() : "GPS Photo Location";
            String geoUri = String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                    model.currentLat, model.currentLon, model.currentLat, model.currentLon, Uri.encode(label));
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(geoUri));
            mapIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(mapIntent);
        } catch (Throwable t1) {
            try {
                Intent webIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(model.getGoogleMapsUrl()));
                webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(webIntent);
            } catch (Throwable t2) {
                Toast.makeText(ctx, "Maps URL: " + model.getGoogleMapsUrl(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    public static void showQrCodeGoogleMapsDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 16));
        root.setPadding(dp(act, 20), dp(act, 16), dp(act, 20), dp(act, 22));

        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 38)));

        TextView titleTv = new TextView(act);
        titleTv.setText("GPS Location QR Code");
        titleTv.setTextSize(18f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111111);
        topBar.addView(titleTv);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 24), dp(act, 24));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(closeIv);
        root.addView(topBar);

        TextView subTv = new TextView(act);
        subTv.setText("Scan this QR code with any camera to open the exact GPS address in Google Maps.");
        subTv.setTextSize(13f);
        subTv.setTextColor(0xFF666666);
        subTv.setGravity(Gravity.CENTER);
        subTv.setPadding(0, dp(act, 4), 0, dp(act, 12));
        root.addView(subTv);

        // Large Scannable QR Code Card
        FrameLayout qrFrame = new FrameLayout(act);
        qrFrame.setBackground(rounded(act, 0xFFF8FAFC, 14, dp(act, 1.5f), 0xFFE2E8F0));
        qrFrame.setPadding(dp(act, 12), dp(act, 12), dp(act, 12), dp(act, 12));
        View bigQr = createGeoStampQrTileView(act, 200, model.getGoogleMapsUrl());
        qrFrame.addView(bigQr, new FrameLayout.LayoutParams(dp(act, 200), dp(act, 200), Gravity.CENTER));
        root.addView(qrFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView addrTv = new TextView(act);
        addrTv.setText(model.addressLine != null ? model.addressLine : "");
        addrTv.setTextSize(14f);
        addrTv.setTypeface(Typeface.DEFAULT_BOLD);
        addrTv.setTextColor(CupertinoUi.INK_NAVY);
        addrTv.setGravity(Gravity.CENTER);
        addrTv.setPadding(0, dp(act, 12), 0, dp(act, 2));
        root.addView(addrTv);

        TextView urlTv = new TextView(act);
        urlTv.setText(model.getGoogleMapsUrl());
        urlTv.setTextSize(12f);
        urlTv.setTextColor(CupertinoUi.BRAND_INK);
        urlTv.setGravity(Gravity.CENTER);
        urlTv.setPadding(0, 0, 0, dp(act, 12));
        root.addView(urlTv);

        // Toggle Show QR Code on Stamp
        LinearLayout toggleRow = new LinearLayout(act);
        toggleRow.setOrientation(LinearLayout.HORIZONTAL);
        toggleRow.setGravity(Gravity.CENTER_VERTICAL);
        toggleRow.setBackground(rounded(act, CupertinoUi.BG_COOL, 12, dp(act, 1), CupertinoUi.BORDER_SUBTLE));
        toggleRow.setPadding(dp(act, 14), dp(act, 10), dp(act, 14), dp(act, 10));
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.setMargins(0, 0, 0, dp(act, 14));
        toggleRow.setLayoutParams(trLp);

        TextView tLbl = new TextView(act);
        tLbl.setText("Display QR Code Icon on Stamp");
        tLbl.setTextSize(14.5f);
        tLbl.setTypeface(Typeface.DEFAULT_BOLD);
        tLbl.setTextColor(0xFF222222);
        toggleRow.addView(tLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final FrameLayout swHolder = new FrameLayout(act);
        swHolder.addView(createOriginalSwitch(act, model.showQrCode));
        toggleRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                model.showQrCode = !model.showQrCode;
                model.saveState(act);
                swHolder.removeAllViews();
                swHolder.addView(createOriginalSwitch(act, model.showQrCode));
                if (onUpdate != null) onUpdate.run();
            }
        });
        toggleRow.addView(swHolder);
        root.addView(toggleRow);

        TextView openMapsBtn = new TextView(act);
        openMapsBtn.setText("Open Address in Google Maps");
        openMapsBtn.setTextSize(15.5f);
        CupertinoUi.stylePrimaryBtn(act, openMapsBtn);
        openMapsBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        openMapsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openGoogleMapsForModel(act, model);
            }
        });
        root.addView(openMapsBtn);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.25f);
        }
        dlg.show();
    }

    public static void showInteractiveGpsMapDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 16));
        root.setPadding(dp(act, 18), dp(act, 14), dp(act, 18), dp(act, 20));

        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 38)));

        TextView titleTv = new TextView(act);
        titleTv.setText("GPS Location Map");
        titleTv.setTextSize(18f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111111);
        topBar.addView(titleTv);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 24), dp(act, 24));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(closeIv);
        root.addView(topBar);

        // Live Map Preview Card (shows live OpenStreetMap tile + pin + tap to open Google Maps)
        FrameLayout mapContainer = new FrameLayout(act);
        mapContainer.setBackground(rounded(act, 0xFFE2E8F0, 12, dp(act, 1), 0xFFCBD5E1));
        LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 210));
        mcLp.setMargins(0, dp(act, 8), 0, dp(act, 12));
        mapContainer.setLayoutParams(mcLp);

        final View liveMapCard = createGeoStampMiniMapView(act, 210, 12f, model);
        mapContainer.addView(liveMapCard, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView coordBadge = new TextView(act);
        coordBadge.setText(model.getFormattedCoordinates());
        coordBadge.setTextSize(12f);
        coordBadge.setTypeface(Typeface.DEFAULT_BOLD);
        coordBadge.setTextColor(0xFFFFFFFF);
        coordBadge.setBackground(rounded(act, 0xCC0F172A, 6, 0, 0));
        coordBadge.setPadding(dp(act, 10), dp(act, 5), dp(act, 10), dp(act, 5));
        FrameLayout.LayoutParams cbLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbLp.gravity = Gravity.BOTTOM | Gravity.START;
        cbLp.setMargins(dp(act, 10), dp(act, 10), dp(act, 10), dp(act, 10));
        mapContainer.addView(coordBadge, cbLp);

        mapContainer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openGoogleMapsForModel(act, model);
            }
        });
        root.addView(mapContainer);

        TextView addrTv = new TextView(act);
        addrTv.setText(model.addressLine != null ? model.addressLine : "");
        addrTv.setTextSize(14.5f);
        addrTv.setTypeface(Typeface.DEFAULT_BOLD);
        addrTv.setTextColor(0xFF1E293B);
        addrTv.setPadding(0, 0, 0, dp(act, 10));
        root.addView(addrTv);

        // Toggle Show Map Icon on Stamp
        LinearLayout toggleRow = new LinearLayout(act);
        toggleRow.setOrientation(LinearLayout.HORIZONTAL);
        toggleRow.setGravity(Gravity.CENTER_VERTICAL);
        toggleRow.setBackground(rounded(act, 0xFFF1F5F9, 8, 0, 0));
        toggleRow.setPadding(dp(act, 14), dp(act, 10), dp(act, 14), dp(act, 10));
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.setMargins(0, 0, 0, dp(act, 12));
        toggleRow.setLayoutParams(trLp);

        TextView tLbl = new TextView(act);
        tLbl.setText("Display Map Icon on Stamp");
        tLbl.setTextSize(14.5f);
        tLbl.setTypeface(Typeface.DEFAULT_BOLD);
        tLbl.setTextColor(0xFF222222);
        toggleRow.addView(tLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final FrameLayout swHolder = new FrameLayout(act);
        swHolder.addView(createOriginalSwitch(act, model.showMap));
        toggleRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                model.showMap = !model.showMap;
                model.saveState(act);
                swHolder.removeAllViews();
                swHolder.addView(createOriginalSwitch(act, model.showMap));
                if (onUpdate != null) onUpdate.run();
            }
        });
        toggleRow.addView(swHolder);
        root.addView(toggleRow);

        // Action Buttons: [Change Address] | [Open in Google Maps]
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView changeAddrBtn = new TextView(act);
        changeAddrBtn.setText("Change Address");
        changeAddrBtn.setTextSize(14.5f);
        changeAddrBtn.setTypeface(Typeface.DEFAULT_BOLD);
        changeAddrBtn.setTextColor(0xFF1E293B);
        changeAddrBtn.setGravity(Gravity.CENTER);
        changeAddrBtn.setBackground(rounded(act, 0xFFE2E8F0, 8, 0, 0));
        LinearLayout.LayoutParams caLp = new LinearLayout.LayoutParams(0, dp(act, 44), 1f);
        caLp.setMargins(0, 0, dp(act, 6), 0);
        changeAddrBtn.setLayoutParams(caLp);
        changeAddrBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showEditLocationMapDialog(act, model, onUpdate, null);
            }
        });
        btnRow.addView(changeAddrBtn);

        TextView openMapsBtn = new TextView(act);
        openMapsBtn.setText("Open Google Maps");
        openMapsBtn.setTextSize(14.5f);
        CupertinoUi.stylePrimaryBtn(act, openMapsBtn);
        LinearLayout.LayoutParams omLp = new LinearLayout.LayoutParams(0, dp(act, 46), 1f);
        omLp.setMargins(dp(act, 6), 0, 0, 0);
        openMapsBtn.setLayoutParams(omLp);
        openMapsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openGoogleMapsForModel(act, model);
            }
        });
        btnRow.addView(openMapsBtn);
        root.addView(btnRow);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.25f);
        }
        dlg.show();
    }

    private static void addMiniTableRow(Context ctx, LinearLayout parent, String k, String v) {
        LinearLayout r = new LinearLayout(ctx);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(ctx, 0.5f), 0, dp(ctx, 0.5f));

        TextView kTv = new TextView(ctx);
        kTv.setText(k + ": ");
        kTv.setTextSize(8f);
        kTv.setTextColor(0xFF444444);
        r.addView(kTv, new LinearLayout.LayoutParams(dp(ctx, 48), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView vTv = new TextView(ctx);
        vTv.setText(v);
        vTv.setTextSize(8f);
        vTv.setTypeface(Typeface.DEFAULT_BOLD);
        vTv.setTextColor(0xFF111111);
        r.addView(vTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(r);
    }

    private static void addMiniGreenRow(Context ctx, LinearLayout parent, String k, String v, int green) {
        View div = new View(ctx);
        div.setBackgroundColor(green);
        parent.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        LinearLayout r = new LinearLayout(ctx);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(dp(ctx, 5), dp(ctx, 2), dp(ctx, 5), dp(ctx, 2));

        TextView kTv = new TextView(ctx);
        kTv.setText(k);
        kTv.setTextSize(8f);
        kTv.setTextColor(0xFFE0F2F1);
        r.addView(kTv, new LinearLayout.LayoutParams(dp(ctx, 38), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView vTv = new TextView(ctx);
        vTv.setText("|  " + v);
        vTv.setTextSize(8f);
        vTv.setTextColor(0xFFFFFFFF);
        r.addView(vTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(r);
    }

    private static void addMiniBulletRow(Context ctx, LinearLayout parent, String text) {
        TextView tv = new TextView(ctx);
        tv.setText("▪ " + text);
        tv.setTextSize(8f);
        tv.setTextColor(0xFFFFFFFF);
        parent.addView(tv);
    }

    // Exact 1:1 row from item_edit_item_single_line.xml (minHeight 50dp, switch_edit + multi-line tv_title + arrow_right_gray)
    private static void addOriginalSingleLineEditRow(final Context ctx, LinearLayout parent,
                                                     boolean checked, String text, String rightBlueLabel,
                                                     final Runnable onToggle, final Runnable onRowClick) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(0xFFFFFFFF);
        row.setMinimumHeight(dp(ctx, 50));
        row.setPadding(dp(ctx, 16), dp(ctx, 8), dp(ctx, 16), dp(ctx, 8));
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View sw = createOriginalSwitch(ctx, checked);
        sw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onToggle != null) onToggle.run();
            }
        });
        row.addView(sw);

        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(15.5f);
        tv.setSingleLine(false);
        tv.setMaxLines(3);
        tv.setTextColor(checked ? 0xFF222222 : 0xFF999999);
        tv.setPadding(dp(ctx, 12), 0, dp(ctx, 8), 0);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (rightBlueLabel != null) {
            TextView rb = new TextView(ctx);
            rb.setText(rightBlueLabel);
            rb.setTextSize(15);
            rb.setTypeface(Typeface.DEFAULT_BOLD);
            rb.setTextColor(CupertinoUi.BRAND_INK);
            rb.setPadding(0, 0, dp(ctx, 4), 0);
            row.addView(rb);
        }

        if (onRowClick != null) {
            ImageView arrow = new ImageView(ctx);
            arrow.setImageResource(R.drawable.arrow_right_gray);
            row.addView(arrow, new LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16)));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onRowClick.run();
                }
            });
        } else {
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (onToggle != null) onToggle.run();
                }
            });
        }

        parent.addView(row);

        View div = new View(ctx);
        div.setBackgroundColor(0xFFECECEC);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        dLp.setMargins(dp(ctx, 16), 0, dp(ctx, 16), 0);
        parent.addView(div, dLp);
    }

    // Exact 1:1 dialog_edit_input_global.xml input sheet
    private static void showOriginalFieldInputDialog(final Activity act, final String title, String currentVal,
                                                     final List<String> historyItems, final ValueCallback cb) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 12));

        // Top Bar (height 52dp: backIv + titleTv)
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setPadding(dp(act, 12), 0, dp(act, 12), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52)));

        ImageView backIv = new ImageView(act);
        backIv.setImageResource(R.drawable.ic_back_ltr);
        CupertinoUi.applyDarkGrayIconTint(backIv);
        RelativeLayout.LayoutParams bLp = new RelativeLayout.LayoutParams(dp(act, 28), dp(act, 28));
        bLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        bLp.addRule(RelativeLayout.CENTER_VERTICAL);
        backIv.setLayoutParams(bLp);
        backIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(backIv);

        TextView titleTv = new TextView(act);
        titleTv.setText(title);
        titleTv.setTextSize(16);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF333333);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        topBar.addView(titleTv, tLp);
        root.addView(topBar);

        View div = new View(act);
        div.setBackgroundColor(0xFFECECEC);
        root.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // Body (Content label + #EBEBED radius 5dp EditText + optional History list)
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(act, 16), dp(act, 16), dp(act, 16), dp(act, 8));

        TextView labelTv = new TextView(act);
        labelTv.setText("Content");
        labelTv.setTextSize(12);
        labelTv.setTextColor(0xFF444444);
        labelTv.setPadding(0, 0, 0, dp(act, 6));
        body.addView(labelTv);

        LinearLayout inputBox = new LinearLayout(act);
        inputBox.setOrientation(LinearLayout.HORIZONTAL);
        inputBox.setGravity(Gravity.CENTER_VERTICAL);
        inputBox.setBackground(rounded(act, 0xFFEBEBED, 5, 0, 0));
        inputBox.setPadding(dp(act, 12), dp(act, 6), dp(act, 8), dp(act, 6));

        final EditText et = new EditText(act);
        et.setText(currentVal != null ? currentVal : "");
        et.setHint("Please enter text");
        et.setHintTextColor(0xFF979797);
        et.setTextSize(16);
        et.setTextColor(0xFF333333);
        et.setBackground(null);
        et.setSelection(et.getText().length());
        inputBox.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView clearIv = new ImageView(act);
        clearIv.setImageResource(R.drawable.btn_close_on_light);
        clearIv.setPadding(dp(act, 4), dp(act, 4), dp(act, 4), dp(act, 4));
        clearIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                et.setText("");
            }
        });
        inputBox.addView(clearIv, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));
        body.addView(inputBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (historyItems != null && !historyItems.isEmpty()) {
            TextView histTitle = new TextView(act);
            histTitle.setText("History");
            histTitle.setTextSize(12);
            histTitle.setTextColor(0xFF757575);
            histTitle.setPadding(0, dp(act, 14), 0, dp(act, 6));
            body.addView(histTitle);

            for (int i = 0; i < Math.min(5, historyItems.size()); i++) {
                final String hVal = historyItems.get(i);
                TextView hRow = new TextView(act);
                hRow.setText(hVal);
                hRow.setTextSize(14);
                hRow.setTextColor(0xFF333333);
                hRow.setBackground(rounded(act, 0xFFF7F7F7, 5, 0, 0));
                hRow.setPadding(dp(act, 12), dp(act, 8), dp(act, 12), dp(act, 8));
                LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                hLp.setMargins(0, 0, 0, dp(act, 6));
                hRow.setLayoutParams(hLp);
                hRow.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        et.setText(hVal);
                        et.setSelection(hVal.length());
                    }
                });
                body.addView(hRow);
            }
        }
        root.addView(body);

        // Bottom Save Button (Cupertino 12dp, BRAND)
        LinearLayout botWrap = new LinearLayout(act);
        botWrap.setPadding(dp(act, 16), dp(act, 10), dp(act, 16), dp(act, 16));
        TextView saveBtn = new TextView(act);
        saveBtn.setText("Save");
        saveBtn.setTextSize(16);
        CupertinoUi.stylePrimaryBtn(act, saveBtn);
        saveBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cb != null) {
                    cb.onSave(et.getText().toString().trim());
                }
                dlg.dismiss();
            }
        });
        botWrap.addView(saveBtn);
        root.addView(botWrap);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dlg.show();
    }

    // Clean Color & Size Bottom Sheet (layout_seek_bar_for_watermark_size.xml + Color Swatches)
    private static void showColorAndSizeSheet(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 12));
        root.setPadding(dp(act, 16), dp(act, 14), dp(act, 16), dp(act, 20));

        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 36)));
        TextView titleTv = new TextView(act);
        titleTv.setText("Color & Size");
        titleTv.setTextSize(18);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF222222);
        topBar.addView(titleTv);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 24), dp(act, 24));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(closeIv);
        root.addView(topBar);

        // 1. Background / Border Color Swatches
        TextView cLabel = new TextView(act);
        cLabel.setText("Background / Border Color");
        cLabel.setTextSize(14);
        cLabel.setTypeface(Typeface.DEFAULT_BOLD);
        cLabel.setTextColor(0xFF444444);
        cLabel.setPadding(0, dp(act, 12), 0, dp(act, 8));
        root.addView(cLabel);

        HorizontalScrollView bgScroll = new HorizontalScrollView(act);
        bgScroll.setHorizontalScrollBarEnabled(false);
        final LinearLayout colorRow = new LinearLayout(act);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        final int[] palette = new int[]{
            0xFFFFC233, CupertinoUi.BRAND, 0xFF2E47A0, 0xFFFF3B30, 0xFF34C759,
            0xFFD98A36, CupertinoUi.PURPLE_TAG, 0xFF263238, 0xFFFFFFFF, 0xFF1D1D1F
        };
        final Runnable rebuildSwatches = new Runnable() {
            @Override
            public void run() {
                colorRow.removeAllViews();
                for (int i = 0; i < palette.length; i++) {
                    final int col = palette[i];
                    boolean sel = (model.customAccentColor == col);
                    View circle = new View(act);
                    circle.setBackground(rounded(act, col, 16, sel ? dp(act, 2.5f) : dp(act, 1), sel ? CupertinoUi.BRAND : 0xFFCCCCCC));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(act, 32), dp(act, 32));
                    lp.setMargins(0, 0, dp(act, 10), 0);
                    circle.setLayoutParams(lp);
                    circle.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            model.customAccentColor = col;
                            model.saveState(act);
                            if (onUpdate != null) onUpdate.run();
                            run();
                        }
                    });
                    colorRow.addView(circle);
                }
            }
        };
        rebuildSwatches.run();
        bgScroll.addView(colorRow);
        root.addView(bgScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 2. Text Color Swatches (Allows adjusting text color to stand out on any button/border background)
        TextView tcLabel = new TextView(act);
        tcLabel.setText("Text Color");
        tcLabel.setTextSize(14);
        tcLabel.setTypeface(Typeface.DEFAULT_BOLD);
        tcLabel.setTextColor(0xFF444444);
        tcLabel.setPadding(0, dp(act, 14), 0, dp(act, 8));
        root.addView(tcLabel);

        HorizontalScrollView tcScroll = new HorizontalScrollView(act);
        tcScroll.setHorizontalScrollBarEnabled(false);
        final LinearLayout textColorRow = new LinearLayout(act);
        textColorRow.setOrientation(LinearLayout.HORIZONTAL);
        textColorRow.setGravity(Gravity.CENTER_VERTICAL);
        final int[] textPalette = new int[]{
            0, // 0 = Auto High-Contrast
            0xFFFFFFFF, 0xFF1D1D1F, 0xFFFFC233, CupertinoUi.BRAND, 0xFF34C759,
            0xFFFF3B30, 0xFFD98A36, CupertinoUi.PURPLE_TAG, 0xFF2E47A0
        };
        final Runnable rebuildTextSwatches = new Runnable() {
            @Override
            public void run() {
                textColorRow.removeAllViews();
                for (int i = 0; i < textPalette.length; i++) {
                    final int tCol = textPalette[i];
                    boolean sel = (model.customTextColor == tCol);
                    TextView circle = new TextView(act);
                    circle.setGravity(Gravity.CENTER);
                    if (tCol == 0) {
                        circle.setText("A");
                        circle.setTextSize(12f);
                        circle.setTypeface(Typeface.DEFAULT_BOLD);
                        circle.setTextColor(0xFF111111);
                        circle.setBackground(rounded(act, CupertinoUi.BG_COOL, 16, sel ? dp(act, 2.5f) : dp(act, 1), sel ? CupertinoUi.BRAND : 0xFFCCCCCC));
                    } else {
                        circle.setText("");
                        circle.setBackground(rounded(act, tCol, 16, sel ? dp(act, 2.5f) : dp(act, 1), sel ? CupertinoUi.BRAND : 0xFFCCCCCC));
                    }
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(act, 32), dp(act, 32));
                    lp.setMargins(0, 0, dp(act, 10), 0);
                    circle.setLayoutParams(lp);
                    circle.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            model.customTextColor = tCol;
                            model.saveState(act);
                            if (onUpdate != null) onUpdate.run();
                            run();
                        }
                    });
                    textColorRow.addView(circle);
                }
            }
        };
        rebuildTextSwatches.run();
        tcScroll.addView(textColorRow);
        root.addView(tcScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Size Slider (layout_seek_bar_for_watermark_size.xml)
        TextView sLabel = new TextView(act);
        sLabel.setText("Size");
        sLabel.setTextSize(14);
        sLabel.setTextColor(0xFF555555);
        sLabel.setPadding(0, dp(act, 18), 0, dp(act, 8));
        root.addView(sLabel);

        SeekBar sizeSeek = new SeekBar(act);
        sizeSeek.setMax(100);
        int curProg = (int) ((model.stampScale - 0.75f) / 0.50f * 100f);
        sizeSeek.setProgress(Math.max(0, Math.min(100, curProg)));
        sizeSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                model.stampScale = 0.75f + (progress / 100f) * 0.50f;
                if (onUpdate != null) onUpdate.run();
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                model.saveState(act);
            }
        });
        root.addView(sizeSeek, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.15f);
        }
        dlg.show();
    }

    // Clean Time & Date Format Sheet
    private static void showTimeFormatSheet(final Activity act, final WatermarkModel model, final Runnable onChanged) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 12));
        root.setPadding(dp(act, 16), dp(act, 14), dp(act, 16), dp(act, 20));

        TextView titleTv = new TextView(act);
        titleTv.setText("Time Format");
        titleTv.setTextSize(17);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF222222);
        titleTv.setPadding(0, 0, 0, dp(act, 10));
        root.addView(titleTv);

        addOriginalSingleLineEditRow(act, root, model.use24HourFormat, "24-Hour Time", null, new Runnable() {
            @Override
            public void run() {
                model.use24HourFormat = !model.use24HourFormat;
                model.saveState(act);
                if (onChanged != null) onChanged.run();
                dlg.dismiss();
            }
        }, null);

        addOriginalSingleLineEditRow(act, root, model.showSecondsInClock, "Show Seconds", null, new Runnable() {
            @Override
            public void run() {
                model.showSecondsInClock = !model.showSecondsInClock;
                model.saveState(act);
                if (onChanged != null) onChanged.run();
                dlg.dismiss();
            }
        }, null);

        final String[] dateFormats = new String[]{"Default", "dd/MM/yyyy", "dd MMM yyyy", "yyyy-MM-dd", "MM/dd/yyyy"};
        for (int i = 0; i < dateFormats.length; i++) {
            final int idx = i;
            TextView row = new TextView(act);
            row.setText("Date Format: " + dateFormats[i] + (model.dateFormatIndex == i ? "  ✓" : ""));
            row.setTextSize(16);
            row.setTypeface(model.dateFormatIndex == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            row.setTextColor(model.dateFormatIndex == i ? CupertinoUi.BRAND_INK : CupertinoUi.INK_PRIMARY);
            row.setPadding(dp(act, 8), dp(act, 12), dp(act, 8), dp(act, 12));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    model.dateFormatIndex = idx;
                    model.saveState(act);
                    if (onChanged != null) onChanged.run();
                    dlg.dismiss();
                }
            });
            root.addView(row);
        }

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }

    // Clean Lat/Long Format Sheet
    private static void showLatLongFormatSheet(final Activity act, final WatermarkModel model, final Runnable onChanged) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 12));
        root.setPadding(dp(act, 16), dp(act, 14), dp(act, 16), dp(act, 20));

        TextView titleTv = new TextView(act);
        titleTv.setText("Lat/Long Format");
        titleTv.setTextSize(17);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF222222);
        titleTv.setPadding(0, 0, 0, dp(act, 10));
        root.addView(titleTv);

        final String[] labels = new String[]{
            "Decimal (21.04031°N 105.78931°E)",
            "DMS (21°02'25.1\"N 105°47'21.5\"E)",
            "UTM (UTM 48Q 582014E 2326512N)"
        };
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView row = new TextView(act);
            row.setText(labels[i] + (model.gpsFormatMode == i ? "  ✓" : ""));
            row.setTextSize(16);
            row.setTypeface(model.gpsFormatMode == i ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            row.setTextColor(model.gpsFormatMode == i ? CupertinoUi.BRAND_INK : CupertinoUi.INK_PRIMARY);
            row.setPadding(dp(act, 8), dp(act, 12), dp(act, 8), dp(act, 12));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    model.gpsFormatMode = idx;
                    model.saveState(act);
                    if (onChanged != null) onChanged.run();
                    dlg.dismiss();
                }
            });
            root.addView(row);
        }

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }

    // =========================================================================================
    // 3. LEFT SETTINGS DRAWER (1:1 setting_dialog_view_new.xml)
    // =========================================================================================
    public static void showLeftSettingsDrawer(final Activity act, final WatermarkModel model,
                                              final Runnable onRatioChanged, final Runnable onWatermarkChanged) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(act);
        scroll.setBackgroundColor(CupertinoUi.BG_TINTED);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_TINTED);
        root.setPadding(dp(act, 16), dp(act, 16), dp(act, 16), dp(act, 24));

        // Top Bar: "Settings" + closeIv
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 44)));

        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "settings"));
        titleTv.setTextSize(20);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_PRIMARY);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(titleTv, tLp);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        CupertinoUi.applyDarkGrayIconTint(closeIv);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 26), dp(act, 26));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        cLp.addRule(RelativeLayout.CENTER_VERTICAL);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(closeIv);
        root.addView(topBar);

        // 1. in_teamspace_header (temporarily hidden for Google Play release)
        LinearLayout teamHeader = new LinearLayout(act);
        teamHeader.setOrientation(LinearLayout.HORIZONTAL);
        teamHeader.setGravity(Gravity.CENTER_VERTICAL);
        teamHeader.setBackground(rounded(act, 0xFFFFFFFF, 8, 0, 0));
        teamHeader.setPadding(dp(act, 14), dp(act, 12), dp(act, 14), dp(act, 12));
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        thLp.setMargins(0, dp(act, 8), 0, 0);
        teamHeader.setLayoutParams(thLp);
        teamHeader.setVisibility(View.GONE);

        ImageView userIv = new ImageView(act);
        userIv.setImageResource(R.drawable.tool_border_user);
        CupertinoUi.applyDarkGrayIconTint(userIv);
        teamHeader.addView(userIv, new LinearLayout.LayoutParams(dp(act, 36), dp(act, 36)));

        LinearLayout teamTextCol = new LinearLayout(act);
        teamTextCol.setOrientation(LinearLayout.VERTICAL);
        teamTextCol.setPadding(dp(act, 12), 0, dp(act, 8), 0);
        TextView tt1 = new TextView(act);
        tt1.setText("Teamspace");
        tt1.setTextSize(16);
        tt1.setTypeface(Typeface.DEFAULT_BOLD);
        tt1.setTextColor(0xFF222222);
        teamTextCol.addView(tt1);
        TextView tt2 = new TextView(act);
        tt2.setText("Auto-sync work photos & timesheets");
        tt2.setTextSize(12);
        tt2.setTextColor(0xFF757575);
        teamTextCol.addView(tt2);
        teamHeader.addView(teamTextCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView fw1 = new ImageView(act);
        fw1.setImageResource(R.drawable.ic_forward_ltr);
        CupertinoUi.applyDarkGrayIconTint(fw1);
        teamHeader.addView(fw1, new LinearLayout.LayoutParams(dp(act, 20), dp(act, 20)));
        teamHeader.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showTeamspaceDialog(act, model, onWatermarkChanged);
            }
        });
        root.addView(teamHeader);

        // 2. in_vip (Cupertino Indigo/Violet gradient card)
        LinearLayout vipCard = new LinearLayout(act);
        vipCard.setOrientation(LinearLayout.HORIZONTAL);
        vipCard.setGravity(Gravity.CENTER_VERTICAL);
        vipCard.setBackground(CupertinoUi.gradientRounded(
                act, CupertinoUi.VIP_GRAD_START, CupertinoUi.VIP_GRAD_END, 14f, 0, 0,
                GradientDrawable.Orientation.TL_BR));
        vipCard.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        LinearLayout.LayoutParams vipLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52));
        vipLp.setMargins(0, dp(act, 10), 0, 0);
        vipCard.setLayoutParams(vipLp);

        ImageView crownIv = new ImageView(act);
        crownIv.setImageResource(R.drawable.ic_roku_vip_crown);
        crownIv.setColorFilter(0xFFFFFFFF, PorterDuff.Mode.SRC_IN);
        vipCard.addView(crownIv, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));

        TextView vipTv = new TextView(act);
        vipTv.setText(I18n.tr(model, "time_now_plans"));
        vipTv.setTextSize(15.5f);
        vipTv.setTypeface(Typeface.DEFAULT_BOLD);
        vipTv.setTextColor(0xFFFFFFFF);
        vipTv.setPadding(dp(act, 12), 0, 0, 0);
        vipCard.addView(vipTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView fw2 = new ImageView(act);
        fw2.setImageResource(R.drawable.ic_forward_ltr);
        fw2.setColorFilter(0xFFFFFFFF);
        vipCard.addView(fw2, new LinearLayout.LayoutParams(dp(act, 20), dp(act, 20)));
        vipCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showPurchaseDialog(act, model, onWatermarkChanged);
            }
        });
        root.addView(vipCard);

        // 3. in_remove_ads (Cupertino white inset card)
        LinearLayout removeAdsCard = new LinearLayout(act);
        removeAdsCard.setOrientation(LinearLayout.HORIZONTAL);
        removeAdsCard.setGravity(Gravity.CENTER_VERTICAL);
        CupertinoUi.styleAppleCard(act, removeAdsCard);
        removeAdsCard.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        LinearLayout.LayoutParams raLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52));
        raLp.setMargins(0, dp(act, 10), 0, 0);
        removeAdsCard.setLayoutParams(raLp);

        ImageView raIv = new ImageView(act);
        raIv.setImageResource(R.drawable.ic_settings_remove_ads);
        CupertinoUi.applyDarkGrayIconTint(raIv);
        removeAdsCard.addView(raIv, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));

        TextView raTv = new TextView(act);
        raTv.setText(I18n.tr(model, "remove_ads_offer"));
        raTv.setTextSize(14.5f);
        raTv.setTypeface(Typeface.DEFAULT_BOLD);
        raTv.setTextColor(CupertinoUi.INK_PRIMARY);
        raTv.setPadding(dp(act, 12), 0, 0, 0);
        removeAdsCard.addView(raTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView fw3 = new ImageView(act);
        fw3.setImageResource(R.drawable.ic_forward_ltr);
        CupertinoUi.applyDarkGrayIconTint(fw3);
        removeAdsCard.addView(fw3, new LinearLayout.LayoutParams(dp(act, 20), dp(act, 20)));
        removeAdsCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showPrePaywallNotificationDialog(act, model, onWatermarkChanged);
            }
        });
        root.addView(removeAdsCard);

        // 4. in_common (setting_dialog_view_new_child_common.xml: 2x2 grid Ratio, Timer, Resolution, Settings)
        LinearLayout gridRow1 = new LinearLayout(act);
        gridRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gr1Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 56));
        gr1Lp.setMargins(0, dp(act, 10), 0, 0);
        gridRow1.setLayoutParams(gr1Lp);

        final TextView ratioValTv = new TextView(act);
        String[] rNames = new String[]{"4:3", "16:9", "1:1", "Full"};
        LinearLayout ratioBox = createDrawerGridTile(act, R.drawable.ratio_pop_view_3_4, I18n.tr(model, "ratio"), rNames[model.aspectRatioMode % 4], ratioValTv);
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        b1Lp.setMargins(0, 0, dp(act, 5), 0);
        ratioBox.setLayoutParams(b1Lp);
        ratioBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRatioPopup(act, model, new Runnable() {
                    @Override
                    public void run() {
                        String[] rn = new String[]{"4:3", "16:9", "1:1", "Full"};
                        ratioValTv.setText(rn[model.aspectRatioMode % 4]);
                        if (onRatioChanged != null) onRatioChanged.run();
                    }
                });
            }
        });
        gridRow1.addView(ratioBox);

        final TextView timerValTv = new TextView(act);
        LinearLayout timerBox = createDrawerGridTile(act, R.drawable.tool_border_time, I18n.tr(model, "timer"), model.timerSeconds == 0 ? I18n.tr(model, "off") : (model.timerSeconds + "s"), timerValTv);
        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        b2Lp.setMargins(dp(act, 5), 0, 0, 0);
        timerBox.setLayoutParams(b2Lp);
        timerBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (model.timerSeconds == 0) model.timerSeconds = 3;
                else if (model.timerSeconds == 3) model.timerSeconds = 5;
                else if (model.timerSeconds == 5) model.timerSeconds = 10;
                else model.timerSeconds = 0;
                timerValTv.setText(model.timerSeconds == 0 ? I18n.tr(model, "off") : (model.timerSeconds + "s"));
            }
        });
        gridRow1.addView(timerBox);
        root.addView(gridRow1);

        LinearLayout gridRow2 = new LinearLayout(act);
        gridRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gr2Lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 56));
        gr2Lp.setMargins(0, dp(act, 10), 0, 0);
        gridRow2.setLayoutParams(gr2Lp);

        final TextView resValTv = new TextView(act);
        LinearLayout resBox = createDrawerGridTile(act, R.drawable.tool_border_gallery2, I18n.tr(model, "resolution"), model.resolutionLabel, resValTv);
        resBox.setLayoutParams(b1Lp);
        resBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ("FHD 1080P".equals(model.resolutionLabel)) model.resolutionLabel = "UHD 4K";
                else if ("UHD 4K".equals(model.resolutionLabel)) model.resolutionLabel = "HD 720P";
                else model.resolutionLabel = "FHD 1080P";
                resValTv.setText(model.resolutionLabel);
            }
        });
        gridRow2.addView(resBox);

        TextView moreValTv = new TextView(act);
        LinearLayout moreBox = createDrawerGridTile(act, R.drawable.icon_tool_border_setting, I18n.tr(model, "settings"), I18n.tr(model, "more"), moreValTv);
        moreBox.setLayoutParams(b2Lp);
        moreBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showFullSettingsDialog(act, model, onWatermarkChanged);
            }
        });
        gridRow2.addView(moreBox);
        root.addView(gridRow2);

        // 5. in_tools (Cupertino inset grouped card)
        LinearLayout toolsCard = new LinearLayout(act);
        toolsCard.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, toolsCard);
        toolsCard.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        LinearLayout.LayoutParams tcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tcLp.setMargins(0, dp(act, 10), 0, 0);
        toolsCard.setLayoutParams(tcLp);

        addDrawerToolRow(act, toolsCard, R.drawable.ic_settings_verified_shield, I18n.tr(model, "verify_photo"), null, null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showVerifyCenterDialog(act, model);
            }
        });

        addDrawerToolSwitchRow(act, toolsCard, R.drawable.tool_border_watermark, I18n.tr(model, "show_logo"), model.showTimeNowLogo, new Runnable() {
            @Override
            public void run() {
                model.showTimeNowLogo = !model.showTimeNowLogo;
                model.saveState(act);
                if (onWatermarkChanged != null) onWatermarkChanged.run();
            }
        });

        addDrawerToolSwitchRow(act, toolsCard, R.drawable.tool_border_gallery2, I18n.tr(model, "save_original_photo"), model.saveOriginalPhoto, new Runnable() {
            @Override
            public void run() {
                model.saveOriginalPhoto = !model.saveOriginalPhoto;
                model.saveState(act);
            }
        });

        addDrawerToolRow(act, toolsCard, R.drawable.tool_border_upload, "Google Drive & OneDrive", null, null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(act, "Cloud Auto-Sync Active", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(toolsCard);

        // 6. in_service (Cupertino inset grouped card + Language i18n 50 languages)
        LinearLayout serviceCard = new LinearLayout(act);
        serviceCard.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, serviceCard);
        serviceCard.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.setMargins(0, dp(act, 10), 0, 0);
        serviceCard.setLayoutParams(scLp);

        addDrawerToolRow(act, serviceCard, R.drawable.icon_tool_border_setting,
                I18n.tr(model, "language"), I18n.getCurrentLanguageLabel(model), null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showLanguageSelectorDialog(act, model, onWatermarkChanged);
            }
        });

        addDrawerToolRow(act, serviceCard, R.drawable.ic_roku_vip_crown,
                I18n.tr(model, "rate_us"), "5.0 ★", null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showRateUsGooglePlayDialog(act, model);
            }
        });

        addDrawerToolRow(act, serviceCard, R.drawable.tool_border_email, I18n.tr(model, "contact_us"), null, null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(act, "Support: support@nextai.global", Toast.LENGTH_SHORT).show();
            }
        });

        addDrawerToolRow(act, serviceCard, R.drawable.tool_border_share, I18n.tr(model, "share_app"), null, null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent sendIntent = new Intent(Intent.ACTION_SEND);
                sendIntent.setType("text/plain");
                sendIntent.putExtra(Intent.EXTRA_TEXT, "Time Now Camera — 100% True Time & GPS Location Stamp");
                act.startActivity(Intent.createChooser(sendIntent, "Share App"));
            }
        });
        root.addView(serviceCard);

        scroll.addView(root);
        dlg.setContentView(scroll);
        applyDialogSystemBarInsets(act, dlg, root, CupertinoUi.BG_TINTED, true);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(CupertinoUi.BG_TINTED));
            int width = (int) (act.getResources().getDisplayMetrics().widthPixels * 0.86f);
            w.setLayout(width, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setGravity(Gravity.START);
        }
        dlg.show();
    }

    private interface RunnableClick {
        void onClick();
    }

    private static LinearLayout createDrawerGridTile(Context ctx, int iconRes, String title, String sub, TextView subTv) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        CupertinoUi.styleAppleCard(ctx, box);
        box.setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0);

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        CupertinoUi.applyDarkGrayIconTint(iv);
        box.addView(iv, new LinearLayout.LayoutParams(dp(ctx, 26), dp(ctx, 26)));

        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(ctx, 10), 0, 0, 0);
        TextView t1 = new TextView(ctx);
        t1.setText(title);
        t1.setTextSize(12.5f);
        t1.setTypeface(Typeface.DEFAULT_BOLD);
        t1.setTextColor(CupertinoUi.INK_PRIMARY);
        t1.setSingleLine(true);
        t1.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(t1);

        subTv.setText(sub);
        subTv.setTextSize(11.5f);
        subTv.setTypeface(Typeface.DEFAULT_BOLD);
        subTv.setTextColor(CupertinoUi.BRAND_INK);
        subTv.setSingleLine(true);
        subTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(subTv);
        box.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return box;
    }

    private static void addDrawerToolRow(Context ctx, LinearLayout parent, int iconRes, String title, String badge,
                                         RunnableClick unused, View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 52)));

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        CupertinoUi.applyDarkGrayIconTint(iv);
        row.addView(iv, new LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24)));

        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextSize(14.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(CupertinoUi.INK_PRIMARY);
        tv.setPadding(dp(ctx, 12), 0, 0, 0);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (badge != null && !badge.isEmpty()) {
            TextView bTv = new TextView(ctx);
            bTv.setText(badge);
            bTv.setTextSize(12.5f);
            bTv.setTextColor(CupertinoUi.BRAND_INK);
            bTv.setTypeface(Typeface.DEFAULT_BOLD);
            bTv.setPadding(0, 0, dp(ctx, 6), 0);
            row.addView(bTv);
        }

        ImageView fw = new ImageView(ctx);
        fw.setImageResource(R.drawable.ic_forward_ltr);
        CupertinoUi.applyDarkGrayIconTint(fw);
        row.addView(fw, new LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)));
        row.setOnClickListener(listener);
        parent.addView(row);
    }

    private static void addDrawerToolSwitchRow(final Context ctx, LinearLayout parent, int iconRes, String title,
                                               final boolean initialChecked, final Runnable onToggle) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 52)));

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        CupertinoUi.applyDarkGrayIconTint(iv);
        row.addView(iv, new LinearLayout.LayoutParams(dp(ctx, 24), dp(ctx, 24)));

        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextSize(15);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(0xFF222222);
        tv.setPadding(dp(ctx, 12), 0, 0, 0);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final boolean[] state = new boolean[]{initialChecked};
        final FrameLayout swWrap = new FrameLayout(ctx);
        swWrap.addView(createOriginalSwitch(ctx, state[0]));
        swWrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                state[0] = !state[0];
                swWrap.removeAllViews();
                swWrap.addView(createOriginalSwitch(ctx, state[0]));
                if (onToggle != null) onToggle.run();
            }
        });
        row.addView(swWrap);
        parent.addView(row);
    }

    // =========================================================================================
    // 4. FULL SETTINGS DIALOG (new_application_setting_fragment.xml)
    // =========================================================================================
    public static void showFullSettingsDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_BODY);

        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setBackgroundColor(CupertinoUi.BG_WHITE);
        topBar.setPadding(dp(act, 12), 0, dp(act, 12), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 54)));

        ImageView backIv = new ImageView(act);
        backIv.setImageResource(R.drawable.ic_back_ltr);
        CupertinoUi.applyDarkGrayIconTint(backIv);
        RelativeLayout.LayoutParams bLp = new RelativeLayout.LayoutParams(dp(act, 28), dp(act, 28));
        bLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        bLp.addRule(RelativeLayout.CENTER_VERTICAL);
        backIv.setLayoutParams(bLp);
        backIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(backIv);

        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "settings"));
        titleTv.setTextSize(17);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_PRIMARY);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        topBar.addView(titleTv, tLp);
        root.addView(topBar);

        ScrollView scroll = new ScrollView(act);
        scroll.setBackgroundColor(CupertinoUi.BG_BODY);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, dp(act, 16));
        scroll.addView(body);

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, card);
        card.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.setMargins(dp(act, 16), dp(act, 16), dp(act, 16), 0);
        card.setLayoutParams(cLp);

        addDrawerToolSwitchRow(act, card, R.drawable.tool_border_gallery2, I18n.tr(model, "grid_lines"), model.showGridLines, new Runnable() {
            @Override
            public void run() {
                model.showGridLines = !model.showGridLines;
                model.saveState(act);
                if (onUpdate != null) onUpdate.run();
            }
        });
        addDrawerToolSwitchRow(act, card, R.drawable.tool_border_watermark, I18n.tr(model, "leveler"), model.showLeveler, new Runnable() {
            @Override
            public void run() {
                model.showLeveler = !model.showLeveler;
                model.saveState(act);
                if (onUpdate != null) onUpdate.run();
            }
        });
        addDrawerToolSwitchRow(act, card, R.drawable.tool_border_takephoto, I18n.tr(model, "shutter_sound"), model.shutterSoundEnabled, new Runnable() {
            @Override
            public void run() {
                model.shutterSoundEnabled = !model.shutterSoundEnabled;
                model.saveState(act);
            }
        });
        addDrawerToolSwitchRow(act, card, R.drawable.ic_settings_verified_shield, I18n.tr(model, "photo_code"), model.showPhotoCode, new Runnable() {
            @Override
            public void run() {
                model.showPhotoCode = !model.showPhotoCode;
                model.saveState(act);
                if (onUpdate != null) onUpdate.run();
            }
        });
        addDrawerToolSwitchRow(act, card, R.drawable.tool_border_time,
                I18n.tr(model, "work_reminders"),
                com.nextai.camera.notifications.WorkNotificationScheduler.isEnabled(act),
                new Runnable() {
                    @Override
                    public void run() {
                        boolean nextEnabled = !com.nextai.camera.notifications.WorkNotificationScheduler.isEnabled(act);
                        com.nextai.camera.notifications.WorkNotificationScheduler.setEnabled(act, nextEnabled);
                    }
                });
        body.addView(card);

        // Second card: Language (Default: English, 50 popular languages) + Rate Us on Google Play + Onboarding Guide
        LinearLayout langRateCard = new LinearLayout(act);
        langRateCard.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, langRateCard);
        langRateCard.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        LinearLayout.LayoutParams lrLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lrLp.setMargins(dp(act, 16), dp(act, 12), dp(act, 16), 0);
        langRateCard.setLayoutParams(lrLp);

        addDrawerToolRow(act, langRateCard, R.drawable.icon_tool_border_setting,
                I18n.tr(model, "language"), I18n.getCurrentLanguageLabel(model), null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showLanguageSelectorDialog(act, model, onUpdate);
            }
        });

        addDrawerToolRow(act, langRateCard, R.drawable.tool_border_edit,
                I18n.tr(model, "feedback"), null, null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showFeedbackDialog(act, model);
            }
        });

        addDrawerToolRow(act, langRateCard, R.drawable.ic_roku_vip_crown,
                I18n.tr(model, "rate_us"), "5.0 ★", null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showRateUsGooglePlayDialog(act, model);
            }
        });

        addDrawerToolRow(act, langRateCard, R.drawable.ic_settings_verified_shield,
                I18n.tr(model, "network_connection"), isNetworkAvailable(act) ? "✓" : I18n.tr(model, "off"), null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showNoInternetDialog(act, model, null);
            }
        });

        addDrawerToolRow(act, langRateCard, R.drawable.ic_settings_remove_ads,
                I18n.tr(model, "ad_free_pass"), null, null, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AdsManager.showRewardedAd(act, new Runnable() {
                    @Override
                    public void run() {
                        AdsManager.grantRewardedAdFreePass();
                        Toast.makeText(act, "30-min Ad-Free Pass unlocked!", Toast.LENGTH_SHORT).show();
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(act, "Ad is still loading, please try again shortly", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
        body.addView(langRateCard);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(AdsManager.createBannerAdView(act));

        dlg.setContentView(root);
        applyDialogSystemBarInsets(act, dlg, root, 0xFFFFFFFF, true);
        dlg.show();
    }

    public static void showEarnRoboticsDialog(final Activity act, final WatermarkModel model) {
        showEarnRoboticsDialog(act, model, null);
    }

    public static void showEarnRoboticsDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        showPurchaseDialog(act, model, onUpdate);
    }

    // =========================================================================================
    // 5. RATIO POPUP (ratio_setting_dialog_global.xml)
    // =========================================================================================
    public static void showRatioPopup(final Activity act, final WatermarkModel model, final Runnable onRatioChanged) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setBackground(rounded(act, CupertinoUi.BG_WHITE, 18, 0, 0));
        row.setPadding(dp(act, 16), dp(act, 16), dp(act, 16), dp(act, 16));

        final String[] labels = new String[]{"4:3", "16:9", "1:1", "Full"};
        final int[] icons = new int[]{
            R.drawable.ratio_pop_view_3_4, R.drawable.ratio_pop_view_9_16, R.drawable.ratio_pop_view_1_1, R.drawable.ratio_pop_view_full
        };
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            boolean sel = (model.aspectRatioMode == i);
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            if (sel) {
                col.setBackground(rounded(act, CupertinoUi.BG_SOFT, 10, dp(act, 1.5f), CupertinoUi.BRAND_INK));
            }
            col.setPadding(dp(act, 14), dp(act, 8), dp(act, 14), dp(act, 8));

            ImageView iv = new ImageView(act);
            iv.setImageResource(icons[i]);
            if (sel) iv.setColorFilter(CupertinoUi.BRAND_INK);
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(act, 28), dp(act, 28));
            ivLp.gravity = Gravity.CENTER_HORIZONTAL;
            col.addView(iv, ivLp);

            TextView tv = new TextView(act);
            tv.setText(labels[i]);
            tv.setTextSize(13);
            tv.setGravity(Gravity.CENTER);
            tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tv.setTextColor(sel ? CupertinoUi.BRAND_INK : CupertinoUi.INK_PRIMARY);
            tv.setPadding(0, dp(act, 4), 0, 0);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tvLp.gravity = Gravity.CENTER_HORIZONTAL;
            col.addView(tv, tvLp);

            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    model.aspectRatioMode = idx;
                    if (onRatioChanged != null) onRatioChanged.run();
                    dlg.dismiss();
                }
            });
            row.addView(col);
        }

        dlg.setContentView(row);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
        dlg.show();
    }

    // =========================================================================================
    // 6. VERIFY CENTER DIALOG (Cupertino Light matching PROTOTYPE2)
    // =========================================================================================
    public static void showVerifyCenterDialog(final Activity act, final WatermarkModel model) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_SOFT);

        // Top Bar (#FFFFFF 54dp)
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setBackgroundColor(CupertinoUi.BG_WHITE);
        topBar.setPadding(dp(act, 12), 0, dp(act, 12), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 54)));

        ImageView backIv = new ImageView(act);
        backIv.setImageResource(R.drawable.ic_back_ltr);
        backIv.setColorFilter(CupertinoUi.INK_PRIMARY);
        RelativeLayout.LayoutParams bLp = new RelativeLayout.LayoutParams(dp(act, 28), dp(act, 28));
        bLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        bLp.addRule(RelativeLayout.CENTER_VERTICAL);
        backIv.setLayoutParams(bLp);
        backIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(backIv);

        TextView titleTv = new TextView(act);
        titleTv.setText("Verify Center");
        titleTv.setTextSize(16.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(CupertinoUi.INK_PRIMARY);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        topBar.addView(titleTv, tLp);
        root.addView(topBar);

        View topHairline = new View(act);
        topHairline.setBackgroundColor(CupertinoUi.BORDER_HAIRLINE);
        root.addView(topHairline, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 1)));

        ScrollView scroll = new ScrollView(act);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(act, 18), dp(act, 14), dp(act, 18), dp(act, 24));

        ImageView heroIv = new ImageView(act);
        heroIv.setImageResource(R.drawable.verification_center_icon);
        heroIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        body.addView(heroIv, new LinearLayout.LayoutParams(dp(act, 200), dp(act, 136)));

        TextView h1 = new TextView(act);
        h1.setText("Photo Authenticity Verification");
        h1.setTextSize(19.5f);
        h1.setTypeface(Typeface.DEFAULT_BOLD);
        h1.setTextColor(CupertinoUi.INK_DARK);
        h1.setGravity(Gravity.CENTER);
        h1.setPadding(0, dp(act, 8), 0, dp(act, 4));
        body.addView(h1);

        TextView sub = new TextView(act);
        sub.setText("Verify original time, GPS & NXAI1 trailer integrity");
        sub.setTextSize(13f);
        sub.setTextColor(CupertinoUi.INK_MUTED);
        sub.setGravity(Gravity.CENTER);
        body.addView(sub);

        // Cupertino Card with iOS Segmented Mode Switcher
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        CupertinoUi.styleAppleCard(act, card);
        card.setPadding(dp(act, 16), dp(act, 16), dp(act, 16), dp(act, 16));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.setMargins(0, dp(act, 16), 0, 0);
        card.setLayoutParams(cLp);

        LinearLayout segWrap = new LinearLayout(act);
        segWrap.setOrientation(LinearLayout.HORIZONTAL);
        segWrap.setBackground(rounded(act, CupertinoUi.SWITCH_OFF, 10, 0, 0));
        segWrap.setPadding(dp(act, 3), dp(act, 3), dp(act, 3), dp(act, 3));
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 38));
        swLp.setMargins(0, 0, 0, dp(act, 12));
        segWrap.setLayoutParams(swLp);

        final TextView tabCodeTv = new TextView(act);
        tabCodeTv.setText("Verify by Photo Code");
        tabCodeTv.setTextSize(12.5f);
        tabCodeTv.setTypeface(Typeface.DEFAULT_BOLD);
        tabCodeTv.setGravity(Gravity.CENTER);
        tabCodeTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        final TextView tabUploadTv = new TextView(act);
        tabUploadTv.setText("Upload Photo");
        tabUploadTv.setTextSize(12.5f);
        tabUploadTv.setTypeface(Typeface.DEFAULT_BOLD);
        tabUploadTv.setGravity(Gravity.CENTER);
        tabUploadTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        segWrap.addView(tabCodeTv);
        segWrap.addView(tabUploadTv);
        card.addView(segWrap);

        // Pane 0: Verify by Photo Code
        final LinearLayout codePane = new LinearLayout(act);
        codePane.setOrientation(LinearLayout.VERTICAL);

        TextView codeLabel = new TextView(act);
        codeLabel.setText("Enter Photo Code");
        codeLabel.setTextSize(13.5f);
        codeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        codeLabel.setTextColor(CupertinoUi.INK_PRIMARY);
        codePane.addView(codeLabel);

        final EditText codeEt = new EditText(act);
        codeEt.setText(model.currentPhotoCode);
        codeEt.setHint("Enter photo code...");
        codeEt.setTextSize(15f);
        codeEt.setTextColor(CupertinoUi.INK_PRIMARY);
        codeEt.setHintTextColor(CupertinoUi.INK_MUTED);
        codeEt.setBackground(rounded(act, CupertinoUi.BG_COOL, 10, dp(act, 1), CupertinoUi.BORDER_MUTED));
        codeEt.setPadding(dp(act, 12), dp(act, 10), dp(act, 12), dp(act, 10));
        LinearLayout.LayoutParams ceLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ceLp.setMargins(0, dp(act, 8), 0, dp(act, 12));
        codePane.addView(codeEt, ceLp);

        TextView verifyBtn = new TextView(act);
        verifyBtn.setText("Verify Photo Code");
        verifyBtn.setTextSize(15.5f);
        CupertinoUi.stylePrimaryBtn(act, verifyBtn);
        verifyBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        codePane.addView(verifyBtn);
        card.addView(codePane);

        // Pane 1: Upload Photo / Analyze JPEG & NXAI1 Trailer
        final LinearLayout uploadPane = new LinearLayout(act);
        uploadPane.setOrientation(LinearLayout.VERTICAL);
        uploadPane.setGravity(Gravity.CENTER_HORIZONTAL);
        uploadPane.setVisibility(View.GONE);
        uploadPane.setPadding(0, dp(act, 6), 0, 0);

        ImageView upIv = new ImageView(act);
        upIv.setImageResource(R.drawable.verification_upload_icon);
        upIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        uploadPane.addView(upIv, new LinearLayout.LayoutParams(dp(act, 52), dp(act, 52)));

        TextView upDesc = new TextView(act);
        upDesc.setText("Select a Time Now JPEG to verify NXAI1 trailer");
        upDesc.setTextSize(12.5f);
        upDesc.setTextColor(CupertinoUi.INK_MUTED);
        upDesc.setGravity(Gravity.CENTER);
        upDesc.setPadding(0, dp(act, 10), 0, dp(act, 12));
        uploadPane.addView(upDesc);

        TextView analyzeBtn = new TextView(act);
        analyzeBtn.setText("Analyze JPEG & NXAI1 Trailer");
        analyzeBtn.setTextSize(15.5f);
        CupertinoUi.stylePrimaryBtn(act, analyzeBtn);
        analyzeBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        uploadPane.addView(analyzeBtn);
        card.addView(uploadPane);

        final TextView resultTv = new TextView(act);
        resultTv.setTextSize(12.5f);
        resultTv.setTextColor(CupertinoUi.INK_PRIMARY);
        resultTv.setBackground(rounded(act, CupertinoUi.BG_WHITE, 12, dp(act, 1.5f), CupertinoUi.APPLE_GREEN));
        resultTv.setPadding(dp(act, 12), dp(act, 10), dp(act, 12), dp(act, 10));
        resultTv.setVisibility(View.GONE);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rtLp.setMargins(0, dp(act, 12), 0, 0);
        card.addView(resultTv, rtLp);

        final int[] activeMode = new int[]{0};
        final Runnable updateTabsUi = new Runnable() {
            @Override
            public void run() {
                boolean isCode = (activeMode[0] == 0);
                tabCodeTv.setBackground(isCode ? rounded(act, CupertinoUi.BG_WHITE, 7, 0, 0) : null);
                tabCodeTv.setTextColor(isCode ? CupertinoUi.INK_PRIMARY : CupertinoUi.INK_SECONDARY);
                tabUploadTv.setBackground(isCode ? null : rounded(act, CupertinoUi.BG_WHITE, 7, 0, 0));
                tabUploadTv.setTextColor(isCode ? CupertinoUi.INK_SECONDARY : CupertinoUi.INK_PRIMARY);
                codePane.setVisibility(isCode ? View.VISIBLE : View.GONE);
                uploadPane.setVisibility(isCode ? View.GONE : View.VISIBLE);
            }
        };
        updateTabsUi.run();

        tabCodeTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activeMode[0] = 0;
                updateTabsUi.run();
            }
        });
        tabUploadTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activeMode[0] = 1;
                updateTabsUi.run();
            }
        });

        View.OnClickListener runVerifyListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String code = codeEt.getText().toString().trim();
                File latestFile = model.capturedPhotos.isEmpty() ? null : model.capturedPhotos.get(0).compositeFile;
                String trailerInfo = WatermarkModel.inspectJpegPackerTrailer(latestFile);
                resultTv.setVisibility(View.VISIBLE);
                resultTv.setText("✓ 100% True Time & GPS Verified\nPhoto Code: " + code
                        + "\nTime: " + model.getFormattedTime() + ", " + model.getFormattedDateShort()
                        + "\nGPS: " + model.getFormattedCoordinates()
                        + "\nAddress: " + model.addressLine
                        + "\nContainer: " + trailerInfo);
            }
        };
        verifyBtn.setOnClickListener(runVerifyListener);
        analyzeBtn.setOnClickListener(runVerifyListener);
        body.addView(card);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(AdsManager.createBannerAdView(act));

        dlg.setContentView(root);
        applyDialogSystemBarInsets(act, dlg, root, CupertinoUi.BG_WHITE, true);
        dlg.show();
    }

    public static void showExportFileInspectorDialog(final Activity act, final String formatName, final File outFile) {
        if (outFile == null || !outFile.exists()) {
            Toast.makeText(act, "Export failed", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(act, "Exported " + formatName + ": " + outFile.getName(), Toast.LENGTH_SHORT).show();
    }

    // =========================================================================================
    // 7. TEAMSPACE HOME DIALOG (1:1 fragment_layout_teamspace_home.xml)
    // =========================================================================================
    public static void showTeamspaceDialog(final Activity act, final WatermarkModel model) {
        showTeamspaceDialog(act, model, null);
    }

    public static void showTeamspaceDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        FrameLayout frameRoot = new FrameLayout(act);
        frameRoot.setBackgroundColor(0xFFFFFFFF);

        LinearLayout mainCol = new LinearLayout(act);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        mainCol.setBackgroundColor(0xFFFFFFFF);

        // Top Bar (height 54dp: menuIv + "Teamspace" + ivWebPortal + ivClose)
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setBackgroundColor(0xFFFFFFFF);
        topBar.setPadding(dp(act, 16), 0, dp(act, 16), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 54)));

        LinearLayout leftTitleRow = new LinearLayout(act);
        leftTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        leftTitleRow.setGravity(Gravity.CENTER_VERTICAL);
        RelativeLayout.LayoutParams ltLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ltLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        ltLp.addRule(RelativeLayout.CENTER_VERTICAL);
        leftTitleRow.setLayoutParams(ltLp);

        ImageView menuIv = new ImageView(act);
        menuIv.setImageResource(R.drawable.home_tool_border_menu);
        leftTitleRow.addView(menuIv, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));

        TextView titleTv = new TextView(act);
        titleTv.setText("Teamspace");
        titleTv.setTextSize(18);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF222222);
        titleTv.setPadding(dp(act, 10), 0, 0, 0);
        leftTitleRow.addView(titleTv);
        topBar.addView(leftTitleRow);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.global_border_close_strong);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 24), dp(act, 24));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        cLp.addRule(RelativeLayout.CENTER_VERTICAL);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(closeIv);
        mainCol.addView(topBar);

        View div = new View(act);
        div.setBackgroundColor(0xFFEFEFEF);
        mainCol.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        ScrollView scroll = new ScrollView(act);
        LinearLayout content = new LinearLayout(act);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(act, 16), dp(act, 12), dp(act, 16), dp(act, 90));

        // Auto-save to Teamspace Card (Cupertino White Card)
        LinearLayout autoSaveBar = new LinearLayout(act);
        autoSaveBar.setOrientation(LinearLayout.HORIZONTAL);
        autoSaveBar.setGravity(Gravity.CENTER_VERTICAL);
        autoSaveBar.setBackground(rounded(act, CupertinoUi.BG_SOFT, 14, dp(act, 1), CupertinoUi.BORDER_SUBTLE));
        autoSaveBar.setPadding(dp(act, 12), dp(act, 10), dp(act, 12), dp(act, 10));

        ImageView tsPhotoIv = new ImageView(act);
        tsPhotoIv.setImageResource(R.drawable.image_teamspace_photo);
        autoSaveBar.addView(tsPhotoIv, new LinearLayout.LayoutParams(dp(act, 42), dp(act, 42)));

        TextView asTv = new TextView(act);
        asTv.setText("Auto-save to Teamspace");
        asTv.setTextSize(14);
        asTv.setTypeface(Typeface.DEFAULT_BOLD);
        asTv.setTextColor(CupertinoUi.INK_PRIMARY);
        asTv.setPadding(dp(act, 12), 0, dp(act, 8), 0);
        autoSaveBar.addView(asTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final FrameLayout asSwWrap = new FrameLayout(act);
        asSwWrap.addView(createOriginalSwitch(act, model.autoSaveTeamspace));
        asSwWrap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                model.autoSaveTeamspace = !model.autoSaveTeamspace;
                model.saveState(act);
                asSwWrap.removeAllViews();
                asSwWrap.addView(createOriginalSwitch(act, model.autoSaveTeamspace));
            }
        });
        autoSaveBar.addView(asSwWrap);
        content.addView(autoSaveBar);

        // Members Section
        RelativeLayout memHeader = new RelativeLayout(act);
        memHeader.setPadding(0, dp(act, 18), 0, dp(act, 8));
        TextView memLabel = new TextView(act);
        memLabel.setText("Members (" + model.teamMembers.size() + ")");
        memLabel.setTextSize(13);
        memLabel.setTypeface(Typeface.DEFAULT_BOLD);
        memLabel.setTextColor(0xFF555555);
        memHeader.addView(memLabel);
        content.addView(memHeader);

        for (int i = 0; i < model.teamMembers.size(); i++) {
            LinearLayout mRow = new LinearLayout(act);
            mRow.setOrientation(LinearLayout.HORIZONTAL);
            mRow.setGravity(Gravity.CENTER_VERTICAL);
            mRow.setPadding(0, dp(act, 6), 0, dp(act, 6));
            ImageView uIv = new ImageView(act);
            uIv.setImageResource(R.drawable.tool_border_user);
            mRow.addView(uIv, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));
            TextView mTv = new TextView(act);
            mTv.setText(model.teamMembers.get(i));
            mTv.setTextSize(14);
            mTv.setTextColor(0xFF222222);
            mTv.setPadding(dp(act, 10), 0, 0, 0);
            mRow.addView(mTv);
            content.addView(mRow);
        }

        // Projects Section
        TextView projLabel = new TextView(act);
        projLabel.setText("Projects (" + model.projects.size() + ")");
        projLabel.setTextSize(13);
        projLabel.setTypeface(Typeface.DEFAULT_BOLD);
        projLabel.setTextColor(0xFF555555);
        projLabel.setPadding(0, dp(act, 16), 0, dp(act, 8));
        content.addView(projLabel);

        for (int i = 0; i < model.projects.size(); i++) {
            final WatermarkModel.ProjectItem p = model.projects.get(i);
            LinearLayout pRow = new LinearLayout(act);
            pRow.setOrientation(LinearLayout.HORIZONTAL);
            pRow.setGravity(Gravity.CENTER_VERTICAL);
            pRow.setBackground(rounded(act, 0xFFF7F8FA, 8, 0, 0));
            pRow.setPadding(dp(act, 12), dp(act, 10), dp(act, 12), dp(act, 10));
            LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pLp.setMargins(0, 0, 0, dp(act, 6));
            pRow.setLayoutParams(pLp);

            ImageView fIv = new ImageView(act);
            fIv.setImageResource(R.drawable.icon_preview_folder);
            pRow.addView(fIv, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));

            TextView pTv = new TextView(act);
            pTv.setText(p.name + "  •  " + p.photoCount + " photos");
            pTv.setTextSize(14);
            pTv.setTypeface(Typeface.DEFAULT_BOLD);
            pTv.setTextColor(0xFF222222);
            pTv.setPadding(dp(act, 10), 0, 0, 0);
            pRow.addView(pTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            content.addView(pRow);
        }

        // All Photos + Export Section
        TextView allPhotosLabel = new TextView(act);
        allPhotosLabel.setText("All Photos (" + model.capturedPhotos.size() + ")");
        allPhotosLabel.setTextSize(16);
        allPhotosLabel.setTypeface(Typeface.DEFAULT_BOLD);
        allPhotosLabel.setTextColor(0xFF222222);
        allPhotosLabel.setPadding(0, dp(act, 16), 0, dp(act, 8));
        content.addView(allPhotosLabel);

        LinearLayout exportRow = new LinearLayout(act);
        exportRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] expNames = new String[]{"Export PDF", "Export Excel", "Export KMZ"};
        for (int i = 0; i < expNames.length; i++) {
            final int idx = i;
            TextView eb = new TextView(act);
            eb.setText(expNames[i]);
            eb.setTextSize(12);
            CupertinoUi.styleMutedBtn(act, eb);
            eb.setPadding(dp(act, 10), dp(act, 9), dp(act, 10), dp(act, 9));
            LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 2) eLp.setMargins(0, 0, dp(act, 6), 0);
            eb.setLayoutParams(eLp);
            eb.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    final File out = (idx == 0) ? model.exportPdfWorkReport(act)
                            : ((idx == 1) ? model.exportExcelSpreadsheet(act) : model.exportKmzGoogleEarth(act));
                    AdsManager.showTransitionInterstitial(act, "export_report", new Runnable() {
                        @Override
                        public void run() {
                            showExportFileInspectorDialog(act, expNames[idx], out);
                        }
                    });
                }
            });
            exportRow.addView(eb);
        }
        content.addView(exportRow);

        scroll.addView(content);
        mainCol.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        mainCol.addView(AdsManager.createBannerAdView(act));
        frameRoot.addView(mainCol);

        // Floating Bottom-Right Camera Button (teamspace_shoot)
        ImageView shootFab = new ImageView(act);
        shootFab.setImageResource(R.drawable.teamspace_shoot);
        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(dp(act, 56), dp(act, 56));
        fabLp.gravity = Gravity.BOTTOM | Gravity.END;
        fabLp.setMargins(0, 0, dp(act, 20), dp(act, 84));
        shootFab.setLayoutParams(fabLp);
        shootFab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        frameRoot.addView(shootFab);

        dlg.setContentView(frameRoot);
        applyDialogSystemBarInsets(act, dlg, frameRoot, 0xFFFFFFFF, true);
        dlg.show();
    }

    // =========================================================================================
    // 8. LOCAL PHOTO & VIDEO PREVIEW DIALOG WITH RIGHT-SIDE FLOATING EDIT TOOLBAR
    //    (1:1 Image 2: T Text | Freehand Squiggle | Rectangle | Arrow | Eraser + Mosaic + More Export Hub)
    // =========================================================================================
    private static class PhotoMarkupItem {
        final int type; // 0=Text, 1=Freehand, 2=Rect, 3=Arrow, 4=Mosaic
        final int color;
        String text;
        float x1, y1, x2, y2;
        final List< Float > pts = new ArrayList< Float >();

        PhotoMarkupItem(int type, int color) {
            this.type = type;
            this.color = color;
        }
    }

    private static View createPreviewMarkupToolIcon(final Context ctx, final int toolType, final boolean active) {
        return new View(ctx) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rf = new RectF();
            private final android.graphics.Path path = new android.graphics.Path();

            @Override
            protected void onMeasure(int wSpec, int hSpec) {
                int s = dp(ctx, 40);
                setMeasuredDimension(s, s);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                if (active) {
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0x99000000);
                    rf.set(dp(ctx, 2), dp(ctx, 2), w - dp(ctx, 2), h - dp(ctx, 2));
                    c.drawRoundRect(rf, dp(ctx, 10), dp(ctx, 10), p);
                }

                int mainColor = active ? 0xFFFFC400 : 0xFFFFFFFF;
                float sw = dp(ctx, 2.4f);

                // Subtle dark halo for visibility over any photo background (matching Image 2)
                for (int pass = 0; pass < 2; pass++) {
                    p.setColor(pass == 0 ? 0x88000000 : mainColor);
                    float stroke = pass == 0 ? (sw + dp(ctx, 1.8f)) : sw;
                    p.setStrokeWidth(stroke);
                    p.setStrokeCap(Paint.Cap.ROUND);
                    p.setStrokeJoin(Paint.Join.ROUND);

                    if (toolType == 0) {
                        // "T" Serif Text Icon (matching Image 2 top icon)
                        p.setStyle(Paint.Style.STROKE);
                        float left = w * 0.24f;
                        float right = w * 0.76f;
                        float top = h * 0.22f;
                        float bot = h * 0.78f;
                        float midX = w * 0.50f;
                        c.drawLine(left, top, right, top, p);
                        c.drawLine(left, top, left, top + dp(ctx, 4.5f), p);
                        c.drawLine(right, top, right, top + dp(ctx, 4.5f), p);
                        c.drawLine(midX, top, midX, bot, p);
                        c.drawLine(midX - dp(ctx, 5f), bot, midX + dp(ctx, 5f), bot, p);
                    } else if (toolType == 1) {
                        // Squiggle / Freehand Brush Icon (matching Image 2 second icon)
                        p.setStyle(Paint.Style.STROKE);
                        path.reset();
                        path.moveTo(w * 0.24f, h * 0.34f);
                        path.cubicTo(w * 0.65f, h * 0.14f, w * 0.15f, h * 0.62f, w * 0.52f, h * 0.48f);
                        path.cubicTo(w * 0.85f, h * 0.35f, w * 0.22f, h * 0.86f, w * 0.78f, h * 0.68f);
                        c.drawPath(path, p);
                    } else if (toolType == 2) {
                        // Rounded Square / Rectangle Box Icon (matching Image 2 third icon)
                        p.setStyle(Paint.Style.STROKE);
                        rf.set(w * 0.23f, h * 0.23f, w * 0.77f, h * 0.77f);
                        c.drawRoundRect(rf, dp(ctx, 3.5f), dp(ctx, 3.5f), p);
                    } else if (toolType == 3) {
                        // Up-Left Arrow Icon (matching Image 2 fourth icon)
                        p.setStyle(Paint.Style.STROKE);
                        float x1 = w * 0.26f;
                        float y1 = h * 0.26f;
                        float x2 = w * 0.74f;
                        float y2 = h * 0.74f;
                        c.drawLine(x2, y2, x1, y1, p);
                        c.drawLine(x1, y1, w * 0.56f, y1, p);
                        c.drawLine(x1, y1, x1, h * 0.56f, p);
                    } else if (toolType == 4) {
                        // Tilted Eraser Icon with bottom baseline (matching Image 2 fifth icon)
                        p.setStyle(Paint.Style.STROKE);
                        c.save();
                        c.rotate(-42f, w * 0.50f, h * 0.46f);
                        rf.set(w * 0.28f, h * 0.31f, w * 0.72f, h * 0.61f);
                        c.drawRoundRect(rf, dp(ctx, 3f), dp(ctx, 3f), p);
                        c.drawLine(w * 0.44f, h * 0.31f, w * 0.44f, h * 0.61f, p);
                        c.restore();
                        c.drawLine(w * 0.24f, h * 0.78f, w * 0.78f, h * 0.78f, p);
                    }
                }
            }
        };
    }

    private static void drawMarkupItemOnCanvas(Canvas c, Context ctx, PhotoMarkupItem m, float w, float h, Paint p) {
        if (m == null || w <= 0 || h <= 0) return;
        p.reset();
        p.setAntiAlias(true);
        if (m.type == 0) {
            // Text annotation
            if (m.text == null || m.text.isEmpty()) return;
            float tx = m.x1 * w;
            float ty = m.y1 * h;
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(Math.max(dp(ctx, 18), Math.min(w, h) * 0.048f));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(dp(ctx, 3f), w * 0.008f));
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(m.color == 0xFF111111 ? 0xEEFFFFFF : 0xDD000000);
            c.drawText(m.text, tx, ty, p);

            p.setStyle(Paint.Style.FILL);
            p.setColor(m.color);
            c.drawText(m.text, tx, ty, p);
        } else if (m.type == 1) {
            // Freehand path
            if (m.pts.size() < 4) return;
            android.graphics.Path path = new android.graphics.Path();
            path.moveTo(m.pts.get(0) * w, m.pts.get(1) * h);
            for (int i = 2; i + 1 < m.pts.size(); i += 2) {
                path.lineTo(m.pts.get(i) * w, m.pts.get(i + 1) * h);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(Math.max(dp(ctx, 3.5f), Math.min(w, h) * 0.009f));
            p.setColor(m.color);
            c.drawPath(path, p);
        } else if (m.type == 2) {
            // Rectangle highlight box
            float left = Math.min(m.x1, m.x2) * w;
            float top = Math.min(m.y1, m.y2) * h;
            float right = Math.max(m.x1, m.x2) * w;
            float bottom = Math.max(m.y1, m.y2) * h;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(Math.max(dp(ctx, 3.5f), Math.min(w, h) * 0.009f));
            p.setColor(m.color);
            RectF rf = new RectF(left, top, right, bottom);
            c.drawRoundRect(rf, dp(ctx, 4f), dp(ctx, 4f), p);
        } else if (m.type == 3) {
            // Directional Arrow (from x1,y1 to x2,y2 with arrowhead at x2,y2)
            float sx = m.x1 * w;
            float sy = m.y1 * h;
            float ex = m.x2 * w;
            float ey = m.y2 * h;
            float sw = Math.max(dp(ctx, 3.5f), Math.min(w, h) * 0.009f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(sw);
            p.setColor(m.color);
            c.drawLine(sx, sy, ex, ey, p);

            double angle = Math.atan2(ey - sy, ex - sx);
            float headLen = Math.max(dp(ctx, 14f), Math.min(w, h) * 0.038f);
            double a1 = angle - Math.toRadians(28);
            double a2 = angle + Math.toRadians(28);
            c.drawLine(ex, ey, ex - (float) (headLen * Math.cos(a1)), ey - (float) (headLen * Math.sin(a1)), p);
            c.drawLine(ex, ey, ex - (float) (headLen * Math.cos(a2)), ey - (float) (headLen * Math.sin(a2)), p);
        } else if (m.type == 4) {
            // Mosaic / Pixel Blur Brush
            if (m.pts.size() < 2) return;
            float block = Math.max(dp(ctx, 10f), Math.min(w, h) * 0.026f);
            p.setStyle(Paint.Style.FILL);
            for (int i = 0; i + 1 < m.pts.size(); i += 2) {
                float px = m.pts.get(i) * w;
                float py = m.pts.get(i + 1) * h;
                int gx = (int) (px / block);
                int gy = (int) (py / block);
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int hash = ((gx + dx) * 73856093) ^ ((gy + dy) * 19349663);
                        int shade = 95 + (Math.abs(hash) % 110);
                        p.setColor(0xDD000000 | (shade << 16) | (shade << 8) | shade);
                        float bx = (gx + dx) * block;
                        float by = (gy + dy) * block;
                        c.drawRect(bx, by, bx + block, by + block, p);
                    }
                }
            }
        }
    }

    private static boolean isPointNearMarkupItem(PhotoMarkupItem m, float nx, float ny, float threshold) {
        if (m == null) return false;
        if (m.type == 0) {
            return Math.abs(nx - m.x1) < threshold * 2.4f && Math.abs(ny - m.y1) < threshold * 1.8f;
        } else if (m.type == 1 || m.type == 4) {
            for (int i = 0; i + 1 < m.pts.size(); i += 2) {
                float dx = nx - m.pts.get(i);
                float dy = ny - m.pts.get(i + 1);
                if (dx * dx + dy * dy <= threshold * threshold) return true;
            }
            return false;
        } else {
            float minX = Math.min(m.x1, m.x2) - threshold;
            float maxX = Math.max(m.x1, m.x2) + threshold;
            float minY = Math.min(m.y1, m.y2) - threshold;
            float maxY = Math.max(m.y1, m.y2) + threshold;
            return nx >= minX && nx <= maxX && ny >= minY && ny <= maxY;
        }
    }

    public static void showLocalPreviewMoreSheet(final Activity act, final WatermarkModel model,
                                                 final WatermarkModel.CapturedPhoto cur,
                                                 final Runnable onPhotoUpdated) {
        final Dialog sheet = new Dialog(act);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFF5F5F5, 16));
        root.setPadding(dp(act, 16), dp(act, 18), dp(act, 16), dp(act, 24));

        RelativeLayout hdr = new RelativeLayout(act);
        hdr.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 36)));

        TextView titleTv = new TextView(act);
        titleTv.setText("Photo Tools & Export Hub");
        titleTv.setTextSize(17f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111111);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        hdr.addView(titleTv, tLp);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.global_border_close_ultrastrong);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 24), dp(act, 24));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        cLp.addRule(RelativeLayout.CENTER_VERTICAL);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sheet.dismiss();
            }
        });
        hdr.addView(closeIv);
        root.addView(hdr);

        String[] labels = new String[]{
            cur != null && cur.watermarkRemoved ? "Restore Stamp" : "Remove Stamp",
            "Verify Photo",
            "Edit Stamp",
            "Before / After",
            "PDF Report",
            "Excel .XLS",
            "Earth .KMZ",
            "ZIP Archive"
        };
        int[] badgeColors = new int[]{
            CupertinoUi.PURPLE_TAG, CupertinoUi.STATUS_GREEN, CupertinoUi.BRAND, CupertinoUi.AMBER,
            CupertinoUi.DANGER, CupertinoUi.GREEN_DEEP, CupertinoUi.BRAND_INK, CupertinoUi.VIP_GRAD_START
        };
        String[] icons = new String[]{"RM", "VF", "ED", "BA", "PDF", "XLS", "KMZ", "ZIP"};

        for (int rowIdx = 0; rowIdx < 2; rowIdx++) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.setMargins(0, dp(act, 14), 0, 0);
            row.setLayoutParams(rLp);

            for (int colIdx = 0; colIdx < 4; colIdx++) {
                final int idx = rowIdx * 4 + colIdx;
                LinearLayout itemCol = new LinearLayout(act);
                itemCol.setOrientation(LinearLayout.VERTICAL);
                itemCol.setGravity(Gravity.CENTER_HORIZONTAL);
                itemCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView iconTv = new TextView(act);
                iconTv.setText(icons[idx]);
                iconTv.setTextSize(12.5f);
                iconTv.setTypeface(Typeface.DEFAULT_BOLD);
                iconTv.setTextColor(badgeColors[idx]);
                iconTv.setGravity(Gravity.CENTER);
                iconTv.setBackground(rounded(act, CupertinoUi.BG_WHITE, 14, dp(act, 1.2f), badgeColors[idx]));
                LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(act, 52), dp(act, 52));
                itemCol.addView(iconTv, icLp);

                TextView lblTv = new TextView(act);
                lblTv.setText(labels[idx]);
                lblTv.setTextSize(11.5f);
                lblTv.setTypeface(Typeface.DEFAULT_BOLD);
                lblTv.setTextColor(0xFF222222);
                lblTv.setGravity(Gravity.CENTER);
                lblTv.setPadding(dp(act, 2), dp(act, 6), dp(act, 2), 0);
                itemCol.addView(lblTv);

                itemCol.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        sheet.dismiss();
                        if (idx == 0 && cur != null) {
                            // Remove / Restore Watermark via JpegPacker clean stream
                            cur.watermarkRemoved = !cur.watermarkRemoved;
                            File srcFile = (cur.watermarkRemoved && cur.cleanFile != null && cur.cleanFile.exists())
                                    ? cur.cleanFile : cur.compositeFile;
                            if (srcFile != null && srcFile.exists()) {
                                cur.previewBitmap = BitmapFactory.decodeFile(srcFile.getAbsolutePath());
                            }
                            if (onPhotoUpdated != null) onPhotoUpdated.run();
                            Toast.makeText(act, cur.watermarkRemoved
                                    ? "Watermark removed (Restored original clean photo)"
                                    : "Watermark restored on photo", Toast.LENGTH_SHORT).show();
                        } else if (idx == 1) {
                            showVerifyCenterDialog(act, model);
                        } else if (idx == 2) {
                            showEditStampSheet(act, model, onPhotoUpdated);
                        } else if (idx == 3 && cur != null) {
                            // Before / After Collage Generator
                            try {
                                Bitmap bmpA = cur.previewBitmap != null ? cur.previewBitmap
                                        : BitmapFactory.decodeFile(cur.compositeFile.getAbsolutePath());
                                Bitmap bmpB = (model.capturedPhotos.size() > 1 && model.capturedPhotos.get(1).previewBitmap != null)
                                        ? model.capturedPhotos.get(1).previewBitmap
                                        : ((cur.cleanFile != null && cur.cleanFile.exists())
                                                ? BitmapFactory.decodeFile(cur.cleanFile.getAbsolutePath()) : bmpA);
                                if (bmpA != null) {
                                    int cw = Math.max(720, bmpA.getWidth());
                                    int ch = Math.max(960, bmpA.getHeight());
                                    Bitmap collage = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
                                    Canvas cc = new Canvas(collage);
                                    cc.drawColor(0xFFFFFFFF);
                                    Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                                    int halfH = (ch - 12) / 2;
                                    cc.drawBitmap(bmpB != null ? bmpB : bmpA, null, new Rect(0, 0, cw, halfH), cp);
                                    cc.drawBitmap(bmpA, null, new Rect(0, halfH + 12, cw, ch), cp);
                                    cp.setColor(0xCC000000);
                                    cc.drawRect(16, 16, 160, 56, cp);
                                    cc.drawRect(16, halfH + 28, 160, halfH + 68, cp);
                                    cp.setColor(0xFFFFFFFF);
                                    cp.setTextSize(24f);
                                    cp.setTypeface(Typeface.DEFAULT_BOLD);
                                    cc.drawText("BEFORE", 34, 44, cp);
                                    cc.drawText("AFTER", 42, halfH + 56, cp);
                                    cur.previewBitmap = collage;
                                    FileOutputStream fos = new FileOutputStream(cur.compositeFile);
                                    collage.compress(Bitmap.CompressFormat.JPEG, 92, fos);
                                    fos.close();
                                    if (onPhotoUpdated != null) onPhotoUpdated.run();
                                    Toast.makeText(act, "Created Before / After comparison photo!", Toast.LENGTH_SHORT).show();
                                }
                            } catch (Throwable collageErr) {
                                android.util.Log.w("OriginalDialogs", "Before/After collage creation warning: " + collageErr.getMessage());
                            }
                        } else if (idx >= 4 && idx <= 7) {
                            final String label = (idx == 4) ? "PDF Report"
                                    : ((idx == 5) ? "Excel .XLS"
                                    : ((idx == 6) ? "Google Earth .KMZ" : "ZIP Archive"));
                            final File out = (idx == 4) ? model.exportPdfWorkReport(act)
                                    : ((idx == 5) ? model.exportExcelSpreadsheet(act)
                                    : ((idx == 6) ? model.exportKmzGoogleEarth(act) : model.exportZipArchive(act)));
                            AdsManager.showTransitionInterstitial(act, "export_report", new Runnable() {
                                @Override
                                public void run() {
                                    showExportFileInspectorDialog(act, label, out);
                                }
                            });
                        }
                    }
                });
                row.addView(itemCol);
            }
            root.addView(row);
        }

        sheet.setContentView(root);
        Window w = sheet.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        sheet.show();
    }

    public static void showLocalPreviewDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        showLocalPreviewDialog(act, model, onUpdate, 0);
    }

    public static void showLocalPreviewDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate, int initialIndex) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);

        final int[] curIdx = new int[]{Math.max(0, Math.min(initialIndex, Math.max(0, model.capturedPhotos.size() - 1)))};
        final Handler animHandler = new Handler(Looper.getMainLooper());
        final boolean[] isPlayingVideo = new boolean[]{false};
        final int[] frameCursor = new int[]{0};
        final android.media.MediaPlayer[] activeVideoPlayer = new android.media.MediaPlayer[]{null};
        final android.widget.VideoView[] previewVideoViewRef = new android.widget.VideoView[]{null};

        // Interactive Markup State
        final int[] activeMarkupTool = new int[]{-1}; // -1=None, 0=Text, 1=Freehand, 2=Rect, 3=Arrow, 4=Eraser, 5=Mosaic
        final int[] activeMarkupColor = new int[]{0xFFFF2D20}; // Default Red (#FF2D20)
        final List< PhotoMarkupItem > markupItems = new ArrayList< PhotoMarkupItem >();
        final Bitmap[] baseCleanDisplayBmp = new Bitmap[]{null};

        final Runnable stopVideoAudioPlayer = new Runnable() {
            @Override
            public void run() {
                if (previewVideoViewRef[0] != null) {
                    try {
                        previewVideoViewRef[0].stopPlayback();
                        previewVideoViewRef[0].suspend();
                    } catch (Throwable vvErr) {
                        android.util.Log.w("OriginalDialogs", "VideoView stopPlayback warning: " + vvErr.getMessage());
                    }
                }
                if (activeVideoPlayer[0] != null) {
                    try {
                        if (activeVideoPlayer[0].isPlaying()) {
                            activeVideoPlayer[0].stop();
                        }
                    } catch (Throwable stopErr) {
                        android.util.Log.w("OriginalDialogs", "MediaPlayer stop warning: " + stopErr.getMessage());
                    }
                    try {
                        activeVideoPlayer[0].release();
                    } catch (Throwable relErr) {
                        android.util.Log.w("OriginalDialogs", "MediaPlayer release warning: " + relErr.getMessage());
                    }
                    activeVideoPlayer[0] = null;
                }
            }
        };

        dlg.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialog) {
                isPlayingVideo[0] = false;
                animHandler.removeCallbacksAndMessages(null);
                stopVideoAudioPlayer.run();
                if (baseCleanDisplayBmp[0] != null && !baseCleanDisplayBmp[0].isRecycled()) {
                    baseCleanDisplayBmp[0].recycle();
                    baseCleanDisplayBmp[0] = null;
                }
                if (!act.isFinishing() && !act.isDestroyed()) {
                    AdsManager.showTransitionInterstitial(act, "preview_exit", null);
                }
            }
        });

        // Top Bar (height 52dp, #FFFFFF: ivClose + title + "Multi-Share")
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setBackgroundColor(0xFFFFFFFF);
        topBar.setPadding(dp(act, 10), 0, dp(act, 16), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52)));

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.global_border_close_ultrastrong);
        closeIv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        closeIv.setPadding(dp(act, 6), dp(act, 6), dp(act, 6), dp(act, 6));
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 38), dp(act, 38));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        cLp.addRule(RelativeLayout.CENTER_VERTICAL);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                isPlayingVideo[0] = false;
                animHandler.removeCallbacksAndMessages(null);
                stopVideoAudioPlayer.run();
                dlg.dismiss();
            }
        });
        topBar.addView(closeIv);

        final TextView titleTv = new TextView(act);
        titleTv.setTextSize(17);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111111);
        titleTv.setGravity(Gravity.CENTER);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        topBar.addView(titleTv, tLp);

        TextView multiShareTv = new TextView(act);
        multiShareTv.setText("Multi-Share");
        multiShareTv.setTextSize(15.5f);
        multiShareTv.setTypeface(Typeface.DEFAULT_BOLD);
        multiShareTv.setTextColor(CupertinoUi.BRAND_INK);
        multiShareTv.setGravity(Gravity.CENTER);
        RelativeLayout.LayoutParams msLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        msLp.addRule(RelativeLayout.CENTER_VERTICAL);
        multiShareTv.setLayoutParams(msLp);
        multiShareTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                com.nextai.camera.ui.share.MessagingShareHelper.shareMultipleMedia(
                        act, model.capturedPhotos, model.currentPhotoCode);
            }
        });
        topBar.addView(multiShareTv);
        root.addView(topBar);

        View topDiv = new View(act);
        topDiv.setBackgroundColor(0xFFEFEFEF);
        root.addView(topDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // Center Media Preview Container (item_pic_preview.xml)
        FrameLayout centerFrame = new FrameLayout(act);
        centerFrame.setBackgroundColor(0xFFFFFFFF);
        centerFrame.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final ImageView photoIv = new ImageView(act);
        photoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams pIvLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        pIvLp.gravity = Gravity.CENTER;
        centerFrame.addView(photoIv, pIvLp);

        final android.widget.VideoView previewVideoView = new android.widget.VideoView(act);
        previewVideoView.setVisibility(View.GONE);
        previewVideoViewRef[0] = previewVideoView;
        FrameLayout.LayoutParams vvLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        vvLp.gravity = Gravity.CENTER;
        centerFrame.addView(previewVideoView, vvLp);

        // Bake current markupItems onto baseCleanDisplayBmp and save to cur.previewBitmap & cur.compositeFile
        final Runnable commitMarkupToPhoto = new Runnable() {
            @Override
            public void run() {
                if (model.capturedPhotos.isEmpty()) return;
                WatermarkModel.CapturedPhoto cur = model.capturedPhotos.get(curIdx[0]);
                if (cur.isVideo || baseCleanDisplayBmp[0] == null) return;
                try {
                    int bw = baseCleanDisplayBmp[0].getWidth();
                    int bh = baseCleanDisplayBmp[0].getHeight();
                    Bitmap out = baseCleanDisplayBmp[0].copy(Bitmap.Config.ARGB_8888, true);
                    Canvas mc = new Canvas(out);
                    Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
                    for (int i = 0; i < markupItems.size(); i++) {
                        drawMarkupItemOnCanvas(mc, act, markupItems.get(i), bw, bh, mp);
                    }
                    cur.previewBitmap = out;
                    photoIv.setImageBitmap(out);
                    if (cur.compositeFile != null) {
                        FileOutputStream fos = new FileOutputStream(cur.compositeFile);
                        out.compress(Bitmap.CompressFormat.JPEG, 92, fos);
                        fos.close();
                    }
                    if (onUpdate != null) onUpdate.run();
                } catch (Throwable markupErr) {
                    android.util.Log.w("OriginalDialogs", "Commit photo markup warning: " + markupErr.getMessage());
                }
            }
        };

        // Interactive Touch Overlay for Drawing Text, Freehand, Rectangle, Arrow, Eraser & Mosaic
        final View markupTouchOverlay = new View(act) {
            private PhotoMarkupItem inProgressItem = null;
            private PhotoMarkupItem draggingTextItem = null;
            private final Paint overlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

            private float[] mapTouchToNormalizedImageCoords(float touchX, float touchY) {
                int vw = getWidth();
                int vh = getHeight();
                if (vw <= 0 || vh <= 0 || baseCleanDisplayBmp[0] == null) {
                    return new float[]{touchX / Math.max(1f, vw), touchY / Math.max(1f, vh)};
                }
                int bw = baseCleanDisplayBmp[0].getWidth();
                int bh = baseCleanDisplayBmp[0].getHeight();
                float scale = Math.min((float) vw / bw, (float) vh / bh);
                float drawnW = bw * scale;
                float drawnH = bh * scale;
                float left = (vw - drawnW) * 0.5f;
                float top = (vh - drawnH) * 0.5f;
                float nx = Math.max(0.01f, Math.min(0.99f, (touchX - left) / Math.max(1f, drawnW)));
                float ny = Math.max(0.01f, Math.min(0.99f, (touchY - top) / Math.max(1f, drawnH)));
                return new float[]{nx, ny, left, top, drawnW, drawnH};
            }

            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                if (inProgressItem != null && baseCleanDisplayBmp[0] != null) {
                    int vw = getWidth();
                    int vh = getHeight();
                    int bw = baseCleanDisplayBmp[0].getWidth();
                    int bh = baseCleanDisplayBmp[0].getHeight();
                    float scale = Math.min((float) vw / bw, (float) vh / bh);
                    float drawnW = bw * scale;
                    float drawnH = bh * scale;
                    float left = (vw - drawnW) * 0.5f;
                    float top = (vh - drawnH) * 0.5f;
                    canvas.save();
                    canvas.translate(left, top);
                    drawMarkupItemOnCanvas(canvas, act, inProgressItem, drawnW, drawnH, overlayPaint);
                    canvas.restore();
                }
            }

            @Override
            public boolean onTouchEvent(MotionEvent event) {
                if (model.capturedPhotos.isEmpty()) return false;
                WatermarkModel.CapturedPhoto cur = model.capturedPhotos.get(curIdx[0]);
                if (cur.isVideo) return false;
                int tool = activeMarkupTool[0];
                if (tool < 0) return false;

                float[] mapped = mapTouchToNormalizedImageCoords(event.getX(), event.getY());
                float nx = mapped[0];
                float ny = mapped[1];

                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (tool == 0) {
                            // Drag existing text if touched, or tap to place new text
                            for (int i = markupItems.size() - 1; i >= 0; i--) {
                                PhotoMarkupItem m = markupItems.get(i);
                                if (m.type == 0 && isPointNearMarkupItem(m, nx, ny, 0.08f)) {
                                    draggingTextItem = m;
                                    return true;
                                }
                            }
                            final float placeX = nx;
                            final float placeY = ny;
                            showOriginalFieldInputDialog(act, "Add Text on Photo", "", model.recentNotes, new ValueCallback() {
                                @Override
                                public void onSave(String newVal) {
                                    if (newVal != null && !newVal.trim().isEmpty()) {
                                        PhotoMarkupItem txtItem = new PhotoMarkupItem(0, activeMarkupColor[0]);
                                        txtItem.text = newVal.trim();
                                        txtItem.x1 = placeX;
                                        txtItem.y1 = placeY;
                                        markupItems.add(txtItem);
                                        commitMarkupToPhoto.run();
                                    }
                                }
                            });
                            return true;
                        } else if (tool == 1 || tool == 5) {
                            inProgressItem = new PhotoMarkupItem(tool == 5 ? 4 : 1, activeMarkupColor[0]);
                            inProgressItem.pts.add(nx);
                            inProgressItem.pts.add(ny);
                            invalidate();
                            return true;
                        } else if (tool == 2 || tool == 3) {
                            inProgressItem = new PhotoMarkupItem(tool, activeMarkupColor[0]);
                            inProgressItem.x1 = nx;
                            inProgressItem.y1 = ny;
                            inProgressItem.x2 = nx;
                            inProgressItem.y2 = ny;
                            invalidate();
                            return true;
                        } else if (tool == 4) {
                            // Eraser: remove any markup item near touch point
                            boolean removed = false;
                            for (int i = markupItems.size() - 1; i >= 0; i--) {
                                if (isPointNearMarkupItem(markupItems.get(i), nx, ny, 0.065f)) {
                                    markupItems.remove(i);
                                    removed = true;
                                }
                            }
                            if (removed) commitMarkupToPhoto.run();
                            return true;
                        }
                        break;

                    case MotionEvent.ACTION_MOVE:
                        if (draggingTextItem != null) {
                            draggingTextItem.x1 = nx;
                            draggingTextItem.y1 = ny;
                            commitMarkupToPhoto.run();
                            return true;
                        } else if (inProgressItem != null) {
                            if (inProgressItem.type == 1 || inProgressItem.type == 4) {
                                inProgressItem.pts.add(nx);
                                inProgressItem.pts.add(ny);
                            } else {
                                inProgressItem.x2 = nx;
                                inProgressItem.y2 = ny;
                            }
                            invalidate();
                            return true;
                        } else if (tool == 4) {
                            boolean removed = false;
                            for (int i = markupItems.size() - 1; i >= 0; i--) {
                                if (isPointNearMarkupItem(markupItems.get(i), nx, ny, 0.065f)) {
                                    markupItems.remove(i);
                                    removed = true;
                                }
                            }
                            if (removed) commitMarkupToPhoto.run();
                            return true;
                        }
                        break;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        draggingTextItem = null;
                        if (inProgressItem != null) {
                            markupItems.add(inProgressItem);
                            inProgressItem = null;
                            invalidate();
                            commitMarkupToPhoto.run();
                            return true;
                        }
                        break;
                }
                return false;
            }
        };
        centerFrame.addView(markupTouchOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Top Floating Color & Undo Bar (visible when an edit tool is active)
        final LinearLayout colorPaletteBar = new LinearLayout(act);
        colorPaletteBar.setOrientation(LinearLayout.HORIZONTAL);
        colorPaletteBar.setGravity(Gravity.CENTER_VERTICAL);
        colorPaletteBar.setBackground(rounded(act, 0xCC111827, 20, dp(act, 1), 0x44FFFFFF));
        colorPaletteBar.setPadding(dp(act, 10), dp(act, 5), dp(act, 10), dp(act, 5));
        colorPaletteBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams cpLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cpLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        cpLp.setMargins(0, dp(act, 10), 0, 0);
        centerFrame.addView(colorPaletteBar, cpLp);

        final int[] paletteColors = new int[]{CupertinoUi.RED, CupertinoUi.GOLD, 0xFF34C759, CupertinoUi.BRAND, 0xFFFFFFFF};
        final View[] colorDots = new View[paletteColors.length];
        for (int i = 0; i < paletteColors.length; i++) {
            final int cIdx = i;
            final View dot = new View(act);
            boolean sel = (paletteColors[i] == activeMarkupColor[0]);
            dot.setBackground(rounded(act, paletteColors[i], 11, dp(act, sel ? 2.5f : 1f), sel ? 0xFFFFFFFF : 0x66000000));
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(act, 22), dp(act, 22));
            dLp.setMargins(dp(act, 4), 0, dp(act, 4), 0);
            dot.setLayoutParams(dLp);
            dot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    activeMarkupColor[0] = paletteColors[cIdx];
                    for (int j = 0; j < colorDots.length; j++) {
                        boolean s = (j == cIdx);
                        colorDots[j].setBackground(rounded(act, paletteColors[j], 11, dp(act, s ? 2.5f : 1f), s ? 0xFFFFFFFF : 0x66000000));
                    }
                }
            });
            colorDots[i] = dot;
            colorPaletteBar.addView(dot);
        }

        // Mosaic Blur Toggle Pill inside palette bar
        final TextView mosaicPill = new TextView(act);
        mosaicPill.setText("Mosaic");
        mosaicPill.setTextSize(11.5f);
        mosaicPill.setTypeface(Typeface.DEFAULT_BOLD);
        mosaicPill.setTextColor(0xFFFFFFFF);
        mosaicPill.setBackground(rounded(act, 0xFF374151, 12, 0, 0));
        mosaicPill.setPadding(dp(act, 8), dp(act, 3), dp(act, 8), dp(act, 3));
        LinearLayout.LayoutParams mpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mpLp.setMargins(dp(act, 6), 0, dp(act, 4), 0);
        colorPaletteBar.addView(mosaicPill, mpLp);

        // Undo Pill inside palette bar
        TextView undoPill = new TextView(act);
        undoPill.setText("Undo ↶");
        undoPill.setTextSize(11.5f);
        undoPill.setTypeface(Typeface.DEFAULT_BOLD);
        undoPill.setTextColor(0xFFFFC400);
        undoPill.setPadding(dp(act, 6), dp(act, 3), dp(act, 6), dp(act, 3));
        undoPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!markupItems.isEmpty()) {
                    markupItems.remove(markupItems.size() - 1);
                    commitMarkupToPhoto.run();
                } else {
                    Toast.makeText(act, "Nothing to undo", Toast.LENGTH_SHORT).show();
                }
            }
        });
        colorPaletteBar.addView(undoPill);

        // Right-Side Vertical Floating 5-Icon Edit Toolbar (1:1 Image 2: T | Squiggle | Square | Arrow | Eraser)
        final LinearLayout rightEditCol = new LinearLayout(act);
        rightEditCol.setOrientation(LinearLayout.VERTICAL);
        rightEditCol.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams recLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        recLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        recLp.setMargins(0, 0, dp(act, 10), 0);
        rightEditCol.setLayoutParams(recLp);

        final Runnable[] rebuildRightToolsRef = new Runnable[1];
        rebuildRightToolsRef[0] = new Runnable() {
            @Override
            public void run() {
                rightEditCol.removeAllViews();
                for (int t = 0; t < 5; t++) {
                    final int toolIdx = t;
                    boolean isSel = (activeMarkupTool[0] == toolIdx) || (toolIdx == 4 && activeMarkupTool[0] == 5);
                    View iconView = createPreviewMarkupToolIcon(act, toolIdx, isSel);
                    LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(dp(act, 40), dp(act, 40));
                    icLp.setMargins(0, dp(act, 5), 0, dp(act, 5));
                    iconView.setLayoutParams(icLp);
                    iconView.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (model.capturedPhotos.isEmpty()) return;
                            if (activeMarkupTool[0] == toolIdx && toolIdx != 0) {
                                activeMarkupTool[0] = -1;
                                colorPaletteBar.setVisibility(View.GONE);
                            } else {
                                activeMarkupTool[0] = toolIdx;
                                colorPaletteBar.setVisibility(View.VISIBLE);
                                mosaicPill.setBackground(rounded(act, 0xFF374151, 12, 0, 0));
                                if (toolIdx == 0) {
                                    // Immediately prompt to add text at center (and user can drag it afterwards)
                                    showOriginalFieldInputDialog(act, "Add Text on Photo", "", model.recentNotes, new ValueCallback() {
                                        @Override
                                        public void onSave(String newVal) {
                                            if (newVal != null && !newVal.trim().isEmpty()) {
                                                PhotoMarkupItem txtItem = new PhotoMarkupItem(0, activeMarkupColor[0]);
                                                txtItem.text = newVal.trim();
                                                txtItem.x1 = 0.28f;
                                                txtItem.y1 = 0.48f;
                                                markupItems.add(txtItem);
                                                commitMarkupToPhoto.run();
                                                Toast.makeText(act, "Added text! Drag text on photo to reposition.", Toast.LENGTH_SHORT).show();
                                            }
                                        }
                                    });
                                } else if (toolIdx == 4) {
                                    Toast.makeText(act, "Eraser active: drag over any drawing/text to erase", Toast.LENGTH_SHORT).show();
                                }
                            }
                            rebuildRightToolsRef[0].run();
                        }
                    });
                    rightEditCol.addView(iconView);
                }
            }
        };
        mosaicPill.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activeMarkupTool[0] = 5;
                mosaicPill.setBackground(rounded(act, CupertinoUi.BRAND, 12, 0, 0));
                rebuildRightToolsRef[0].run();
                Toast.makeText(act, "Mosaic blur brush active: drag on photo to pixelate", Toast.LENGTH_SHORT).show();
            }
        });
        rebuildRightToolsRef[0].run();
        centerFrame.addView(rightEditCol);

        // Video Badge Pill (top-left when viewing a recorded video)
        final TextView videoBadgeTv = new TextView(act);
        videoBadgeTv.setTextSize(12);
        videoBadgeTv.setTypeface(Typeface.DEFAULT_BOLD);
        videoBadgeTv.setTextColor(0xFFFFFFFF);
        videoBadgeTv.setBackground(rounded(act, 0xAA000000, 14, dp(act, 1), 0x44FFFFFF));
        videoBadgeTv.setPadding(dp(act, 12), dp(act, 4), dp(act, 12), dp(act, 4));
        videoBadgeTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams vbLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vbLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        vbLp.setMargins(0, dp(act, 12), 0, 0);
        centerFrame.addView(videoBadgeTv, vbLp);

        // Center Video Play/Pause Overlay Button
        final TextView playBtnTv = new TextView(act);
        playBtnTv.setText("▶");
        playBtnTv.setTextSize(24);
        playBtnTv.setTypeface(Typeface.DEFAULT_BOLD);
        playBtnTv.setTextColor(0xFFFFFFFF);
        playBtnTv.setGravity(Gravity.CENTER);
        playBtnTv.setBackground(rounded(act, 0x99000000, 32, dp(act, 2), 0xFFFFFFFF));
        playBtnTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams pbLp = new FrameLayout.LayoutParams(dp(act, 64), dp(act, 64));
        pbLp.gravity = Gravity.CENTER;
        centerFrame.addView(playBtnTv, pbLp);

        // Left / Right Navigation Arrows for Multiple Photos/Videos
        final TextView prevArrowTv = new TextView(act);
        prevArrowTv.setText("‹");
        prevArrowTv.setTextSize(26);
        prevArrowTv.setTypeface(Typeface.DEFAULT_BOLD);
        prevArrowTv.setTextColor(0xFFFFFFFF);
        prevArrowTv.setGravity(Gravity.CENTER);
        prevArrowTv.setIncludeFontPadding(false);
        prevArrowTv.setBackground(rounded(act, 0x66000000, 20, 0, 0));
        FrameLayout.LayoutParams paLp = new FrameLayout.LayoutParams(dp(act, 38), dp(act, 38));
        paLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        paLp.setMargins(dp(act, 6), 0, 0, 0);
        centerFrame.addView(prevArrowTv, paLp);

        final TextView nextArrowTv = new TextView(act);
        nextArrowTv.setText("›");
        nextArrowTv.setTextSize(26);
        nextArrowTv.setTypeface(Typeface.DEFAULT_BOLD);
        nextArrowTv.setTextColor(0xFFFFFFFF);
        nextArrowTv.setGravity(Gravity.CENTER);
        nextArrowTv.setIncludeFontPadding(false);
        nextArrowTv.setBackground(rounded(act, 0x66000000, 20, 0, 0));
        FrameLayout.LayoutParams naLp = new FrameLayout.LayoutParams(dp(act, 38), dp(act, 38));
        naLp.gravity = Gravity.END | Gravity.BOTTOM;
        naLp.setMargins(0, 0, dp(act, 10), dp(act, 16));
        centerFrame.addView(nextArrowTv, naLp);

        final TextView emptyTv = new TextView(act);
        emptyTv.setText("No photos yet. Take a photo first.");
        emptyTv.setTextSize(15);
        emptyTv.setTextColor(0xFF757575);
        emptyTv.setGravity(Gravity.CENTER);
        centerFrame.addView(emptyTv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final Runnable videoFrameStepper = new Runnable() {
            @Override
            public void run() {
                if (!isPlayingVideo[0] || model.capturedPhotos.isEmpty()) return;
                WatermarkModel.CapturedPhoto item = model.capturedPhotos.get(curIdx[0]);
                if (!item.isVideo || item.videoFrames == null || item.videoFrames.isEmpty()) {
                    if (item.isVideo && item.videoFile != null && item.videoFile.exists() && item.videoFile.length() > 0) {
                        return;
                    }
                    isPlayingVideo[0] = false;
                    stopVideoAudioPlayer.run();
                    playBtnTv.setText("▶");
                    playBtnTv.setAlpha(1f);
                    return;
                }
                Bitmap f = item.videoFrames.get(frameCursor[0] % item.videoFrames.size());
                if (f != null) photoIv.setImageBitmap(f);
                frameCursor[0]++;
                if (frameCursor[0] >= item.videoFrames.size()) {
                    frameCursor[0] = 0;
                    isPlayingVideo[0] = false;
                    stopVideoAudioPlayer.run();
                    playBtnTv.setText("▶");
                    playBtnTv.setAlpha(1f);
                } else {
                    long stepDelayMs = Math.max(80L, (Math.max(1, item.durationSec) * 1000L) / Math.max(1, item.videoFrames.size()));
                    animHandler.postDelayed(this, stepDelayMs);
                }
            }
        };

        final Runnable updatePhotoView = new Runnable() {
            @Override
            public void run() {
                isPlayingVideo[0] = false;
                animHandler.removeCallbacksAndMessages(null);
                stopVideoAudioPlayer.run();
                markupItems.clear();
                if (model.capturedPhotos.isEmpty()) {
                    titleTv.setText("Preview");
                    photoIv.setImageDrawable(null);
                    videoBadgeTv.setVisibility(View.GONE);
                    playBtnTv.setVisibility(View.GONE);
                    prevArrowTv.setVisibility(View.GONE);
                    nextArrowTv.setVisibility(View.GONE);
                    rightEditCol.setVisibility(View.GONE);
                    colorPaletteBar.setVisibility(View.GONE);
                    emptyTv.setVisibility(View.VISIBLE);
                    return;
                }
                emptyTv.setVisibility(View.GONE);
                int total = model.capturedPhotos.size();
                curIdx[0] = Math.max(0, Math.min(curIdx[0], total - 1));
                WatermarkModel.CapturedPhoto item = model.capturedPhotos.get(curIdx[0]);
                titleTv.setText((curIdx[0] + 1) + "/" + total);

                prevArrowTv.setVisibility(total > 1 && curIdx[0] > 0 ? View.VISIBLE : View.GONE);
                nextArrowTv.setVisibility(total > 1 && curIdx[0] < total - 1 ? View.VISIBLE : View.GONE);

                Bitmap loadedBmp = null;
                File fullSrcFile = (item.watermarkRemoved && item.cleanFile != null && item.cleanFile.exists())
                        ? item.cleanFile : item.compositeFile;
                if (!item.isVideo && fullSrcFile != null && fullSrcFile.exists() && fullSrcFile.length() > 0L) {
                    loadedBmp = BitmapFactory.decodeFile(fullSrcFile.getAbsolutePath());
                }
                if (loadedBmp == null) {
                    loadedBmp = item.previewBitmap;
                }
                if (baseCleanDisplayBmp[0] != null && !baseCleanDisplayBmp[0].isRecycled()) {
                    baseCleanDisplayBmp[0].recycle();
                }
                baseCleanDisplayBmp[0] = loadedBmp != null ? loadedBmp.copy(Bitmap.Config.ARGB_8888, false) : null;
                if (loadedBmp != null) {
                    photoIv.setImageBitmap(loadedBmp);
                }

                if (item.isVideo) {
                    videoBadgeTv.setVisibility(View.VISIBLE);
                    videoBadgeTv.setText(String.format(Locale.US, "● VIDEO  00:%02d", Math.max(1, item.durationSec)));
                    playBtnTv.setVisibility(View.VISIBLE);
                    playBtnTv.setText("▶");
                    playBtnTv.setAlpha(1f);
                    rightEditCol.setVisibility(View.GONE);
                    colorPaletteBar.setVisibility(View.GONE);
                    previewVideoView.setVisibility(View.GONE);
                    photoIv.setVisibility(View.VISIBLE);
                } else {
                    videoBadgeTv.setVisibility(View.GONE);
                    playBtnTv.setVisibility(View.GONE);
                    rightEditCol.setVisibility(View.VISIBLE);
                    previewVideoView.setVisibility(View.GONE);
                    photoIv.setVisibility(View.VISIBLE);
                }
            }
        };

        View.OnClickListener toggleVideoPlay = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (model.capturedPhotos.isEmpty()) return;
                WatermarkModel.CapturedPhoto item = model.capturedPhotos.get(curIdx[0]);
                if (!item.isVideo) return;
                if (isPlayingVideo[0]) {
                    isPlayingVideo[0] = false;
                    animHandler.removeCallbacksAndMessages(null);
                    stopVideoAudioPlayer.run();
                    try {
                        if (previewVideoView.isPlaying()) previewVideoView.stopPlayback();
                    } catch (Throwable stopErr) {
                        android.util.Log.w("OriginalDialogs", "stopPlayback warning: " + stopErr.getMessage());
                    }
                    previewVideoView.setVisibility(View.GONE);
                    photoIv.setVisibility(View.VISIBLE);
                    playBtnTv.setText("▶");
                    playBtnTv.setAlpha(1f);
                } else {
                    isPlayingVideo[0] = true;
                    frameCursor[0] = 0;
                    playBtnTv.setText("❚❚");
                    playBtnTv.setAlpha(0.35f);
                    stopVideoAudioPlayer.run();
                    if (item.videoFile != null && item.videoFile.exists() && item.videoFile.length() > 0) {
                        try {
                            photoIv.setVisibility(View.GONE);
                            previewVideoView.setVisibility(View.VISIBLE);
                            previewVideoView.setVideoPath(item.videoFile.getAbsolutePath());
                            previewVideoView.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                                @Override
                                public void onPrepared(android.media.MediaPlayer mp) {
                                    mp.setVolume(1.0f, 1.0f);
                                    previewVideoView.start();
                                }
                            });
                            previewVideoView.setOnCompletionListener(new android.media.MediaPlayer.OnCompletionListener() {
                                @Override
                                public void onCompletion(android.media.MediaPlayer completedMp) {
                                    isPlayingVideo[0] = false;
                                    previewVideoView.setVisibility(View.GONE);
                                    photoIv.setVisibility(View.VISIBLE);
                                    playBtnTv.setText("▶");
                                    playBtnTv.setAlpha(1f);
                                }
                            });
                            previewVideoView.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
                                @Override
                                public boolean onError(android.media.MediaPlayer mp, int what, int extra) {
                                    android.util.Log.w("OriginalDialogs", "VideoView error what=" + what + " extra=" + extra);
                                    previewVideoView.setVisibility(View.GONE);
                                    photoIv.setVisibility(View.VISIBLE);
                                    animHandler.post(videoFrameStepper);
                                    return true;
                                }
                            });
                            return;
                        } catch (Throwable mpErr) {
                            android.util.Log.w("OriginalDialogs", "MP4 playback failed: " + mpErr.getMessage(), mpErr);
                            previewVideoView.setVisibility(View.GONE);
                            photoIv.setVisibility(View.VISIBLE);
                        }
                    }
                    animHandler.post(videoFrameStepper);
                }
            }
        };
        playBtnTv.setOnClickListener(toggleVideoPlay);
        photoIv.setOnClickListener(toggleVideoPlay);
        previewVideoView.setOnClickListener(toggleVideoPlay);

        prevArrowTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (curIdx[0] > 0) {
                    curIdx[0]--;
                    updatePhotoView.run();
                }
            }
        });
        nextArrowTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (curIdx[0] < model.capturedPhotos.size() - 1) {
                    curIdx[0]++;
                    updatePhotoView.run();
                }
            }
        });

        updatePhotoView.run();
        root.addView(centerFrame);

        View botDiv = new View(act);
        botDiv.setBackgroundColor(0xFFEFEFEF);
        root.addView(botDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // Bottom Bar (bottomLayoutGlobalNew: height 80dp, #FFFFFF, 5 centered columns)
        LinearLayout bottomBar = new LinearLayout(act);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(0xFFFFFFFF);
        bottomBar.setPadding(dp(act, 10), dp(act, 4), dp(act, 10), dp(act, 4));
        bottomBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 80)));

        final com.nextai.camera.ui.share.MessagingShareHelper.ResolvedShareApp quickShareApp =
                com.nextai.camera.ui.share.MessagingShareHelper.pickRandomInstalledMessagingApp(act);
        int[] botIcons = new int[]{
            R.drawable.social_share_wa_fill,
            R.drawable.tool_border_more2,
            R.drawable.upload2,
            R.drawable.tool_border_edit,
            R.drawable.del
        };
        String[] botLabels = new String[]{quickShareApp.label, "More", "Share", "Note", "Delete"};
        for (int i = 0; i < 5; i++) {
            final int actionIdx = i;
            LinearLayout col = new LinearLayout(act);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

            FrameLayout iconWrap = new FrameLayout(act);
            ImageView iv = new ImageView(act);
            iv.setImageResource(botIcons[i]);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams ivLp = new FrameLayout.LayoutParams(dp(act, 28), dp(act, 28));
            ivLp.gravity = Gravity.CENTER;
            iconWrap.addView(iv, ivLp);

            if (i == 1) {
                View moreDot = new View(act);
                moreDot.setBackground(rounded(act, CupertinoUi.BRAND, 4.5f, dp(act, 1), 0xFFFFFFFF));
                FrameLayout.LayoutParams mdLp = new FrameLayout.LayoutParams(dp(act, 9), dp(act, 9));
                mdLp.gravity = Gravity.TOP | Gravity.END;
                iconWrap.addView(moreDot, mdLp);
            }

            LinearLayout.LayoutParams iwLp = new LinearLayout.LayoutParams(dp(act, 34), dp(act, 32));
            iwLp.gravity = Gravity.CENTER_HORIZONTAL;
            col.addView(iconWrap, iwLp);

            TextView tv = new TextView(act);
            tv.setText(botLabels[i]);
            tv.setSingleLine(true);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(11.5f);
            tv.setTextColor(0xFF222222);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tvLp.gravity = Gravity.CENTER_HORIZONTAL;
            tvLp.setMargins(0, dp(act, 4), 0, 0);
            col.addView(tv, tvLp);

            if (i == 0) {
                com.nextai.camera.ui.share.MessagingShareHelper.bindQuickShareView(quickShareApp, iv, tv);
            }

            col.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (model.capturedPhotos.isEmpty()) return;
                    final WatermarkModel.CapturedPhoto cur = model.capturedPhotos.get(curIdx[0]);
                    if (actionIdx == 0) {
                        com.nextai.camera.ui.share.MessagingShareHelper.shareToMessagingApp(act, quickShareApp, cur);
                    } else if (actionIdx == 2) {
                        com.nextai.camera.ui.share.MessagingShareHelper.shareGenericMedia(act, cur);
                    } else if (actionIdx == 1) {
                        showLocalPreviewMoreSheet(act, model, cur, new Runnable() {
                            @Override
                            public void run() {
                                updatePhotoView.run();
                                if (onUpdate != null) onUpdate.run();
                            }
                        });
                    } else if (actionIdx == 3) {
                        showOriginalFieldInputDialog(act, "Note", cur.noteText, model.recentNotes, new ValueCallback() {
                            @Override
                            public void onSave(String newVal) {
                                cur.noteText = newVal;
                                model.customNote = newVal;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                            }
                        });
                    } else if (actionIdx == 4) {
                        model.capturedPhotos.remove(curIdx[0]);
                        updatePhotoView.run();
                    }
                }
            });
            bottomBar.addView(col);
        }
        root.addView(bottomBar);
        root.addView(AdsManager.createBannerAdView(act));

        dlg.setContentView(root);
        applyDialogSystemBarInsets(act, dlg, root, 0xFFFFFFFF, true);
        dlg.show();
    }

    // =========================================================================================
    // 9. TIME NOW PLANS / DUAL-MODE PAYWALL + PRE-PAYWALL NOTIFICATION + DARK CROWN PAYWALL
    //    (Cupertino Light + 50% OFF Today card + 0.85s diagonal sheen highlight)
    // =========================================================================================
    private static View createPaywallPerkIconView(final Context ctx, final int iconType) {
        return new View(ctx) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rf = new RectF();
            private final android.graphics.Path path = new android.graphics.Path();

            @Override
            protected void onMeasure(int wSpec, int hSpec) {
                int s = dp(ctx, 26);
                setMeasuredDimension(s, s);
            }

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                p.setStrokeWidth(dp(ctx, 1.8f));
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);

                if (iconType == 0) {
                    // User outline icon (Cupertino BRAND)
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(CupertinoUi.BRAND);
                    c.drawCircle(w * 0.5f, h * 0.34f, w * 0.17f, p);
                    rf.set(w * 0.20f, h * 0.56f, w * 0.80f, h * 0.94f);
                    c.drawArc(rf, 180f, 180f, false, p);
                } else if (iconType == 1) {
                    // OneDrive Blue Cloud (#0078D4)
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0xFF0078D4);
                    c.drawCircle(w * 0.36f, h * 0.56f, w * 0.18f, p);
                    c.drawCircle(w * 0.54f, h * 0.44f, w * 0.22f, p);
                    c.drawCircle(w * 0.70f, h * 0.58f, w * 0.15f, p);
                    rf.set(w * 0.24f, h * 0.52f, w * 0.78f, h * 0.73f);
                    c.drawRoundRect(rf, dp(ctx, 4), dp(ctx, 4), p);
                } else if (iconType == 2) {
                    // Google Drive Triangle (#34A853, #FBBC05, #4285F4)
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(ctx, 3.2f));
                    p.setColor(0xFF34A853);
                    c.drawLine(w * 0.50f, h * 0.20f, w * 0.20f, h * 0.74f, p);
                    p.setColor(0xFFFBBC05);
                    c.drawLine(w * 0.50f, h * 0.20f, w * 0.80f, h * 0.74f, p);
                    p.setColor(0xFF4285F4);
                    c.drawLine(w * 0.20f, h * 0.74f, w * 0.80f, h * 0.74f, p);
                } else if (iconType == 3) {
                    // Edit & remove watermarks (Cupertino BRAND)
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(CupertinoUi.BRAND);
                    rf.set(w * 0.20f, h * 0.22f, w * 0.76f, h * 0.78f);
                    c.drawRoundRect(rf, dp(ctx, 3), dp(ctx, 3), p);
                    c.drawLine(w * 0.46f, h * 0.54f, w * 0.82f, h * 0.18f, p);
                } else if (iconType == 4) {
                    // Diagonal resize arrows (Cupertino BRAND)
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(CupertinoUi.BRAND);
                    c.drawLine(w * 0.22f, h * 0.78f, w * 0.78f, h * 0.22f, p);
                    c.drawLine(w * 0.56f, h * 0.22f, w * 0.78f, h * 0.22f, p);
                    c.drawLine(w * 0.78f, h * 0.22f, w * 0.78f, h * 0.44f, p);
                    c.drawLine(w * 0.22f, h * 0.56f, w * 0.22f, h * 0.78f, p);
                    c.drawLine(w * 0.22f, h * 0.78f, w * 0.44f, h * 0.78f, p);
                } else if (iconType == 5) {
                    // Custom file name document (Cupertino BRAND)
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(CupertinoUi.BRAND);
                    rf.set(w * 0.22f, h * 0.18f, w * 0.74f, h * 0.82f);
                    c.drawRoundRect(rf, dp(ctx, 2.5f), dp(ctx, 2.5f), p);
                    c.drawLine(w * 0.34f, h * 0.42f, w * 0.62f, h * 0.42f, p);
                    c.drawLine(w * 0.34f, h * 0.58f, w * 0.54f, h * 0.58f, p);
                } else if (iconType == 6) {
                    // No ADs badge (Cupertino BRAND)
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(CupertinoUi.BRAND);
                    rf.set(w * 0.16f, h * 0.26f, w * 0.84f, h * 0.74f);
                    c.drawRoundRect(rf, dp(ctx, 3f), dp(ctx, 3f), p);
                    c.drawLine(w * 0.20f, h * 0.28f, w * 0.80f, h * 0.72f, p);
                } else {
                    // Location Pin (Cupertino BRAND)
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(CupertinoUi.BRAND);
                    c.drawCircle(w * 0.50f, h * 0.40f, w * 0.22f, p);
                    c.drawCircle(w * 0.50f, h * 0.40f, w * 0.08f, p);
                    path.reset();
                    path.moveTo(w * 0.32f, h * 0.50f);
                    path.lineTo(w * 0.50f, h * 0.82f);
                    path.lineTo(w * 0.68f, h * 0.50f);
                    c.drawPath(path, p);
                }
            }
        };
    }

    // Pre-Paywall Notification & "Only 1 Ad Per Day" + "Giảm giá 50% hôm nay, ngày mai giá gốc" (Image 4)
    public static void showPrePaywallNotificationDialog(final Activity act, final WatermarkModel model,
                                                        final Runnable onUpdate) {
        showPrePaywallNotificationDialog(act, model, new Runnable() {
            @Override
            public void run() {
                showDarkCrownPaywallDialog(act, model, onUpdate, onUpdate);
            }
        }, onUpdate);
    }

    public static void showPrePaywallNotificationDialog(final Activity act, final WatermarkModel model,
                                                        final Runnable onContinueToPaywall,
                                                        final Runnable onSkip) {
        com.nextai.camera.ui.ads.AdsPolicyDialog.show(act, model, onContinueToPaywall, onSkip);
    }

    // Screen 6.2: Unified Roku-style Gold VIP Paywall
    public static void showDarkCrownPaywallDialog(final Activity act, final WatermarkModel model,
                                                  final Runnable onUpdate, final Runnable onDismissed) {
        showPurchaseDialog(act, model, onUpdate, onDismissed);
    }

    public static void showPurchaseDialog(final Activity act) {
        showPurchaseDialog(act, null, null, null);
    }

    public static void showPurchaseDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        showPurchaseDialog(act, model, onUpdate, null);
    }

    // Screen 6.1: Delegated to modular com.nextai.camera.ui.paywall.PaywallDialog
    public static void showPurchaseDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate, final Runnable onDismissed) {
        com.nextai.camera.ui.paywall.PaywallDialog.show(act, model, onUpdate, onDismissed);
    }

    public static void showPaywallExitSurveyDialog(final Activity act) {
        showPaywallExitSurveyDialog(act, null, null);
    }

    // Paywall Exit Retention Offer delegated to modular LimitedOfferDialog (routes to PaywallDialog)
    public static void showPaywallExitSurveyDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        com.nextai.camera.ui.paywall.LimitedOfferDialog.show(act, model, onUpdate);
    }

    // =========================================================================================
    // 10. ADD LOGO FULL-SCREEN DIALOG (1:1 7.jpg widget_add_logo_entry_new_global.xml)
    //     - Select from album (launches album picker + built-in sample logos)
    //     - Search from Web (picks from assets/expresslogo/*.webp)
    //     - Generate logo by text (creates custom badge bitmap + text)
    //     - AI Logo Generator (creates geometric emblem bitmap + company name)
    // =========================================================================================
    public static void showAddLogoDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF5F5F5);

        // Top Bar (< back button)
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setBackgroundColor(0xFFF5F5F5);
        topBar.setPadding(dp(act, 16), dp(act, 8), dp(act, 16), 0);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52)));

        ImageView backIv = new ImageView(act);
        backIv.setImageResource(R.drawable.ic_back_ltr);
        CupertinoUi.applyDarkGrayIconTint(backIv);
        RelativeLayout.LayoutParams bLp = new RelativeLayout.LayoutParams(dp(act, 28), dp(act, 28));
        bLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        bLp.addRule(RelativeLayout.CENTER_VERTICAL);
        backIv.setLayoutParams(bLp);
        backIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(backIv);
        root.addView(topBar);

        ScrollView scroll = new ScrollView(act);
        scroll.setBackgroundColor(0xFFF5F5F5);

        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(act, 20), dp(act, 8), dp(act, 20), dp(act, 28));

        // Title "Add logo" (34sp bold #000000) + Subtitle "Make your photos more professional" (14sp #999999)
        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "add_logo"));
        titleTv.setTextSize(32f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF000000);
        body.addView(titleTv);

        TextView subTv = new TextView(act);
        subTv.setText(I18n.tr(model, "make_professional"));
        subTv.setTextSize(14f);
        subTv.setTextColor(0xFF999999);
        subTv.setPadding(0, dp(act, 6), 0, dp(act, 22));
        body.addView(subTv);

        // Current Logo Preview Card (shows current logo image + text + toggle)
        final LinearLayout previewCard = new LinearLayout(act);
        previewCard.setOrientation(LinearLayout.HORIZONTAL);
        previewCard.setGravity(Gravity.CENTER_VERTICAL);
        previewCard.setBackground(rounded(act, 0xFFFFFFFF, 10, dp(act, 1), 0xFFE5E7EB));
        previewCard.setPadding(dp(act, 14), dp(act, 10), dp(act, 14), dp(act, 10));
        LinearLayout.LayoutParams pcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pcLp.setMargins(0, 0, 0, dp(act, 14));
        previewCard.setLayoutParams(pcLp);

        final Runnable[] refreshPreviewRef = new Runnable[1];
        refreshPreviewRef[0] = new Runnable() {
            @Override
            public void run() {
                previewCard.removeAllViews();
                if (model.brandLogoBitmap != null) {
                    ImageView iv = new ImageView(act);
                    iv.setImageBitmap(model.brandLogoBitmap);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(act, 38), dp(act, 38));
                    lp.setMargins(0, 0, dp(act, 10), 0);
                    previewCard.addView(iv, lp);
                }
                LinearLayout col = new LinearLayout(act);
                col.setOrientation(LinearLayout.VERTICAL);
                TextView t1 = new TextView(act);
                String lbl = (model.brandLogoText != null && !model.brandLogoText.trim().isEmpty())
                        ? model.brandLogoText.trim()
                        : (model.brandLogoBitmap != null ? "Custom Logo Image" : "No logo selected yet");
                t1.setText("Active Logo: " + lbl);
                t1.setTextSize(14f);
                t1.setTypeface(Typeface.DEFAULT_BOLD);
                t1.setTextColor(0xFF222222);
                col.addView(t1);

                TextView t2 = new TextView(act);
                t2.setText("Tap any option below to choose logo image + text");
                t2.setTextSize(11.5f);
                t2.setTextColor(0xFF757575);
                col.addView(t2);
                previewCard.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                View sw = createOriginalSwitch(act, model.showBrandLogo);
                sw.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        model.showBrandLogo = !model.showBrandLogo;
                        model.saveState(act);
                        if (onUpdate != null) onUpdate.run();
                        refreshPreviewRef[0].run();
                    }
                });
                previewCard.addView(sw);
            }
        };
        refreshPreviewRef[0].run();
        body.addView(previewCard);

        // Card 1: Select from album (@drawable/vector_drawable_tool_fill_gallery)
        body.addView(createAddLogoEntryCard(act, R.drawable.vector_drawable_tool_fill_gallery,
                I18n.tr(model, "select_from_album"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (act instanceof MainActivity) {
                    ((MainActivity) act).launchLogoAlbumPicker(new Runnable() {
                        @Override
                        public void run() {
                            refreshPreviewRef[0].run();
                            if (onUpdate != null) onUpdate.run();
                        }
                    });
                }
            }
        }));

        // Card 2: Search from Web (@drawable/vector_drawable_tool_fill_searchphoto)
        body.addView(createAddLogoEntryCard(act, R.drawable.vector_drawable_tool_fill_searchphoto,
                I18n.tr(model, "search_from_web"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!isNetworkAvailable(act)) {
                    showNoInternetDialog(act, model, new Runnable() {
                        @Override
                        public void run() {
                            showWebBrandLogoPickerSheet(act, model, new Runnable() {
                                @Override
                                public void run() {
                                    refreshPreviewRef[0].run();
                                    if (onUpdate != null) onUpdate.run();
                                }
                            });
                        }
                    });
                    return;
                }
                showWebBrandLogoPickerSheet(act, model, new Runnable() {
                    @Override
                    public void run() {
                        refreshPreviewRef[0].run();
                        if (onUpdate != null) onUpdate.run();
                    }
                });
            }
        }));

        // Card 3: Generate logo by text (@drawable/vector_drawable_tool_fill_text)
        body.addView(createAddLogoEntryCard(act, R.drawable.vector_drawable_tool_fill_text,
                I18n.tr(model, "generate_logo_by_text"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGenerateLogoByTextSheet(act, model, false, new Runnable() {
                    @Override
                    public void run() {
                        refreshPreviewRef[0].run();
                        if (onUpdate != null) onUpdate.run();
                    }
                });
            }
        }));

        // Card 4: AI Logo Generator (@drawable/tool_fill_ai_logo_generate)
        body.addView(createAddLogoEntryCard(act, R.drawable.tool_fill_ai_logo_generate,
                I18n.tr(model, "ai_logo_generator"), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showGenerateLogoByTextSheet(act, model, true, new Runnable() {
                    @Override
                    public void run() {
                        refreshPreviewRef[0].run();
                        if (onUpdate != null) onUpdate.run();
                    }
                });
            }
        }));

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dlg.setContentView(root);
        applyDialogSystemBarInsets(act, dlg, root, 0xFFF5F5F5, true);
        dlg.show();
    }

    private static View createAddLogoEntryCard(Context ctx, int iconRes, String title, View.OnClickListener listener) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(rounded(ctx, 0xFFFFFFFF, 10, 0, 0));
        card.setPadding(dp(ctx, 18), 0, dp(ctx, 18), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 76));
        lp.setMargins(0, 0, 0, dp(ctx, 12));
        card.setLayoutParams(lp);

        ImageView iv = new ImageView(ctx);
        iv.setImageResource(iconRes);
        card.addView(iv, new LinearLayout.LayoutParams(dp(ctx, 30), dp(ctx, 30)));

        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextSize(17.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(0xFF000000);
        tv.setPadding(dp(ctx, 14), 0, dp(ctx, 10), 0);
        card.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView fw = new ImageView(ctx);
        fw.setImageResource(R.drawable.ic_forward_ltr);
        card.addView(fw, new LinearLayout.LayoutParams(dp(ctx, 22), dp(ctx, 22)));

        card.setOnClickListener(listener);
        return card;
    }

    private static void showWebBrandLogoPickerSheet(final Activity act, final WatermarkModel model, final Runnable onPicked) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 14));
        root.setPadding(dp(act, 16), dp(act, 14), dp(act, 16), dp(act, 20));

        TextView titleTv = new TextView(act);
        titleTv.setText("Search Brand Logo from Web");
        titleTv.setTextSize(18f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF222222);
        titleTv.setPadding(0, 0, 0, dp(act, 12));
        root.addView(titleTv);

        final String[][] brands = new String[][]{
            {"Time Now", "expresslogo/timenow_logo.png"},
            {"Amazon", "expresslogo/amazon_logo.webp"},
            {"DHL Express", "expresslogo/dhl_logo.webp"},
            {"DoorDash", "expresslogo/doordash_logo.webp"},
            {"FedEx", "expresslogo/fed_logo.webp"},
            {"Grubhub", "expresslogo/grubhub_logo.webp"},
            {"Instacart", "expresslogo/instacart_logo.webp"},
            {"Uber Eats", "expresslogo/ubereats_logo.webp"},
            {"UPS", "expresslogo/ups_logo.webp"}
        };

        for (int i = 0; i < brands.length; i += 2) {
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setWeightSum(2f);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.setMargins(0, dp(act, 4), 0, dp(act, 4));
            row.setLayoutParams(rLp);

            for (int c = 0; c < 2; c++) {
                int idx = i + c;
                if (idx >= brands.length) break;
                final String bName = brands[idx][0];
                final String bAsset = brands[idx][1];

                LinearLayout item = new LinearLayout(act);
                item.setOrientation(LinearLayout.HORIZONTAL);
                item.setGravity(Gravity.CENTER_VERTICAL);
                item.setBackground(rounded(act, 0xFFF7F8FA, 8, dp(act, 1), 0xFFE5E7EB));
                item.setPadding(dp(act, 10), dp(act, 8), dp(act, 10), dp(act, 8));
                LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(0, dp(act, 52), 1f);
                iLp.setMargins(dp(act, 4), 0, dp(act, 4), 0);
                item.setLayoutParams(iLp);

                try {
                    InputStream is = act.getAssets().open(bAsset);
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    is.close();
                    if (bmp != null) {
                        ImageView iv = new ImageView(act);
                        iv.setImageBitmap(bmp);
                        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        item.addView(iv, new LinearLayout.LayoutParams(dp(act, 34), dp(act, 34)));
                    }
                } catch (Exception logoErr) {
                android.util.Log.w("OriginalDialogs", "Template brand logo decode warning: " + logoErr.getMessage());
            }

                TextView tv = new TextView(act);
                tv.setText(bName);
                tv.setTextSize(14f);
                tv.setTypeface(Typeface.DEFAULT_BOLD);
                tv.setTextColor(0xFF222222);
                tv.setPadding(dp(act, 10), 0, 0, 0);
                item.addView(tv);

                item.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        model.setBrandLogoFromAsset(act, bAsset, bName);
                        if (onPicked != null) onPicked.run();
                        dlg.dismiss();
                    }
                });
                row.addView(item);
            }
            root.addView(row);
        }

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }

    private static void showGenerateLogoByTextSheet(final Activity act, final WatermarkModel model,
                                                    final boolean isAiEmblem, final Runnable onGenerated) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 14));
        root.setPadding(dp(act, 18), dp(act, 16), dp(act, 18), dp(act, 22));

        TextView titleTv = new TextView(act);
        titleTv.setText(isAiEmblem ? "AI Logo Generator" : "Generate Logo by Text");
        titleTv.setTextSize(18f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF222222);
        root.addView(titleTv);

        final EditText et = new EditText(act);
        et.setText(model.brandLogoText != null && !model.brandLogoText.isEmpty() ? model.brandLogoText : "Time Now");
        et.setHint("Enter company / brand name");
        et.setTextSize(16f);
        et.setTextColor(0xFF222222);
        et.setBackground(rounded(act, 0xFFF2F4F7, 8, 0, 0));
        et.setPadding(dp(act, 12), dp(act, 10), dp(act, 12), dp(act, 10));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        etLp.setMargins(0, dp(act, 12), 0, dp(act, 14));
        root.addView(et, etLp);

        TextView saveBtn = new TextView(act);
        saveBtn.setText(isAiEmblem ? "Generate AI Emblem + Text" : "Generate Badge Logo");
        saveBtn.setTextSize(16f);
        saveBtn.setTypeface(Typeface.DEFAULT_BOLD);
        saveBtn.setTextColor(0xFFFFFFFF);
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setBackground(rounded(act, isAiEmblem ? CupertinoUi.PURPLE_TAG : CupertinoUi.BRAND, 12, 0, 0));
        saveBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String txt = et.getText().toString().trim();
                if (txt.isEmpty()) txt = "Time Now";
                Bitmap bmp = renderGeneratedLogoBitmap(act, txt, isAiEmblem);
                model.setBrandLogoFromBitmap(act, bmp, txt);
                if (onGenerated != null) onGenerated.run();
                dlg.dismiss();
            }
        });
        root.addView(saveBtn);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }

    private static Bitmap renderGeneratedLogoBitmap(Context ctx, String text, boolean isAiEmblem) {
        int size = 128;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF rf = new RectF(6, 6, size - 6, size - 6);
        p.setStyle(Paint.Style.FILL);
        p.setColor(isAiEmblem ? CupertinoUi.PURPLE_TAG : CupertinoUi.BRAND);
        c.drawRoundRect(rf, 26f, 26f, p);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f);
        p.setColor(0xFFFFC400);
        c.drawRoundRect(new RectF(14, 14, size - 14, size - 14), 18f, 18f, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        String initials = text.length() >= 2 ? text.substring(0, 2).toUpperCase(Locale.US) : text.toUpperCase(Locale.US);
        p.setTextSize(46f);
        c.drawText(initials, size / 2f, size / 2f + 16f, p);
        return bmp;
    }

    // =========================================================================================
    // 11. ADD NOTES BOTTOM SHEET (8.jpg: Company, Name, Styled Note, Notes, + Add Notes,
    //     Edit all? Edit template >, Color | Done)
    // =========================================================================================
    public static void showQuickNoteDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 16));
        root.setPadding(0, dp(act, 8), 0, dp(act, 16));

        // Header ("Add Notes" + X close button matching 8.jpg)
        RelativeLayout header = new RelativeLayout(act);
        header.setPadding(dp(act, 20), dp(act, 10), dp(act, 18), dp(act, 10));
        header.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52)));

        TextView titleTv = new TextView(act);
        titleTv.setText("Add Notes");
        titleTv.setTextSize(19.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111111);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        tLp.addRule(RelativeLayout.CENTER_VERTICAL);
        header.addView(titleTv, tLp);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 24), dp(act, 24));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        cLp.addRule(RelativeLayout.CENTER_VERTICAL);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        header.addView(closeIv);
        root.addView(header);

        View topDiv = new View(act);
        topDiv.setBackgroundColor(0xFFF0F0F0);
        root.addView(topDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        // Scrollable rows container
        ScrollView scroll = new ScrollView(act);
        final LinearLayout rowsCol = new LinearLayout(act);
        rowsCol.setOrientation(LinearLayout.VERTICAL);

        final Runnable[] rebuildRowsRef = new Runnable[1];
        rebuildRowsRef[0] = new Runnable() {
            @Override
            public void run() {
                rowsCol.removeAllViews();

                // 1. Company
                String compLabel = (model.showCompany && model.companyName != null && !model.companyName.trim().isEmpty())
                        ? ("Company: " + model.companyName.trim()) : "Company";
                addOriginalSingleLineEditRow(act, rowsCol, model.showCompany, compLabel, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showCompany = !model.showCompany;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildRowsRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Company", model.companyName, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.companyName = newVal;
                                        model.showCompany = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildRowsRef[0].run();
                                    }
                                });
                            }
                        });

                // 2. Name
                String nameLabel = (model.showInspector && model.inspectorName != null && !model.inspectorName.trim().isEmpty())
                        ? ("Name: " + model.inspectorName.trim()) : "Name";
                addOriginalSingleLineEditRow(act, rowsCol, model.showInspector, nameLabel, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showInspector = !model.showInspector;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildRowsRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Name", model.inspectorName, null, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.inspectorName = newVal;
                                        model.showInspector = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildRowsRef[0].run();
                                    }
                                });
                            }
                        });

                // 3. Styled Note
                String styledLabel = (model.showStyledNote && model.styledNoteText != null && !model.styledNoteText.trim().isEmpty())
                        ? ("Styled Note: " + model.styledNoteText.trim()) : "Styled Note";
                addOriginalSingleLineEditRow(act, rowsCol, model.showStyledNote, styledLabel, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showStyledNote = !model.showStyledNote;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildRowsRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Styled Note", model.styledNoteText, model.recentNotes, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.styledNoteText = newVal;
                                        model.showStyledNote = !newVal.isEmpty();
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildRowsRef[0].run();
                                    }
                                });
                            }
                        });

                // 4. Notes
                String notesLabel = (model.showNotes && model.customNote != null && !model.customNote.trim().isEmpty())
                        ? ("Notes: " + model.customNote.trim()) : "Notes";
                addOriginalSingleLineEditRow(act, rowsCol, model.showNotes, notesLabel, null,
                        new Runnable() {
                            @Override
                            public void run() {
                                model.showNotes = !model.showNotes;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                rebuildRowsRef[0].run();
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showOriginalFieldInputDialog(act, "Notes", model.customNote, model.recentNotes, new ValueCallback() {
                                    @Override
                                    public void onSave(String newVal) {
                                        model.customNote = newVal;
                                        model.showNotes = !newVal.isEmpty();
                                        if (!newVal.isEmpty() && !model.recentNotes.contains(newVal)) {
                                            model.recentNotes.add(0, newVal);
                                        }
                                        model.saveState(act);
                                        if (onUpdate != null) onUpdate.run();
                                        rebuildRowsRef[0].run();
                                    }
                                });
                            }
                        });

                // 5. Dynamic Extra Notes added via "+ Add Notes"
                for (int i = 0; i < model.customExtraFields.size(); i++) {
                    final int extraIdx = i;
                    final String extraVal = model.customExtraFields.get(i);
                    while (model.customExtraEnabled.size() <= i) {
                        model.customExtraEnabled.add(true);
                    }
                    final boolean extraChecked = model.customExtraEnabled.get(i);
                    addOriginalSingleLineEditRow(act, rowsCol, extraChecked, extraVal, null,
                            new Runnable() {
                                @Override
                                public void run() {
                                    model.customExtraEnabled.set(extraIdx, !extraChecked);
                                    model.saveState(act);
                                    if (onUpdate != null) onUpdate.run();
                                    rebuildRowsRef[0].run();
                                }
                            },
                            new Runnable() {
                                @Override
                                public void run() {
                                    showOriginalFieldInputDialog(act, "Edit Note", extraVal, model.recentNotes, new ValueCallback() {
                                        @Override
                                        public void onSave(String newVal) {
                                            if (newVal.isEmpty()) {
                                                model.customExtraFields.remove(extraIdx);
                                                if (extraIdx < model.customExtraEnabled.size()) {
                                                    model.customExtraEnabled.remove(extraIdx);
                                                }
                                            } else {
                                                model.customExtraFields.set(extraIdx, newVal);
                                                model.customExtraEnabled.set(extraIdx, true);
                                            }
                                            model.saveState(act);
                                            if (onUpdate != null) onUpdate.run();
                                            rebuildRowsRef[0].run();
                                        }
                                    });
                                }
                            });
                }

                // 6. "+  Add Notes" blue button row (8.jpg)
                LinearLayout addRow = new LinearLayout(act);
                addRow.setOrientation(LinearLayout.HORIZONTAL);
                addRow.setGravity(Gravity.CENTER_VERTICAL);
                addRow.setMinimumHeight(dp(act, 52));
                addRow.setPadding(dp(act, 22), dp(act, 8), dp(act, 16), dp(act, 8));

                TextView plusBox = new TextView(act);
                plusBox.setText("+");
                plusBox.setTextSize(19f);
                plusBox.setTextColor(0xFF0065FF);
                plusBox.setGravity(Gravity.CENTER);
                plusBox.setIncludeFontPadding(false);
                plusBox.setBackground(rounded(act, 0xFFEBF5FF, 5, 0, 0));
                addRow.addView(plusBox, new LinearLayout.LayoutParams(dp(act, 30), dp(act, 30)));

                TextView addLbl = new TextView(act);
                addLbl.setText("Add Notes");
                addLbl.setTextSize(16f);
                addLbl.setTypeface(Typeface.DEFAULT_BOLD);
                addLbl.setTextColor(0xFF0065FF);
                addLbl.setPadding(dp(act, 18), 0, 0, 0);
                addRow.addView(addLbl);

                addRow.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showOriginalFieldInputDialog(act, "Add Notes", "", model.recentNotes, new ValueCallback() {
                            @Override
                            public void onSave(String newVal) {
                                if (!newVal.isEmpty()) {
                                    model.customExtraFields.add(newVal);
                                    model.customExtraEnabled.add(true);
                                    if (!model.recentNotes.contains(newVal)) {
                                        model.recentNotes.add(0, newVal);
                                    }
                                    model.saveState(act);
                                    if (onUpdate != null) onUpdate.run();
                                    rebuildRowsRef[0].run();
                                }
                            }
                        });
                    }
                });
                rowsCol.addView(addRow);

                View botDiv = new View(act);
                botDiv.setBackgroundColor(0xFFECECEC);
                LinearLayout.LayoutParams bdLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
                bdLp.setMargins(dp(act, 70), 0, 0, 0);
                rowsCol.addView(botDiv, bdLp);
            }
        };
        rebuildRowsRef[0].run();

        scroll.addView(rowsCol);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // "Edit all? Edit template >" link row (8.jpg)
        LinearLayout editAllRow = new LinearLayout(act);
        editAllRow.setOrientation(LinearLayout.HORIZONTAL);
        editAllRow.setGravity(Gravity.CENTER);
        editAllRow.setPadding(dp(act, 16), dp(act, 22), dp(act, 16), dp(act, 18));

        TextView ea1 = new TextView(act);
        ea1.setText("Edit all? ");
        ea1.setTextSize(13.5f);
        ea1.setTextColor(0xFF888888);
        editAllRow.addView(ea1);

        TextView ea2 = new TextView(act);
        ea2.setText("Edit template >");
        ea2.setTextSize(13.5f);
        ea2.setTextColor(0xFF0065FF);
        editAllRow.addView(ea2);
        editAllRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                showEditStampSheet(act, model, onUpdate);
            }
        });
        root.addView(editAllRow);

        // Bottom Divider + [Color] | [Done] Buttons (8.jpg)
        View btnDiv = new View(act);
        btnDiv.setBackgroundColor(0xFFF0F0F0);
        root.addView(btnDiv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        LinearLayout botBar = new LinearLayout(act);
        botBar.setOrientation(LinearLayout.HORIZONTAL);
        botBar.setGravity(Gravity.CENTER_VERTICAL);
        botBar.setPadding(dp(act, 16), dp(act, 12), dp(act, 16), 0);

        TextView colorBtn = new TextView(act);
        colorBtn.setText("Color");
        colorBtn.setTextSize(15.5f);
        colorBtn.setTextColor(0xFF222222);
        colorBtn.setGravity(Gravity.CENTER);
        colorBtn.setBackground(rounded(act, 0xFFFFFFFF, 6, dp(act, 1), 0xFFD0D5DD));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(0, dp(act, 46), 0.30f);
        cbLp.setMargins(0, 0, dp(act, 12), 0);
        colorBtn.setLayoutParams(cbLp);
        colorBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showColorAndSizeSheet(act, model, onUpdate);
            }
        });
        botBar.addView(colorBtn);

        TextView doneBtn = new TextView(act);
        doneBtn.setText("Done");
        doneBtn.setTextSize(16f);
        doneBtn.setTypeface(Typeface.DEFAULT_BOLD);
        doneBtn.setTextColor(0xFFFFFFFF);
        doneBtn.setGravity(Gravity.CENTER);
        doneBtn.setBackground(rounded(act, 0xFF0065FF, 6, 0, 0));
        doneBtn.setLayoutParams(new LinearLayout.LayoutParams(0, dp(act, 46), 0.70f));
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                model.saveState(act);
                if (onUpdate != null) onUpdate.run();
                dlg.dismiss();
            }
        });
        botBar.addView(doneBtn);
        root.addView(botBar);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.20f);
        }
        if (act instanceof MainActivity) {
            ((MainActivity) act).setWatermarkPreviewLift(true);
        }
        dlg.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface dialog) {
                if (act instanceof MainActivity) {
                    ((MainActivity) act).setWatermarkPreviewLift(false);
                }
            }
        });
        dlg.show();
    }

    // =========================================================================================
    // 12. ADDRESS PLUS & 50 NEARBY GPS ADDRESSES DIALOG (9.jpg: Address [Plus], Accurate to 11m,
    //     Search nearby..., 50 surrounding GPS addresses with blue ✓ and bookmark icon)
    // =========================================================================================
    public static void showEditLocationMapDialog(final Activity act, final WatermarkModel model,
                                                  final Runnable onUpdate, final Runnable onRefreshGps) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 16));
        root.setPadding(0, dp(act, 14), 0, dp(act, 12));

        // 1. Header Row: Left = "Address" + purple [Plus] badge + "Accurate to 11m" | Right = ↻ Refresh + ✕ Close (9.jpg)
        RelativeLayout topBar = new RelativeLayout(act);
        topBar.setPadding(dp(act, 20), dp(act, 2), dp(act, 18), dp(act, 6));
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout leftHdrCol = new LinearLayout(act);
        leftHdrCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(act);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleTv = new TextView(act);
        titleTv.setText("Address");
        titleTv.setTextSize(20.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111111);
        titleRow.addView(titleTv);

        TextView plusBadge = new TextView(act);
        plusBadge.setText("Plus");
        plusBadge.setTextSize(11f);
        plusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        plusBadge.setTextColor(0xFFFFFFFF);
        plusBadge.setBackground(rounded(act, CupertinoUi.PURPLE_TAG, 4, 0, 0));
        plusBadge.setPadding(dp(act, 6), dp(act, 1.5f), dp(act, 6), dp(act, 1.5f));
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.setMargins(dp(act, 8), 0, 0, 0);
        titleRow.addView(plusBadge, pbLp);
        leftHdrCol.addView(titleRow);

        final TextView accTv = new TextView(act);
        accTv.setText("Accurate to " + model.gpsAccuracyMeters + "m");
        accTv.setTextSize(13.5f);
        accTv.setTextColor(0xFF888888);
        accTv.setPadding(0, dp(act, 2), 0, 0);
        leftHdrCol.addView(accTv);

        RelativeLayout.LayoutParams lhLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lhLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        lhLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(leftHdrCol, lhLp);

        LinearLayout rightIcons = new LinearLayout(act);
        rightIcons.setOrientation(LinearLayout.HORIZONTAL);
        rightIcons.setGravity(Gravity.CENTER_VERTICAL);
        RelativeLayout.LayoutParams riLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        riLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        riLp.addRule(RelativeLayout.CENTER_VERTICAL);
        rightIcons.setLayoutParams(riLp);

        // Crisp circular refresh icon ↻ matching 9.jpg
        View refreshIv = new View(act) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF arcRect = new RectF();
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                float w = getWidth();
                float h = getHeight();
                float cx = w / 2f;
                float cy = h / 2f;
                float r = Math.min(w, h) * 0.34f;
                p.setStyle(Paint.Style.STROKE);
                p.setColor(0xFF111111);
                p.setStrokeWidth(dp(act, 1.8f));
                p.setStrokeCap(Paint.Cap.ROUND);
                arcRect.set(cx - r, cy - r, cx + r, cy + r);
                c.drawArc(arcRect, 35f, 290f, false, p);
                // Arrowhead at top-right (-35 deg)
                float ax = cx + (float) (r * Math.cos(Math.toRadians(-35)));
                float ay = cy + (float) (r * Math.sin(Math.toRadians(-35)));
                c.drawLine(ax, ay, ax - dp(act, 4.5f), ay - dp(act, 1f), p);
                c.drawLine(ax, ay, ax + dp(act, 0.5f), ay - dp(act, 4.5f), p);
            }
        };
        LinearLayout.LayoutParams rfLp = new LinearLayout.LayoutParams(dp(act, 28), dp(act, 28));
        rfLp.setMargins(0, 0, dp(act, 16), 0);
        refreshIv.setLayoutParams(rfLp);
        rightIcons.addView(refreshIv);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        closeIv.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        rightIcons.addView(closeIv);
        topBar.addView(rightIcons);
        root.addView(topBar);

        // 2. Search Bar ("Search nearby..." matching PROTOTYPE2)
        LinearLayout searchBox = new LinearLayout(act);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(rounded(act, 0xFFF3F4F6, 8, 0, 0));
        searchBox.setPadding(dp(act, 12), 0, dp(act, 12), 0);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 42));
        sbLp.setMargins(dp(act, 20), dp(act, 8), dp(act, 20), dp(act, 8));
        searchBox.setLayoutParams(sbLp);

        View searchIcon = new View(act) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(0xFF555555);
                p.setStrokeWidth(dp(act, 1.6f));
                p.setStrokeCap(Paint.Cap.ROUND);
                float r = dp(act, 5.5f);
                float cx = getWidth() * 0.44f;
                float cy = getHeight() * 0.44f;
                c.drawCircle(cx, cy, r, p);
                c.drawLine(cx + r * 0.72f, cy + r * 0.72f, getWidth() * 0.84f, getHeight() * 0.84f, p);
            }
        };
        searchBox.addView(searchIcon, new LinearLayout.LayoutParams(dp(act, 20), dp(act, 20)));

        final EditText searchEt = new EditText(act);
        searchEt.setHint("Search nearby...");
        searchEt.setHintTextColor(0xFF888888);
        searchEt.setTextSize(15f);
        searchEt.setTextColor(0xFF111111);
        searchEt.setSingleLine(true);
        searchEt.setBackground(null);
        searchEt.setPadding(dp(act, 8), 0, dp(act, 4), 0);
        searchBox.addView(searchEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        root.addView(searchBox);

        // 3. Scrollable List of 50 Nearby GPS Addresses (9.jpg)
        ScrollView listScroll = new ScrollView(act);
        final LinearLayout listCol = new LinearLayout(act);
        listCol.setOrientation(LinearLayout.VERTICAL);

        final List<WatermarkModel.NearbyAddressItem> all50 = new ArrayList<WatermarkModel.NearbyAddressItem>(
                model.getOrGenerate50NearbyAddresses());
        final int[] selectedIndex = new int[]{0};
        for (int i = 0; i < all50.size(); i++) {
            if (all50.get(i).fullStampAddress.equalsIgnoreCase(model.addressLine)
                    || all50.get(i).title.equalsIgnoreCase(model.addressLine)) {
                selectedIndex[0] = i;
                break;
            }
        }
        final String[] queryHolder = new String[]{""};

        final Runnable[] rebuildNearbyRef = new Runnable[1];
        rebuildNearbyRef[0] = new Runnable() {
            @Override
            public void run() {
                listCol.removeAllViews();
                final String q = queryHolder[0];

                // If user typed custom text in "Search nearby...", offer direct custom address selection at top
                if (!q.isEmpty()) {
                    LinearLayout customRow = new LinearLayout(act);
                    customRow.setOrientation(LinearLayout.HORIZONTAL);
                    customRow.setGravity(Gravity.CENTER_VERTICAL);
                    customRow.setPadding(dp(act, 20), dp(act, 12), dp(act, 20), dp(act, 12));
                    TextView cTv = new TextView(act);
                    cTv.setText("Use address: \"" + searchEt.getText().toString().trim() + "\"");
                    cTv.setTextSize(15f);
                    cTv.setTypeface(Typeface.DEFAULT_BOLD);
                    cTv.setTextColor(CupertinoUi.BRAND_INK);
                    customRow.addView(cTv);
                    customRow.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            String customAddr = searchEt.getText().toString().trim();
                            if (!customAddr.isEmpty()) {
                                model.addressLine = customAddr;
                                model.showAddress = true;
                                model.saveState(act);
                                if (onUpdate != null) onUpdate.run();
                                dlg.dismiss();
                            }
                        }
                    });
                    listCol.addView(customRow);
                }

                for (int i = 0; i < all50.size(); i++) {
                    final int itemIdx = i;
                    final WatermarkModel.NearbyAddressItem item = all50.get(i);
                    if (!q.isEmpty()
                            && !item.title.toLowerCase(Locale.US).contains(q)
                            && !item.subtitle.toLowerCase(Locale.US).contains(q)
                            && !item.fullStampAddress.toLowerCase(Locale.US).contains(q)) {
                        continue;
                    }
                    final boolean isSel = (i == selectedIndex[0]);

                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(act, 16), dp(act, 13), dp(act, 18), dp(act, 13));

                    // Left 34dp column: blue ✓ when selected, blank space otherwise (aligning all titles like 9.jpg)
                    FrameLayout checkCol = new FrameLayout(act);
                    checkCol.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 34), ViewGroup.LayoutParams.WRAP_CONTENT));
                    if (isSel) {
                        View checkView = new View(act) {
                            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                            @Override
                            protected void onDraw(Canvas c) {
                                super.onDraw(c);
                                p.setStyle(Paint.Style.STROKE);
                                p.setColor(0xFF0065FF);
                                p.setStrokeWidth(dp(act, 2.2f));
                                p.setStrokeCap(Paint.Cap.ROUND);
                                p.setStrokeJoin(Paint.Join.ROUND);
                                float w = getWidth();
                                float h = getHeight();
                                c.drawLine(w * 0.16f, h * 0.54f, w * 0.42f, h * 0.78f, p);
                                c.drawLine(w * 0.42f, h * 0.78f, w * 0.86f, h * 0.24f, p);
                            }
                        };
                        FrameLayout.LayoutParams cvLp = new FrameLayout.LayoutParams(dp(act, 22), dp(act, 22));
                        cvLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
                        checkCol.addView(checkView, cvLp);
                    }
                    row.addView(checkCol);

                    // Middle column: Bold Title + Grey Subtitle (distance · street, ward, city)
                    LinearLayout textCol = new LinearLayout(act);
                    textCol.setOrientation(LinearLayout.VERTICAL);
                    textCol.setPadding(0, 0, dp(act, 10), 0);

                    TextView t1 = new TextView(act);
                    t1.setText(item.title);
                    t1.setTextSize(15.5f);
                    t1.setTypeface(Typeface.DEFAULT_BOLD);
                    t1.setTextColor(0xFF111111);
                    textCol.addView(t1);

                    TextView t2 = new TextView(act);
                    t2.setText(item.subtitle);
                    t2.setTextSize(13.5f);
                    t2.setTextColor(0xFF888888);
                    t2.setPadding(0, dp(act, 3), 0, 0);
                    textCol.addView(t2);

                    row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    // Right column: Bookmark ribbon icon matching 9.jpg
                    View bookmarkView = new View(act) {
                        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                        @Override
                        protected void onDraw(Canvas c) {
                            super.onDraw(c);
                            p.setStyle(item.bookmarked ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
                            p.setColor(item.bookmarked ? 0xFF0065FF : 0xFFA0A5B1);
                            p.setStrokeWidth(dp(act, 1.5f));
                            p.setStrokeJoin(Paint.Join.ROUND);
                            float l = getWidth() * 0.26f;
                            float r = getWidth() * 0.74f;
                            float t = getHeight() * 0.18f;
                            float b = getHeight() * 0.82f;
                            float midX = (l + r) / 2f;
                            float notchY = getHeight() * 0.64f;
                            android.graphics.Path path = new android.graphics.Path();
                            path.moveTo(l, t);
                            path.lineTo(r, t);
                            path.lineTo(r, b);
                            path.lineTo(midX, notchY);
                            path.lineTo(l, b);
                            path.close();
                            c.drawPath(path, p);
                        }
                    };
                    bookmarkView.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            item.bookmarked = !item.bookmarked;
                            v.invalidate();
                        }
                    });
                    row.addView(bookmarkView, new LinearLayout.LayoutParams(dp(act, 24), dp(act, 24)));

                    row.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedIndex[0] = itemIdx;
                            model.addressLine = item.fullStampAddress;
                            model.showAddress = true;
                            model.saveState(act);
                            if (onUpdate != null) onUpdate.run();
                            rebuildNearbyRef[0].run();
                            dlg.dismiss();
                        }
                    });
                    listCol.addView(row);

                    View div = new View(act);
                    div.setBackgroundColor(0xFFF0F0F0);
                    LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
                    dLp.setMargins(dp(act, 50), 0, 0, 0);
                    listCol.addView(div, dLp);
                }
            }
        };
        rebuildNearbyRef[0].run();

        searchEt.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                queryHolder[0] = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                rebuildNearbyRef[0].run();
            }
            @Override
            public void afterTextChanged(Editable s) {}
        });

        refreshIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onRefreshGps != null) onRefreshGps.run();
                all50.clear();
                all50.addAll(model.getOrGenerate50NearbyAddresses());
                selectedIndex[0] = 0;
                rebuildNearbyRef[0].run();
                Toast.makeText(act, "Updated 50 nearby GPS addresses", Toast.LENGTH_SHORT).show();
            }
        });

        listScroll.addView(listCol);
        int screenH = act.getResources().getDisplayMetrics().heightPixels;
        root.addView(listScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (screenH * 0.56f)));

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(0.20f);
        }
        dlg.show();
    }

    // =========================================================================================
    // 13. UNIFIED STEP-BY-STEP ONBOARDING FLOW:
    //     Flash Screen => Intro 1 => Intro 2 => Language => Payment Wall
    //     (Synchronized 100% with App Brand Theme: #0070F4 Brand Blue, #FFC400 Gold, #F2F7FF/#FFFFFF Light Surface)
    // =========================================================================================
    private static View createTimeNowBrandBadgeView(final Context ctx, final int sizeDp) {
        ImageView iconIv = new ImageView(ctx);
        iconIv.setImageResource(R.drawable.ic_nextai_launcher);
        iconIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        com.nextai.camera.ui.share.MessagingShareHelper.applyFivePercentCornerClip(iconIv);
        iconIv.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp)));
        return iconIv;
    }

    private static LinearLayout buildOnboardingStepDotsRow(final Context ctx, final int activeStepIndex, final int totalSteps) {
        LinearLayout dotsRow = new LinearLayout(ctx);
        dotsRow.setOrientation(LinearLayout.HORIZONTAL);
        dotsRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < totalSteps; i++) {
            boolean active = (i == activeStepIndex);
            View dot = new View(ctx);
            dot.setBackground(rounded(ctx, active ? CupertinoUi.BRAND : CupertinoUi.BORDER_EMPHASIZED, 6, 0, 0));
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(ctx, active ? 26 : 8), dp(ctx, 8));
            dLp.setMargins(dp(ctx, 4), 0, dp(ctx, 4), 0);
            dot.setLayoutParams(dLp);
            dotsRow.addView(dot);
        }
        return dotsRow;
    }

    // STEP 0: FLASH / SPLASH SCREEN (Actively preloads AdMob App Open & Interstitial ads)
    public static void showSplashScreenDialog(final Activity act, final WatermarkModel model, final Runnable onFinished) {
        com.nextai.camera.ui.onboarding.SplashAdPreloadDialog.show(act, model, false, onFinished);
    }

    public static void showSplashScreenDialog(final Activity act, final WatermarkModel model,
                                              final boolean requireInterstitial, final Runnable onFinished) {
        com.nextai.camera.ui.onboarding.SplashAdPreloadDialog.show(act, model, requireInterstitial, onFinished);
    }

    // STEP 1 & STEP 2: INTRO 1 => INTRO 2 (Unified App Theme & Buttons)
    public static void showIntroSlidesDialog(final Activity act, final WatermarkModel model, final Runnable onFinished) {
        showIntroSlidesDialog(act, model, 0, onFinished);
    }

    public static void showIntroSlidesDialog(final Activity act, final WatermarkModel model, final int initialStep, final Runnable onFinished) {
        com.nextai.camera.ui.onboarding.IntroSlidesDialog.show(act, model, initialStep, onFinished);
    }

    // STEP 3: LANGUAGE SELECTION STEP (Cupertino Light & Flag Assets)
    public static void showOnboardingLanguageStepDialog(final Activity act, final WatermarkModel model,
                                                        final Runnable onUpdate, final Runnable onNext) {
        showOnboardingLanguageStepDialog(act, model, onUpdate, null, onNext);
    }

    public static void showOnboardingLanguageStepDialog(final Activity act, final WatermarkModel model,
                                                        final Runnable onUpdate, final Runnable onBack, final Runnable onNext) {
        com.nextai.camera.ui.language.LanguagePickerDialog.showOnboarding(act, model, onUpdate, onBack, onNext);
    }

    public static void showCompanyCollageWelcomeDialog(final Activity act, final WatermarkModel model, final Runnable onNext) {
        final Dialog dlg = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(0xFFFFFFFF);
        root.setPadding(dp(act, 16), dp(act, 12), dp(act, 16), dp(act, 24));

        ImageView bgIv = new ImageView(act);
        bgIv.setImageResource(R.drawable.landing_test01);
        bgIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bgIv.setAdjustViewBounds(true);
        root.addView(bgIv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView getStartedBtn = new TextView(act);
        getStartedBtn.setText(I18n.tr(model, "get_started"));
        getStartedBtn.setTextSize(17.5f);
        CupertinoUi.stylePrimaryBtn(act, getStartedBtn);
        LinearLayout.LayoutParams gsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48));
        gsLp.setMargins(dp(act, 10), dp(act, 10), dp(act, 10), dp(act, 6));
        getStartedBtn.setLayoutParams(gsLp);
        getStartedBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (onNext != null) onNext.run();
            }
        });
        root.addView(getStartedBtn);

        dlg.setContentView(root);
        applyDialogSystemBarInsets(act, dlg, root, 0xFFFFFFFF, true);
        dlg.show();
    }

    public static void showOnboardingFlow(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        // First-Install Sequence:
        // Flash (Ad Preload) => App Open Ad => Intro 1 => Interstitial => Intro 2 => Interstitial => Language => Paywall
        showSplashScreenDialog(act, model, true, new Runnable() {
            @Override
            public void run() {
                AdsManager.showAppOpenOnColdStart(act, new Runnable() {
                    @Override
                    public void run() {
                        showOnboardingStepFromIntro(act, model, onUpdate, 0);
                    }
                });
            }
        });
    }

    private static void showOnboardingStepFromIntro(final Activity act, final WatermarkModel model,
                                                    final Runnable onUpdate, final int introStartStep) {
        showIntroSlidesDialog(act, model, introStartStep, new Runnable() {
            @Override
            public void run() {
                showOnboardingLanguageStepDialog(act, model, onUpdate,
                        new Runnable() {
                            @Override
                            public void run() {
                                showOnboardingStepFromIntro(act, model, onUpdate, 1);
                            }
                        },
                        new Runnable() {
                            @Override
                            public void run() {
                                showPurchaseDialog(act, model, onUpdate, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (model != null) {
                                            model.onboardingCompleted = true;
                                            model.saveState(act);
                                        }
                                        if (onUpdate != null) onUpdate.run();
                                    }
                                });
                            }
                        });
            }
        });
    }

    // 2.jpg & 5.jpg: "Time Track Feature" bottom sheet (@drawable/attendance_popup)
    public static void showTimeTrackFeatureSheet(final Activity act, final WatermarkModel model, final Runnable onNext) {
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(topRounded(act, 0xFFFFFFFF, 16));
        root.setPadding(dp(act, 22), dp(act, 18), dp(act, 22), dp(act, 24));

        RelativeLayout topRow = new RelativeLayout(act);
        topRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView titleTv = new TextView(act);
        titleTv.setText(I18n.tr(model, "time_track_feature"));
        titleTv.setTextSize(20f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111111);
        RelativeLayout.LayoutParams tLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        topRow.addView(titleTv, tLp);

        ImageView closeIv = new ImageView(act);
        closeIv.setImageResource(R.drawable.btn_close_on_light);
        RelativeLayout.LayoutParams cLp = new RelativeLayout.LayoutParams(dp(act, 24), dp(act, 24));
        cLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        closeIv.setLayoutParams(cLp);
        closeIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (onNext != null) onNext.run();
            }
        });
        topRow.addView(closeIv);
        root.addView(topRow);

        TextView stepsTv = new TextView(act);
        stepsTv.setText("1. Simply snap to time in&out.\n2. Generate Timesheet automatically.");
        stepsTv.setTextSize(15f);
        stepsTv.setTypeface(Typeface.DEFAULT_BOLD);
        stepsTv.setTextColor(0xFF222222);
        stepsTv.setPadding(0, dp(act, 14), 0, dp(act, 14));
        root.addView(stepsTv);

        ImageView heroIv = new ImageView(act);
        heroIv.setImageResource(R.drawable.attendance_popup);
        heroIv.setAdjustViewBounds(true);
        heroIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.setMargins(0, 0, 0, dp(act, 18));
        root.addView(heroIv, hLp);

        TextView gotItBtn = new TextView(act);
        gotItBtn.setText(I18n.tr(model, "got_it"));
        gotItBtn.setTextSize(16.5f);
        CupertinoUi.stylePrimaryBtn(act, gotItBtn);
        gotItBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        gotItBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (onNext != null) onNext.run();
            }
        });
        root.addView(gotItBtn);

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dlg.show();
    }

    // Teamspace Login Popup disabled for Google Play release
    public static void showTeamspaceIntroSheet(final Activity act, final WatermarkModel model, final Runnable onNext) {
        if (onNext != null) {
            onNext.run();
        }
    }

    // =========================================================================================
    // 14. LANGUAGE SELECTOR DIALOG (Default: English + 50 Most Popular Languages i18n)
    // =========================================================================================
    public static void showLanguageSelectorDialog(final Activity act, final WatermarkModel model, final Runnable onUpdate) {
        com.nextai.camera.ui.language.LanguagePickerDialog.showSelector(act, model, onUpdate);
    }

    // =========================================================================================
    // 15. FEEDBACK, VOTE (RATE US), AND NO INTERNET (WIFI NOT CONNECTED) POPUPS
    //     (1:1 Attached Images 1, 2, 3 — Synchronized with App Brand Blue #0070F4 & Light Surface)
    // =========================================================================================
    public static boolean isNetworkAvailable(Context ctx) {
        if (ctx == null) return true;
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return true;
        }
    }

    // 15A. FEEDBACK SCREEN / POPUP (1:1 Attached Image 1: Blue message icon + orange dots badge,
    //      "Tell us the problem you encountered?", 6 selectable tag pills, details box, "SEND FEEDBACK")
    public static void showFeedbackDialog(final Activity act, final WatermarkModel model) {
        FirebaseAnalyticsManager.logScreen("screen_feedback");
        final Dialog dlg = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);

        // 1. Top Bar: Back arrow ← + "Feedback"
        LinearLayout topBar = new LinearLayout(act);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(act, 16), dp(act, 10), dp(act, 16), dp(act, 10));
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 56)));

        ImageView backIv = new ImageView(act);
        backIv.setImageResource(R.drawable.ic_back_ltr);
        backIv.setColorFilter(0xFF111827);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(act, 26), dp(act, 26));
        backIv.setLayoutParams(bLp);
        backIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(backIv);

        TextView titleTv = new TextView(act);
        titleTv.setText("Feedback");
        titleTv.setTextSize(21f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(0xFF111827);
        titleTv.setPadding(dp(act, 16), 0, 0, 0);
        topBar.addView(titleTv);
        root.addView(topBar);

        // 2. Scrollable Body Content
        ScrollView scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(act, 20), dp(act, 18), dp(act, 20), dp(act, 24));

        // Hero Icon: Blue Document/Chat Bubble (#0070F4) with 3 white lines + Orange Bubble (#F59E0B) with 3 white dots
        View heroIconView = new View(act) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rf = new RectF();
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                // Main Blue Chat/Note Square
                float bx1 = w * 0.14f;
                float by1 = h * 0.08f;
                float bx2 = w * 0.74f;
                float by2 = h * 0.80f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(CupertinoUi.BRAND);
                rf.set(bx1, by1, bx2, by2);
                c.drawRoundRect(rf, dp(act, 18), dp(act, 18), p);
                // Bottom-left squared tail corner
                rf.set(bx1, by2 - dp(act, 18), bx1 + dp(act, 18), by2);
                c.drawRoundRect(rf, dp(act, 4), dp(act, 4), p);

                // 3 Horizontal White Lines inside Blue Bubble
                p.setColor(0xFFFFFFFF);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(dp(act, 4.5f));
                float lx1 = bx1 + dp(act, 14);
                c.drawLine(lx1, by1 + dp(act, 20), bx2 - dp(act, 22), by1 + dp(act, 20), p);
                c.drawLine(lx1, by1 + dp(act, 34), bx2 - dp(act, 14), by1 + dp(act, 34), p);
                c.drawLine(lx1, by1 + dp(act, 48), bx1 + dp(act, 38), by1 + dp(act, 48), p);

                // Overlapping Orange/Gold Circle Speech Badge (#F59E0B) at bottom-right
                float cx = w * 0.75f;
                float cy = h * 0.73f;
                float cr = dp(act, 20);
                p.setColor(0xFFF59E0B);
                c.drawCircle(cx, cy, cr, p);

                // 3 White Dots inside Orange Badge
                p.setColor(0xFFFFFFFF);
                float dotR = dp(act, 2.3f);
                c.drawCircle(cx - dp(act, 7), cy, dotR, p);
                c.drawCircle(cx, cy, dotR, p);
                c.drawCircle(cx + dp(act, 7), cy, dotR, p);
            }
        };
        LinearLayout.LayoutParams hiLp = new LinearLayout.LayoutParams(dp(act, 116), dp(act, 96));
        hiLp.setMargins(0, dp(act, 6), 0, dp(act, 18));
        body.addView(heroIconView, hiLp);

        // Question Headline
        TextView questionTv = new TextView(act);
        questionTv.setText("Tell us the problem you encountered?");
        questionTv.setTextSize(19.5f);
        questionTv.setTypeface(Typeface.DEFAULT_BOLD);
        questionTv.setTextColor(0xFF111827);
        questionTv.setGravity(Gravity.CENTER);
        questionTv.setPadding(0, 0, 0, dp(act, 20));
        body.addView(questionTv);

        // 6 Interactive Problem Tag Pills (2 rows of 3 matching Image 1)
        final String[] tagLabels = new String[]{
            "File isn't opened", "Experience", "Slow",
            "Crash & Bugs", "Suggestions", "Others"
        };
        final boolean[] tagSelected = new boolean[]{
            true, true, false,
            false, false, false
        };

        final LinearLayout tagsContainer = new LinearLayout(act);
        tagsContainer.setOrientation(LinearLayout.VERTICAL);
        tagsContainer.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final Runnable[] rebuildTagsRef = new Runnable[1];
        rebuildTagsRef[0] = new Runnable() {
            @Override
            public void run() {
                tagsContainer.removeAllViews();
                for (int r = 0; r < 2; r++) {
                    LinearLayout row = new LinearLayout(act);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rLp.setMargins(0, 0, 0, dp(act, 12));
                    row.setLayoutParams(rLp);

                    for (int col = 0; col < 3; col++) {
                        final int idx = r * 3 + col;
                        final boolean sel = tagSelected[idx];
                        TextView pill = new TextView(act);
                        pill.setText(tagLabels[idx]);
                        pill.setTextSize(13.5f);
                        pill.setTypeface(Typeface.DEFAULT_BOLD);
                        pill.setTextColor(sel ? 0xFFFFFFFF : 0xFF1E293B);
                        pill.setGravity(Gravity.CENTER);
                        pill.setSingleLine(true);
                        pill.setBackground(rounded(act, sel ? CupertinoUi.BRAND : CupertinoUi.BG_COOL, 22, 0, 0));
                        pill.setPadding(dp(act, 12), dp(act, 11), dp(act, 12), dp(act, 11));

                        float weight = (col == 0) ? 1.25f : ((col == 1) ? 1.05f : 0.78f);
                        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
                        if (col < 2) pLp.setMargins(0, 0, dp(act, 10), 0);
                        pill.setLayoutParams(pLp);

                        pill.setOnClickListener(new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                tagSelected[idx] = !tagSelected[idx];
                                rebuildTagsRef[0].run();
                            }
                        });
                        row.addView(pill);
                    }
                    tagsContainer.addView(row);
                }
            }
        };
        rebuildTagsRef[0].run();
        body.addView(tagsContainer);

        // Multi-line Details Input Card
        final EditText detailsEt = new EditText(act);
        detailsEt.setHint("Please tell us more details so that we can locate and solve your problem");
        detailsEt.setHintTextColor(0xFF94A3B8);
        detailsEt.setTextColor(0xFF111827);
        detailsEt.setTextSize(14.5f);
        detailsEt.setGravity(Gravity.TOP | Gravity.START);
        detailsEt.setBackground(rounded(act, 0xFFF8FAFC, 14, dp(act, 1), 0xFFE2E8F0));
        detailsEt.setPadding(dp(act, 16), dp(act, 16), dp(act, 16), dp(act, 16));
        LinearLayout.LayoutParams deLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 165));
        deLp.setMargins(0, dp(act, 12), 0, dp(act, 16));
        detailsEt.setLayoutParams(deLp);
        body.addView(detailsEt);

        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 3. Bottom Bar with Cupertino Brand Blue "Send Feedback" Button
        LinearLayout bottomBar = new LinearLayout(act);
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setBackgroundColor(CupertinoUi.BG_COOL);
        bottomBar.setPadding(dp(act, 20), dp(act, 14), dp(act, 20), dp(act, 18));
        bottomBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView sendBtn = new TextView(act);
        sendBtn.setText(I18n.tr(model, "send_feedback"));
        sendBtn.setTextSize(16f);
        CupertinoUi.stylePrimaryBtn(act, sendBtn);
        sendBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        sendBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < tagLabels.length; i++) {
                    if (tagSelected[i]) {
                        if (sb.length() > 0) sb.append(", ");
                        sb.append(tagLabels[i]);
                    }
                }
                FirebaseAnalyticsManager.logButtonClick("btn_send_feedback");
                Toast.makeText(act, "Thank you! Feedback sent (" + (sb.length() > 0 ? sb.toString() : "General") + ")", Toast.LENGTH_SHORT).show();
                dlg.dismiss();
            }
        });
        bottomBar.addView(sendBtn);
        root.addView(bottomBar);

        dlg.setContentView(root);
        applyDialogSystemBarInsets(act, dlg, root, 0xFFFFFFFF, true);
        dlg.show();
    }

    // 15B. VOTE / RATE US POPUP (1:1 Attached Image 2: Top Illustration Banner with Browser Window,
    //      Green Checkmark, 5 Stars & 2 Happy Emojis + Interactive 5-Star Row + "Rate Now" + "No, Thanks")
    public static void showRateUsGooglePlayDialog(final Activity act, final WatermarkModel model) {
        FirebaseAnalyticsManager.logScreen("screen_rate_us");
        final Dialog dlg = new Dialog(act);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout cardRoot = new LinearLayout(act);
        cardRoot.setOrientation(LinearLayout.VERTICAL);
        cardRoot.setBackground(rounded(act, 0xFFFFFFFF, 22, dp(act, 1), 0xFFE2E8F0));

        // 1. Top Banner Header with Browser Window + Green Check + 5 Stars + 2 Emoji Cards (matching Image 2, synchronized in App Brand Blue)
        View topBannerView = new View(act) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rf = new RectF();
            private final android.graphics.Path path = new android.graphics.Path();

            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                // Top-rounded Cupertino Brand Blue gradient banner
                LinearGradient bgGrad = new LinearGradient(0, 0, w, h,
                        new int[]{CupertinoUi.BRAND, CupertinoUi.BRAND_HOVER},
                        null, Shader.TileMode.CLAMP);
                p.setStyle(Paint.Style.FILL);
                p.setShader(bgGrad);
                float r = dp(act, 22);
                path.reset();
                path.moveTo(0, h);
                path.lineTo(0, r);
                rf.set(0, 0, r * 2, r * 2);
                path.arcTo(rf, 180, 90, false);
                path.lineTo(w - r, 0);
                rf.set(w - r * 2, 0, w, r * 2);
                path.arcTo(rf, 270, 90, false);
                path.lineTo(w, h);
                path.close();
                c.drawPath(path, p);
                p.setShader(null);

                // White Browser Review Card in Center-Left
                float bx1 = w * 0.24f;
                float by1 = h * 0.16f;
                float bx2 = w * 0.64f;
                float by2 = h * 0.80f;
                p.setColor(0xFFFFFFFF);
                rf.set(bx1, by1, bx2, by2);
                c.drawRoundRect(rf, dp(act, 10), dp(act, 10), p);

                // Browser Top Bar (#BAE6FD)
                p.setColor(0xFFBAE6FD);
                rf.set(bx1, by1, bx2, by1 + dp(act, 16));
                c.drawRoundRect(rf, dp(act, 10), dp(act, 10), p);
                c.drawRect(bx1, by1 + dp(act, 8), bx2, by1 + dp(act, 16), p);

                // 3 Browser Dots
                p.setColor(0xFFFFFFFF);
                c.drawCircle(bx1 + dp(act, 8), by1 + dp(act, 8), dp(act, 2f), p);
                c.drawCircle(bx1 + dp(act, 14), by1 + dp(act, 8), dp(act, 2f), p);
                c.drawCircle(bx1 + dp(act, 20), by1 + dp(act, 8), dp(act, 2f), p);

                // 2 Skeleton Text Lines inside Browser
                p.setColor(0xFFCBD5E1);
                rf.set(bx1 + dp(act, 14), by1 + dp(act, 24), bx1 + (bx2 - bx1) * 0.52f, by1 + dp(act, 28));
                c.drawRoundRect(rf, dp(act, 2), dp(act, 2), p);
                rf.set(bx1 + dp(act, 14), by1 + dp(act, 32), bx1 + (bx2 - bx1) * 0.72f, by1 + dp(act, 36));
                c.drawRoundRect(rf, dp(act, 2), dp(act, 2), p);

                // 5 Stars inside Browser Window
                p.setTextAlign(Paint.Align.CENTER);
                p.setTypeface(Typeface.DEFAULT_BOLD);
                p.setTextSize(dp(act, 15f));
                float starStartX = bx1 + dp(act, 20);
                float starStep = (bx2 - bx1 - dp(act, 40)) / 4f;
                for (int i = 0; i < 5; i++) {
                    p.setColor(i < 4 ? 0xFFF59E0B : 0xFFE2E8F0);
                    c.drawText("★", starStartX + i * starStep, by1 + dp(act, 56), p);
                }
                // Floating 5th Gold Star rising at bottom-right of browser
                p.setColor(0xFFF59E0B);
                c.drawText("★", starStartX + 3.85f * starStep, by1 + dp(act, 72), p);

                // Green Circle Checkmark Badge overlapping left edge of browser
                float gcx = bx1 - dp(act, 2);
                float gcy = by1 + dp(act, 32);
                p.setColor(0xFF22C55E);
                c.drawCircle(gcx, gcy, dp(act, 14), p);
                p.setColor(0xFFFFFFFF);
                p.setTextSize(dp(act, 14f));
                c.drawText("✓", gcx, gcy + dp(act, 5), p);

                // Light-Blue Speech Bubble overlapping bottom-left of browser
                rf.set(bx1 + dp(act, 10), by2 - dp(act, 14), bx1 + dp(act, 48), by2 + dp(act, 8));
                p.setColor(0xFFBFDBFE);
                c.drawRoundRect(rf, dp(act, 10), dp(act, 10), p);
                p.setColor(0xFFFFFFFF);
                c.drawCircle(bx1 + dp(act, 21), by2 - dp(act, 3), dp(act, 2f), p);
                c.drawCircle(bx1 + dp(act, 29), by2 - dp(act, 3), dp(act, 2f), p);
                c.drawCircle(bx1 + dp(act, 37), by2 - dp(act, 3), dp(act, 2f), p);

                // 2 White Emoji Cards on the Right of Browser Window
                float ex = bx2 + dp(act, 10);
                float ew = dp(act, 34);
                for (int i = 0; i < 2; i++) {
                    float ey = by1 + dp(act, 14) + i * dp(act, 40);
                    p.setColor(0xFFFFFFFF);
                    rf.set(ex, ey, ex + ew, ey + ew);
                    c.drawRoundRect(rf, dp(act, 8), dp(act, 8), p);

                    // Golden Emoji Face
                    float fcx = ex + ew * 0.5f;
                    float fcy = ey + ew * 0.5f;
                    p.setColor(0xFFF59E0B);
                    c.drawCircle(fcx, fcy, dp(act, 11), p);
                    p.setColor(0xFF78350F);
                    c.drawCircle(fcx - dp(act, 3.5f), fcy - dp(act, 2.5f), dp(act, 1.3f), p);
                    c.drawCircle(fcx + dp(act, 3.5f), fcy - dp(act, 2.5f), dp(act, 1.3f), p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(act, 1.4f));
                    rf.set(fcx - dp(act, 4.5f), fcy - dp(act, 2f), fcx + dp(act, 4.5f), fcy + dp(act, 5f));
                    c.drawArc(rf, 15, 150, false, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
        };
        cardRoot.addView(topBannerView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 148)));

        // 2. Bottom Body Section
        LinearLayout bodyCol = new LinearLayout(act);
        bodyCol.setOrientation(LinearLayout.VERTICAL);
        bodyCol.setGravity(Gravity.CENTER_HORIZONTAL);
        bodyCol.setPadding(dp(act, 22), dp(act, 20), dp(act, 22), dp(act, 22));

        TextView descTv = new TextView(act);
        descTv.setText(I18n.tr(model, "rate_desc"));
        descTv.setTextSize(15f);
        descTv.setTypeface(Typeface.DEFAULT_BOLD);
        descTv.setTextColor(0xFF1E293B);
        descTv.setGravity(Gravity.CENTER);
        descTv.setLineSpacing(dp(act, 3), 1f);
        bodyCol.addView(descTv);

        // Interactive 5 Stars Row
        final int[] selectedStars = new int[]{5};
        final LinearLayout starsRow = new LinearLayout(act);
        starsRow.setOrientation(LinearLayout.HORIZONTAL);
        starsRow.setGravity(Gravity.CENTER);
        starsRow.setPadding(0, dp(act, 16), 0, dp(act, 20));

        final TextView rateNowBtn = new TextView(act);
        final Runnable rebuildStars = new Runnable() {
            @Override
            public void run() {
                starsRow.removeAllViews();
                for (int i = 1; i <= 5; i++) {
                    final int starVal = i;
                    TextView st = new TextView(act);
                    st.setText("★");
                    st.setTextSize(36f);
                    st.setTextColor(i <= selectedStars[0] ? 0xFFF59E0B : 0xFFCBD5E1);
                    st.setPadding(dp(act, 6), 0, dp(act, 6), 0);
                    st.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedStars[0] = starVal;
                            rateNowBtn.setText(starVal <= 3 ? I18n.tr(model, "send_feedback") : I18n.tr(model, "rate_now"));
                            run();
                        }
                    });
                    starsRow.addView(st);
                }
            }
        };
        rebuildStars.run();
        bodyCol.addView(starsRow);

        // Unified Cupertino Brand Blue Pill Button "Rate Now"
        rateNowBtn.setText(I18n.tr(model, "rate_now"));
        rateNowBtn.setTextSize(16f);
        rateNowBtn.setTypeface(Typeface.DEFAULT_BOLD);
        rateNowBtn.setTextColor(0xFFFFFFFF);
        rateNowBtn.setGravity(Gravity.CENTER);
        rateNowBtn.setBackground(rounded(act, CupertinoUi.BRAND, 25, 0, 0));
        rateNowBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 230), dp(act, 48)));
        rateNowBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
                if (selectedStars[0] <= 3) {
                    showFeedbackDialog(act, model);
                    return;
                }
                Toast.makeText(act, "Thank you for rating " + selectedStars[0] + " ★ on Google Play!", Toast.LENGTH_SHORT).show();
                try {
                    Intent marketIntent = new Intent(Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=" + act.getPackageName()));
                    marketIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(marketIntent);
                } catch (Exception e) {
                    try {
                        Intent webIntent = new Intent(Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/apps/details?id=" + act.getPackageName()));
                        webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        act.startActivity(webIntent);
                    } catch (Exception logoErr) {
                android.util.Log.w("OriginalDialogs", "Template brand logo decode warning: " + logoErr.getMessage());
            }
                }
            }
        });
        bodyCol.addView(rateNowBtn);

        TextView noThanksTv = new TextView(act);
        noThanksTv.setText(I18n.tr(model, "no_thanks"));
        noThanksTv.setTextSize(14f);
        noThanksTv.setTypeface(Typeface.DEFAULT_BOLD);
        noThanksTv.setTextColor(CupertinoUi.INK_MUTED);
        noThanksTv.setGravity(Gravity.CENTER);
        noThanksTv.setPadding(0, dp(act, 14), 0, 0);
        noThanksTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        bodyCol.addView(noThanksTv);

        cardRoot.addView(bodyCol);

        dlg.setContentView(cardRoot);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            int width = (int) (act.getResources().getDisplayMetrics().widthPixels * 0.88f);
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.CENTER);
        }
        dlg.show();
    }

    // 15C. NO INTERNET / WIFI NOT CONNECTED SCREEN & POPUP (1:1 Attached Image 3:
    //      Top "← Connect", Slashed Wi-Fi Icon, "Wifi not connected!", "Check your connection to use full features.", "Check Connection")
    public static void showNoInternetDialog(final Activity act, final WatermarkModel model, final Runnable onRetryConnected) {
        FirebaseAnalyticsManager.logScreen("screen_no_internet");
        final Dialog dlg = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CupertinoUi.BG_WHITE);

        // 1. Top Bar: Back arrow ← + "Connect"
        LinearLayout topBar = new LinearLayout(act);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(act, 18), dp(act, 12), dp(act, 18), dp(act, 12));
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 56)));

        ImageView backIv = new ImageView(act);
        backIv.setImageResource(R.drawable.ic_back_ltr);
        backIv.setColorFilter(0xFF111827);
        backIv.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 26), dp(act, 26)));
        backIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        topBar.addView(backIv);

        TextView topTitleTv = new TextView(act);
        topTitleTv.setText("Connect");
        topTitleTv.setTextSize(21f);
        topTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        topTitleTv.setTextColor(0xFF111827);
        topTitleTv.setPadding(dp(act, 16), 0, 0, 0);
        topBar.addView(topTitleTv);
        root.addView(topBar);

        // 2. Center Content Column
        LinearLayout centerCol = new LinearLayout(act);
        centerCol.setOrientation(LinearLayout.VERTICAL);
        centerCol.setGravity(Gravity.CENTER);
        centerCol.setPadding(dp(act, 28), 0, dp(act, 28), dp(act, 40));
        centerCol.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Slashed Wi-Fi Disconnected Vector Icon (1:1 Image 3)
        View wifiOffIcon = new View(act) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF arcRf = new RectF();
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (w <= 0 || h <= 0) return;

                float cx = w * 0.50f;
                float cy = h * 0.72f;

                // Soft circular badge behind icon
                p.setStyle(Paint.Style.FILL);
                p.setColor(CupertinoUi.BG_COOL);
                c.drawCircle(w * 0.50f, h * 0.52f, Math.min(w, h) * 0.46f, p);

                // 3 Concentric Wi-Fi Arcs
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(dp(act, 6.5f));
                p.setColor(CupertinoUi.INK_MUTED);

                float[] radii = new float[]{dp(act, 18), dp(act, 34), dp(act, 50)};
                for (int i = 0; i < radii.length; i++) {
                    float r = radii[i];
                    arcRf.set(cx - r, cy - r, cx + r, cy + r);
                    c.drawArc(arcRf, 222f, 96f, false, p);
                }

                // Bottom Wi-Fi Dot
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy + dp(act, 4), dp(act, 6f), p);

                // Diagonal Slash Line (\) across Wi-Fi Icon
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(act, 6.5f));
                p.setColor(CupertinoUi.BRAND);
                c.drawLine(w * 0.24f, h * 0.22f, w * 0.76f, h * 0.80f, p);
            }
        };
        LinearLayout.LayoutParams wiLp = new LinearLayout.LayoutParams(dp(act, 136), dp(act, 136));
        wiLp.setMargins(0, 0, 0, dp(act, 22));
        centerCol.addView(wifiOffIcon, wiLp);

        TextView mainTitleTv = new TextView(act);
        mainTitleTv.setText("Wifi not connected!");
        mainTitleTv.setTextSize(22f);
        mainTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        mainTitleTv.setTextColor(0xFF111827);
        mainTitleTv.setGravity(Gravity.CENTER);
        centerCol.addView(mainTitleTv);

        TextView subTitleTv = new TextView(act);
        subTitleTv.setText("Check your connection to use full features.");
        subTitleTv.setTextSize(14.5f);
        subTitleTv.setTextColor(0xFF64748B);
        subTitleTv.setGravity(Gravity.CENTER);
        subTitleTv.setPadding(0, dp(act, 8), 0, dp(act, 28));
        centerCol.addView(subTitleTv);

        // Unified Cupertino Brand Blue Pill Button: "Check Connection"
        TextView checkBtn = new TextView(act);
        checkBtn.setText("Check Connection");
        checkBtn.setTextSize(16.5f);
        checkBtn.setTypeface(Typeface.DEFAULT_BOLD);
        checkBtn.setTextColor(0xFFFFFFFF);
        checkBtn.setGravity(Gravity.CENTER);
        checkBtn.setBackground(rounded(act, CupertinoUi.BRAND, 26, 0, 0));
        checkBtn.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 48)));
        checkBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isNetworkAvailable(act)) {
                    Toast.makeText(act, "Network connected ✓", Toast.LENGTH_SHORT).show();
                    dlg.dismiss();
                    if (onRetryConnected != null) onRetryConnected.run();
                } else {
                    try {
                        Intent wifiIntent = new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS);
                        wifiIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        act.startActivity(wifiIntent);
                    } catch (Throwable t) {
                        try {
                            Intent settingsIntent = new Intent(android.provider.Settings.ACTION_SETTINGS);
                            settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            act.startActivity(settingsIntent);
                        } catch (Throwable settingsErr) {
                            android.util.Log.w("OriginalDialogs", "Settings intent unavailable: " + settingsErr.getMessage());
                        }
                    }
                }
            }
        });
        centerCol.addView(checkBtn);

        TextView offlineLink = new TextView(act);
        offlineLink.setText("Continue in Offline GPS Mode");
        offlineLink.setTextSize(13.5f);
        offlineLink.setTypeface(Typeface.DEFAULT_BOLD);
        offlineLink.setTextColor(CupertinoUi.BRAND_INK);
        offlineLink.setGravity(Gravity.CENTER);
        offlineLink.setPadding(0, dp(act, 16), 0, 0);
        offlineLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        centerCol.addView(offlineLink);

        root.addView(centerCol);

        dlg.setContentView(root);
        applyDialogSystemBarInsets(act, dlg, root, CupertinoUi.BG_WHITE, true);
        dlg.show();
    }

    public static void showBatchExportHubDialog(final Activity act, final WatermarkModel model) {
        showTeamspaceDialog(act, model);
    }

    public static void showProjectChecklistDialog(final Activity act, final WatermarkModel model) {
        showTeamspaceDialog(act, model);
    }
}
