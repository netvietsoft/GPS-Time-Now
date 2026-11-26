package com.nextai.camera;

import android.app.Application;
import android.os.Bundle;
import android.util.Log;

import com.android.installreferrer.api.InstallReferrerClient;
import com.android.installreferrer.api.InstallReferrerStateListener;
import com.android.installreferrer.api.ReferrerDetails;
import com.facebook.FacebookSdk;
import com.facebook.appevents.AppEventsLogger;

import java.math.BigDecimal;
import java.util.Currency;

/**
 * Official Meta / Facebook Android SDK v18.0.3 Manager for Time Now (com.photo.gps.timenow).
 * App ID: 1458625762473586
 * Note: App Secret and Install Referrer Decryption Key stay server-side only (never bundled in APK).
 */
public class FacebookAnalyticsManager {
    public static final String TAG = "FacebookAnalytics";
    public static final String FB_APP_ID = "1458625762473586";
    public static final String FB_CLIENT_TOKEN = "f01a63510298345be163944d2b87f685";

    private static volatile boolean sInitialized = false;
    private static AppEventsLogger sLogger;

    public static synchronized void init(final Application app) {
        if (app == null || sInitialized) {
            return;
        }
        try {
            FacebookSdk.setApplicationId(FB_APP_ID);
            FacebookSdk.setClientToken(FB_CLIENT_TOKEN);
            FacebookSdk.setAutoInitEnabled(true);
            FacebookSdk.setAutoLogAppEventsEnabled(true);
            FacebookSdk.setAdvertiserIDCollectionEnabled(true);
            FacebookSdk.fullyInitialize();

            AppEventsLogger.activateApp(app);
            sLogger = AppEventsLogger.newLogger(app);
            sInitialized = true;

            Log.i(TAG, "Meta Facebook SDK v" + FacebookSdk.getSdkVersion()
                    + " active | AppID=" + FacebookSdk.getApplicationId()
                    + " | initialized=" + FacebookSdk.isInitialized());
        } catch (Throwable t) {
            Log.w(TAG, "Meta Facebook SDK init warning: " + t.getMessage(), t);
        }

        queryInstallReferrerAsync(app);
    }

    private static void queryInstallReferrerAsync(final Application app) {
        try {
            final InstallReferrerClient referrerClient = InstallReferrerClient.newBuilder(app).build();
            referrerClient.startConnection(new InstallReferrerStateListener() {
                @Override
                public void onInstallReferrerSetupFinished(int responseCode) {
                    try {
                        if (responseCode == InstallReferrerClient.InstallReferrerResponse.OK) {
                            ReferrerDetails details = referrerClient.getInstallReferrer();
                            if (details != null) {
                                String ref = details.getInstallReferrer();
                                Log.i(TAG, "InstallReferrer OK | referrer=" + ref);
                                if (ref != null && ref.length() > 0) {
                                    Bundle b = new Bundle();
                                    b.putString("install_referrer", ref.length() > 100 ? ref.substring(0, 100) : ref);
                                    logEvent("fb_install_referrer_captured", b);
                                }
                            }
                        } else {
                            Log.d(TAG, "InstallReferrer setup finished with code=" + responseCode);
                        }
                    } catch (Throwable refErr) {
                        Log.w(TAG, "InstallReferrer read warning: " + refErr.getMessage());
                    } finally {
                        try {
                            referrerClient.endConnection();
                        } catch (Throwable endErr) {
                            Log.w(TAG, "InstallReferrer endConnection warning: " + endErr.getMessage());
                        }
                    }
                }

                @Override
                public void onInstallReferrerServiceDisconnected() {
                    // Connection will be closed when finished
                }
            });
        } catch (Throwable t) {
            Log.d(TAG, "InstallReferrer unavailable: " + t.getMessage());
        }
    }

    public static void logEvent(final String eventName, final Bundle params) {
        if (eventName == null || eventName.trim().isEmpty()) {
            return;
        }
        try {
            if (sLogger == null) {
                return;
            }
            String safeName = sanitizeEventName(eventName);
            if (safeName.isEmpty()) {
                return;
            }
            if (params != null && !params.isEmpty()) {
                sLogger.logEvent(safeName, params);
            } else {
                sLogger.logEvent(safeName);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Meta logEvent warning (" + eventName + "): " + t.getMessage());
        }
    }

    public static void logPurchase(final String productId, final double amountUsd,
                                   final String currencyCode, final String orderId) {
        try {
            if (sLogger == null) {
                return;
            }
            String safeCurrency = (currencyCode != null && currencyCode.trim().length() == 3)
                    ? currencyCode.trim().toUpperCase(java.util.Locale.US)
                    : "USD";
            Currency currency = Currency.getInstance(safeCurrency);
            BigDecimal amount = BigDecimal.valueOf(amountUsd);

            Bundle bundle = new Bundle();
            bundle.putString("fb_content_type", "product");
            if (productId != null) {
                bundle.putString("fb_content_id", productId);
            }
            if (orderId != null) {
                bundle.putString("fb_order_id", orderId);
            }
            bundle.putString("fb_currency", safeCurrency);

            sLogger.logPurchase(amount, currency, bundle);
            sLogger.logEvent("Subscribe", amountUsd, bundle);
            Log.i(TAG, "Meta logPurchase/Subscribe logged | product=" + productId + " amount=" + amountUsd + " " + safeCurrency);
        } catch (Throwable t) {
            Log.w(TAG, "Meta logPurchase warning: " + t.getMessage());
        }
    }

    private static String sanitizeEventName(String raw) {
        String safe = raw.replaceAll("[^a-zA-Z0-9_ -]", "_").trim();
        if (safe.length() > 40) {
            safe = safe.substring(0, 40);
        }
        return safe;
    }
}
