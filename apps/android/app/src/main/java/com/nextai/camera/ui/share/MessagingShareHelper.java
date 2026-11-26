package com.nextai.camera.ui.share;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;

import com.nextai.camera.WatermarkModel;
import com.photo.gps.timenow.R;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Resolves installed messaging apps from MessagingAppCatalog, picks a random installed app
 * for the quick-share slot, shares real photo/video files via MediaShareFileProvider,
 * and applies consistent 5% corner rounding to app icons across Flash and Intro screens.
 */
public final class MessagingShareHelper {

    private static final String TAG = "MessagingShareHelper";
    public static final float APP_ICON_CORNER_RATIO = MessagingAppCatalog.APP_ICON_CORNER_RATIO;
    private static final Random RANDOM = new Random();

    public static final class ResolvedShareApp {
        public final String packageName;
        public final String label;
        public final Drawable appIcon;
        public final int fallbackDrawableRes;

        public ResolvedShareApp(String packageName, String label, Drawable appIcon, int fallbackDrawableRes) {
            this.packageName = packageName;
            this.label = label;
            this.appIcon = appIcon;
            this.fallbackDrawableRes = fallbackDrawableRes;
        }
    }

    private MessagingShareHelper() {
    }

    public static ResolvedShareApp pickRandomInstalledMessagingApp(Context ctx) {
        if (ctx == null) {
            return defaultWhatsAppFallback();
        }
        PackageManager pm = ctx.getPackageManager();
        List<ResolvedShareApp> ottInstalled = new ArrayList<ResolvedShareApp>();
        List<ResolvedShareApp> smsInstalled = new ArrayList<ResolvedShareApp>();

        for (MessagingAppCatalog.Spec spec : MessagingAppCatalog.all()) {
            ResolvedShareApp resolved = tryResolvePackage(pm, spec);
            if (resolved == null) {
                continue;
            }
            if (spec.isSystemSmsFallback) {
                smsInstalled.add(resolved);
            } else {
                ottInstalled.add(resolved);
            }
        }
        if (!ottInstalled.isEmpty()) {
            return ottInstalled.get(RANDOM.nextInt(ottInstalled.size()));
        }
        if (!smsInstalled.isEmpty()) {
            return smsInstalled.get(RANDOM.nextInt(smsInstalled.size()));
        }
        return defaultWhatsAppFallback();
    }

    public static void bindQuickShareView(ResolvedShareApp app, ImageView iconIv, TextView labelTv) {
        if (iconIv != null) {
            if (app != null && app.appIcon != null) {
                iconIv.setImageDrawable(app.appIcon);
                applyFivePercentCornerClip(iconIv);
            } else {
                int resId = (app != null && app.fallbackDrawableRes != 0)
                        ? app.fallbackDrawableRes : R.drawable.social_share_wa_fill;
                iconIv.setImageResource(resId);
            }
        }
        if (labelTv != null) {
            labelTv.setText((app != null && app.label != null && !app.label.isEmpty()) ? app.label : "WhatsApp");
        }
    }

    public static void shareToMessagingApp(Activity act, ResolvedShareApp app, WatermarkModel.CapturedPhoto cur) {
        if (act == null || cur == null) {
            return;
        }
        Intent directIntent = buildSingleShareIntent(act, cur);
        if (app != null && app.packageName != null && !app.packageName.isEmpty()) {
            try {
                directIntent.setPackage(app.packageName);
                if (directIntent.resolveActivity(act.getPackageManager()) != null) {
                    act.startActivity(directIntent);
                    return;
                }
            } catch (Throwable t) {
                Log.w(TAG, "Direct share to " + app.packageName + " failed, opening chooser: " + t.getMessage());
            }
        }
        shareGenericMedia(act, cur);
    }

    public static void shareGenericMedia(Activity act, WatermarkModel.CapturedPhoto cur) {
        if (act == null || cur == null) {
            return;
        }
        try {
            Intent intent = buildSingleShareIntent(act, cur);
            String title = cur.isVideo ? "Share Video" : "Share Photo";
            act.startActivity(Intent.createChooser(intent, title));
        } catch (Throwable t) {
            Log.w(TAG, "Generic media share failed: " + t.getMessage(), t);
        }
    }

    public static void shareMultipleMedia(Activity act, List<WatermarkModel.CapturedPhoto> items, String fallbackCode) {
        if (act == null) {
            return;
        }
        ArrayList<Uri> uris = new ArrayList<Uri>();
        WatermarkModel.CapturedPhoto firstValidItem = null;
        boolean hasVideo = false;
        boolean hasImage = false;
        if (items != null) {
            int limit = Math.min(items.size(), 10);
            for (int i = 0; i < limit; i++) {
                WatermarkModel.CapturedPhoto item = items.get(i);
                Uri uri = MediaShareFileProvider.buildUriForFile(act, resolveShareableFile(item));
                if (uri != null) {
                    if (firstValidItem == null) {
                        firstValidItem = item;
                    }
                    uris.add(uri);
                    if (item.isVideo) hasVideo = true; else hasImage = true;
                }
            }
        }
        try {
            if (uris.size() == 1 && firstValidItem != null) {
                shareGenericMedia(act, firstValidItem);
                return;
            }
            if (uris.size() > 1) {
                Intent multi = new Intent(Intent.ACTION_SEND_MULTIPLE);
                multi.setType((hasVideo && hasImage) ? "*/*" : (hasVideo ? "video/mp4" : "image/jpeg"));
                multi.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
                multi.putExtra(Intent.EXTRA_TEXT, "Time Now Verified Media • Code: " + fallbackCode);
                multi.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                ClipData clip = ClipData.newUri(act.getContentResolver(), "Time Now Media", uris.get(0));
                for (int i = 1; i < uris.size(); i++) {
                    clip.addItem(new ClipData.Item(uris.get(i)));
                }
                multi.setClipData(clip);
                act.startActivity(Intent.createChooser(multi, "Multi-Share"));
                return;
            }
            Intent textOnly = new Intent(Intent.ACTION_SEND);
            textOnly.setType("text/plain");
            textOnly.putExtra(Intent.EXTRA_TEXT, "Time Now Verified Photo Code: " + fallbackCode);
            act.startActivity(Intent.createChooser(textOnly, "Multi-Share"));
        } catch (Throwable t) {
            Log.w(TAG, "Multi-share failed: " + t.getMessage(), t);
        }
    }

    public static void applyFivePercentCornerClip(final View view) {
        if (view == null || Build.VERSION.SDK_INT < 21) {
            return;
        }
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                int w = v.getWidth();
                int h = v.getHeight();
                if (w <= 0 || h <= 0) {
                    return;
                }
                float r = Math.max(1.5f, Math.min(w, h) * APP_ICON_CORNER_RATIO);
                outline.setRoundRect(0, 0, w, h, r);
            }
        });
        view.setClipToOutline(true);
    }

    public static Bitmap createFivePercentRoundedBitmap(Bitmap src) {
        if (src == null || src.isRecycled()) {
            return src;
        }
        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= 0 || h <= 0) {
            return src;
        }
        try {
            Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(out);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setShader(new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            float r = Math.max(2f, Math.min(w, h) * APP_ICON_CORNER_RATIO);
            c.drawRoundRect(new RectF(0f, 0f, w, h), r, r, p);
            return out;
        } catch (Throwable t) {
            Log.w(TAG, "createFivePercentRoundedBitmap fallback: " + t.getMessage());
            return src;
        }
    }

    private static Intent buildSingleShareIntent(Activity act, WatermarkModel.CapturedPhoto cur) {
        String caption = "Verified Photo Code: " + cur.photoCode + " • " + cur.timestampText;
        File targetFile = resolveShareableFile(cur);
        Uri contentUri = MediaShareFileProvider.buildUriForFile(act, targetFile);
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.putExtra(Intent.EXTRA_TEXT, caption);
        if (contentUri != null) {
            String mime = MediaShareFileProvider.resolveMimeType(targetFile.getName());
            intent.setType(mime);
            intent.putExtra(Intent.EXTRA_STREAM, contentUri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setClipData(ClipData.newUri(act.getContentResolver(), targetFile.getName(), contentUri));
        } else {
            intent.setType("text/plain");
        }
        return intent;
    }

    private static File resolveShareableFile(WatermarkModel.CapturedPhoto cur) {
        if (cur == null) {
            return null;
        }
        if (cur.isVideo && cur.videoFile != null && cur.videoFile.exists() && cur.videoFile.length() > 0L) {
            return cur.videoFile;
        }
        if (cur.watermarkRemoved && cur.cleanFile != null && cur.cleanFile.exists() && cur.cleanFile.length() > 0L) {
            return cur.cleanFile;
        }
        if (cur.compositeFile != null && cur.compositeFile.exists() && cur.compositeFile.length() > 0L) {
            return cur.compositeFile;
        }
        return null;
    }

    private static ResolvedShareApp tryResolvePackage(PackageManager pm, MessagingAppCatalog.Spec spec) {
        if (pm == null || spec == null) {
            return null;
        }
        try {
            ApplicationInfo appInfo = pm.getApplicationInfo(spec.packageName, 0);
            if (appInfo == null || !appInfo.enabled) {
                return null;
            }
            Drawable icon = pm.getApplicationIcon(appInfo);
            if (icon == null) {
                return null;
            }
            return new ResolvedShareApp(spec.packageName, spec.defaultLabel, icon, R.drawable.social_share_wa_fill);
        } catch (PackageManager.NameNotFoundException notInstalled) {
            return null;
        } catch (Throwable t) {
            Log.w(TAG, "Unable to inspect package " + spec.packageName + ": " + t.getMessage());
            return null;
        }
    }

    private static ResolvedShareApp defaultWhatsAppFallback() {
        return new ResolvedShareApp("com.whatsapp", "WhatsApp", null, R.drawable.social_share_wa_fill);
    }
}
