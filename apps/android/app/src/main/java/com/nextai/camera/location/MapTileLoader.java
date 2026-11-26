package com.nextai.camera.location;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.nextai.camera.WatermarkModel;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Managed background tile fetcher and 256x256 centered map stitcher for the GPS stamp map widget.
 * Recycles every intermediate tile immediately after stitching to avoid heap churn.
 */
public final class MapTileLoader {

    private static final String TAG = "MapTileLoader";
    private static final int TILE_ZOOM = 16;
    private static final int TILE_SIZE_PX = 256;
    private static final String USER_AGENT = "Mozilla/5.0 (Linux; Android 14) TimeNowCamera/3.0";

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final ExecutorService TILE_EXECUTOR = Executors.newSingleThreadExecutor();
    private static volatile String sInFlightTileKey = "";

    private MapTileLoader() {
    }

    public static void ensureLiveMapTileLoaded(final WatermarkModel model, final Runnable onLoaded) {
        if (model == null) {
            return;
        }
        final double lat = Math.max(-85.0511, Math.min(85.0511, model.currentLat));
        final double lon = model.currentLon;
        final String lang = resolveTileLanguage(model);
        final String key = String.format(Locale.US, "gmap_%d_%s_%.4f_%.4f", TILE_ZOOM, lang, lat, lon);
        if (key.equals(model.cachedMapTileKey)
                && model.cachedMapTileBitmap != null
                && !model.cachedMapTileBitmap.isRecycled()) {
            return;
        }
        if (key.equals(sInFlightTileKey)) {
            return;
        }
        sInFlightTileKey = key;

        final int n = 1 << TILE_ZOOM;
        final double worldX = ((lon + 180.0) / 360.0) * n * TILE_SIZE_PX;
        final double latRad = Math.toRadians(lat);
        final double worldY = ((1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0)
                * n * TILE_SIZE_PX;

        TILE_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                stitchAndDeliver(model, key, lang, n, worldX, worldY, onLoaded);
            }
        });
    }

    private static void stitchAndDeliver(final WatermarkModel model, final String key, String lang, int n,
                                         double worldX, double worldY, final Runnable onLoaded) {
        Bitmap centeredBmp = null;
        try {
            int leftWorldX = (int) Math.round(worldX) - 128;
            int topWorldY = (int) Math.round(worldY) - 128;
            int minTx = (int) Math.floor(leftWorldX / 256.0);
            int maxTx = (int) Math.floor((leftWorldX + 255.0) / 256.0);
            int minTy = (int) Math.floor(topWorldY / 256.0);
            int maxTy = (int) Math.floor((topWorldY + 255.0) / 256.0);

            centeredBmp = Bitmap.createBitmap(TILE_SIZE_PX, TILE_SIZE_PX, Bitmap.Config.ARGB_8888);
            Canvas stitchCanvas = new Canvas(centeredBmp);
            Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
            boolean anyLoaded = false;

            for (int ty = minTy; ty <= maxTy; ty++) {
                int clampedTy = Math.max(0, Math.min(n - 1, ty));
                for (int tx = minTx; tx <= maxTx; tx++) {
                    int wrappedTx = ((tx % n) + n) % n;
                    Bitmap tile = downloadSingleMapTile(TILE_ZOOM, wrappedTx, clampedTy, lang);
                    if (tile != null) {
                        try {
                            float drawX = (float) (tx * TILE_SIZE_PX - leftWorldX);
                            float drawY = (float) (ty * TILE_SIZE_PX - topWorldY);
                            stitchCanvas.drawBitmap(tile, null,
                                    new RectF(drawX, drawY, drawX + TILE_SIZE_PX, drawY + TILE_SIZE_PX), tilePaint);
                            anyLoaded = true;
                        } finally {
                            if (!tile.isRecycled()) {
                                tile.recycle();
                            }
                        }
                    }
                }
            }

            if (anyLoaded && key.equals(sInFlightTileKey)) {
                final Bitmap ready = centeredBmp;
                centeredBmp = null;
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        model.cachedMapTileKey = key;
                        model.cachedMapTileBitmap = ready;
                        if (onLoaded != null) {
                            onLoaded.run();
                        }
                    }
                });
            }
        } catch (Throwable t) {
            Log.w(TAG, "Map tile stitching warning: " + t.getMessage());
        } finally {
            if (key.equals(sInFlightTileKey)) {
                sInFlightTileKey = "";
            }
            if (centeredBmp != null && !centeredBmp.isRecycled()) {
                centeredBmp.recycle();
            }
        }
    }

    private static Bitmap downloadSingleMapTile(int zoom, int tx, int ty, String lang) {
        String[] urls = new String[]{
            String.format(Locale.US, "https://mt1.google.com/vt/lyrs=m&x=%d&y=%d&z=%d&hl=%s", tx, ty, zoom, lang),
            String.format(Locale.US, "https://tile.openstreetmap.org/%d/%d/%d.png", zoom, tx, ty)
        };
        for (int i = 0; i < urls.length; i++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(urls[i]).openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(4500);
                conn.setReadTimeout(4500);
                conn.setRequestProperty("User-Agent", USER_AGENT);
                if (conn.getResponseCode() == 200) {
                    InputStream is = conn.getInputStream();
                    try {
                        Bitmap bmp = BitmapFactory.decodeStream(is);
                        if (bmp != null) {
                            return bmp;
                        }
                    } finally {
                        is.close();
                    }
                }
            } catch (Throwable t) {
                Log.w(TAG, "Tile download attempt " + (i + 1) + " failed: " + t.getMessage());
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }
        return null;
    }

    private static String resolveTileLanguage(WatermarkModel model) {
        if (model != null && model.languageCode != null && !model.languageCode.trim().isEmpty()) {
            String clean = model.languageCode.trim().replaceAll("[^a-zA-Z-]", "");
            if (!clean.isEmpty()) {
                return clean;
            }
        }
        String sysLang = Locale.getDefault().getLanguage();
        return (sysLang != null && !sysLang.isEmpty()) ? sysLang : "en";
    }
}
