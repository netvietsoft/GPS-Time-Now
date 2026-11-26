package com.nextai.camera.location;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Managed asynchronous reverse-geocoding, IP location fallback, and global hemisphere-aware
 * GPS coordinate formatting (N/S, E/W). Replaces unmanaged Threads and silent catches.
 */
public final class LocationGeocodeHelper {

    private static final String TAG = "LocationGeocodeHelper";
    private static final String USER_AGENT = "TimeNowCamera/3.0 (Android)";
    private static final int NETWORK_TIMEOUT_MS = 4500;

    public interface GeocodeCallback {
        void onAddressResolved(double lat, double lon, String address);
    }

    public interface IpLocationCallback {
        void onLocationResolved(double lat, double lon, String displayAddress);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean geocodeInFlight = new AtomicBoolean(false);
    private final AtomicBoolean ipFallbackInFlight = new AtomicBoolean(false);
    private volatile boolean released = false;

    /**
     * Pure-Java hemisphere-aware coordinate formatter (supports Northern/Southern & Eastern/Western hemispheres).
     */
    public static String formatCoordinates(double lat, double lon) {
        String ns = lat >= 0.0 ? "°N" : "°S";
        String ew = lon >= 0.0 ? "°E" : "°W";
        return String.format(Locale.US, "%.5f%s  %.5f%s", Math.abs(lat), ns, Math.abs(lon), ew);
    }

    public void reverseGeocodeAsync(final Context ctx, final double lat, final double lon,
                                    final GeocodeCallback callback) {
        if (released || ctx == null || !geocodeInFlight.compareAndSet(false, true)) {
            return;
        }
        final Context appCtx = ctx.getApplicationContext();
        try {
            executor.execute(new Runnable() {
                @Override
                public void run() {
                    String resolved = resolveWithAndroidGeocoder(appCtx, lat, lon);
                    if (resolved == null || resolved.isEmpty()) {
                        resolved = resolveWithNominatim(lat, lon);
                    }
                    final String finalAddress = resolved;
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            geocodeInFlight.set(false);
                            if (!released && callback != null && finalAddress != null && !finalAddress.isEmpty()) {
                                callback.onAddressResolved(lat, lon, finalAddress);
                            }
                        }
                    });
                }
            });
        } catch (Throwable t) {
            geocodeInFlight.set(false);
            Log.w(TAG, "Unable to schedule reverse geocode: " + t.getMessage());
        }
    }

    public void fetchIpLocationFallbackAsync(final IpLocationCallback callback) {
        if (released || !ipFallbackInFlight.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(new Runnable() {
                @Override
                public void run() {
                    runIpLookup(callback);
                }
            });
        } catch (Throwable t) {
            ipFallbackInFlight.set(false);
            Log.w(TAG, "Unable to schedule IP location lookup: " + t.getMessage());
        }
    }

    public void shutdown() {
        released = true;
        mainHandler.removeCallbacksAndMessages(null);
        executor.shutdownNow();
    }

    private String resolveWithAndroidGeocoder(Context appCtx, double lat, double lon) {
        try {
            Geocoder geocoder = new Geocoder(appCtx, Locale.getDefault());
            List<Address> addrs = geocoder.getFromLocation(lat, lon, 1);
            if (addrs != null && !addrs.isEmpty()) {
                String line = addrs.get(0).getAddressLine(0);
                if (line != null && !line.trim().isEmpty()) {
                    return line.trim();
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Android Geocoder fallback triggered: " + t.getMessage());
        }
        return null;
    }

    private String resolveWithNominatim(double lat, double lon) {
        HttpURLConnection conn = null;
        try {
            String urlStr = String.format(Locale.US,
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1",
                    lat, lon);
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(NETWORK_TIMEOUT_MS);
            conn.setReadTimeout(NETWORK_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept-Language", Locale.getDefault().getLanguage());
            if (conn.getResponseCode() == 200) {
                String body = readStreamUtf8(conn);
                JSONObject json = new JSONObject(body);
                String displayName = json.optString("display_name", "");
                if (!displayName.isEmpty()) {
                    return displayName;
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "Nominatim reverse geocode warning: " + t.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private void runIpLookup(final IpLocationCallback callback) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL("https://ipwho.is/").openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(NETWORK_TIMEOUT_MS);
            conn.setReadTimeout(NETWORK_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (conn.getResponseCode() == 200) {
                JSONObject json = new JSONObject(readStreamUtf8(conn));
                if (json.optBoolean("success", true)) {
                    final double lat = json.optDouble("latitude", 0.0);
                    final double lon = json.optDouble("longitude", 0.0);
                    final String ipAddr = buildCityRegionCountry(
                            json.optString("city", ""),
                            json.optString("region", ""),
                            json.optString("country", ""));
                    if (lat != 0.0 || lon != 0.0) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!released && callback != null) {
                                    callback.onLocationResolved(lat, lon, ipAddr);
                                }
                            }
                        });
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "IP location fallback warning: " + t.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
            ipFallbackInFlight.set(false);
        }
    }

    private static String readStreamUtf8(HttpURLConnection conn) throws Exception {
        BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
        try {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        } finally {
            br.close();
        }
    }

    private static String buildCityRegionCountry(String city, String region, String country) {
        StringBuilder sb = new StringBuilder();
        if (city != null && !city.isEmpty()) sb.append(city);
        if (region != null && !region.isEmpty() && !region.equals(city)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(region);
        }
        if (country != null && !country.isEmpty()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(country);
        }
        return sb.toString();
    }
}
