package com.nextai.camera.ui.onboarding;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.nextai.camera.CupertinoUi;
import com.nextai.camera.OriginalDialogs;
import com.nextai.camera.WatermarkModel;
import com.photo.gps.timenow.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Builds the 1:1 authentic Time Now Template 34 (Time & Location + Map + QR + Verified Footer)
 * showcased on Onboarding Slide 1, plus shared stamp typography/footer helpers.
 */
final class IntroHeroStampBuilder {

    private static final String TAG = "IntroHeroStampBuilder";

    private IntroHeroStampBuilder() {
    }

    static Typeface loadBebasFont(Activity act) {
        try {
            return Typeface.createFromAsset(act.getAssets(), "fonts/BebasNeue.otf");
        } catch (Throwable t) {
            Log.w(TAG, "BebasNeue font unavailable, using bold fallback: " + t.getMessage());
            return Typeface.DEFAULT_BOLD;
        }
    }

    static View buildHeroTemplate34(Activity act, WatermarkModel model, Typeface bebas) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        int pad = CupertinoUi.dp(act, 12);
        row.setPadding(pad, CupertinoUi.dp(act, 8), pad, pad);

        LinearLayout left = buildLeftStampBlock(act, model, bebas);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        leftLp.setMargins(0, 0, CupertinoUi.dp(act, 8), 0);
        row.addView(left, leftLp);

        row.addView(buildSideWidgetsAndBrand(act, model), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private static LinearLayout buildLeftStampBlock(Activity act, WatermarkModel model, Typeface bebas) {
        Date now = new Date();
        String clockStr = new SimpleDateFormat("HH:mm", Locale.US).format(now);
        String dateStr = new SimpleDateFormat("dd MMM yyyy", Locale.US).format(now);
        String dayWeather = new SimpleDateFormat("EEEE", Locale.US).format(now) + "  "
                + safeStr(model != null ? model.weatherLine : null, "29°C Sunny");
        String address = safeStr(model != null ? model.addressLine : null,
                "113 P. Trần Đăng Ninh, Cầu Giấy, Hà Nội");
        String coords = (model != null) ? model.getFormattedCoordinates() : "21.03768°N  105.79351°E";
        String geoLine = coords + "  " + safeStr(model != null ? model.compassLine : null, "359° SW")
                + "  " + safeStr(model != null ? model.altitudeLine : null, "18.4m ASL");
        String project = "Project: " + safeStr(model != null ? model.projectName : null, "Metro Line 1 Station B");

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(buildClockHeaderRow(act, bebas, clockStr, dateStr, dayWeather), wrapLp());
        col.addView(createShadowLine(act, address, 10.5f, false, 2, 3), wrapLp());
        col.addView(createShadowLine(act, geoLine, 9.5f, false, 2, 2), wrapLp());
        col.addView(createShadowLine(act, project, 9.5f, false, 1, 2), wrapLp());
        col.addView(buildVerifiedFooter(act, 11, 10.5f, 3), wrapLp());
        return col;
    }

    private static LinearLayout buildClockHeaderRow(Activity act, Typeface bebas,
                                                    String clockStr, String dateStr, String dayWeather) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView clockTv = createShadowLine(act, clockStr, 28f, true, 1, 0);
        clockTv.setTypeface(bebas, Typeface.BOLD);
        clockTv.setIncludeFontPadding(false);
        row.addView(clockTv, wrapLp());

        View bar = new View(act);
        bar.setBackground(CupertinoUi.rounded(act, CupertinoUi.STAMP_YELLOW, 1.5f, 0, 0));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 3), CupertinoUi.dp(act, 28));
        barLp.setMargins(CupertinoUi.dp(act, 6), 0, CupertinoUi.dp(act, 6), 0);
        row.addView(bar, barLp);

        LinearLayout dateCol = new LinearLayout(act);
        dateCol.setOrientation(LinearLayout.VERTICAL);
        dateCol.addView(createShadowLine(act, dateStr, 11f, true, 1, 0), wrapLp());
        dateCol.addView(createShadowLine(act, dayWeather, 9.5f, false, 1, 0), wrapLp());
        row.addView(dateCol, wrapLp());
        return row;
    }

    private static LinearLayout buildSideWidgetsAndBrand(final Activity act, final WatermarkModel model) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.END | Gravity.BOTTOM);

        LinearLayout widgetsRow = new LinearLayout(act);
        widgetsRow.setOrientation(LinearLayout.HORIZONTAL);
        widgetsRow.setGravity(Gravity.BOTTOM);

        View mapView = new View(act) {
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                OriginalDialogs.drawGoogleMapThumbnailCanvas(c, act, getWidth(), getHeight(), 6f, model);
            }
        };
        LinearLayout.LayoutParams mapLp = new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, 46), CupertinoUi.dp(act, 46));
        mapLp.setMargins(0, 0, CupertinoUi.dp(act, 6), 0);
        widgetsRow.addView(mapView, mapLp);

        widgetsRow.addView(buildQrColumn(act, model), wrapLp());
        col.addView(widgetsRow, wrapLp());

        LinearLayout.LayoutParams brLp = wrapLp();
        brLp.setMargins(0, CupertinoUi.dp(act, 6), 0, 0);
        col.addView(buildPhotoByTimeNow(act), brLp);
        return col;
    }

    private static LinearLayout buildQrColumn(Activity act, WatermarkModel model) {
        LinearLayout qrCol = new LinearLayout(act);
        qrCol.setOrientation(LinearLayout.VERTICAL);
        qrCol.setGravity(Gravity.CENTER_HORIZONTAL);
        String mapsUrl = (model != null) ? model.getGoogleMapsUrl()
                : "https://maps.google.com/?q=21.03768,105.79351";
        qrCol.addView(OriginalDialogs.createGeoStampQrTileView(act, 44, mapsUrl),
                new LinearLayout.LayoutParams(CupertinoUi.dp(act, 44), CupertinoUi.dp(act, 44)));
        qrCol.addView(createShadowLine(act, "SCAN MAPS", 6.5f, true, 1, 2), wrapLp());
        return qrCol;
    }

    private static LinearLayout buildPhotoByTimeNow(Activity act) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.END);

        TextView byTv = createShadowLine(act, "Photo by", 9.5f, false, 1, 0);
        byTv.setIncludeFontPadding(false);
        col.addView(byTv, wrapLp());

        TextView brandTv = createShadowLine(act, "", 13.5f, true, 1, 0);
        brandTv.setText(CupertinoUi.formatTimeNowBrand(true));
        brandTv.setIncludeFontPadding(false);
        col.addView(brandTv, wrapLp());
        return col;
    }

    static LinearLayout buildVerifiedFooter(Activity act, int iconDp, float sp, int topPadDp) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, CupertinoUi.dp(act, topPadDp), 0, 0);

        ImageView shield = new ImageView(act);
        shield.setImageResource(R.drawable.watermark_shield);
        row.addView(shield, new LinearLayout.LayoutParams(
                CupertinoUi.dp(act, iconDp), CupertinoUi.dp(act, iconDp)));

        TextView tv = new TextView(act);
        tv.setText(" 100% True Time");
        tv.setTextSize(sp);
        tv.setTextColor(CupertinoUi.STAMP_VERIFIED_TEXT);
        tv.setShadowLayer(2f, 0f, 1f, CupertinoUi.STAMP_SHADOW);
        tv.setSingleLine(true);
        row.addView(tv, wrapLp());
        return row;
    }

    static TextView createShadowLine(Activity act, String text, float sp, boolean bold,
                                     int maxLines, int topPadDp) {
        TextView tv = new TextView(act);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(CupertinoUi.BG_WHITE);
        if (bold) {
            tv.setTypeface(Typeface.DEFAULT_BOLD);
        }
        tv.setShadowLayer(3.5f, 0f, 1.2f, CupertinoUi.STAMP_SHADOW);
        tv.setMaxLines(maxLines);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        if (topPadDp > 0) {
            tv.setPadding(0, CupertinoUi.dp(act, topPadDp), 0, 0);
        }
        return tv;
    }

    static LinearLayout.LayoutParams wrapLp() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static String safeStr(String value, String fallback) {
        return (value != null && !value.trim().isEmpty()) ? value.trim() : fallback;
    }
}
