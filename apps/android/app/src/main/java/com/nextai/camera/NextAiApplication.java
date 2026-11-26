package com.nextai.camera;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.nextai.camera.crash.FirebaseCrashlyticsManager;

public class NextAiApplication extends Application {
    public static final String TAG = "TimeNowApp";

    @Override
    public void onCreate() {
        super.onCreate();
        Log.i(TAG, "Time Now Runtime initialized");

        I18n.init(this);
        FirebaseAnalyticsManager.init(this);
        FirebaseCrashlyticsManager.init(this);
        AdsManager.init(this);
        AppPerformanceAndMemoryTracker.init(this);

        // Defer secondary SDK warmups past Application.onCreate so Activity launch & background
        // BroadcastReceiver wakeups complete promptly without startup ANRs.
        final NextAiApplication app = this;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                FacebookAnalyticsManager.init(app);
                PlayBillingManager.init(app);
                com.nextai.camera.notifications.WorkNotificationScheduler.ensureScheduled(app);
            }
        });
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        FirebaseCrashlyticsManager.onTrimMemory(level);
        AppPerformanceAndMemoryTracker.onTrimMemory(level);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        FirebaseCrashlyticsManager.onLowMemory();
        AppPerformanceAndMemoryTracker.onLowMemory();
    }
}
