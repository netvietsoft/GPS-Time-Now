package com.nextai.camera;

import com.photo.gps.timenow.R;
import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.nextai.camera.media.VideoRecorderEngine;
import com.nextai.camera.ui.common.BackNavigationController;
import com.nextai.camera.ui.common.ExitConfirmDialog;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    public static final int REQ_PICK_LOGO_IMAGE = 1001;
    private Runnable mOnLogoPickedCallback;

    private final WatermarkModel mModel = new WatermarkModel();
    private final Handler mUiHandler = new Handler(Looper.getMainLooper());
    private final BackNavigationController mBackNavController = new BackNavigationController();
    private Object mBackInvokedCallback;

    // Original Fonts from assets/fonts/
    private Typeface mFontBebas;
    private Typeface mFontSegment;
    private Typeface mFontMono;

    // UI References matching activity_camera_preview.xml
    private LinearLayout mRootLayout;
    private FrameLayout mCenterHost;
    private LinearLayout mBottomOverlayContainer;
    private TextView mTeamspaceLoginTv;
    private TextView mVerifyPhotosTv;
    private TextView mPreviewLabelTv;
    private TextView mTemplatesLabelTv;
    private LinearLayout mZoomCol;
    private FrameLayout mBottomActionHost;
    private FrameLayout mViewfinderContainer;
    private TextureView mTextureView;
    private int mPreviewBufferWidth = 1280;
    private int mPreviewBufferHeight = 960;
    private View mShutterFlashView;
    private View mGridLevelerView;
    private TextView mTimerCountdownTv;
    private LinearLayout mWatermarkCardContainer;
    private LinearLayout mPhotoByBadgeContainer;
    private TextView mAntiCodeVerticalTv;
    private ImageView mFlashIv;
    private ImageView mPreviewThumbIv;
    private ImageView mShootIv;
    private LinearLayout mLayoutPlus;
    private TextView mPlusTv;
    private final TextView[] mZoomPills = new TextView[3];
    private final TextView[] mModeTabs = new TextView[5];
    private final View[] mModeDots = new View[5];

    // Original Bottom Action Bar Layouts (layout_preview_global_bottom.xml)
    private LinearLayout mModeRow;
    private LinearLayout mRecordTopPill;
    private RelativeLayout mNormalActionBar;
    private LinearLayout mAttendActionBar;
    private RelativeLayout mVideoRecordingActionBar;
    private View mWorkStatusDot;
    private TextView mWorkStatusTv;
    private TextView mClockTypeTv;
    private TextView mStartBreakTv;
    private TextView mRecordDurationTv;
    private boolean mIsWorkingState = false;

    // Live Clock Ticker References
    private TextView mLiveBigClockTv;
    private TextView mLiveDateTv;
    private TextView mLiveWeatherTv;
    private String mDatePattern = "dd MMM yyyy";
    private View mActiveStampMapWidget = null;
    private View mActiveStampQrWidget = null;
    private View mTopLeftMapWidget = null;
    private boolean mShownStartupPromo = false;
    private boolean mShownSessionRatePopup = false;

    // Camera2 Hardware & Video Recording State
    private CameraDevice mCameraDevice;
    private CameraCaptureSession mCaptureSession;
    private CaptureRequest.Builder mPreviewRequestBuilder;
    private Surface mPreviewSurface;
    private boolean mUseFrontCamera = false;
    private Rect mSensorActiveArraySize;
    private boolean mSupportsZoomRatioRange = false;
    private float mMinHardwareZoomRatio = 1.0f;
    private float mMaxHardwareZoomRatio = 8.0f;
    private ScaleGestureDetector mPinchZoomDetector;
    private boolean mIsRecordingVideo = false;
    private boolean mVideoAdSuppressed = false;
    private long mVideoStartTimeMs = 0L;
    private File mCurrentVideoFile = null;
    private final VideoRecorderEngine mVideoRecorderEngine = new VideoRecorderEngine();
    private final ExecutorService mIoExecutor = Executors.newSingleThreadExecutor();
    private final com.nextai.camera.location.LocationGeocodeHelper mLocationHelper =
            new com.nextai.camera.location.LocationGeocodeHelper();
    private final android.graphics.Matrix mCameraDrawMatrix = new android.graphics.Matrix();
    private final Paint mCameraDrawPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private boolean mPendingVideoStartAfterMicPermission = false;
    private boolean mCountdownActive = false;
    private android.view.OrientationEventListener mOrientationListener;
    private int mDeviceOrientationDeg = 0; // 0 = Portrait, 270 = Left-Landscape, 90 = Right-Landscape
    private int mRawSensorOrientationDeg = -1;

    private final Runnable mVideoFrameSampler = new Runnable() {
        @Override
        public void run() {
            if (!mIsRecordingVideo) return;
            Bitmap wf = captureFastWatermarkedVideoFrame();
            if (wf != null) {
                mVideoRecorderEngine.submitFrame(wf);
            }
            if (mIsRecordingVideo) {
                mUiHandler.postDelayed(this, 55);
            }
        }
    };

    private final Runnable mClockTicker = new Runnable() {
        @Override
        public void run() {
            checkSystemUserRotationFallback();
            updateClockTexts();
            if (mIsRecordingVideo && mRecordDurationTv != null) {
                int sec = Math.max(1, (int) ((System.currentTimeMillis() - mVideoStartTimeMs) / 1000L));
                mRecordDurationTv.setText(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60));
            }
            mUiHandler.postDelayed(this, 1000);
        }
    };

    private int dp(float val) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, val, getResources().getDisplayMetrics());
    }

    private GradientDrawable roundedRect(int fillColor, float radiusDp, int strokePx, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        if (strokePx > 0) gd.setStroke(strokePx, strokeColor);
        return gd;
    }

    private GradientDrawable roundedCorners(int fillColor, float topLeftDp, float topRightDp, float bottomRightDp, float bottomLeftDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        float tl = dp(topLeftDp);
        float tr = dp(topRightDp);
        float br = dp(bottomRightDp);
        float bl = dp(bottomLeftDp);
        gd.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
        return gd;
    }

    private void configureAutoFitText(TextView tv, String text, float baseSp, float minSp, int maxWidthDp) {
        String safe = (text != null) ? text : "";
        tv.setText(safe);
        tv.setMaxWidth(dp(maxWidthDp));
        tv.setEllipsize(null);
        Paint paint = new Paint(tv.getPaint());
        float pxAtBase = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, baseSp, getResources().getDisplayMetrics());
        paint.setTextSize(pxAtBase);
        float measured = paint.measureText(safe);
        float availPx = dp(maxWidthDp - 14);
        if (measured <= availPx || measured <= 0f) {
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSp);
            tv.setSingleLine(false);
            tv.setMaxLines(4);
        } else {
            float scaledSp = baseSp * (availPx / measured);
            if (scaledSp >= minSp) {
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, scaledSp);
                tv.setSingleLine(false);
                tv.setMaxLines(4);
            } else {
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, minSp);
                tv.setSingleLine(false);
                tv.setMaxLines(6);
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        Window w = getWindow();
        if (w != null && Build.VERSION.SDK_INT >= 23) {
            w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            w.setStatusBarColor(0xFFFFFFFF);
            w.setNavigationBarColor(0xFFFFFFFF);
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }

        FirebaseAnalyticsManager.init(this);
        I18n.init(this);
        FirebaseAnalyticsManager.logScreen("camera_screen");

        loadOriginalFonts();
        mModel.loadState(this);
        AdsManager.setVipAdFree(mModel.isVipPlus);
        if (mModel.cameraMode < 0 || mModel.cameraMode > 2) {
            mModel.cameraMode = 1;
        }
        setContentView(buildOriginalPreviewActivityLayout());
        registerHardwareBackHandler();
        refreshLanguageUI();
        if (!mModel.capturedPhotos.isEmpty() && mPreviewThumbIv != null) {
            try {
                WatermarkModel.CapturedPhoto latest = mModel.capturedPhotos.get(0);
                if (latest.previewBitmap != null) {
                    mPreviewThumbIv.setImageBitmap(latest.previewBitmap);
                } else if (latest.compositeFile != null && latest.compositeFile.exists()) {
                    Bitmap b = android.graphics.BitmapFactory.decodeFile(latest.compositeFile.getAbsolutePath());
                    if (b != null) {
                        latest.previewBitmap = b;
                        mPreviewThumbIv.setImageBitmap(b);
                    }
                }
            } catch (Throwable thumbErr) {
                Log.w("MainActivity", "Initial gallery thumbnail decode warning: " + thumbErr.getMessage());
            }
        }

        // Silently verify VIP entitlement state against Google Play Store
        PlayBillingManager.syncActiveEntitlements(this, new PlayBillingManager.EntitlementSyncCallback() {
            @Override
            public void onEntitlementSynced(boolean hasActiveVip, String activeProductId) {
                if (isFinishing() || isDestroyed()) return;
                if (mModel.isVipPlus != hasActiveVip) {
                    mModel.isVipPlus = hasActiveVip;
                    mModel.saveState(MainActivity.this);
                    AdsManager.setVipAdFree(hasActiveVip);
                }
            }
        });

        initLiveGpsListener();
        initOrientationSensorListener();
        com.nextai.camera.notifications.WorkNotificationScheduler.ensureScheduled(this);
        boolean openedFromNotification = handleWorkNotificationLaunch(getIntent());

        if (!mModel.onboardingCompleted) {
            mUiHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        mShownStartupPromo = true;
                        OriginalDialogs.showOnboardingFlow(MainActivity.this, mModel, new Runnable() {
                            @Override
                            public void run() {
                                rebuildWatermarkOverlay();
                                refreshLanguageUI();
                                requestCameraAndLocationPermissions();
                                com.nextai.camera.notifications.WorkNotificationScheduler.ensureScheduled(MainActivity.this);
                                if (!OriginalDialogs.isNetworkAvailable(MainActivity.this)) {
                                    OriginalDialogs.showNoInternetDialog(MainActivity.this, mModel, null);
                                }
                            }
                        });
                    }
                }
            }, 250);
        } else if (!openedFromNotification) {
            mUiHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!isFinishing()) {
                        OriginalDialogs.showSplashScreenDialog(MainActivity.this, mModel, false, new Runnable() {
                            @Override
                            public void run() {
                                AdsManager.showAppOpenOnColdStart(MainActivity.this, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (isFinishing() || isDestroyed()) {
                                            return;
                                        }
                                        requestCameraAndLocationPermissions();
                                        if (!OriginalDialogs.isNetworkAvailable(MainActivity.this)) {
                                            OriginalDialogs.showNoInternetDialog(MainActivity.this, mModel, null);
                                        } else if (!mModel.isVipPlus && !mShownStartupPromo) {
                                            mShownStartupPromo = true;
                                            OriginalDialogs.showPrePaywallNotificationDialog(MainActivity.this, mModel, null);
                                        }
                                    }
                                });
                            }
                        });
                    }
                }
            }, 150);
        } else {
            requestCameraAndLocationPermissions();
        }
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleWorkNotificationLaunch(intent);
    }

    private boolean handleWorkNotificationLaunch(android.content.Intent intent) {
        return com.nextai.camera.notifications.WorkNotificationScheduler.handleLaunchIntent(
                this, intent, new Runnable() {
                    @Override
                    public void run() {
                        mShownStartupPromo = true;
                        applyCameraModeFromBack(1);
                    }
                });
    }

    public void launchLogoAlbumPicker(Runnable onPicked) {
        this.mOnLogoPickedCallback = onPicked;
        try {
            android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
            startActivityForResult(android.content.Intent.createChooser(intent, "Select Logo Image"), REQ_PICK_LOGO_IMAGE);
        } catch (Throwable t) {
            Toast.makeText(this, "Unable to open album picker", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_LOGO_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                java.io.InputStream is = getContentResolver().openInputStream(data.getData());
                Bitmap raw = android.graphics.BitmapFactory.decodeStream(is);
                if (is != null) is.close();
                if (raw != null) {
                    int maxDim = 240;
                    int w = raw.getWidth();
                    int h = raw.getHeight();
                    if (w > maxDim || h > maxDim) {
                        float ratio = Math.min((float) maxDim / w, (float) maxDim / h);
                        raw = Bitmap.createScaledBitmap(raw, Math.max(1, Math.round(w * ratio)), Math.max(1, Math.round(h * ratio)), true);
                    }
                    mModel.setBrandLogoFromBitmap(this, raw, mModel.brandLogoText);
                    rebuildWatermarkOverlay();
                    if (mOnLogoPickedCallback != null) {
                        mOnLogoPickedCallback.run();
                    }
                    Toast.makeText(this, "Logo applied from album", Toast.LENGTH_SHORT).show();
                }
            } catch (Throwable t) {
                Toast.makeText(this, "Could not load selected image", Toast.LENGTH_SHORT).show();
            }
        }
    }

    public void refreshLanguageUI() {
        if (mVerifyPhotosTv != null) {
            mVerifyPhotosTv.setText(" " + I18n.tr(mModel, "Verify Photos"));
        }
        if (mPlusTv != null) {
            mPlusTv.setText(mModel.isVipPlus ? " VIP" : (" " + I18n.tr(mModel, "Plus")));
        }
        AdsManager.setVipAdFree(mModel != null && mModel.isVipPlus);
        if (mTeamspaceLoginTv != null) {
            mTeamspaceLoginTv.setText(I18n.tr(mModel, "Log in to Teamspace  →"));
        }
        if (mPreviewLabelTv != null) {
            mPreviewLabelTv.setText(I18n.tr(mModel, "Preview"));
        }
        if (mTemplatesLabelTv != null) {
            mTemplatesLabelTv.setText(I18n.tr(mModel, "Templates"));
        }
        String[] tabKeys = new String[]{"Reports", "Video", "Photo", "Clock", "Checklist"};
        for (int i = 0; i < 5; i++) {
            if (mModeTabs[i] != null) {
                mModeTabs[i].setText(I18n.tr(mModel, tabKeys[i]));
            }
        }
        if (mWorkStatusTv != null) {
            mWorkStatusTv.setText(I18n.tr(mModel, mIsWorkingState ? "working" : "off_work"));
        }
        if (mClockTypeTv != null) {
            mClockTypeTv.setText(I18n.tr(mModel, mIsWorkingState ? "clock_out" : "clock_in"));
        }
        if (mStartBreakTv != null) {
            mStartBreakTv.setText(I18n.tr(mModel, "start_break"));
        }
    }

    private void loadOriginalFonts() {
        try {
            mFontBebas = Typeface.createFromAsset(getAssets(), "fonts/BebasNeue.otf");
        } catch (Throwable t) {
            mFontBebas = Typeface.DEFAULT_BOLD;
        }
        try {
            mFontSegment = Typeface.createFromAsset(getAssets(), "fonts/Segment7Standard.otf");
        } catch (Throwable t) {
            mFontSegment = Typeface.MONOSPACE;
        }
        try {
            mFontMono = Typeface.createFromAsset(getAssets(), "fonts/RobotoMono-Bold.ttf");
        } catch (Throwable t) {
            mFontMono = Typeface.MONOSPACE;
        }
    }

    // Builds the exact layout hierarchy of activity_camera_preview.xml + 6.jpg full-screen camera
    private View buildOriginalPreviewActivityLayout() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);
        root.setFitsSystemWindows(true);
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // =================================================================================
        // 1. TOP BAR: view_preview_title_normal_global.xml (height 52dp, white #FFFFFF, 6.jpg)
        // =================================================================================
        RelativeLayout topBar = new RelativeLayout(this);
        topBar.setBackgroundColor(0xFFFFFFFF);
        topBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        // Left: menuIv (home_tool_border_menu, 40dp x 40dp, marginStart 10dp)
        ImageView menuIv = new ImageView(this);
        menuIv.setId(View.generateViewId());
        menuIv.setImageResource(R.drawable.home_tool_border_menu);
        menuIv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        menuIv.setPadding(dp(8), dp(8), dp(8), dp(8));
        RelativeLayout.LayoutParams menuLp = new RelativeLayout.LayoutParams(dp(40), dp(40));
        menuLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        menuLp.addRule(RelativeLayout.CENTER_VERTICAL);
        menuLp.setMarginStart(dp(10));
        menuIv.setLayoutParams(menuLp);
        menuIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_menu_settings");
                FirebaseAnalyticsManager.logScreen("screen_settings_drawer");
                OriginalDialogs.showLeftSettingsDrawer(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        applyAspectRatioLayout();
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                        refreshLanguageUI();
                    }
                });
            }
        });
        topBar.addView(menuIv);

        // Left-Center: operation_layout (1dp #333333 stroke pill with "Verify Photos" matching PROTOTYPE2)
        LinearLayout opLayout = new LinearLayout(this);
        opLayout.setOrientation(LinearLayout.HORIZONTAL);
        opLayout.setGravity(Gravity.CENTER_VERTICAL);
        opLayout.setBackground(roundedRect(CupertinoUi.BG_WHITE, 18, dp(1), 0xFF333333));
        opLayout.setPadding(dp(11), dp(5), dp(11), dp(5));
        RelativeLayout.LayoutParams opLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        opLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        opLp.addRule(RelativeLayout.CENTER_VERTICAL);
        opLp.setMarginStart(dp(56));
        opLayout.setLayoutParams(opLp);

        ImageView opIcon = new ImageView(this);
        opIcon.setImageResource(R.drawable.tool_border_safe_green);
        opLayout.addView(opIcon, new LinearLayout.LayoutParams(dp(15), dp(15)));

        mVerifyPhotosTv = new TextView(this);
        mVerifyPhotosTv.setText(" Verify Photos");
        mVerifyPhotosTv.setTextSize(12f);
        mVerifyPhotosTv.setTypeface(Typeface.DEFAULT_BOLD);
        mVerifyPhotosTv.setTextColor(CupertinoUi.INK_PRIMARY);
        opLayout.addView(mVerifyPhotosTv);
        opLayout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_verify_photos");
                FirebaseAnalyticsManager.logScreen("screen_verify_center");
                OriginalDialogs.showVerifyCenterDialog(MainActivity.this, mModel);
            }
        });
        topBar.addView(opLayout);

        // Right Container: Apple Space-Black layoutPlus pill + flashIv + ivSwitchCamera
        LinearLayout rightContainer = new LinearLayout(this);
        rightContainer.setOrientation(LinearLayout.HORIZONTAL);
        rightContainer.setGravity(Gravity.CENTER_VERTICAL);
        RelativeLayout.LayoutParams rcLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        rcLp.addRule(RelativeLayout.CENTER_VERTICAL);
        rcLp.setMarginEnd(dp(10));
        rightContainer.setLayoutParams(rcLp);

        mLayoutPlus = new LinearLayout(this);
        mLayoutPlus.setOrientation(LinearLayout.HORIZONTAL);
        mLayoutPlus.setGravity(Gravity.CENTER_VERTICAL);
        mLayoutPlus.setBackground(roundedRect(CupertinoUi.BRAND, 16, 0, 0));
        mLayoutPlus.setPadding(dp(11), dp(4), dp(11), dp(4));
        LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
        plusLp.setMarginEnd(dp(6));
        mLayoutPlus.setLayoutParams(plusLp);

        ImageView crownIv = new ImageView(this);
        crownIv.setImageResource(R.drawable.ic_vip_crown);
        mLayoutPlus.addView(crownIv, new LinearLayout.LayoutParams(dp(13), dp(13)));

        mPlusTv = new TextView(this);
        mPlusTv.setText(" Plus");
        mPlusTv.setTextSize(12f);
        mPlusTv.setTypeface(Typeface.DEFAULT_BOLD);
        mPlusTv.setTextColor(CupertinoUi.BG_WHITE);
        mLayoutPlus.addView(mPlusTv);
        mLayoutPlus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_vip_plus");
                FirebaseAnalyticsManager.logScreen("screen_vip_purchase");
                OriginalDialogs.showPurchaseDialog(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                    }
                });
            }
        });
        rightContainer.addView(mLayoutPlus);

        mFlashIv = new ImageView(this);
        mFlashIv.setImageResource(R.drawable.flash_off_dark);
        mFlashIv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        mFlashIv.setPadding(dp(6), dp(6), dp(6), dp(6));
        LinearLayout.LayoutParams flashLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        flashLp.setMarginEnd(dp(4));
        mFlashIv.setLayoutParams(flashLp);
        mFlashIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mModel.flashMode = (mModel.flashMode + 1) % 3;
                FirebaseAnalyticsManager.logButtonClick("btn_flash_toggle", "mode", String.valueOf(mModel.flashMode));
                if (mModel.flashMode == 0) {
                    mFlashIv.setImageResource(R.drawable.flash_off_dark);
                    Toast.makeText(MainActivity.this, "Flash: Off", Toast.LENGTH_SHORT).show();
                } else if (mModel.flashMode == 1) {
                    mFlashIv.setImageResource(R.drawable.flash_auto_dark);
                    Toast.makeText(MainActivity.this, "Flash: Auto", Toast.LENGTH_SHORT).show();
                } else {
                    mFlashIv.setImageResource(R.drawable.flash_on_dark);
                    Toast.makeText(MainActivity.this, "Flash: On", Toast.LENGTH_SHORT).show();
                }
                updateCameraPreviewSession();
            }
        });
        rightContainer.addView(mFlashIv);

        ImageView switchCamIv = new ImageView(this);
        switchCamIv.setImageResource(R.drawable.img_camera_switch);
        switchCamIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        switchCamIv.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
        switchCamIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mUseFrontCamera = !mUseFrontCamera;
                FirebaseAnalyticsManager.logButtonClick("btn_switch_camera", "use_front", String.valueOf(mUseFrontCamera));
                closeCameraHardware();
                openCameraHardware();
            }
        });
        rightContainer.addView(switchCamIv);

        topBar.addView(rightContainer);
        root.addView(topBar);

        // Subtle Cupertino hairline below header
        View topDivider = new View(this);
        topDivider.setBackgroundColor(CupertinoUi.BORDER_ROAD);
        root.addView(topDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // =================================================================================
        // 2. FULL-SCREEN CAMERA VIEWFINDER + TOP-LAYER TRANSPARENT CONTROLS (6.jpg)
        // =================================================================================
        mRootLayout = root;
        FrameLayout centerHost = new FrameLayout(this);
        mCenterHost = centerHost;
        centerHost.setBackgroundColor(0xFF000000);
        centerHost.setClipChildren(false);
        centerHost.setClipToPadding(false);
        centerHost.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        centerHost.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                int h = bottom - top;
                int oh = oldBottom - oldTop;
                if (h > 0 && h != oh) {
                    centerHost.post(new Runnable() {
                        @Override
                        public void run() {
                            applyAspectRatioLayout();
                        }
                    });
                }
            }
        });

        mViewfinderContainer = new FrameLayout(this);
        mViewfinderContainer.setBackgroundColor(0xFF000000);
        mViewfinderContainer.setClipChildren(false);
        mViewfinderContainer.setClipToPadding(false);
        FrameLayout.LayoutParams vfLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        vfLp.gravity = Gravity.CENTER;
        mViewfinderContainer.setLayoutParams(vfLp);

        // Live Hardware Camera2 TextureView (opens directly without any default fallback scene image)
        mTextureView = new TextureView(this);
        mTextureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
                configureTextureViewTransform(width, height);
                openCameraHardware();
            }
            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
                configureTextureViewTransform(width, height);
            }
            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
                closeCameraHardware();
                return true;
            }
            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
        });
        mTextureView.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                int w = right - left;
                int h = bottom - top;
                if (w > 0 && h > 0 && (w != (oldRight - oldLeft) || h != (oldBottom - oldTop))) {
                    configureTextureViewTransform(w, h);
                }
            }
        });
        mPinchZoomDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float factor = detector.getScaleFactor();
                if (Float.isNaN(factor) || Float.isInfinite(factor) || factor <= 0f) return false;
                float nextZoom = clampFloat(mModel.zoomLevel * factor, 0.6f, 4.0f);
                if (Math.abs(nextZoom - mModel.zoomLevel) >= 0.01f) {
                    mModel.zoomLevel = nextZoom;
                    updateZoomPillsUI();
                    updateCameraPreviewSession();
                }
                return true;
            }
        });
        mTextureView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (mPinchZoomDetector != null) {
                    mPinchZoomDetector.onTouchEvent(event);
                }
                return true;
            }
        });
        mViewfinderContainer.addView(mTextureView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Right-Edge Vertical Anti-Fake Photo Code (anti_code_view in activity_camera_preview.xml)
        mAntiCodeVerticalTv = new TextView(this);
        mAntiCodeVerticalTv.setTypeface(mFontMono, Typeface.BOLD);
        mAntiCodeVerticalTv.setTextSize(10);
        mAntiCodeVerticalTv.setTextColor(0xCCFFFFFF);
        mAntiCodeVerticalTv.setShadowLayer(3f, 0f, 1f, 0xCC000000);
        mAntiCodeVerticalTv.setRotation(-90f);
        FrameLayout.LayoutParams acLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        acLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        acLp.setMarginEnd(dp(-48));
        mAntiCodeVerticalTv.setLayoutParams(acLp);
        mViewfinderContainer.addView(mAntiCodeVerticalTv);

        // Right-Side Floating Column (6.jpg):
        // Zoom Pills (2 | 1.0x | .6) + Pencil Edit Note (@drawable/ic_quick_note) + Map Pin Edit Location (@drawable/cam_loc_btn)
        LinearLayout zoomCol = new LinearLayout(this);
        mZoomCol = zoomCol;
        zoomCol.setOrientation(LinearLayout.VERTICAL);
        zoomCol.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams zColLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        zColLp.gravity = Gravity.BOTTOM | Gravity.END;
        zColLp.setMargins(0, 0, dp(10), dp(44));
        zoomCol.setLayoutParams(zColLp);

        final float[] zoomVals = new float[]{2.0f, 1.0f, 0.6f};
        final String[] zoomLabels = new String[]{"2", "1.0x", ".6"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView zTv = new TextView(this);
            zTv.setText(zoomLabels[i]);
            zTv.setTextSize(10.5f);
            zTv.setTypeface(Typeface.DEFAULT_BOLD);
            zTv.setTextColor(0xFFFFFFFF);
            zTv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams zLp = new LinearLayout.LayoutParams(dp(34), dp(34));
            zLp.setMargins(0, dp(4), 0, dp(4));
            zTv.setLayoutParams(zLp);
            zTv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    FirebaseAnalyticsManager.logButtonClick("btn_zoom", "level", zoomLabels[idx]);
                    mModel.zoomLevel = zoomVals[idx];
                    updateZoomPillsUI();
                    updateCameraPreviewSession();
                }
            });
            mZoomPills[i] = zTv;
            zoomCol.addView(zTv);
        }
        updateZoomPillsUI();

        // Borderless Quick Note icon button
        ImageView quickNoteBtn = new ImageView(this);
        quickNoteBtn.setImageResource(R.drawable.ic_quick_note);
        quickNoteBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        quickNoteBtn.setBackground(null);
        quickNoteBtn.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams qnLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        qnLp.setMargins(0, dp(8), 0, dp(4));
        quickNoteBtn.setLayoutParams(qnLp);
        quickNoteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_quick_note");
                FirebaseAnalyticsManager.logScreen("screen_quick_note");
                OriginalDialogs.showQuickNoteDialog(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                    }
                });
            }
        });
        zoomCol.addView(quickNoteBtn);

        // Borderless Location Pin icon button
        ImageView locMapBtn = new ImageView(this);
        locMapBtn.setImageResource(R.drawable.cam_loc_btn);
        locMapBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        locMapBtn.setBackground(null);
        locMapBtn.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams lmLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        lmLp.setMargins(0, dp(8), 0, dp(2));
        locMapBtn.setLayoutParams(lmLp);
        locMapBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_location_map");
                FirebaseAnalyticsManager.logScreen("screen_location_map");
                OriginalDialogs.showEditLocationMapDialog(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                    }
                }, new Runnable() {
                    @Override
                    public void run() {
                        initLiveGpsListener();
                    }
                });
            }
        });
        zoomCol.addView(locMapBtn);

        mViewfinderContainer.addView(zoomCol);

        // Optional Grid Lines (3x3) & Leveler Overlay
        mGridLevelerView = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                int w = getWidth();
                int h = getHeight();
                if (mModel.showGridLines) {
                    p.setColor(0x66FFFFFF);
                    p.setStrokeWidth(dp(1));
                    c.drawLine(w / 3f, 0, w / 3f, h, p);
                    c.drawLine(2f * w / 3f, 0, 2f * w / 3f, h, p);
                    c.drawLine(0, h / 3f, w, h / 3f, p);
                    c.drawLine(0, 2f * h / 3f, w, 2f * h / 3f, p);
                }
                if (mModel.showLeveler) {
                    p.setColor(0xFF00E676);
                    p.setStrokeWidth(dp(2));
                    float cy = h * 0.45f;
                    c.drawLine(w * 0.32f, cy, w * 0.68f, cy, p);
                    p.setStyle(Paint.Style.STROKE);
                    c.drawCircle(w * 0.5f, cy, dp(10), p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
        };
        mGridLevelerView.setClickable(false);
        mViewfinderContainer.addView(mGridLevelerView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Center Timer Countdown Overlay (3... 2... 1...)
        mTimerCountdownTv = new TextView(this);
        mTimerCountdownTv.setTextSize(72);
        mTimerCountdownTv.setTypeface(mFontBebas, Typeface.BOLD);
        mTimerCountdownTv.setTextColor(0xFFFFFFFF);
        mTimerCountdownTv.setShadowLayer(8f, 0f, 3f, 0xCC000000);
        mTimerCountdownTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams cdLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cdLp.gravity = Gravity.CENTER;
        mTimerCountdownTv.setLayoutParams(cdLp);
        mViewfinderContainer.addView(mTimerCountdownTv);

        // Bottom-Left Draggable & Clickable Live Watermark Overlay (waterMarkLayoutRl)
        mWatermarkCardContainer = new LinearLayout(this) {
            @Override
            protected LayoutParams generateDefaultLayoutParams() {
                return new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            }

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int unconstrainedHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                super.onMeasure(widthMeasureSpec, unconstrainedHeightSpec);
                int totalH = getPaddingTop() + getPaddingBottom();
                int maxW = getMeasuredWidth();
                int padW = getPaddingLeft() + getPaddingRight();
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c == null || c.getVisibility() == View.GONE) continue;
                    LayoutParams lp = (LayoutParams) c.getLayoutParams();
                    int topM = (lp != null) ? lp.topMargin : 0;
                    int botM = (lp != null) ? lp.bottomMargin : 0;
                    int leftM = (lp != null) ? lp.leftMargin : 0;
                    int rightM = (lp != null) ? lp.rightMargin : 0;
                    totalH += c.getMeasuredHeight() + topM + botM;
                    int cw = padW + c.getMeasuredWidth() + leftM + rightM;
                    if (cw > maxW) maxW = cw;
                }
                if (totalH > getMeasuredHeight() || maxW > getMeasuredWidth()) {
                    setMeasuredDimension(maxW, Math.max(getMeasuredHeight(), totalH));
                }
            }

            @Override
            protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                applyWatermarkScreenPositionImmediate();
            }
        };
        mWatermarkCardContainer.setOrientation(LinearLayout.VERTICAL);
        mWatermarkCardContainer.setClipChildren(false);
        mWatermarkCardContainer.setClipToPadding(false);
        FrameLayout.LayoutParams wmLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wmLp.gravity = Gravity.BOTTOM | Gravity.START;
        wmLp.setMargins(dp(6), dp(6), dp(6), dp(4));
        mWatermarkCardContainer.setLayoutParams(wmLp);
        setupDraggableAndClickableWatermark(mWatermarkCardContainer);
        mViewfinderContainer.addView(mWatermarkCardContainer);

        // Top-Left Google Maps Thumbnail Widget (94dp x 94dp, matching Image 1 e185d6c6...)
        mTopLeftMapWidget = new View(this) {
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                OriginalDialogs.drawGoogleMapThumbnailCanvas(c, MainActivity.this, getWidth(), getHeight(), 6f, mModel);
            }
        };
        FrameLayout.LayoutParams tlmLp = new FrameLayout.LayoutParams(dp(94), dp(94));
        tlmLp.gravity = Gravity.TOP | Gravity.START;
        tlmLp.setMargins(dp(10), dp(10), dp(10), dp(10));
        mTopLeftMapWidget.setLayoutParams(tlmLp);
        mTopLeftMapWidget.setVisibility(View.GONE);
        mTopLeftMapWidget.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                OriginalDialogs.showInteractiveGpsMapDialog(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                    }
                });
            }
        });
        mViewfinderContainer.addView(mTopLeftMapWidget);

        // Bottom-Right Official Developer Watermark Badge ("Photo by / Time Now")
        mPhotoByBadgeContainer = new LinearLayout(this);
        mPhotoByBadgeContainer.setOrientation(LinearLayout.VERTICAL);
        mPhotoByBadgeContainer.setGravity(Gravity.END);
        TextView photoByTv = new TextView(this);
        photoByTv.setText("Photo by");
        photoByTv.setTextSize(11.5f);
        photoByTv.setTextColor(0xEEFFFFFF);
        photoByTv.setGravity(Gravity.END);
        photoByTv.setIncludeFontPadding(false);
        photoByTv.setShadowLayer(3f, 0f, 1f, 0xCC000000);
        mPhotoByBadgeContainer.addView(photoByTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView brandLogoTv = new TextView(this);
        brandLogoTv.setText(CupertinoUi.formatTimeNowBrand(true));
        brandLogoTv.setTextSize(16.5f);
        brandLogoTv.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        brandLogoTv.setGravity(Gravity.END);
        brandLogoTv.setIncludeFontPadding(false);
        brandLogoTv.setShadowLayer(3.5f, 0f, 1.2f, 0xDD000000);
        LinearLayout.LayoutParams blLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blLp.setMargins(0, dp(-1), 0, 0);
        mPhotoByBadgeContainer.addView(brandLogoTv, blLp);

        FrameLayout.LayoutParams pbLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.gravity = Gravity.BOTTOM | Gravity.END;
        pbLp.setMargins(dp(6), dp(6), dp(6), dp(4));
        mPhotoByBadgeContainer.setLayoutParams(pbLp);
        mViewfinderContainer.addView(mPhotoByBadgeContainer);

        // Shutter Flash Overlay
        mShutterFlashView = new View(this);
        mShutterFlashView.setBackgroundColor(0xFFFFFFFF);
        mShutterFlashView.setAlpha(0f);
        mShutterFlashView.setClickable(false);
        mViewfinderContainer.addView(mShutterFlashView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        centerHost.addView(mViewfinderContainer);

        // =================================================================================
        // 3. CUPERTINO LIGHT CAMERA BOTTOM DOCK (White chrome matching PROTOTYPE2)
        // =================================================================================
        mBottomOverlayContainer = new LinearLayout(this);
        mBottomOverlayContainer.setOrientation(LinearLayout.VERTICAL);
        mBottomOverlayContainer.setBackgroundColor(CupertinoUi.BG_WHITE);
        mBottomOverlayContainer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View dockTopHairline = new View(this);
        dockTopHairline.setBackgroundColor(CupertinoUi.BORDER_ROAD);
        mBottomOverlayContainer.addView(dockTopHairline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // 3A. Teamspace strip bar (temporarily hidden for Google Play release)
        LinearLayout teamspaceBar = new LinearLayout(this);
        teamspaceBar.setOrientation(LinearLayout.HORIZONTAL);
        teamspaceBar.setGravity(Gravity.CENTER);
        teamspaceBar.setBackgroundColor(CupertinoUi.BG_SOFT);
        teamspaceBar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32)));
        teamspaceBar.setVisibility(View.GONE);

        mTeamspaceLoginTv = new TextView(this);
        mTeamspaceLoginTv.setText("Log in to Teamspace");
        mTeamspaceLoginTv.setTextSize(12f);
        mTeamspaceLoginTv.setTypeface(Typeface.DEFAULT_BOLD);
        mTeamspaceLoginTv.setTextColor(CupertinoUi.INK_PRIMARY);
        teamspaceBar.addView(mTeamspaceLoginTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mBottomOverlayContainer.addView(teamspaceBar);

        // 3B. Cupertino White Camera Action Host (Preview | Shutter | Templates)
        FrameLayout bottomActionHost = new FrameLayout(this);
        mBottomActionHost = bottomActionHost;
        bottomActionHost.setBackgroundColor(CupertinoUi.BG_WHITE);
        bottomActionHost.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(96)));

        // Normal Action Bar
        mNormalActionBar = new RelativeLayout(this);
        mNormalActionBar.setBackgroundColor(CupertinoUi.BG_WHITE);
        mNormalActionBar.setPadding(dp(24), dp(4), dp(24), dp(4));
        mNormalActionBar.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Center: shootIv (68dp x 68dp Cupertino ring shutter)
        mShootIv = new ImageView(this);
        mShootIv.setId(View.generateViewId());
        mShootIv.setImageResource(R.drawable.ic_shutter_photo_white_ring);
        mShootIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        RelativeLayout.LayoutParams shootLp = new RelativeLayout.LayoutParams(dp(68), dp(68));
        shootLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        mShootIv.setLayoutParams(shootLp);
        mShootIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onShutterButtonClicked();
            }
        });
        mNormalActionBar.addView(mShootIv);

        // Left: clPreview (36dp squircle thumbnail + crisp #1D1D1F "Preview" text)
        LinearLayout clPreview = new LinearLayout(this);
        clPreview.setOrientation(LinearLayout.VERTICAL);
        clPreview.setGravity(Gravity.CENTER_HORIZONTAL);
        clPreview.setMinimumWidth(dp(64));
        clPreview.setPadding(dp(4), dp(2), dp(4), dp(2));
        RelativeLayout.LayoutParams prvLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prvLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        prvLp.addRule(RelativeLayout.CENTER_VERTICAL);
        prvLp.setMarginStart(dp(12));
        clPreview.setLayoutParams(prvLp);

        mPreviewThumbIv = new ImageView(this);
        mPreviewThumbIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mPreviewThumbIv.setBackground(roundedRect(CupertinoUi.BG_PILL, 10, dp(1), CupertinoUi.BORDER_GRID));
        LinearLayout.LayoutParams ptIvLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        ptIvLp.gravity = Gravity.CENTER_HORIZONTAL;
        clPreview.addView(mPreviewThumbIv, ptIvLp);

        mPreviewLabelTv = new TextView(this);
        mPreviewLabelTv.setText("Preview");
        mPreviewLabelTv.setSingleLine(true);
        mPreviewLabelTv.setGravity(Gravity.CENTER);
        mPreviewLabelTv.setTextSize(11.5f);
        mPreviewLabelTv.setTypeface(Typeface.DEFAULT_BOLD);
        mPreviewLabelTv.setTextColor(CupertinoUi.INK_PRIMARY);
        mPreviewLabelTv.setShadowLayer(0f, 0f, 0f, 0);
        mPreviewLabelTv.setPadding(0, dp(4), 0, 0);
        LinearLayout.LayoutParams ptTvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptTvLp.gravity = Gravity.CENTER_HORIZONTAL;
        clPreview.addView(mPreviewLabelTv, ptTvLp);
        clPreview.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_preview_gallery");
                FirebaseAnalyticsManager.logScreen("screen_local_preview");
                OriginalDialogs.showLocalPreviewDialog(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                    }
                });
            }
        });
        mNormalActionBar.addView(clPreview);

        // Right: clTemplate (@drawable/ic_watermark_white_ltr tinted dark #1D1D1F + Apple red dot + "Templates")
        LinearLayout clTemplate = new LinearLayout(this);
        clTemplate.setOrientation(LinearLayout.VERTICAL);
        clTemplate.setGravity(Gravity.CENTER_HORIZONTAL);
        clTemplate.setMinimumWidth(dp(64));
        clTemplate.setPadding(dp(4), dp(2), dp(4), dp(2));
        RelativeLayout.LayoutParams tmplLp = new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tmplLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        tmplLp.addRule(RelativeLayout.CENTER_VERTICAL);
        tmplLp.setMarginEnd(dp(12));
        clTemplate.setLayoutParams(tmplLp);

        FrameLayout wmIconWrap = new FrameLayout(this);
        ImageView wmImg = new ImageView(this);
        wmImg.setImageResource(R.drawable.ic_watermark_white_ltr);
        wmImg.setColorFilter(CupertinoUi.INK_PRIMARY);
        wmImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams wmImgLp = new FrameLayout.LayoutParams(dp(32), dp(32));
        wmImgLp.gravity = Gravity.CENTER;
        wmIconWrap.addView(wmImg, wmImgLp);

        View redDot = new View(this);
        redDot.setBackground(roundedRect(CupertinoUi.RED, 4, 0, 0));
        FrameLayout.LayoutParams rdLp = new FrameLayout.LayoutParams(dp(7), dp(7));
        rdLp.gravity = Gravity.TOP | Gravity.END;
        wmIconWrap.addView(redDot, rdLp);
        LinearLayout.LayoutParams wmWrapLp = new LinearLayout.LayoutParams(dp(38), dp(34));
        wmWrapLp.gravity = Gravity.CENTER_HORIZONTAL;
        clTemplate.addView(wmIconWrap, wmWrapLp);

        mTemplatesLabelTv = new TextView(this);
        mTemplatesLabelTv.setText("Templates");
        mTemplatesLabelTv.setSingleLine(true);
        mTemplatesLabelTv.setGravity(Gravity.CENTER);
        mTemplatesLabelTv.setTextSize(11.5f);
        mTemplatesLabelTv.setTypeface(Typeface.DEFAULT_BOLD);
        mTemplatesLabelTv.setTextColor(CupertinoUi.INK_PRIMARY);
        mTemplatesLabelTv.setShadowLayer(0f, 0f, 0f, 0);
        mTemplatesLabelTv.setPadding(0, dp(4), 0, 0);
        LinearLayout.LayoutParams wmTvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wmTvLp.gravity = Gravity.CENTER_HORIZONTAL;
        clTemplate.addView(mTemplatesLabelTv, wmTvLp);
        clTemplate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_watermark_templates");
                FirebaseAnalyticsManager.logScreen("screen_watermark_templates");
                OriginalDialogs.showTemplatesSheet(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                    }
                });
            }
        });
        mNormalActionBar.addView(clTemplate);
        bottomActionHost.addView(mNormalActionBar);

        // Attendance Action Bar (Cupertino Light dock)
        mAttendActionBar = new LinearLayout(this);
        mAttendActionBar.setOrientation(LinearLayout.VERTICAL);
        mAttendActionBar.setGravity(Gravity.CENTER);
        mAttendActionBar.setBackgroundColor(CupertinoUi.BG_WHITE);
        mAttendActionBar.setPadding(dp(16), dp(2), dp(16), dp(4));
        mAttendActionBar.setVisibility(View.GONE);
        mAttendActionBar.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER);
        mWorkStatusDot = new View(this);
        mWorkStatusDot.setBackground(roundedRect(0xFFA1A1AA, 4, 0, 0));
        LinearLayout.LayoutParams wsDotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        wsDotLp.setMargins(0, 0, dp(5), 0);
        statusRow.addView(mWorkStatusDot, wsDotLp);

        mWorkStatusTv = new TextView(this);
        mWorkStatusTv.setText("Off Work");
        mWorkStatusTv.setTextSize(11.5f);
        mWorkStatusTv.setTypeface(Typeface.DEFAULT_BOLD);
        mWorkStatusTv.setTextColor(CupertinoUi.INK_PRIMARY);
        mWorkStatusTv.setShadowLayer(0f, 0f, 0f, 0);
        statusRow.addView(mWorkStatusTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mAttendActionBar.addView(statusRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout attendBottomRow = new LinearLayout(this);
        attendBottomRow.setOrientation(LinearLayout.HORIZONTAL);
        attendBottomRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        abLp.setMargins(0, dp(4), 0, 0);
        attendBottomRow.setLayoutParams(abLp);

        LinearLayout clTimeSheet = new LinearLayout(this);
        clTimeSheet.setOrientation(LinearLayout.VERTICAL);
        clTimeSheet.setGravity(Gravity.CENTER);
        clTimeSheet.setLayoutParams(new LinearLayout.LayoutParams(dp(68), ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView tsIv = new ImageView(this);
        tsIv.setImageResource(R.drawable.attendance_timesheet_calendar);
        tsIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams tsIvLp = new LinearLayout.LayoutParams(dp(30), dp(30));
        tsIvLp.gravity = Gravity.CENTER_HORIZONTAL;
        clTimeSheet.addView(tsIv, tsIvLp);

        TextView tsTv = new TextView(this);
        tsTv.setText("Timesheet");
        tsTv.setGravity(Gravity.CENTER);
        tsTv.setTextSize(11.5f);
        tsTv.setTypeface(Typeface.DEFAULT_BOLD);
        tsTv.setTextColor(CupertinoUi.INK_PRIMARY);
        tsTv.setShadowLayer(0f, 0f, 0f, 0);
        tsTv.setSingleLine(true);
        LinearLayout.LayoutParams tsTvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tsTvLp.gravity = Gravity.CENTER_HORIZONTAL;
        clTimeSheet.addView(tsTv, tsTvLp);
        clTimeSheet.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_timesheet");
                FirebaseAnalyticsManager.logScreen("screen_timesheet");
                OriginalDialogs.showTeamspaceDialog(MainActivity.this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        rebuildWatermarkOverlay();
                    }
                });
            }
        });
        attendBottomRow.addView(clTimeSheet);

        LinearLayout clAttendClock = new LinearLayout(this);
        clAttendClock.setOrientation(LinearLayout.HORIZONTAL);
        clAttendClock.setGravity(Gravity.CENTER);
        clAttendClock.setBackground(roundedRect(CupertinoUi.BRAND, 25, 0, 0));
        LinearLayout.LayoutParams acBtnLp = new LinearLayout.LayoutParams(0, dp(50), 1f);
        acBtnLp.setMargins(dp(12), 0, dp(12), 0);
        clAttendClock.setLayoutParams(acBtnLp);

        ImageView camIcon = new ImageView(this);
        camIcon.setImageResource(R.drawable.tool_border_takephoto);
        camIcon.setColorFilter(CupertinoUi.BG_WHITE);
        LinearLayout.LayoutParams ciLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        ciLp.setMargins(0, 0, dp(6), 0);
        clAttendClock.addView(camIcon, ciLp);

        mClockTypeTv = new TextView(this);
        mClockTypeTv.setText("Clock In");
        mClockTypeTv.setTextSize(16f);
        mClockTypeTv.setTypeface(Typeface.DEFAULT_BOLD);
        mClockTypeTv.setTextColor(CupertinoUi.BG_WHITE);
        mClockTypeTv.setSingleLine(true);
        clAttendClock.addView(mClockTypeTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        clAttendClock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_attendance_clock", "status", mClockTypeTv != null ? mClockTypeTv.getText().toString() : "");
                onShutterButtonClicked();
                mIsWorkingState = !mIsWorkingState;
                updateAttendanceStatusUI();
            }
        });
        attendBottomRow.addView(clAttendClock);

        mStartBreakTv = new TextView(this);
        mStartBreakTv.setText("Start Break");
        mStartBreakTv.setTextSize(11.5f);
        mStartBreakTv.setTypeface(Typeface.DEFAULT_BOLD);
        mStartBreakTv.setTextColor(CupertinoUi.INK_PRIMARY);
        mStartBreakTv.setGravity(Gravity.CENTER);
        mStartBreakTv.setBackground(roundedRect(CupertinoUi.BG_IOS_GROUP, 10, dp(1), CupertinoUi.BORDER_EMPHASIZED));
        mStartBreakTv.setPadding(dp(4), dp(4), dp(4), dp(4));
        mStartBreakTv.setLayoutParams(new LinearLayout.LayoutParams(dp(74), dp(46)));
        mStartBreakTv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAnalyticsManager.logButtonClick("btn_start_break");
                if ("Start Break".equals(mModel.customTitle)) {
                    mModel.customTitle = "End Break";
                    mStartBreakTv.setText("Clock Out");
                } else if ("End Break".equals(mModel.customTitle)) {
                    mModel.customTitle = "Clock Out";
                    mStartBreakTv.setText("Clock In");
                } else if ("Clock Out".equals(mModel.customTitle)) {
                    mModel.customTitle = "Clock In";
                    mStartBreakTv.setText("Start Break");
                } else {
                    mModel.customTitle = "Start Break";
                    mStartBreakTv.setText("End Break");
                }
                mModel.showTitle = true;
                mClockTypeTv.setText(mModel.customTitle);
                rebuildWatermarkOverlay();
            }
        });
        attendBottomRow.addView(mStartBreakTv);
        mAttendActionBar.addView(attendBottomRow);
        bottomActionHost.addView(mAttendActionBar);

        // Video Recording Action Bar (Cupertino Light dock with dark circular control badges)
        mVideoRecordingActionBar = new RelativeLayout(this);
        mVideoRecordingActionBar.setBackgroundColor(CupertinoUi.BG_WHITE);
        mVideoRecordingActionBar.setPadding(dp(16), dp(4), dp(16), dp(4));
        mVideoRecordingActionBar.setVisibility(View.GONE);
        mVideoRecordingActionBar.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ImageView switchCamDuringVideoIv = new ImageView(this);
        switchCamDuringVideoIv.setImageResource(R.drawable.ico_video_recording_cam_switch);
        switchCamDuringVideoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        switchCamDuringVideoIv.setBackground(roundedRect(CupertinoUi.INK_PRIMARY, 22, 0, 0));
        switchCamDuringVideoIv.setPadding(dp(8), dp(8), dp(8), dp(8));
        RelativeLayout.LayoutParams scvLp = new RelativeLayout.LayoutParams(dp(44), dp(44));
        scvLp.addRule(RelativeLayout.ALIGN_PARENT_START);
        scvLp.addRule(RelativeLayout.CENTER_VERTICAL);
        scvLp.setMarginStart(dp(44));
        switchCamDuringVideoIv.setLayoutParams(scvLp);
        switchCamDuringVideoIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mUseFrontCamera = !mUseFrontCamera;
                closeCameraHardware();
                openCameraHardware();
            }
        });
        mVideoRecordingActionBar.addView(switchCamDuringVideoIv);

        ImageView stopIv = new ImageView(this);
        stopIv.setImageResource(R.drawable.cam_shooting);
        stopIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        RelativeLayout.LayoutParams swLp = new RelativeLayout.LayoutParams(dp(68), dp(68));
        swLp.addRule(RelativeLayout.CENTER_IN_PARENT);
        stopIv.setLayoutParams(swLp);
        stopIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopVideoRecording();
            }
        });
        mVideoRecordingActionBar.addView(stopIv);

        ImageView snapDuringVideoIv = new ImageView(this);
        snapDuringVideoIv.setImageResource(R.drawable.ic_video_snap_white);
        snapDuringVideoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        snapDuringVideoIv.setBackground(roundedRect(CupertinoUi.INK_PRIMARY, 22, 0, 0));
        snapDuringVideoIv.setPadding(dp(8), dp(8), dp(8), dp(8));
        RelativeLayout.LayoutParams sdvLp = new RelativeLayout.LayoutParams(dp(44), dp(44));
        sdvLp.addRule(RelativeLayout.ALIGN_PARENT_END);
        sdvLp.addRule(RelativeLayout.CENTER_VERTICAL);
        sdvLp.setMarginEnd(dp(44));
        snapDuringVideoIv.setLayoutParams(sdvLp);
        snapDuringVideoIv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                captureWatermarkedPhoto();
            }
        });
        mVideoRecordingActionBar.addView(snapDuringVideoIv);
        bottomActionHost.addView(mVideoRecordingActionBar);

        mBottomOverlayContainer.addView(bottomActionHost);

        // 3C. Bottom Mode Tabs (Reports | Video | Photo | Clock | Checklist on clean white surface)
        LinearLayout modeSection = new LinearLayout(this);
        modeSection.setOrientation(LinearLayout.VERTICAL);
        modeSection.setGravity(Gravity.CENTER);
        modeSection.setBackgroundColor(CupertinoUi.BG_WHITE);
        modeSection.setMinimumHeight(dp(42));
        modeSection.setPadding(0, 0, 0, dp(6));
        modeSection.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View modeDivider = new View(this);
        modeDivider.setBackgroundColor(CupertinoUi.BG_COOL);
        modeSection.addView(modeDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout modeRow = new LinearLayout(this);
        mModeRow = modeRow;
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setGravity(Gravity.CENTER);
        modeRow.setPadding(0, dp(4), 0, 0);
        modeRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        String[] modes = new String[]{"Reports", "Video", "Photo", "Clock", "Checklist"};
        for (int i = 0; i < 5; i++) {
            final int tabIdx = i;
            LinearLayout tabCol = new LinearLayout(this);
            tabCol.setOrientation(LinearLayout.VERTICAL);
            tabCol.setGravity(Gravity.CENTER_HORIZONTAL);
            tabCol.setPadding(dp(2), dp(2), dp(2), dp(2));

            TextView tv = new TextView(this);
            tv.setText(modes[i]);
            tv.setSingleLine(true);
            tv.setIncludeFontPadding(false);
            tv.setGravity(Gravity.CENTER);
            tv.setTextSize(12.5f);
            tv.setShadowLayer(0f, 0f, 0f, 0);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tvLp.gravity = Gravity.CENTER_HORIZONTAL;
            tabCol.addView(tv, tvLp);

            View dot = new View(this);
            dot.setBackground(roundedRect(CupertinoUi.GOLD, 2f, 0, 0));
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(20), dp(3));
            dotLp.gravity = Gravity.CENTER_HORIZONTAL;
            dotLp.setMargins(0, dp(4), 0, 0);
            dot.setLayoutParams(dotLp);
            tabCol.addView(dot);

            mModeTabs[i] = tv;
            mModeDots[i] = dot;

            tabCol.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    FirebaseAnalyticsManager.logButtonClick("btn_tab_mode", "mode", modes[tabIdx]);
                    FirebaseAnalyticsManager.logScreen("screen_mode_" + modes[tabIdx].toLowerCase());
                    if (tabIdx == 0) {
                        OriginalDialogs.showBatchExportHubDialog(MainActivity.this, mModel);
                        return;
                    }
                    if (tabIdx == 4) {
                        OriginalDialogs.showProjectChecklistDialog(MainActivity.this, mModel);
                        return;
                    }
                    if (mIsRecordingVideo) {
                        stopVideoRecording();
                    }
                    int newCamMode = tabIdx - 1; // 1->0 (Video), 2->1 (Photo), 3->2 (Clock/Attendance)
                    mBackNavController.recordModeTransition(mModel.cameraMode, newCamMode);
                    mModel.cameraMode = newCamMode;
                    if (newCamMode == 2) {
                        mModel.selectTemplate(mModel.templates.get(1)); // Clock in (index 1 in 42 templates)
                        if (!mModel.hasShownTimeTrackIntro) {
                            mModel.hasShownTimeTrackIntro = true;
                            mModel.saveState(MainActivity.this);
                            OriginalDialogs.showTimeTrackFeatureSheet(MainActivity.this, mModel, null);
                        }
                    } else if (newCamMode == 1 && "21".equals(mModel.activeTemplate.id)) {
                        mModel.selectTemplate(mModel.templates.get(0));
                    }
                    rebuildWatermarkOverlay();
                    updateModeTabsUI();
                }
            });
            modeRow.addView(tabCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        modeSection.addView(modeRow);

        // Recording duration pill when video recording is active (Cupertino white pill)
        LinearLayout recTopPill = new LinearLayout(this);
        mRecordTopPill = recTopPill;
        recTopPill.setOrientation(LinearLayout.HORIZONTAL);
        recTopPill.setGravity(Gravity.CENTER);
        recTopPill.setBackground(roundedRect(CupertinoUi.BG_WHITE, 16, dp(1), CupertinoUi.BORDER_ROAD));
        recTopPill.setPadding(dp(14), dp(4), dp(14), dp(4));
        recTopPill.setVisibility(View.GONE);
        LinearLayout.LayoutParams rtpLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
        rtpLp.gravity = Gravity.CENTER;
        rtpLp.setMargins(0, dp(4), 0, 0);
        recTopPill.setLayoutParams(rtpLp);

        View recRedDot = new View(this);
        recRedDot.setBackground(roundedRect(CupertinoUi.DANGER, 4, 0, 0));
        LinearLayout.LayoutParams rrdLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        rrdLp.gravity = Gravity.CENTER_VERTICAL;
        rrdLp.setMargins(0, 0, dp(6), 0);
        recTopPill.addView(recRedDot, rrdLp);

        mRecordDurationTv = new TextView(this);
        mRecordDurationTv.setText("00:01");
        mRecordDurationTv.setTextSize(13.5f);
        mRecordDurationTv.setTypeface(Typeface.DEFAULT_BOLD);
        mRecordDurationTv.setTextColor(CupertinoUi.INK_PRIMARY);
        mRecordDurationTv.setGravity(Gravity.CENTER);
        mRecordDurationTv.setIncludeFontPadding(false);
        recTopPill.addView(mRecordDurationTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        modeSection.addView(recTopPill);

        mBottomOverlayContainer.addView(modeSection);
        root.addView(centerHost);
        root.addView(mBottomOverlayContainer);

        // Adaptive banner anchored cleanly BELOW bottom menu bar with AdMob-safe blue separator
        View adMobBanner = AdsManager.createBannerAdView(this);
        root.addView(adMobBanner);

        root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                int w = right - left;
                int h = bottom - top;
                if (w > 0 && h > 0 && (w != (oldRight - oldLeft) || h != (oldBottom - oldTop))) {
                    root.post(new Runnable() {
                        @Override
                        public void run() {
                            applyAspectRatioLayout();
                        }
                    });
                }
            }
        });
        root.post(new Runnable() {
            @Override
            public void run() {
                applyAspectRatioLayout();
            }
        });

        updateModeTabsUI();
        rebuildWatermarkOverlay();
        return root;
    }

    private void updateAttendanceStatusUI() {
        if (mWorkStatusDot == null || mWorkStatusTv == null || mClockTypeTv == null) return;
        if (mIsWorkingState) {
            mWorkStatusDot.setBackground(roundedRect(0xFF10B981, 4, 0, 0));
            mWorkStatusTv.setText(I18n.tr(mModel, "working"));
            mModel.customTitle = "Clock Out";
            mClockTypeTv.setText(I18n.tr(mModel, "clock_out"));
        } else {
            mWorkStatusDot.setBackground(roundedRect(0xFFB5B5B8, 4, 0, 0));
            mWorkStatusTv.setText(I18n.tr(mModel, "off_work"));
            mModel.customTitle = "Clock In";
            mClockTypeTv.setText(I18n.tr(mModel, "clock_in"));
        }
        rebuildWatermarkOverlay();
    }

    // =========================================================================================
    // 1:1 AUTHENTIC WATERMARK OVERLAY BUILDER MATCHING DECOMPILED XML LAYOUTS
    // (100% Uncut Content, Multi-Line Wrapping, & Smart Viewfinder Auto-Fit)
    // =========================================================================================
    private boolean mWatermarkLiftedForSheet = false;
    private float mStampDragOffsetX = 0f;
    private float mStampDragOffsetY = 0f;
    private int mLastStampPositionIndex = -1;
    private String mLastTemplateIdForDrag = "";

    public void setWatermarkPreviewLift(boolean lift) {
        mWatermarkLiftedForSheet = lift;
        applySafeStampScaleAndPivot();
    }

    private void rebuildWatermarkOverlay() {
        if (mWatermarkCardContainer == null) return;
        String currentTmplId = (mModel.activeTemplate != null) ? mModel.activeTemplate.id : "34";
        if (mLastStampPositionIndex != -1 && mLastStampPositionIndex != mModel.stampPositionIndex) {
            mStampDragOffsetX = 0f;
            mStampDragOffsetY = 0f;
        }
        mLastStampPositionIndex = mModel.stampPositionIndex;
        mLastTemplateIdForDrag = currentTmplId;

        mWatermarkCardContainer.removeAllViews();
        mWatermarkCardContainer.setRotation(0f);
        mWatermarkCardContainer.setBackground(null);
        mLiveBigClockTv = null;
        mLiveDateTv = null;
        mLiveWeatherTv = null;
        mActiveStampMapWidget = null;
        mActiveStampQrWidget = null;
        mDatePattern = "dd MMM yyyy";

        // Apply user-selected Stamp Position (0=Bottom-Left flush above dock, 1=Bottom-Right, 2=Top-Left, 3=Top-Right)
        int bottomSafeMargin = dp(4);
        FrameLayout.LayoutParams wmLp = (FrameLayout.LayoutParams) mWatermarkCardContainer.getLayoutParams();
        if (wmLp != null) {
            if (mModel.stampPositionIndex == 1) {
                wmLp.gravity = Gravity.BOTTOM | Gravity.END;
                wmLp.setMargins(dp(6), dp(6), dp(6), bottomSafeMargin);
            } else if (mModel.stampPositionIndex == 2) {
                wmLp.gravity = Gravity.TOP | Gravity.START;
                wmLp.setMargins(dp(6), dp(8), dp(6), dp(6));
            } else if (mModel.stampPositionIndex == 3) {
                wmLp.gravity = Gravity.TOP | Gravity.END;
                wmLp.setMargins(dp(6), dp(8), dp(6), dp(6));
            } else {
                wmLp.gravity = Gravity.BOTTOM | Gravity.START;
                wmLp.setMargins(dp(6), dp(6), dp(6), bottomSafeMargin);
            }
            mWatermarkCardContainer.setLayoutParams(wmLp);
        }

        if (mZoomCol != null) {
            FrameLayout.LayoutParams zLp = (FrameLayout.LayoutParams) mZoomCol.getLayoutParams();
            if (zLp != null) {
                zLp.setMargins(0, 0, dp(10), dp(44));
                mZoomCol.setLayoutParams(zLp);
            }
        }

        mAntiCodeVerticalTv.setVisibility(mModel.showPhotoCode ? View.VISIBLE : View.GONE);
        mAntiCodeVerticalTv.setText("Photo Code: " + mModel.currentPhotoCode);
        if (mPhotoByBadgeContainer != null) {
            mPhotoByBadgeContainer.setVisibility(mModel.showTimeNowLogo ? View.VISIBLE : View.GONE);
            mPhotoByBadgeContainer.setTranslationX(0f);
            mPhotoByBadgeContainer.setTranslationY(0f);
            mPhotoByBadgeContainer.setRotation(0f);
            FrameLayout.LayoutParams pbLp = (FrameLayout.LayoutParams) mPhotoByBadgeContainer.getLayoutParams();
            if (pbLp != null) {
                pbLp.gravity = (mModel.stampPositionIndex == 1)
                        ? (Gravity.BOTTOM | Gravity.START)
                        : (Gravity.BOTTOM | Gravity.END);
                pbLp.setMargins(dp(6), dp(6), dp(6), bottomSafeMargin);
                mPhotoByBadgeContainer.setLayoutParams(pbLp);
            }
        }
        if (mPlusTv != null && mLayoutPlus != null) {
            mPlusTv.setText(" " + I18n.tr(mModel, "Plus"));
            mLayoutPlus.setBackground(roundedRect(CupertinoUi.BRAND, 16, 0, 0));
        }

        WatermarkModel.TemplateInfo tmpl = mModel.activeTemplate;
        String id = (tmpl != null) ? tmpl.id : "34";
        String baseId = (tmpl != null && tmpl.baseId != null && !tmpl.baseId.isEmpty()) ? tmpl.baseId : id;

        // Top-left 94dp x 94dp Google Maps square (matching Image 1 e185d6c6... on Clock In & vertical templates)
        boolean hasDedicatedInlineMap = "map01".equals(id) || "110".equals(id) || id.startsWith("gps_");
        if (mTopLeftMapWidget != null) {
            if (mModel.showMap && !hasDedicatedInlineMap) {
                mTopLeftMapWidget.setVisibility(View.VISIBLE);
                FrameLayout.LayoutParams tlmLp = (FrameLayout.LayoutParams) mTopLeftMapWidget.getLayoutParams();
                if (tlmLp != null) {
                    tlmLp.gravity = (mModel.stampPositionIndex == 2)
                            ? (Gravity.TOP | Gravity.END)
                            : (Gravity.TOP | Gravity.START);
                    tlmLp.setMargins(dp(10), dp(10), dp(10), dp(10));
                    mTopLeftMapWidget.setLayoutParams(tlmLp);
                }
                OriginalDialogs.ensureLiveMapTileLoaded(this, mModel, new Runnable() {
                    @Override
                    public void run() {
                        if (mTopLeftMapWidget != null) mTopLeftMapWidget.invalidate();
                        if (mWatermarkCardContainer != null) mWatermarkCardContainer.invalidate();
                    }
                });
                mTopLeftMapWidget.invalidate();
            } else {
                mTopLeftMapWidget.setVisibility(View.GONE);
            }
        }

        if (id.startsWith("gps_")) {
            // ---------------------------------------------------------------------------------
            // 9 GPS PHOTO TEMPLATES INTEGRATED INTO TIME NOW'S COMMON TRANSPARENT TEMPLATE
            // Transparent background, same Bebas/Sans font, white shadow text & gold/green accent
            // as Time Now (Time&Location / GPS Map Stamp), zero text bunching!
            // ---------------------------------------------------------------------------------
            mDatePattern = "dd MMM yyyy";
            boolean hasCompassWidget = "gps_compass".equals(id) && mModel.showCompass;
            boolean hasQrWidget = mModel.showQrCode;
            boolean hasMapWidget = mModel.showMap;
            boolean hasSideWidget = hasCompassWidget || hasQrWidget || hasMapWidget;
            int maxAddrW = hasSideWidget ? 186 : 248;
            int mainTxtCol = mModel.getStampTextColor(0xFFFFFFFF);
            int mainShadowCol = mModel.getStampShadowColor(mainTxtCol);

            LinearLayout outerRow = createHorizontalStampLayout();
            outerRow.setGravity(Gravity.BOTTOM);
            outerRow.setBackgroundColor(0x00000000);
            outerRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout leftBlock = createVerticalStampLayout();
            leftBlock.setBackgroundColor(0x00000000);
            leftBlock.setMinimumWidth(dp(maxAddrW));
            leftBlock.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            appendOptionalBrandLogoHeader(leftBlock);

            if ("gps_reporting".equals(id) || "gps_delivery_proof".equals(id)
                    || "gps_site_inspection".equals(id) || "gps_field_report".equals(id)
                    || (mModel.showTitle && mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())) {
                String defaultPill = "gps_delivery_proof".equals(id) ? "✓ Delivery Proof"
                        : ("gps_site_inspection".equals(id) ? "Site Inspection"
                        : ("gps_field_report".equals(id) ? "Field Report"
                        : ("gps_reporting".equals(id) ? "✓ Check in" : "")));
                String pillTitle = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty()
                        && !mModel.customTitle.contains("🇻🇳")) ? mModel.customTitle.trim() : defaultPill;
                if (mModel.showTitle && !pillTitle.isEmpty()) {
                    TextView badge = new TextView(this);
                    badge.setTypeface(Typeface.DEFAULT_BOLD);
                    badge.setTextColor(mModel.getBadgeTextColor(mModel.customAccentColor));
                    badge.setBackground(roundedRect(mModel.customAccentColor, 4, 0, 0));
                    badge.setPadding(dp(8), dp(2), dp(8), dp(2));
                    configureAutoFitText(badge, pillTitle, 12.5f, 9f, maxAddrW);
                    LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    bLp.setMargins(0, 0, 0, dp(4));
                    leftBlock.addView(badge, bLp);
                }
            }

            if (mModel.showTime) {
                LinearLayout middleRow = createHorizontalStampLayout();
                middleRow.setGravity(Gravity.CENTER_VERTICAL);
                middleRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                mLiveBigClockTv = new TextView(this);
                mLiveBigClockTv.setTextSize(hasSideWidget ? 26 : 34);
                mLiveBigClockTv.setSingleLine(true);
                mLiveBigClockTv.setTypeface(mFontBebas, Typeface.BOLD);
                mLiveBigClockTv.setTextColor(mainTxtCol);
                mLiveBigClockTv.setShadowLayer(4f, 0f, 1.5f, mainShadowCol);
                mLiveBigClockTv.setIncludeFontPadding(false);
                middleRow.addView(mLiveBigClockTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                View blockBar = new View(this);
                blockBar.setBackground(roundedRect(mModel.customAccentColor, 1.5f, 0, 0));
                LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(3), dp(30));
                barLp.setMargins(dp(6), 0, dp(6), 0);
                middleRow.addView(blockBar, barLp);

                LinearLayout dateCol = createVerticalStampLayout();
                dateCol.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                int maxDateColW = hasSideWidget ? 96 : 140;
                mLiveDateTv = new TextView(this);
                mLiveDateTv.setTextSize(hasSideWidget ? 11.5f : 13f);
                mLiveDateTv.setSingleLine(false);
                mLiveDateTv.setMaxWidth(dp(maxDateColW));
                mLiveDateTv.setTypeface(Typeface.DEFAULT_BOLD);
                mLiveDateTv.setTextColor(mainTxtCol);
                mLiveDateTv.setShadowLayer(3f, 0f, 1f, mainShadowCol);
                dateCol.addView(mLiveDateTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                mLiveWeatherTv = new TextView(this);
                mLiveWeatherTv.setTextSize(hasSideWidget ? 10.5f : 12f);
                mLiveWeatherTv.setSingleLine(false);
                mLiveWeatherTv.setMaxWidth(dp(maxDateColW));
                mLiveWeatherTv.setTextColor(mainTxtCol);
                mLiveWeatherTv.setShadowLayer(3f, 0f, 1f, mainShadowCol);
                dateCol.addView(mLiveWeatherTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                middleRow.addView(dateCol, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                leftBlock.addView(middleRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            // Place Title with Flag (e.g. "Cầu Giấy, Hà Nội 🇻🇳") in Time Now bold white shadow text
            TextView placeTv = createShadowText(mModel.getGpsPhotoPlaceTitle(), 13.5f, true, maxAddrW);
            placeTv.setPadding(0, dp(3), 0, 0);
            leftBlock.addView(placeTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            if (mModel.showAddress) {
                TextView addrTv = createShadowText(mModel.addressLine, hasSideWidget ? 12.5f : 13f, false, maxAddrW);
                addrTv.setPadding(0, dp(2), 0, 0);
                leftBlock.addView(addrTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            appendOptionalGeoAndNoteLines(leftBlock, maxAddrW);
            appendTimeNowVerifiedFooter(leftBlock);
            outerRow.addView(leftBlock, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            if (hasSideWidget) {
                LinearLayout sideCol = createVerticalStampLayout();
                sideCol.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
                LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                scLp.setMargins(dp(8), 0, 0, 0);
                sideCol.setLayoutParams(scLp);

                if (hasCompassWidget) {
                    View dialView = OriginalDialogs.createGeoStampCompassDialView(this, 56, mModel.compassLine);
                    LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(56), dp(56));
                    if (hasMapWidget || hasQrWidget) dLp.setMargins(0, 0, 0, dp(4));
                    sideCol.addView(dialView, dLp);
                }
                if (hasMapWidget) {
                    View mapCard = createMiniGpsMapCard(68);
                    LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(68), dp(68));
                    if (hasQrWidget) mLp.setMargins(0, 0, 0, dp(4));
                    mapCard.setLayoutParams(mLp);
                    sideCol.addView(mapCard);
                }
                if (hasQrWidget) {
                    View qrCol = createQrWidgetColumn(54);
                    LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    qrCol.setLayoutParams(qLp);
                    sideCol.addView(qrCol);
                }
                outerRow.addView(sideCol);
            }

            updateClockTexts();
            mWatermarkCardContainer.addView(outerRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        } else if ("150".equals(id)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 150: OUTDOOR (4.jpg: orange [359° SW] + grey [23 ft] + dark [📍 Lat, Lon])
            // ---------------------------------------------------------------------------------
            mDatePattern = "dd MMM yyyy";
            LinearLayout wrap = createVerticalStampLayout();
            appendOptionalBrandLogoHeader(wrap);

            if (mModel.showTitle && mModel.customTitle != null && !mModel.customTitle.trim().isEmpty()) {
                TextView badge = new TextView(this);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setTextColor(mModel.getBadgeTextColor(mModel.customAccentColor));
                badge.setBackground(roundedRect(mModel.customAccentColor, 4, 0, 0));
                badge.setPadding(dp(8), dp(2), dp(8), dp(2));
                configureAutoFitText(badge, mModel.customTitle.trim(), 12.5f, 9f, 260);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bLp.setMargins(0, 0, 0, dp(4));
                wrap.addView(badge, bLp);
            }

            if (mModel.showCompass || mModel.showAltitude || mModel.showLatLong) {
                LinearLayout pillsRow = createHorizontalStampLayout();
                pillsRow.setGravity(Gravity.CENTER_VERTICAL);
                pillsRow.setPadding(0, 0, 0, dp(4));

                if (mModel.showCompass) {
                    TextView compPill = new TextView(this);
                    compPill.setText("🧭 " + (mModel.compassLine != null && !mModel.compassLine.isEmpty() ? mModel.compassLine : "359° SW"));
                    compPill.setTextSize(10.5f);
                    compPill.setSingleLine(true);
                    compPill.setTypeface(Typeface.DEFAULT_BOLD);
                    compPill.setTextColor(0xFFFFFFFF);
                    compPill.setBackground(roundedRect(0xFFFA7B17, 4, 0, 0));
                    compPill.setPadding(dp(6), dp(2), dp(6), dp(2));
                    pillsRow.addView(compPill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }

                if (mModel.showAltitude) {
                    TextView altPill = new TextView(this);
                    altPill.setText("⛰ " + (mModel.altitudeLine != null && !mModel.altitudeLine.isEmpty() ? mModel.altitudeLine : "23 ft"));
                    altPill.setTextSize(10.5f);
                    altPill.setSingleLine(true);
                    altPill.setTypeface(Typeface.DEFAULT_BOLD);
                    altPill.setTextColor(0xFFFFFFFF);
                    altPill.setBackground(roundedRect(0xCC7A7A7A, 4, 0, 0));
                    altPill.setPadding(dp(6), dp(2), dp(6), dp(2));
                    LinearLayout.LayoutParams altLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (pillsRow.getChildCount() > 0) altLp.setMargins(dp(4), 0, 0, 0);
                    pillsRow.addView(altPill, altLp);
                }

                if (mModel.showLatLong) {
                    TextView gpsPill = new TextView(this);
                    gpsPill.setText("📍 " + mModel.getFormattedCoordinates());
                    gpsPill.setTextSize(10f);
                    gpsPill.setSingleLine(false);
                    gpsPill.setMaxWidth(dp(145));
                    gpsPill.setTypeface(Typeface.DEFAULT_BOLD);
                    gpsPill.setTextColor(0xFFFFFFFF);
                    gpsPill.setBackground(roundedRect(0xCC3A3A3A, 4, 0, 0));
                    gpsPill.setPadding(dp(6), dp(2), dp(6), dp(2));
                    LinearLayout.LayoutParams gpsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (pillsRow.getChildCount() > 0) gpsLp.setMargins(dp(4), 0, 0, 0);
                    pillsRow.addView(gpsPill, gpsLp);
                }

                wrap.addView(pillsRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            if (mModel.showTime) {
                LinearLayout middleRow = createHorizontalStampLayout();
                middleRow.setGravity(Gravity.CENTER_VERTICAL);

                int mainTxtCol = mModel.getStampTextColor(0xFFFFFFFF);
                mLiveBigClockTv = new TextView(this);
                mLiveBigClockTv.setTextSize(32);
                mLiveBigClockTv.setSingleLine(true);
                mLiveBigClockTv.setTypeface(mFontBebas, Typeface.BOLD);
                mLiveBigClockTv.setTextColor(mainTxtCol);
                mLiveBigClockTv.setShadowLayer(4f, 0f, 1.5f, mModel.getStampShadowColor(mainTxtCol));
                mLiveBigClockTv.setIncludeFontPadding(false);
                middleRow.addView(mLiveBigClockTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                View blockBar = new View(this);
                blockBar.setBackground(roundedRect(mModel.customAccentColor, 1.5f, 0, 0));
                LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(3), dp(28));
                barLp.setMargins(dp(6), 0, dp(6), 0);
                middleRow.addView(blockBar, barLp);

                LinearLayout dateCol = createVerticalStampLayout();
                mLiveDateTv = createShadowText("", 12.5f, true, 168);
                mLiveWeatherTv = createShadowText("", 11.5f, false, 168);
                dateCol.addView(mLiveDateTv);
                dateCol.addView(mLiveWeatherTv);
                middleRow.addView(dateCol, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                wrap.addView(middleRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            if (mModel.showAddress) {
                TextView addrTv = createShadowText(mModel.addressLine, 12.5f, false, 260);
                addrTv.setPadding(0, dp(3), 0, 0);
                wrap.addView(addrTv);
            }
            appendOptionalWorkAndNoteLinesOnly(wrap, 260);
            appendOptionalMiniMapRow(wrap);
            appendTimeNowVerifiedFooter(wrap);
            updateClockTexts();
            mWatermarkCardContainer.addView(wrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        } else if ("21".equals(id) || "21".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 21: CLOCK IN (1:1 watermark_cover_id21.xml)
            // ---------------------------------------------------------------------------------
            mDatePattern = "dd/MM/yyyy";
            LinearLayout wrap = createVerticalStampLayout();
            appendOptionalBrandLogoHeader(wrap);

            LinearLayout topPill = createHorizontalStampLayout();
            topPill.setGravity(Gravity.CENTER_VERTICAL);
            topPill.setBackground(roundedRect(0xFFFFFFFF, 4, 0, 0));
            topPill.setPadding(dp(3), dp(3), dp(8), dp(3));

            if (mModel.showTitle) {
                TextView badgeTv = new TextView(this);
                String titleText = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : "Clock In";
                badgeTv.setTypeface(Typeface.DEFAULT_BOLD);
                badgeTv.setTextColor(mModel.getBadgeTextColor(mModel.customAccentColor));
                badgeTv.setGravity(Gravity.CENTER);
                badgeTv.setMinimumHeight(dp(24));
                badgeTv.setBackground(roundedRect(mModel.customAccentColor, 2.5f, 0, 0));
                badgeTv.setPadding(dp(7), dp(2), dp(7), dp(2));
                configureAutoFitText(badgeTv, titleText, 14f, 8.5f, 135);
                topPill.addView(badgeTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            if (mModel.showTime) {
                mLiveBigClockTv = new TextView(this);
                mLiveBigClockTv.setTextSize(23);
                mLiveBigClockTv.setSingleLine(true);
                mLiveBigClockTv.setTypeface(mFontBebas, Typeface.BOLD);
                mLiveBigClockTv.setTextColor(mModel.customTextColor != 0 ? mModel.customTextColor : 0xFF0A2246);
                mLiveBigClockTv.setIncludeFontPadding(false);
                mLiveBigClockTv.setPadding(dp(7), 0, dp(2), 0);
                topPill.addView(mLiveBigClockTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (topPill.getChildCount() > 0) {
                wrap.addView(topPill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            LinearLayout rightCol = createVerticalBarContainer(mModel.customAccentColor, 3, 9);
            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            midLp.setMargins(0, dp(7), 0, 0);
            rightCol.setLayoutParams(midLp);

            if (mModel.showTime) {
                mLiveDateTv = createShadowText("", 13.5f, true, 265);
                rightCol.addView(mLiveDateTv);
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                TextView wTv = createShadowText(mModel.weatherLine.trim(), 13f, false, 265);
                wTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(wTv);
            }
            if (mModel.showAddress) {
                TextView addrTv = createShadowText(mModel.addressLine, 13.5f, false, 265);
                addrTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(addrTv);
            }
            appendOptionalGeoAndNoteLines(rightCol, 265);
            wrap.addView(rightCol);

            appendOptionalMiniMapRow(wrap);
            appendTimeNowVerifiedFooter(wrap);
            updateClockTexts();
            mWatermarkCardContainer.addView(wrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        } else if ("80".equals(id) || "dasher01".equals(id) || "80".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 80 (COMPLETED) & DASHER01 (DELIVERY SERVICE) (watermark_cover_id80.xml)
            // ---------------------------------------------------------------------------------
            boolean isDasher = "dasher01".equals(id) || id.startsWith("brand_");
            mDatePattern = "MM/dd/yyyy";
            int pillBg = isDasher ? 0xFFFF1717 : 0xFF391A13;
            int barColor = isDasher ? 0xFFFF1717 : mModel.customAccentColor;

            LinearLayout wrap = createVerticalStampLayout();
            appendOptionalBrandLogoHeader(wrap);

            if (mModel.showTime) {
                LinearLayout topPill = createHorizontalStampLayout();
                topPill.setGravity(Gravity.CENTER_VERTICAL);
                topPill.setBackground(roundedRect(pillBg, 6, 0, 0));
                topPill.setPadding(dp(10), dp(4), dp(10), dp(4));

                mLiveBigClockTv = new TextView(this);
                mLiveBigClockTv.setTextSize(25);
                mLiveBigClockTv.setSingleLine(true);
                mLiveBigClockTv.setTypeface(mFontBebas, Typeface.BOLD);
                mLiveBigClockTv.setTextColor(mModel.getStampTextColor(0xFFFFFFFF));
                mLiveBigClockTv.setIncludeFontPadding(false);
                topPill.addView(mLiveBigClockTv);

                TextView chkBadge = new TextView(this);
                chkBadge.setText("✓");
                chkBadge.setTextSize(13);
                chkBadge.setTypeface(Typeface.DEFAULT_BOLD);
                chkBadge.setGravity(Gravity.CENTER);
                chkBadge.setTextColor(isDasher ? 0xFFFF1717 : mModel.getBadgeTextColor(mModel.customAccentColor));
                chkBadge.setBackground(roundedRect(isDasher ? 0xFFFFFFFF : mModel.customAccentColor, isDasher ? 4 : 11, 0, 0));
                LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(dp(22), dp(22));
                cbLp.setMargins(dp(8), 0, 0, 0);
                topPill.addView(chkBadge, cbLp);
                wrap.addView(topPill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            LinearLayout rightCol = createVerticalBarContainer(barColor, 3, 10);
            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            midLp.setMargins(0, dp(6), 0, 0);
            rightCol.setLayoutParams(midLp);

            if (isDasher) {
                TextView starsTv = createShadowText("★ ★ ★ ★ ★", 13, true, 265);
                starsTv.setTextColor(0xFFFFD700);
                rightCol.addView(starsTv);
            }

            if (mModel.showTitle) {
                String titleText = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : (isDasher ? "TIPS & REVIEWS KEEP ME DRIVING" : "Completed");
                TextView titleTv = createShadowText(titleText, 15, true, 265);
                configureAutoFitText(titleTv, titleText, isDasher ? 13.5f : 15.5f, 10f, 265);
                rightCol.addView(titleTv);
            }

            // Authentic Delivery Business Card in dasher01 (matching cover_wm80_dasher01.webp & watermark_cover_id80.xml)
            if (isDasher) {
                LinearLayout bizCard = createHorizontalStampLayout();
                bizCard.setGravity(Gravity.CENTER_VERTICAL);
                bizCard.setBackground(roundedRect(0xFFFFFFFF, 3, 0, 0));
                LinearLayout.LayoutParams bzLp = new LinearLayout.LayoutParams(dp(235), ViewGroup.LayoutParams.WRAP_CONTENT);
                bzLp.setMargins(0, dp(4), 0, dp(2));
                bizCard.setLayoutParams(bzLp);

                LinearLayout leftBiz = createVerticalStampLayout();
                leftBiz.setPadding(dp(8), dp(4), dp(6), dp(4));
                String courierName = (mModel.inspectorName != null && !mModel.inspectorName.trim().isEmpty())
                        ? mModel.inspectorName.trim() : "Courier";
                TextView delivByTv = new TextView(this);
                delivByTv.setText("Delivered By: " + courierName);
                delivByTv.setTextSize(10.5f);
                delivByTv.setSingleLine(false);
                delivByTv.setTypeface(Typeface.DEFAULT_BOLD);
                delivByTv.setTextColor(0xFF222222);
                leftBiz.addView(delivByTv);

                TextView thxTv = new TextView(this);
                thxTv.setText("Thanks & Enjoy • Delivery Service");
                thxTv.setTextSize(9.5f);
                thxTv.setTextColor(0xFF666666);
                leftBiz.addView(thxTv);
                bizCard.addView(leftBiz, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                TextView rightRedBadge = new TextView(this);
                rightRedBadge.setText("📦✓");
                rightRedBadge.setTextSize(12);
                rightRedBadge.setGravity(Gravity.CENTER);
                rightRedBadge.setMinimumHeight(dp(38));
                rightRedBadge.setTextColor(0xFFFFFFFF);
                rightRedBadge.setBackground(roundedCorners(0xFFFF1717, 0, 3, 3, 0));
                rightRedBadge.setPadding(dp(10), dp(8), dp(10), dp(8));
                bizCard.addView(rightRedBadge, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.MATCH_PARENT));

                rightCol.addView(bizCard);
            }

            if (mModel.showTime) {
                mLiveDateTv = createShadowText("", 13f, false, 265);
                mLiveDateTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(mLiveDateTv);
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                TextView wTv = createShadowText(mModel.weatherLine.trim(), 12.5f, false, 265);
                wTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(wTv);
            }
            if (mModel.showAddress) {
                TextView addrTv = createShadowText(mModel.addressLine, 13f, false, 265);
                addrTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(addrTv);
            }
            appendOptionalGeoAndNoteLines(rightCol, 265);
            wrap.addView(rightCol);

            appendOptionalMiniMapRow(wrap);
            appendTimeNowVerifiedFooter(wrap);
            updateClockTexts();
            mWatermarkCardContainer.addView(wrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        } else if ("90".equals(id) || "90".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 90: CLEANED & SANITIZED (watermark_cover_id90.xml)
            // ---------------------------------------------------------------------------------
            mDatePattern = "MM/dd/yyyy";
            LinearLayout wrap = createVerticalStampLayout();
            appendOptionalBrandLogoHeader(wrap);

            TextView stars = createShadowText("★ ★ ★ ★ ★", 13, true, 260);
            stars.setTextColor(0xFFFFEB3B);
            stars.setPadding(dp(2), 0, 0, dp(2));
            wrap.addView(stars);

            LinearLayout twoTone = createHorizontalStampLayout();
            twoTone.setGravity(Gravity.CENTER_VERTICAL);

            if (mModel.showTitle) {
                TextView leftBox = new TextView(this);
                String cleanTitle = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : "Cleaned";
                leftBox.setTypeface(Typeface.DEFAULT_BOLD);
                leftBox.setTextColor(mModel.getBadgeTextColor(mModel.customAccentColor));
                leftBox.setGravity(Gravity.CENTER);
                leftBox.setMinimumHeight(dp(34));
                leftBox.setBackground(roundedCorners(mModel.customAccentColor, 4, mModel.showTime ? 0 : 4, mModel.showTime ? 0 : 4, 4));
                leftBox.setPadding(dp(10), dp(4), dp(10), dp(4));
                configureAutoFitText(leftBox, cleanTitle, 16f, 10f, 160);
                twoTone.addView(leftBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            if (mModel.showTime) {
                mLiveBigClockTv = new TextView(this);
                mLiveBigClockTv.setTextSize(20);
                mLiveBigClockTv.setSingleLine(true);
                mLiveBigClockTv.setTypeface(mFontBebas, Typeface.BOLD);
                mLiveBigClockTv.setTextColor(mModel.getStampTextColor(0xFFFFFFFF));
                mLiveBigClockTv.setGravity(Gravity.CENTER);
                mLiveBigClockTv.setMinimumHeight(dp(34));
                mLiveBigClockTv.setBackground(roundedCorners(0xFF229CD7, mModel.showTitle ? 0 : 4, 4, 4, mModel.showTitle ? 0 : 4));
                mLiveBigClockTv.setPadding(dp(10), dp(4), dp(10), dp(4));
                twoTone.addView(mLiveBigClockTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            if (twoTone.getChildCount() > 0) {
                wrap.addView(twoTone, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            LinearLayout rightCol = createVerticalBarContainer(mModel.customAccentColor, 3, 10);
            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            midLp.setMargins(0, dp(6), 0, 0);
            rightCol.setLayoutParams(midLp);

            if (mModel.showTime) {
                mLiveDateTv = createShadowText("", 13.5f, true, 265);
                rightCol.addView(mLiveDateTv);
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                TextView wTv = createShadowText(mModel.weatherLine.trim(), 12.5f, false, 265);
                wTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(wTv);
            }
            if (mModel.showAddress) {
                TextView addrTv = createShadowText(mModel.addressLine, 13f, false, 265);
                addrTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(addrTv);
            }
            appendOptionalGeoAndNoteLines(rightCol, 265);
            wrap.addView(rightCol);

            appendOptionalMiniMapRow(wrap);
            appendTimeNowVerifiedFooter(wrap);
            updateClockTexts();
            mWatermarkCardContainer.addView(wrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        } else if ("43".equals(id) || "43".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 43: SECURITY GUARD (watermark_cover_id43.xml & new_watermark_cover_id43.xml)
            // ---------------------------------------------------------------------------------
            mDatePattern = "dd MMM yyyy";
            LinearLayout card = createVerticalCardLayout(266);
            appendOptionalBrandLogoHeader(card);

            if (mModel.showTitle) {
                LinearLayout header = createHorizontalStampLayout();
                header.setGravity(Gravity.CENTER_VERTICAL);
                header.setBackground(roundedCorners(0xE628356E, 6, 6, 0, 0));
                header.setPadding(dp(10), dp(6), dp(10), dp(6));

                ImageView shieldIv = new ImageView(this);
                shieldIv.setImageResource(R.drawable.tool_border_safe_green);
                header.addView(shieldIv, new LinearLayout.LayoutParams(dp(22), dp(22)));

                TextView titleTv = new TextView(this);
                String secTitle = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : "Security Guard";
                titleTv.setTypeface(Typeface.DEFAULT_BOLD);
                titleTv.setTextColor(mModel.getStampTextColor(0xFFFFF15C));
                titleTv.setPadding(dp(8), 0, 0, 0);
                configureAutoFitText(titleTv, secTitle, 16.5f, 11f, 215);
                header.addView(titleTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(header);

                View yellowLine = new View(this);
                yellowLine.setBackgroundColor(mModel.customAccentColor);
                card.addView(yellowLine, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
            }

            LinearLayout body = createVerticalCardLayout(0);
            body.setBackground(roundedCorners(0xE63651C9, mModel.showTitle ? 0 : 6, mModel.showTitle ? 0 : 6, 6, 6));
            body.setPadding(dp(10), dp(4), dp(10), dp(8));

            TextView chevrons = new TextView(this);
            chevrons.setText(">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>");
            chevrons.setTextSize(8);
            chevrons.setSingleLine(true);
            chevrons.setTextColor(0xAAFFF15C);
            body.addView(chevrons);

            if (mModel.showTime) {
                LinearLayout timeRow = createHorizontalStampLayout();
                timeRow.setGravity(Gravity.BOTTOM);

                mLiveBigClockTv = new TextView(this);
                mLiveBigClockTv.setTextSize(26);
                mLiveBigClockTv.setSingleLine(true);
                mLiveBigClockTv.setTypeface(mFontBebas, Typeface.BOLD);
                mLiveBigClockTv.setTextColor(mModel.getStampTextColor(0xFFFFF15C));
                mLiveBigClockTv.setIncludeFontPadding(false);
                timeRow.addView(mLiveBigClockTv);

                mLiveDateTv = new TextView(this);
                mLiveDateTv.setTextSize(12.5f);
                mLiveDateTv.setSingleLine(false);
                mLiveDateTv.setTextColor(mModel.getStampTextColor(0xFFFFFFFF));
                mLiveDateTv.setPadding(dp(8), 0, 0, dp(2));
                timeRow.addView(mLiveDateTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                body.addView(timeRow);
            }

            if (mModel.showCompany && mModel.companyName != null && !mModel.companyName.trim().isEmpty()) {
                body.addView(createRedBulletRow("Company: " + mModel.companyName.trim()));
            }
            if (mModel.showProject && mModel.projectName != null && !mModel.projectName.trim().isEmpty()) {
                body.addView(createRedBulletRow("Project: " + mModel.projectName.trim()));
            }
            if (mModel.showArea && mModel.areaName != null && !mModel.areaName.trim().isEmpty()) {
                body.addView(createRedBulletRow("Area: " + mModel.areaName.trim()));
            }
            if (mModel.showInspector && mModel.inspectorName != null && !mModel.inspectorName.trim().isEmpty()) {
                body.addView(createRedBulletRow("By: " + mModel.inspectorName.trim()));
            }
            if (mModel.showAddress) {
                body.addView(createRedBulletRow(mModel.addressLine));
            }
            if (mModel.showLatLong) {
                body.addView(createRedBulletRow(mModel.getFormattedCoordinates()));
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                body.addView(createRedBulletRow(mModel.weatherLine.trim()));
            }
            if (mModel.showAltitude && mModel.altitudeLine != null && !mModel.altitudeLine.trim().isEmpty()) {
                body.addView(createRedBulletRow("Altitude: " + mModel.altitudeLine.trim()));
            }
            if (mModel.showCompass && mModel.compassLine != null && !mModel.compassLine.trim().isEmpty()) {
                body.addView(createRedBulletRow("Compass: " + mModel.compassLine.trim()));
            }
            if (mModel.showStyledNote && mModel.styledNoteText != null && !mModel.styledNoteText.trim().isEmpty()) {
                body.addView(createRedBulletRow("✦ " + mModel.styledNoteText.trim()));
            }
            if (mModel.showNotes && mModel.customNote != null && !mModel.customNote.trim().isEmpty()) {
                body.addView(createRedBulletRow("Note: " + mModel.customNote.trim()));
            }
            for (int i = 0; i < mModel.customExtraFields.size(); i++) {
                boolean en = (i < mModel.customExtraEnabled.size()) ? mModel.customExtraEnabled.get(i) : true;
                if (!en) continue;
                body.addView(createRedBulletRow(mModel.customExtraFields.get(i)));
            }
            card.addView(body);
            appendOptionalMiniMapRow(card);
            appendTimeNowVerifiedFooter(card);
            updateClockTexts();
            mWatermarkCardContainer.addView(card);

        } else if ("10".equals(id) || "service01".equals(id) || "10".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 10 (CUSTOM TEXT) & SERVICE01 (FIELD SERVICE) (watermark_cover_id10.xml)
            // ---------------------------------------------------------------------------------
            boolean isService = "service01".equals(id);
            mDatePattern = "dd/MM/yyyy HH:mm";

            LinearLayout wrap = createVerticalStampLayout();
            appendOptionalBrandLogoHeader(wrap);

            if (mModel.showTitle) {
                String topTitle = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : (isService ? "Service Name" : "Work Record");
                TextView titleTv = createShadowText(topTitle, 16.5f, true, 268);
                configureAutoFitText(titleTv, topTitle, 16.5f, 11f, 268);
                wrap.addView(titleTv);
            }

            LinearLayout rightCol = createVerticalBarContainer(mModel.customAccentColor, 3, 10);
            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            midLp.setMargins(0, dp(5), 0, 0);
            rightCol.setLayoutParams(midLp);

            if (mModel.showTime) {
                mLiveDateTv = createShadowText("", 13f, true, 265);
                rightCol.addView(mLiveDateTv);
            }
            if (isService) {
                if (mModel.showProject && mModel.projectName != null && !mModel.projectName.trim().isEmpty()) {
                    TextView sv1 = createShadowText("👉 Service: " + mModel.projectName.trim(), 13f, false, 265);
                    sv1.setPadding(0, dp(2), 0, 0);
                    rightCol.addView(sv1);
                }
                if (mModel.showNotes && mModel.customNote != null && !mModel.customNote.trim().isEmpty()) {
                    TextView sv2 = createShadowText("👉 Details: " + mModel.customNote.trim(), 13f, false, 265);
                    sv2.setPadding(0, dp(2), 0, 0);
                    rightCol.addView(sv2);
                }
                if (mModel.showInspector && mModel.inspectorName != null && !mModel.inspectorName.trim().isEmpty()) {
                    TextView sv3 = createShadowText("☎️ Staff/Tel: " + mModel.inspectorName.trim(), 13f, false, 265);
                    sv3.setPadding(0, dp(2), 0, 0);
                    rightCol.addView(sv3);
                }
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                TextView wTv = createShadowText(mModel.weatherLine.trim(), 12.5f, false, 265);
                wTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(wTv);
            }
            if (mModel.showAddress) {
                TextView addrTv = createShadowText(mModel.addressLine, 13f, false, 265);
                addrTv.setPadding(0, dp(2), 0, 0);
                rightCol.addView(addrTv);
            }
            appendOptionalGeoAndNoteLines(rightCol, 265, !isService, !isService);
            wrap.addView(rightCol);

            appendOptionalMiniMapRow(wrap);
            appendTimeNowVerifiedFooter(wrap);
            updateClockTexts();
            mWatermarkCardContainer.addView(wrap, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        } else if ("120".equals(id) || "20".equals(id) || "120".equals(baseId) || "20".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 120 (CONSTRUCTION RECORD) & TEMPLATE 20 (WORK REPORT)
            // (watermark_cover_id120.xml & watermark_cover_id20.xml)
            // ---------------------------------------------------------------------------------
            boolean isConst = "120".equals(id) || "120".equals(baseId);
            mDatePattern = "dd/MM/yyyy HH:mm";

            LinearLayout card = createVerticalCardLayout(268);

            LinearLayout header = createVerticalCardLayout(0);
            header.setBackground(roundedCorners(mModel.customAccentColor, 5, 5, 0, 0));
            header.setPadding(dp(10), dp(6), dp(10), dp(6));

            if (isConst || mModel.showBrandLogo) {
                LinearLayout logosRow = createHorizontalStampLayout();
                logosRow.setGravity(Gravity.CENTER);
                logosRow.setPadding(0, 0, 0, dp(4));
                if (mModel.showBrandLogo && mModel.brandLogoText != null && !mModel.brandLogoText.trim().isEmpty()) {
                    TextView lPill = new TextView(this);
                    lPill.setText("🏢 " + mModel.brandLogoText.trim());
                    lPill.setTextSize(10f);
                    lPill.setTypeface(Typeface.DEFAULT_BOLD);
                    lPill.setTextColor(0xFF1F3A8A);
                    lPill.setGravity(Gravity.CENTER);
                    lPill.setBackground(roundedRect(0xFFF2F5FA, 3, 0, 0));
                    lPill.setPadding(dp(8), dp(2), dp(8), dp(2));
                    logosRow.addView(lPill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                } else {
                    String[] lg = new String[]{"🏢 LOGO", "🏗 LOGO", "🏛 LOGO"};
                    for (int i = 0; i < 3; i++) {
                        TextView lPill = new TextView(this);
                        lPill.setText(lg[i]);
                        lPill.setTextSize(9f);
                        lPill.setTypeface(Typeface.DEFAULT_BOLD);
                        lPill.setTextColor(0xFF1F3A8A);
                        lPill.setGravity(Gravity.CENTER);
                        lPill.setBackground(roundedRect(0xFFF2F5FA, 2.5f, 0, 0));
                        lPill.setPadding(dp(4), dp(2), dp(4), dp(2));
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                        if (i < 2) lp.setMargins(0, 0, dp(4), 0);
                        logosRow.addView(lPill, lp);
                    }
                }
                header.addView(logosRow);
            }

            if (mModel.showTitle || !isConst) {
                TextView hTitle = new TextView(this);
                String titleStr = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : (isConst ? "Construction Record" : "Work Report");
                hTitle.setTypeface(Typeface.DEFAULT_BOLD);
                hTitle.setTextColor(mModel.getBadgeTextColor(mModel.customAccentColor));
                hTitle.setGravity(isConst ? Gravity.CENTER : Gravity.START);
                configureAutoFitText(hTitle, titleStr, 15.5f, 11f, 246);
                header.addView(hTitle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            card.addView(header);

            LinearLayout body = createVerticalCardLayout(0);
            body.setBackground(roundedCorners(0xEED9E2EC, 0, 0, 5, 5));
            body.setPadding(dp(8), dp(6), dp(8), dp(6));

            if (mModel.showCompany && mModel.companyName != null && !mModel.companyName.trim().isEmpty()) {
                addDarkTableRow(body, "Company", mModel.companyName.trim());
            }
            if (mModel.showProject && mModel.projectName != null && !mModel.projectName.trim().isEmpty()) {
                addDarkTableRow(body, "Project", mModel.projectName.trim());
            }
            if (mModel.showArea && mModel.areaName != null && !mModel.areaName.trim().isEmpty()) {
                addDarkTableRow(body, "Area", mModel.areaName.trim());
            }
            if (mModel.showInspector && mModel.inspectorName != null && !mModel.inspectorName.trim().isEmpty()) {
                addDarkTableRow(body, isConst ? "By" : "Inspector", mModel.inspectorName.trim());
            }
            if (mModel.showStyledNote && mModel.styledNoteText != null && !mModel.styledNoteText.trim().isEmpty()) {
                addDarkTableRow(body, "Status", "✦ " + mModel.styledNoteText.trim());
            }
            if (mModel.showNotes && mModel.customNote != null && !mModel.customNote.trim().isEmpty()) {
                addDarkTableRow(body, isConst ? "Description" : "Note", mModel.customNote.trim());
            }
            if (mModel.showTime) {
                mLiveDateTv = addDarkTableRow(body, "Time", "");
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                addDarkTableRow(body, "Weather", mModel.weatherLine.trim());
            }
            if (mModel.showAddress) {
                addDarkTableRow(body, "Address", mModel.addressLine);
            }
            if (mModel.showLatLong) {
                addDarkTableRow(body, "Lat/Long", mModel.getFormattedCoordinates());
            }
            if (mModel.showAltitude && mModel.altitudeLine != null && !mModel.altitudeLine.trim().isEmpty()) {
                addDarkTableRow(body, "Altitude", mModel.altitudeLine.trim());
            }
            if (mModel.showCompass && mModel.compassLine != null && !mModel.compassLine.trim().isEmpty()) {
                addDarkTableRow(body, "Compass", mModel.compassLine.trim());
            }
            for (int i = 0; i < mModel.customExtraFields.size(); i++) {
                boolean en = (i < mModel.customExtraEnabled.size()) ? mModel.customExtraEnabled.get(i) : true;
                if (!en) continue;
                String raw = mModel.customExtraFields.get(i);
                int idx = raw.indexOf(':');
                if (idx > 0 && idx < raw.length() - 1) {
                    addDarkTableRow(body, raw.substring(0, idx).trim(), raw.substring(idx + 1).trim());
                } else {
                    addDarkTableRow(body, "Custom", raw);
                }
            }
            card.addView(body);
            appendOptionalMiniMapRow(card);
            appendTimeNowVerifiedFooter(card);
            updateClockTexts();
            mWatermarkCardContainer.addView(card);

        } else if ("100".equals(id) || "100".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 100: WORK SHEET (watermark_cover_id100.xml)
            // ---------------------------------------------------------------------------------
            mDatePattern = "dd/MM/yyyy HH:mm";
            int sheetGreen = mModel.customAccentColor;

            LinearLayout card = createVerticalCardLayout(268);
            card.setBackground(roundedRect(0xCC263238, 2, dp(1.5f), sheetGreen));

            View topGreenBar = new View(this);
            topGreenBar.setBackgroundColor(sheetGreen);
            card.addView(topGreenBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4)));

            if (mModel.showBrandLogo && mModel.brandLogoText != null && !mModel.brandLogoText.trim().isEmpty()) {
                addGreenSheetRow(card, "Logo", mModel.brandLogoText.trim(), sheetGreen);
            }
            if (mModel.showCompany && mModel.companyName != null && !mModel.companyName.trim().isEmpty()) {
                addGreenSheetRow(card, "Company", mModel.companyName.trim(), sheetGreen);
            }

            if (mModel.showTitle) {
                TextView titleTv = new TextView(this);
                String sheetTitle = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : "Work Record";
                titleTv.setTypeface(Typeface.DEFAULT_BOLD);
                titleTv.setTextColor(mModel.customTextColor != 0 ? mModel.customTextColor : sheetGreen);
                titleTv.setPadding(dp(8), dp(5), dp(8), dp(5));
                configureAutoFitText(titleTv, sheetTitle, 15f, 11f, 250);
                card.addView(titleTv);
                addGreenSheetDivider(card, sheetGreen);
            }

            if (mModel.showTime) {
                mLiveDateTv = addGreenSheetRow(card, "Time", "", sheetGreen);
            }
            if (mModel.showProject && mModel.projectName != null && !mModel.projectName.trim().isEmpty()) {
                addGreenSheetRow(card, "Project", mModel.projectName.trim(), sheetGreen);
            }
            if (mModel.showArea && mModel.areaName != null && !mModel.areaName.trim().isEmpty()) {
                addGreenSheetRow(card, "Area", mModel.areaName.trim(), sheetGreen);
            }
            if (mModel.showInspector && mModel.inspectorName != null && !mModel.inspectorName.trim().isEmpty()) {
                addGreenSheetRow(card, "By", mModel.inspectorName.trim(), sheetGreen);
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                addGreenSheetRow(card, "Weather", mModel.weatherLine.trim(), sheetGreen);
            }
            if (mModel.showAddress) {
                addGreenSheetRow(card, "Address", mModel.addressLine, sheetGreen);
            }
            if (mModel.showLatLong) {
                addGreenSheetRow(card, "Lat/Long", mModel.getFormattedCoordinates(), sheetGreen);
            }
            if (mModel.showAltitude && mModel.altitudeLine != null && !mModel.altitudeLine.trim().isEmpty()) {
                addGreenSheetRow(card, "Altitude", mModel.altitudeLine.trim(), sheetGreen);
            }
            if (mModel.showCompass && mModel.compassLine != null && !mModel.compassLine.trim().isEmpty()) {
                addGreenSheetRow(card, "Compass", mModel.compassLine.trim(), sheetGreen);
            }
            if (mModel.showStyledNote && mModel.styledNoteText != null && !mModel.styledNoteText.trim().isEmpty()) {
                addGreenSheetRow(card, "Status", "✦ " + mModel.styledNoteText.trim(), sheetGreen);
            }
            if (mModel.showNotes && mModel.customNote != null && !mModel.customNote.trim().isEmpty()) {
                addGreenSheetRow(card, "Note", mModel.customNote.trim(), sheetGreen);
            }
            for (int i = 0; i < mModel.customExtraFields.size(); i++) {
                boolean en = (i < mModel.customExtraEnabled.size()) ? mModel.customExtraEnabled.get(i) : true;
                if (!en) continue;
                String raw = mModel.customExtraFields.get(i);
                int idx = raw.indexOf(':');
                if (idx > 0 && idx < raw.length() - 1) {
                    addGreenSheetRow(card, raw.substring(0, idx).trim(), raw.substring(idx + 1).trim(), sheetGreen);
                } else {
                    addGreenSheetRow(card, "Custom", raw, sheetGreen);
                }
            }

            appendOptionalMiniMapRow(card);
            appendTimeNowVerifiedFooter(card);
            updateClockTexts();
            mWatermarkCardContainer.addView(card);

        } else if ("60".equals(id) || "130".equals(id) || "60".equals(baseId) || "130".equals(baseId)) {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 60 (LOCATION STAMP) & TEMPLATE 130 (BIG MAP & COMPASS)
            // (watermark_cover_id60.xml & watermark_cover_id130.xml)
            // ---------------------------------------------------------------------------------
            boolean isBigMap = mModel.showMap;
            int mainTxtCol = mModel.getStampTextColor(0xFFFFFFFF);
            int subTxtCol = mModel.getStampTextColor(0xEEFFFFFF);
            mDatePattern = "dd/MM/yyyy HH:mm";

            LinearLayout card = createVerticalCardLayout(274);
            appendOptionalBrandLogoHeader(card);

            if (isBigMap) {
                View surveyMapBanner = OriginalDialogs.createSurveyMapBannerView(this, 68);
                mActiveStampMapWidget = surveyMapBanner;
                card.addView(surveyMapBanner,
                        new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68)));
            }

            LinearLayout body = createVerticalCardLayout(0);
            body.setBackgroundColor(0xBF263238);
            body.setPadding(dp(10), dp(7), dp(10), dp(7));

            if (mModel.showTitle) {
                String locTitle = (mModel.customTitle != null && !mModel.customTitle.trim().isEmpty())
                        ? mModel.customTitle.trim() : (isBigMap ? "Survey Map" : "Location Verified");
                TextView tTv = new TextView(this);
                tTv.setTypeface(Typeface.DEFAULT_BOLD);
                tTv.setTextColor(mainTxtCol);
                configureAutoFitText(tTv, locTitle, 15.5f, 11f, 254);
                body.addView(tTv);
            }

            if (!isBigMap && mModel.showAddress) {
                TextView aTv = new TextView(this);
                aTv.setText(mModel.addressLine);
                aTv.setTextSize(12.5f);
                aTv.setSingleLine(false);
                aTv.setTextColor(subTxtCol);
                aTv.setPadding(0, dp(3), 0, 0);
                body.addView(aTv);
            }

            LinearLayout twoCol = createHorizontalStampLayout();
            twoCol.setGravity(Gravity.CENTER_VERTICAL);
            twoCol.setPadding(0, dp(4), 0, 0);

            LinearLayout leftMeta = createVerticalStampLayout();
            if (mModel.showLatLong) {
                TextView gTv = new TextView(this);
                gTv.setText(mModel.getFormattedCoordinates());
                gTv.setTextSize(11.5f);
                gTv.setSingleLine(false);
                gTv.setTextColor(mainTxtCol);
                leftMeta.addView(gTv);
            }
            if (mModel.showAltitude && mModel.altitudeLine != null && !mModel.altitudeLine.trim().isEmpty()) {
                TextView altTv = new TextView(this);
                altTv.setText("Altitude: " + mModel.altitudeLine.trim());
                altTv.setTextSize(11.5f);
                altTv.setSingleLine(false);
                altTv.setTextColor(subTxtCol);
                leftMeta.addView(altTv);
            }
            if (mModel.showTime) {
                mLiveDateTv = new TextView(this);
                mLiveDateTv.setTextSize(11.5f);
                mLiveDateTv.setSingleLine(false);
                mLiveDateTv.setTextColor(subTxtCol);
                leftMeta.addView(mLiveDateTv);
            }
            twoCol.addView(leftMeta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout rightMeta = createVerticalStampLayout();
            rightMeta.setGravity(Gravity.END);
            rightMeta.setPadding(dp(6), 0, 0, 0);
            if (mModel.showCompass && mModel.compassLine != null && !mModel.compassLine.trim().isEmpty()) {
                TextView cTv = new TextView(this);
                cTv.setText("🧭 " + mModel.compassLine);
                cTv.setTextSize(11.5f);
                cTv.setTextColor(mainTxtCol);
                rightMeta.addView(cTv);
            }
            if (mModel.showWeather && mModel.weatherLine != null && !mModel.weatherLine.trim().isEmpty()) {
                TextView wTv = new TextView(this);
                wTv.setText("☀ " + mModel.weatherLine.trim());
                wTv.setTextSize(11.5f);
                wTv.setTextColor(mainTxtCol);
                rightMeta.addView(wTv);
            }
            twoCol.addView(rightMeta, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (leftMeta.getChildCount() > 0 || rightMeta.getChildCount() > 0) {
                body.addView(twoCol);
            }

            if (isBigMap && mModel.showAddress) {
                TextView aTv = new TextView(this);
                aTv.setText(mModel.addressLine);
                aTv.setTextSize(12f);
                aTv.setSingleLine(false);
                aTv.setTextColor(subTxtCol);
                aTv.setPadding(0, dp(4), 0, 0);
                body.addView(aTv);
            }

            appendOptionalWorkAndNoteLinesOnly(body, 254);
            if (mModel.showQrCode) {
                View qrCol = createQrWidgetColumn(52);
                LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                qLp.setMargins(0, dp(4), 0, 0);
                qrCol.setLayoutParams(qLp);
                body.addView(qrCol);
            }
            card.addView(body);

            View bottomAccent = new View(this);
            bottomAccent.setBackgroundColor(mModel.customAccentColor);
            card.addView(bottomAccent, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(2.5f)));

            appendTimeNowVerifiedFooter(card);
            updateClockTexts();
            mWatermarkCardContainer.addView(card);

        } else {
            // ---------------------------------------------------------------------------------
            // TEMPLATE 34 (TIME & LOCATION) & MAP01 (GPS MAP STAMP)
            // Classic watermark_cover_id1034.xml / new_watermark_cover_id34.xml
            // ---------------------------------------------------------------------------------
            boolean hasMapWidget = mModel.showMap;
            boolean hasQrWidget = mModel.showQrCode;
            boolean hasSideWidget = hasMapWidget || hasQrWidget;
            int mainTxtCol = mModel.getStampTextColor(0xFFFFFFFF);
            int mainShadowCol = mModel.getStampShadowColor(mainTxtCol);
            mDatePattern = "dd MMM yyyy";

            LinearLayout outerRow = createHorizontalStampLayout();
            outerRow.setGravity(Gravity.BOTTOM);
            outerRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout leftBlock = createVerticalStampLayout();
            leftBlock.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            int maxAddrW = hasSideWidget ? 186 : 248;
            appendOptionalBrandLogoHeader(leftBlock);

            if (mModel.showTitle && mModel.customTitle != null && !mModel.customTitle.trim().isEmpty()) {
                TextView badge = new TextView(this);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setTextColor(mModel.getBadgeTextColor(mModel.customAccentColor));
                badge.setBackground(roundedRect(mModel.customAccentColor, 4, 0, 0));
                badge.setPadding(dp(8), dp(2), dp(8), dp(2));
                configureAutoFitText(badge, mModel.customTitle.trim(), 12.5f, 9f, maxAddrW);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bLp.setMargins(0, 0, 0, dp(4));
                leftBlock.addView(badge, bLp);
            }

            if (mModel.showTime) {
                LinearLayout middleRow = createHorizontalStampLayout();
                middleRow.setGravity(Gravity.CENTER_VERTICAL);
                middleRow.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                mLiveBigClockTv = new TextView(this);
                mLiveBigClockTv.setTextSize(hasSideWidget ? 26 : 34);
                mLiveBigClockTv.setSingleLine(true);
                mLiveBigClockTv.setTypeface(mFontBebas, Typeface.BOLD);
                mLiveBigClockTv.setTextColor(mainTxtCol);
                mLiveBigClockTv.setShadowLayer(4f, 0f, 1.5f, mainShadowCol);
                mLiveBigClockTv.setIncludeFontPadding(false);
                middleRow.addView(mLiveBigClockTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                View blockBar = new View(this);
                blockBar.setBackground(roundedRect(mModel.customAccentColor, 1.5f, 0, 0));
                LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(3), dp(30));
                barLp.setMargins(dp(6), 0, dp(6), 0);
                middleRow.addView(blockBar, barLp);

                LinearLayout dateCol = createVerticalStampLayout();
                dateCol.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                int maxDateColW = hasSideWidget ? 96 : 140;
                mLiveDateTv = new TextView(this);
                mLiveDateTv.setTextSize(hasSideWidget ? 11f : 13f);
                mLiveDateTv.setSingleLine(false);
                mLiveDateTv.setMaxWidth(dp(maxDateColW));
                mLiveDateTv.setTypeface(Typeface.DEFAULT_BOLD);
                mLiveDateTv.setTextColor(mainTxtCol);
                mLiveDateTv.setShadowLayer(3f, 0f, 1f, mainShadowCol);
                dateCol.addView(mLiveDateTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                mLiveWeatherTv = new TextView(this);
                mLiveWeatherTv.setTextSize(hasSideWidget ? 10.5f : 12f);
                mLiveWeatherTv.setSingleLine(false);
                mLiveWeatherTv.setMaxWidth(dp(maxDateColW));
                mLiveWeatherTv.setTextColor(mainTxtCol);
                mLiveWeatherTv.setShadowLayer(3f, 0f, 1f, mainShadowCol);
                dateCol.addView(mLiveWeatherTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                middleRow.addView(dateCol, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                leftBlock.addView(middleRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            if (mModel.showAddress) {
                TextView addrTv = createShadowText(mModel.addressLine, hasSideWidget ? 12.5f : 13f, false, maxAddrW);
                addrTv.setPadding(0, dp(4), 0, 0);
                leftBlock.addView(addrTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            appendOptionalGeoAndNoteLines(leftBlock, maxAddrW);
            appendTimeNowVerifiedFooter(leftBlock);
            outerRow.addView(leftBlock, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            if (hasSideWidget) {
                LinearLayout sideCol = createVerticalStampLayout();
                sideCol.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
                LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                scLp.setMargins(dp(8), 0, 0, 0);
                sideCol.setLayoutParams(scLp);

                if (hasMapWidget) {
                    View mapCard = createMiniGpsMapCard(68);
                    LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(68), dp(68));
                    if (hasQrWidget) mLp.setMargins(0, 0, 0, dp(4));
                    mapCard.setLayoutParams(mLp);
                    sideCol.addView(mapCard);
                }
                if (hasQrWidget) {
                    View qrCol = createQrWidgetColumn(54);
                    LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    qrCol.setLayoutParams(qLp);
                    sideCol.addView(qrCol);
                }
                outerRow.addView(sideCol);
            }

            updateClockTexts();
            mWatermarkCardContainer.addView(outerRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        updateClockTexts();
        mWatermarkCardContainer.requestLayout();
        applySafeStampScaleAndPivot();
    }

    private static float clampFloat(float val, float minVal, float maxVal) {
        if (maxVal < minVal) return minVal;
        return Math.max(minVal, Math.min(maxVal, val));
    }

    private void applyWatermarkScreenPositionImmediate() {
        if (mWatermarkCardContainer == null) return;
        int cardW = mWatermarkCardContainer.getWidth();
        int cardH = mWatermarkCardContainer.getHeight();
        if (cardW <= 0 || cardH <= 0) return;
        int pbW = (mPhotoByBadgeContainer != null) ? mPhotoByBadgeContainer.getWidth() : dp(64);
        int pbH = (mPhotoByBadgeContainer != null) ? mPhotoByBadgeContainer.getHeight() : dp(28);
        int vfW = (mViewfinderContainer != null && mViewfinderContainer.getWidth() > 0)
                ? mViewfinderContainer.getWidth() : getResources().getDisplayMetrics().widthPixels;
        int vfH = (mViewfinderContainer != null && mViewfinderContainer.getHeight() > 0)
                ? mViewfinderContainer.getHeight() : Math.round(vfW * 4f / 3f);

        int bottomSafeMargin = dp(4);
        int visibleBottomY = Math.max(dp(160), vfH - bottomSafeMargin);

        if (mDeviceOrientationDeg == 270) {
            float maxAvailW = Math.max(dp(190), visibleBottomY - pbW - dp(24));
            float maxAvailH = Math.max(dp(130), vfW * 0.62f);
            float effectiveScale = mModel.stampScale;
            if (cardW * effectiveScale > maxAvailW) effectiveScale = Math.min(effectiveScale, maxAvailW / (float) cardW);
            if (cardH * effectiveScale > maxAvailH) effectiveScale = Math.min(effectiveScale, maxAvailH / (float) cardH);

            mWatermarkCardContainer.setPivotX(0f);
            mWatermarkCardContainer.setPivotY(0f);
            mWatermarkCardContainer.setScaleX(effectiveScale);
            mWatermarkCardContainer.setScaleY(effectiveScale);
            mWatermarkCardContainer.setRotation(90f);
            float scaledW = cardW * effectiveScale;
            float scaledH = cardH * effectiveScale;
            float baseWmX = dp(6) + scaledH + (mWatermarkLiftedForSheet ? dp(120) : 0f);
            float baseWmY = dp(8);
            float wmX = clampFloat(baseWmX + mStampDragOffsetX, scaledH + dp(4), vfW - dp(4));
            float wmY = clampFloat(baseWmY + mStampDragOffsetY, dp(4), visibleBottomY - scaledW - dp(4));
            mStampDragOffsetX = wmX - baseWmX;
            mStampDragOffsetY = wmY - baseWmY;
            mWatermarkCardContainer.setX(wmX);
            mWatermarkCardContainer.setY(wmY);

            if (mPhotoByBadgeContainer != null) {
                mPhotoByBadgeContainer.setPivotX(0f);
                mPhotoByBadgeContainer.setPivotY(0f);
                mPhotoByBadgeContainer.setRotation(90f);
                mPhotoByBadgeContainer.setX(dp(6) + pbH);
                mPhotoByBadgeContainer.setY(visibleBottomY - dp(6) - pbW);
            }
        } else if (mDeviceOrientationDeg == 90) {
            float maxAvailW = Math.max(dp(190), visibleBottomY - pbW - dp(24));
            float maxAvailH = Math.max(dp(130), vfW * 0.62f);
            float effectiveScale = mModel.stampScale;
            if (cardW * effectiveScale > maxAvailW) effectiveScale = Math.min(effectiveScale, maxAvailW / (float) cardW);
            if (cardH * effectiveScale > maxAvailH) effectiveScale = Math.min(effectiveScale, maxAvailH / (float) cardH);

            mWatermarkCardContainer.setPivotX(0f);
            mWatermarkCardContainer.setPivotY(0f);
            mWatermarkCardContainer.setScaleX(effectiveScale);
            mWatermarkCardContainer.setScaleY(effectiveScale);
            mWatermarkCardContainer.setRotation(-90f);
            float scaledW = cardW * effectiveScale;
            float scaledH = cardH * effectiveScale;
            float baseWmX = vfW - dp(6) - scaledH - (mWatermarkLiftedForSheet ? dp(120) : 0f);
            float baseWmY = visibleBottomY - dp(8);
            float wmX = clampFloat(baseWmX + mStampDragOffsetX, dp(4), vfW - scaledH - dp(4));
            float wmY = clampFloat(baseWmY + mStampDragOffsetY, scaledW + dp(4), visibleBottomY - dp(4));
            mStampDragOffsetX = wmX - baseWmX;
            mStampDragOffsetY = wmY - baseWmY;
            mWatermarkCardContainer.setX(wmX);
            mWatermarkCardContainer.setY(wmY);

            if (mPhotoByBadgeContainer != null) {
                mPhotoByBadgeContainer.setPivotX(0f);
                mPhotoByBadgeContainer.setPivotY(0f);
                mPhotoByBadgeContainer.setRotation(-90f);
                mPhotoByBadgeContainer.setX(vfW - dp(6) - pbH);
                mPhotoByBadgeContainer.setY(dp(8) + pbW);
            }
        } else {
            float sheetLiftPx = mWatermarkLiftedForSheet ? dp(195) : 0f;
            float availBottomY = Math.max(dp(160), visibleBottomY - sheetLiftPx);
            float maxAvailW = Math.max(dp(190), vfW - pbW - dp(20));
            float maxAvailH = Math.max(dp(135), availBottomY - dp(12));
            float effectiveScale = mModel.stampScale;
            if (cardW * effectiveScale > maxAvailW) effectiveScale = Math.min(effectiveScale, maxAvailW / (float) cardW);
            if (cardH * effectiveScale > maxAvailH) effectiveScale = Math.min(effectiveScale, maxAvailH / (float) cardH);

            boolean rightAnchored = (mModel.stampPositionIndex == 1 || mModel.stampPositionIndex == 3);
            boolean topAnchored = (mModel.stampPositionIndex == 2 || mModel.stampPositionIndex == 3);

            mWatermarkCardContainer.setPivotX(0f);
            mWatermarkCardContainer.setPivotY(0f);
            mWatermarkCardContainer.setScaleX(effectiveScale);
            mWatermarkCardContainer.setScaleY(effectiveScale);
            mWatermarkCardContainer.setRotation(0f);

            float scaledW = cardW * effectiveScale;
            float scaledH = cardH * effectiveScale;
            float baseWmX = rightAnchored ? (vfW - scaledW - dp(6)) : dp(6);
            float baseWmY = topAnchored ? dp(8) : (availBottomY - scaledH - dp(2));
            float wmX = clampFloat(baseWmX + mStampDragOffsetX, dp(4), vfW - scaledW - dp(4));
            float wmY = clampFloat(baseWmY + mStampDragOffsetY, dp(4), visibleBottomY - scaledH - dp(2));
            if (!mWatermarkLiftedForSheet) {
                mStampDragOffsetX = wmX - baseWmX;
                mStampDragOffsetY = wmY - baseWmY;
            }
            mWatermarkCardContainer.setX(wmX);
            mWatermarkCardContainer.setY(wmY);

            if (mPhotoByBadgeContainer != null) {
                mPhotoByBadgeContainer.setPivotX(0f);
                mPhotoByBadgeContainer.setPivotY(0f);
                mPhotoByBadgeContainer.setRotation(0f);
                float pbX = (mModel.stampPositionIndex == 1) ? dp(6) : (vfW - pbW - dp(6));
                float pbY = visibleBottomY - pbH - dp(2);
                mPhotoByBadgeContainer.setX(pbX);
                mPhotoByBadgeContainer.setY(pbY);
            }
        }
    }

    private void applySafeStampScaleAndPivot() {
        if (mWatermarkCardContainer == null) return;
        applyWatermarkScreenPositionImmediate();
        mWatermarkCardContainer.post(new Runnable() {
            @Override
            public void run() {
                applyWatermarkScreenPositionImmediate();
            }
        });
    }

    // Self-expanding vertical LinearLayout for WRAP_CONTENT stamp containers so Android's 2-pass
    // LinearLayout.forceUniformWidth never underestimates total height or clips bottom text rows
    private LinearLayout createVerticalStampLayout() {
        LinearLayout layout = new LinearLayout(this) {
            @Override
            protected LayoutParams generateDefaultLayoutParams() {
                return new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            }

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int unconstrainedHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                super.onMeasure(widthMeasureSpec, unconstrainedHeightSpec);
                int totalH = getPaddingTop() + getPaddingBottom();
                int maxW = getMeasuredWidth();
                int padW = getPaddingLeft() + getPaddingRight();
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c == null || c.getVisibility() == View.GONE) continue;
                    LayoutParams lp = (LayoutParams) c.getLayoutParams();
                    int topM = (lp != null) ? lp.topMargin : 0;
                    int botM = (lp != null) ? lp.bottomMargin : 0;
                    int leftM = (lp != null) ? lp.leftMargin : 0;
                    int rightM = (lp != null) ? lp.rightMargin : 0;
                    totalH += c.getMeasuredHeight() + topM + botM;
                    int cw = padW + c.getMeasuredWidth() + leftM + rightM;
                    if (cw > maxW) maxW = cw;
                }
                if (totalH > getMeasuredHeight() || maxW > getMeasuredWidth()) {
                    setMeasuredDimension(maxW, Math.max(getMeasuredHeight(), totalH));
                }
            }
        };
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setClipChildren(false);
        layout.setClipToPadding(false);
        return layout;
    }

    // Self-expanding vertical LinearLayout for fixed-width card templates (43, 120, 20, 100, 60, 130)
    private LinearLayout createVerticalCardLayout(int widthDp) {
        LinearLayout layout = new LinearLayout(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int unconstrainedHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                super.onMeasure(widthMeasureSpec, unconstrainedHeightSpec);
                int totalH = getPaddingTop() + getPaddingBottom();
                int maxW = getMeasuredWidth();
                int padW = getPaddingLeft() + getPaddingRight();
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c == null || c.getVisibility() == View.GONE) continue;
                    LayoutParams lp = (LayoutParams) c.getLayoutParams();
                    int topM = (lp != null) ? lp.topMargin : 0;
                    int botM = (lp != null) ? lp.bottomMargin : 0;
                    int leftM = (lp != null) ? lp.leftMargin : 0;
                    int rightM = (lp != null) ? lp.rightMargin : 0;
                    totalH += c.getMeasuredHeight() + topM + botM;
                    int cw = padW + c.getMeasuredWidth() + leftM + rightM;
                    if (cw > maxW) maxW = cw;
                }
                if (totalH > getMeasuredHeight() || maxW > getMeasuredWidth()) {
                    setMeasuredDimension(maxW, Math.max(getMeasuredHeight(), totalH));
                }
            }
        };
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setClipChildren(false);
        layout.setClipToPadding(false);
        if (widthDp > 0) {
            layout.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            layout.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return layout;
    }

    // Self-expanding horizontal LinearLayout that guarantees measured height >= tallest child height
    private LinearLayout createHorizontalStampLayout() {
        LinearLayout layout = new LinearLayout(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int unconstrainedHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                super.onMeasure(widthMeasureSpec, unconstrainedHeightSpec);
                int maxH = getMeasuredHeight();
                int padH = getPaddingTop() + getPaddingBottom();
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c == null || c.getVisibility() == View.GONE) continue;
                    LayoutParams lp = (LayoutParams) c.getLayoutParams();
                    int topM = (lp != null) ? lp.topMargin : 0;
                    int botM = (lp != null) ? lp.bottomMargin : 0;
                    int ch = padH + c.getMeasuredHeight() + topM + botM;
                    if (ch > maxH) maxH = ch;
                }
                if (maxH > getMeasuredHeight()) {
                    setMeasuredDimension(getMeasuredWidth(), maxH);
                }
            }
        };
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setClipChildren(false);
        layout.setClipToPadding(false);
        return layout;
    }

    // Custom vertical-bar container that draws the left accent bar via dispatchDraw so it never collapses inside WRAP_CONTENT
    private LinearLayout createVerticalBarContainer(final int barColor, final int barWidthDp, int leftPadDp) {
        LinearLayout col = new LinearLayout(this) {
            private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF barRect = new RectF();

            @Override
            protected LayoutParams generateDefaultLayoutParams() {
                return new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            }

            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int unconstrainedHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                super.onMeasure(widthMeasureSpec, unconstrainedHeightSpec);
                int totalH = getPaddingTop() + getPaddingBottom();
                int maxW = getMeasuredWidth();
                int padW = getPaddingLeft() + getPaddingRight();
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c == null || c.getVisibility() == View.GONE) continue;
                    LayoutParams lp = (LayoutParams) c.getLayoutParams();
                    int topM = (lp != null) ? lp.topMargin : 0;
                    int botM = (lp != null) ? lp.bottomMargin : 0;
                    int leftM = (lp != null) ? lp.leftMargin : 0;
                    int rightM = (lp != null) ? lp.rightMargin : 0;
                    totalH += c.getMeasuredHeight() + topM + botM;
                    int cw = padW + c.getMeasuredWidth() + leftM + rightM;
                    if (cw > maxW) maxW = cw;
                }
                if (totalH > getMeasuredHeight() || maxW > getMeasuredWidth()) {
                    setMeasuredDimension(maxW, Math.max(getMeasuredHeight(), totalH));
                }
            }

            @Override
            protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                int h = getHeight();
                if (h > dp(4)) {
                    barPaint.setColor(barColor);
                    float bw = dp(barWidthDp);
                    float r = bw / 2f;
                    barRect.set(0f, dp(2), bw, h - dp(2));
                    canvas.drawRoundRect(barRect, r, r, barPaint);
                }
            }
        };
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        col.setPadding(dp(leftPadDp), 0, 0, 0);
        return col;
    }

    private void appendOptionalBrandLogoHeader(LinearLayout parent) {
        if (!mModel.showBrandLogo) return;
        boolean hasBmp = (mModel.brandLogoBitmap != null);
        boolean hasText = (mModel.brandLogoText != null && !mModel.brandLogoText.trim().isEmpty());
        if (!hasBmp && !hasText) return;

        LinearLayout logoPill = new LinearLayout(this);
        logoPill.setOrientation(LinearLayout.HORIZONTAL);
        logoPill.setGravity(Gravity.CENTER_VERTICAL);
        logoPill.setBackground(roundedRect(hasBmp ? 0xDDFFFFFF : 0xAA000000, 5, dp(1), mModel.customAccentColor));
        logoPill.setPadding(dp(6), dp(3), dp(8), dp(3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(4));
        logoPill.setLayoutParams(lp);

        if (hasBmp) {
            ImageView logoIv = new ImageView(this);
            logoIv.setImageBitmap(mModel.brandLogoBitmap);
            logoIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            logoPill.addView(logoIv, new LinearLayout.LayoutParams(dp(26), dp(22)));
        } else {
            ImageView shieldIv = new ImageView(this);
            shieldIv.setImageResource(R.drawable.watermark_shield);
            logoPill.addView(shieldIv, new LinearLayout.LayoutParams(dp(12), dp(12)));
        }

        if (hasText) {
            TextView tv = new TextView(this);
            tv.setText(" " + mModel.brandLogoText.trim());
            tv.setTextSize(11.5f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(hasBmp ? 0xFF111111 : 0xFFFFFFFF);
            logoPill.addView(tv);
        }
        parent.addView(logoPill);
    }

    private View createQrWidgetColumn(int sizeDp) {
        LinearLayout qrCol = new LinearLayout(this);
        qrCol.setOrientation(LinearLayout.VERTICAL);
        qrCol.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams qcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qcLp.setMargins(dp(8), 0, 0, 0);
        qrCol.setLayoutParams(qcLp);

        View qrTile = OriginalDialogs.createGeoStampQrTileView(this, sizeDp, mModel.getGoogleMapsUrl());
        qrCol.addView(qrTile, new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));

        TextView qrLbl = createShadowText("SCAN MAPS", 8f, true, sizeDp + 12);
        qrLbl.setPadding(0, dp(2), 0, 0);
        qrCol.addView(qrLbl);
        mActiveStampQrWidget = qrCol;
        return qrCol;
    }

    private View createMiniGpsMapCard(int sizeDp) {
        FrameLayout mapCard = new FrameLayout(this);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        mLp.setMargins(dp(8), 0, 0, 0);
        mapCard.setLayoutParams(mLp);

        final View mapCanvasView = new View(this) {
            @Override
            protected void onDraw(Canvas c) {
                super.onDraw(c);
                OriginalDialogs.drawGoogleMapThumbnailCanvas(c, MainActivity.this, getWidth(), getHeight(), 6f, mModel);
            }
        };
        mapCard.addView(mapCanvasView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        OriginalDialogs.ensureLiveMapTileLoaded(this, mModel, new Runnable() {
            @Override
            public void run() {
                mapCanvasView.invalidate();
                if (mWatermarkCardContainer != null) mWatermarkCardContainer.invalidate();
                if (mTopLeftMapWidget != null) mTopLeftMapWidget.invalidate();
            }
        });

        mActiveStampMapWidget = mapCard;
        return mapCard;
    }

    private void appendOptionalMiniMapRow(LinearLayout parent) {
        String activeId = (mModel.activeTemplate != null) ? mModel.activeTemplate.id : "34";
        boolean topLeftActive = (mTopLeftMapWidget != null && mTopLeftMapWidget.getVisibility() == View.VISIBLE
                && ("21".equals(activeId) || "20".equals(activeId) || "120".equals(activeId)));
        boolean showInlineMap = mModel.showMap && !topLeftActive;
        if (!showInlineMap && !mModel.showQrCode) return;
        LinearLayout mapRow = new LinearLayout(this);
        mapRow.setOrientation(LinearLayout.HORIZONTAL);
        mapRow.setGravity(Gravity.CENTER_VERTICAL);
        mapRow.setPadding(0, dp(4), 0, 0);
        if (showInlineMap) {
            View card = createMiniGpsMapCard(64);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(64));
            if (mModel.showQrCode) lp.setMargins(0, 0, dp(8), 0);
            card.setLayoutParams(lp);
            mapRow.addView(card);
        }
        if (mModel.showQrCode) {
            View qrCol = createQrWidgetColumn(54);
            LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            qrCol.setLayoutParams(qLp);
            mapRow.addView(qrCol);
        }
        parent.addView(mapRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private TextView createShadowText(String text, float sp, boolean bold, int maxWidthDp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setSingleLine(false);
        tv.setEllipsize(null);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        int txtCol = mModel.getStampTextColor(0xFFFFFFFF);
        tv.setTextColor(txtCol);
        tv.setShadowLayer(3.5f, 0f, 1.2f, mModel.getStampShadowColor(txtCol));
        tv.setMaxWidth(dp(maxWidthDp));
        tv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return tv;
    }

    private void appendOptionalGeoAndNoteLines(LinearLayout parent, int maxWidthDp) {
        appendOptionalGeoAndNoteLines(parent, maxWidthDp, true, true);
    }

    private void appendOptionalGeoAndNoteLines(LinearLayout parent, int maxWidthDp, boolean includeProjectLine, boolean includeNoteLine) {
        if (mModel.showLatLong || mModel.showCompass || mModel.showAltitude) {
            StringBuilder geo = new StringBuilder();
            if (mModel.showLatLong) geo.append(mModel.getFormattedCoordinates());
            if (mModel.showCompass) {
                if (geo.length() > 0) geo.append("  ");
                geo.append(mModel.compassLine);
            }
            if (mModel.showAltitude) {
                if (geo.length() > 0) geo.append("  ");
                geo.append(mModel.altitudeLine);
            }
            TextView geoTv = createShadowText(geo.toString(), 12.5f, false, maxWidthDp);
            geoTv.setPadding(0, dp(2), 0, 0);
            parent.addView(geoTv);
        }
        appendOptionalWorkAndNoteLines(parent, maxWidthDp, includeProjectLine, includeNoteLine);
    }

    private void appendOptionalWorkAndNoteLinesOnly(LinearLayout parent, int maxWidthDp) {
        appendOptionalWorkAndNoteLines(parent, maxWidthDp, true, true);
    }

    private void appendOptionalWorkAndNoteLines(LinearLayout parent, int maxWidthDp, boolean includeProjectLine, boolean includeNoteLine) {
        if (mModel.showCompany && mModel.companyName != null && !mModel.companyName.trim().isEmpty()) {
            TextView compTv = createShadowText("Company: " + mModel.companyName.trim(), 12.5f, false, maxWidthDp);
            compTv.setPadding(0, dp(2), 0, 0);
            parent.addView(compTv);
        }
        if (includeProjectLine && mModel.showProject && mModel.projectName != null && !mModel.projectName.trim().isEmpty()) {
            TextView projTv = createShadowText("Project: " + mModel.projectName.trim(), 12.5f, false, maxWidthDp);
            projTv.setPadding(0, dp(2), 0, 0);
            parent.addView(projTv);
        }
        if (mModel.showArea && mModel.areaName != null && !mModel.areaName.trim().isEmpty()) {
            TextView areaTv = createShadowText("Area: " + mModel.areaName.trim(), 12.5f, false, maxWidthDp);
            areaTv.setPadding(0, dp(2), 0, 0);
            parent.addView(areaTv);
        }
        String activeId = mModel.activeTemplate != null ? mModel.activeTemplate.id : "";
        if (!"dasher01".equals(activeId) && !"service01".equals(activeId)
                && mModel.showInspector && mModel.inspectorName != null && !mModel.inspectorName.trim().isEmpty()) {
            TextView inspTv = createShadowText("Name: " + mModel.inspectorName.trim(), 12.5f, false, maxWidthDp);
            inspTv.setPadding(0, dp(2), 0, 0);
            parent.addView(inspTv);
        }
        if (mModel.showStyledNote && mModel.styledNoteText != null && !mModel.styledNoteText.trim().isEmpty()) {
            TextView stTv = new TextView(this);
            stTv.setText("✦ " + mModel.styledNoteText.trim());
            stTv.setTextSize(12f);
            stTv.setTypeface(Typeface.DEFAULT_BOLD);
            stTv.setTextColor(mModel.getStampTextColor(0xFFFFFFFF));
            stTv.setBackground(roundedRect(0xAA000000, 4, dp(1), mModel.customAccentColor));
            stTv.setPadding(dp(6), dp(2), dp(6), dp(2));
            LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            stLp.setMargins(0, dp(3), 0, 0);
            parent.addView(stTv, stLp);
        }
        if (includeNoteLine && mModel.showNotes && mModel.customNote != null && !mModel.customNote.trim().isEmpty()) {
            TextView noteTv = createShadowText("Notes: " + mModel.customNote.trim(), 12.5f, false, maxWidthDp);
            noteTv.setPadding(0, dp(2), 0, 0);
            parent.addView(noteTv);
        }
        for (int i = 0; i < mModel.customExtraFields.size(); i++) {
            boolean en = (i < mModel.customExtraEnabled.size()) ? mModel.customExtraEnabled.get(i) : true;
            if (!en) continue;
            TextView exTv = createShadowText(mModel.customExtraFields.get(i), 12.5f, false, maxWidthDp);
            exTv.setPadding(0, dp(2), 0, 0);
            parent.addView(exTv);
        }
    }

    // Exact original watermark_cover_id1034.xml / watermark_cover_id21.xml footer:
    // @drawable/watermark_shield (12dp) + "100% True Time" (12sp #B3FFFFFF)
    private void appendTimeNowVerifiedFooter(LinearLayout parent) {
        if (!mModel.showTimeNowLogo) return;
        LinearLayout verRow = new LinearLayout(this);
        verRow.setOrientation(LinearLayout.HORIZONTAL);
        verRow.setGravity(Gravity.CENTER_VERTICAL);
        verRow.setPadding(0, dp(4), 0, 0);

        ImageView shieldIv = new ImageView(this);
        shieldIv.setImageResource(R.drawable.watermark_shield);
        verRow.addView(shieldIv, new LinearLayout.LayoutParams(dp(12), dp(12)));

        TextView verTv = new TextView(this);
        verTv.setText(" 100% True Time");
        verTv.setTextSize(11.5f);
        verTv.setTextColor(0xB3FFFFFF);
        verTv.setShadowLayer(2f, 0f, 1f, 0x80000000);
        verRow.addView(verTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        parent.addView(verRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private LinearLayout createRedBulletRow(String text) {
        LinearLayout row = createHorizontalStampLayout();
        row.setPadding(0, dp(2.5f), 0, 0);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View bullet = new View(this);
        bullet.setBackgroundColor(0xFFFF2D20);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(4.5f), dp(10));
        bLp.setMargins(0, dp(3), dp(6), 0);
        row.addView(bullet, bLp);

        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(12f);
        tv.setSingleLine(false);
        tv.setEllipsize(null);
        tv.setTextColor(mModel.getStampTextColor(0xFFFFFFFF));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private TextView addDarkTableRow(LinearLayout parent, String label, String value) {
        LinearLayout row = createHorizontalStampLayout();
        row.setPadding(0, dp(1.5f), 0, dp(1.5f));
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView lTv = new TextView(this);
        lTv.setText(label);
        lTv.setTextSize(11.5f);
        lTv.setSingleLine(false);
        lTv.setTextColor(0xFF444444);
        row.addView(lTv, new LinearLayout.LayoutParams(dp(68), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView colon = new TextView(this);
        colon.setText(": ");
        colon.setTextSize(11.5f);
        colon.setTextColor(0xFF444444);
        row.addView(colon);

        TextView vTv = new TextView(this);
        vTv.setText(value);
        vTv.setTextSize(11.5f);
        vTv.setSingleLine(false);
        vTv.setEllipsize(null);
        vTv.setTypeface(Typeface.DEFAULT_BOLD);
        vTv.setTextColor(mModel.customTextColor != 0 ? mModel.customTextColor : 0xFF111111);
        row.addView(vTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        parent.addView(row);
        return vTv;
    }

    private void addGreenSheetDivider(LinearLayout parent, int color) {
        View div = new View(this);
        div.setBackgroundColor(color);
        parent.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.8f))));
    }

    private TextView addGreenSheetRow(LinearLayout parent, String label, String value, final int greenColor) {
        final int divX = dp(66);
        LinearLayout row = new LinearLayout(this) {
            private final Paint divPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int unconstrainedHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
                super.onMeasure(widthMeasureSpec, unconstrainedHeightSpec);
                int maxH = getMeasuredHeight();
                int padH = getPaddingTop() + getPaddingBottom();
                for (int i = 0; i < getChildCount(); i++) {
                    View c = getChildAt(i);
                    if (c == null || c.getVisibility() == View.GONE) continue;
                    LayoutParams lp = (LayoutParams) c.getLayoutParams();
                    int topM = (lp != null) ? lp.topMargin : 0;
                    int botM = (lp != null) ? lp.bottomMargin : 0;
                    int ch = padH + c.getMeasuredHeight() + topM + botM;
                    if (ch > maxH) maxH = ch;
                }
                if (maxH > getMeasuredHeight()) {
                    setMeasuredDimension(getMeasuredWidth(), maxH);
                }
            }
            @Override
            protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                divPaint.setColor(greenColor);
                divPaint.setStrokeWidth(Math.max(1f, dp(0.8f)));
                canvas.drawLine(divX, 0, divX, getHeight(), divPaint);
            }
        };
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView lTv = new TextView(this);
        lTv.setText(label);
        lTv.setTextSize(11.5f);
        lTv.setTextColor(mModel.customTextColor != 0 ? mModel.customTextColor : 0xFFE0F2F1);
        lTv.setPadding(dp(6), dp(3.5f), dp(4), dp(3.5f));
        row.addView(lTv, new LinearLayout.LayoutParams(divX, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView vTv = new TextView(this);
        vTv.setText(value);
        vTv.setTextSize(11.5f);
        vTv.setSingleLine(false);
        vTv.setTextColor(mModel.getStampTextColor(0xFFFFFFFF));
        vTv.setPadding(dp(6), dp(3.5f), dp(6), dp(3.5f));
        row.addView(vTv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        parent.addView(row);
        addGreenSheetDivider(parent, greenColor);
        return vTv;
    }

    private void updateClockTexts() {
        Date now = new Date();
        String activeId = (mModel.activeTemplate != null) ? mModel.activeTemplate.id : "34";
        if (mLiveBigClockTv != null) {
            Typeface tf = (mModel.clockFontIndex == 1) ? mFontSegment
                    : ((mModel.clockFontIndex == 2) ? mFontMono : mFontBebas);
            mLiveBigClockTv.setTypeface(tf, Typeface.BOLD);
            String clockStr = new SimpleDateFormat(mModel.getClockPattern(), Locale.US).format(now);
            mLiveBigClockTv.setText(clockStr);

            // Auto-size big clock when seconds / AM-PM are active so adjacent date/map columns never get pushed off-screen
            String id = activeId;
            boolean hasSide = mModel.showMap || mModel.showQrCode || ("gps_compass".equals(id) && mModel.showCompass);
            float targetSp = 0f;
            if ("34".equals(id) || "map01".equals(id) || id.startsWith("gps_")) {
                if (clockStr.length() > 8) {
                    targetSp = hasSide ? 18.5f : 24f;
                } else if (clockStr.length() > 5) {
                    targetSp = hasSide ? 21.5f : 28f;
                } else {
                    targetSp = hasSide ? 26f : 34f;
                }
            } else if ("43".equals(id) && clockStr.length() > 8) {
                targetSp = 21f;
            } else if ("21".equals(id) && clockStr.length() > 8) {
                targetSp = 19.5f;
            }
            if (targetSp > 0f) {
                float targetPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, targetSp, getResources().getDisplayMetrics());
                if (Math.abs(mLiveBigClockTv.getTextSize() - targetPx) > 0.5f) {
                    mLiveBigClockTv.setTextSize(targetSp);
                }
            }
        }
        if (mLiveDateTv != null) {
            String effectivePattern = mModel.getEffectiveDatePattern(mDatePattern);
            mLiveDateTv.setText(new SimpleDateFormat(effectivePattern, Locale.US).format(now));
        }
        if (mLiveWeatherTv != null) {
            String day = new SimpleDateFormat("EEEE", Locale.US).format(now);
            mLiveWeatherTv.setText(mModel.showWeather ? (day + "  " + mModel.weatherLine) : day);
        }
        if (mGridLevelerView != null) {
            mGridLevelerView.invalidate();
        }
    }

    private boolean isTouchInsideView(View target, float rawX, float rawY) {
        if (target == null || target.getVisibility() != View.VISIBLE || !target.isAttachedToWindow()) {
            return false;
        }
        int[] loc = new int[2];
        target.getLocationOnScreen(loc);
        float scale = (mWatermarkCardContainer != null) ? mWatermarkCardContainer.getScaleX() : 1f;
        float w = target.getWidth() * scale;
        float h = target.getHeight() * scale;
        int pad = dp(6);
        return rawX >= (loc[0] - pad) && rawX <= (loc[0] + w + pad)
                && rawY >= (loc[1] - pad) && rawY <= (loc[1] + h + pad);
    }

    private void setupDraggableAndClickableWatermark(final View wmView) {
        wmView.setOnTouchListener(new View.OnTouchListener() {
            private float startDragX, startDragY;
            private float downRawX, downRawY;
            private boolean dragged;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startDragX = mStampDragOffsetX;
                        startDragY = mStampDragOffsetY;
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        dragged = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float moveX = Math.abs(event.getRawX() - downRawX);
                        float moveY = Math.abs(event.getRawY() - downRawY);
                        if (moveX > dp(6) || moveY > dp(6)) {
                            dragged = true;
                            mStampDragOffsetX = startDragX + (event.getRawX() - downRawX);
                            mStampDragOffsetY = startDragY + (event.getRawY() - downRawY);
                            applyWatermarkScreenPositionImmediate();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!dragged) {
                            final Runnable rebuildCb = new Runnable() {
                                @Override
                                public void run() {
                                    rebuildWatermarkOverlay();
                                }
                            };
                            if (isTouchInsideView(mActiveStampQrWidget, event.getRawX(), event.getRawY())) {
                                OriginalDialogs.showQrCodeGoogleMapsDialog(MainActivity.this, mModel, rebuildCb);
                            } else if (isTouchInsideView(mActiveStampMapWidget, event.getRawX(), event.getRawY())) {
                                OriginalDialogs.showInteractiveGpsMapDialog(MainActivity.this, mModel, rebuildCb);
                            } else {
                                OriginalDialogs.showEditStampSheet(MainActivity.this, mModel, rebuildCb);
                            }
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void updateZoomPillsUI() {
        float[] zoomVals = new float[]{2.0f, 1.0f, 0.6f};
        String[] baseLabels = new String[]{"2", "1.0", ".6"};
        int activeIdx = 2; // default .6
        if (mModel.zoomLevel >= 1.45f) {
            activeIdx = 0; // 2x
        } else if (mModel.zoomLevel >= 0.80f) {
            activeIdx = 1; // 1.0x
        }
        for (int i = 0; i < 3; i++) {
            if (mZoomPills[i] == null) continue;
            boolean sel = (i == activeIdx);
            if (sel && Math.abs(mModel.zoomLevel - zoomVals[i]) >= 0.08f) {
                mZoomPills[i].setText(String.format(Locale.US, "%.1fx", mModel.zoomLevel));
            } else {
                mZoomPills[i].setText(sel ? (baseLabels[i] + "x") : (i == 1 ? "1x" : baseLabels[i]));
            }
            mZoomPills[i].setTextColor(CupertinoUi.BG_WHITE);
            mZoomPills[i].setBackground(roundedRect(
                    sel ? 0xCC111827 : 0x8C000000,
                    17,
                    dp(sel ? 2f : 1f),
                    sel ? CupertinoUi.BG_WHITE : 0xBFFFFFFF));
        }
    }

    private void updateModeTabsUI() {
        int activeTabIdx = mModel.cameraMode + 1; // 0(Video)->1, 1(Photo)->2, 2(Clock)->3
        for (int i = 0; i < 5; i++) {
            if (mModeTabs[i] == null) continue;
            boolean sel = (i == activeTabIdx);
            mModeTabs[i].setTypeface(Typeface.DEFAULT_BOLD);
            mModeTabs[i].setTextColor(sel ? CupertinoUi.INK_PRIMARY : CupertinoUi.INK_MUTED);
            if (mModeDots[i] != null) {
                mModeDots[i].setVisibility(sel ? View.VISIBLE : View.INVISIBLE);
            }
        }

        boolean recActive = (mIsRecordingVideo && mModel.cameraMode == 0);
        if (mModeRow != null && mRecordTopPill != null) {
            mModeRow.setVisibility(recActive ? View.GONE : View.VISIBLE);
            mRecordTopPill.setVisibility(recActive ? View.VISIBLE : View.GONE);
        }

        if (mNormalActionBar != null && mAttendActionBar != null && mVideoRecordingActionBar != null) {
            if (recActive) {
                mNormalActionBar.setVisibility(View.GONE);
                mAttendActionBar.setVisibility(View.GONE);
                mVideoRecordingActionBar.setVisibility(View.VISIBLE);
            } else if (mModel.cameraMode == 2) {
                mNormalActionBar.setVisibility(View.GONE);
                mAttendActionBar.setVisibility(View.VISIBLE);
                mVideoRecordingActionBar.setVisibility(View.GONE);
            } else {
                mNormalActionBar.setVisibility(View.VISIBLE);
                mAttendActionBar.setVisibility(View.GONE);
                mVideoRecordingActionBar.setVisibility(View.GONE);
            }
        }

        if (mShootIv != null) {
            if (mModel.cameraMode == 0) {
                mShootIv.setImageResource(R.drawable.cam_shoot_video);
            } else {
                mShootIv.setImageResource(R.drawable.ic_shutter_photo_white_ring);
            }
        }
    }

    private void applyAspectRatioLayout() {
        if (mRootLayout == null || mCenterHost == null || mViewfinderContainer == null) return;
        int rootW = mRootLayout.getWidth();
        int rootH = mRootLayout.getHeight();
        if (rootW <= 0 || rootH <= 0) return;

        int topH = dp(52);
        int insetH = mRootLayout.getPaddingTop() + mRootLayout.getPaddingBottom();
        int fullCenterH = (mCenterHost.getHeight() > 0)
                ? mCenterHost.getHeight()
                : Math.max(dp(320), rootH - insetH - topH);

        LinearLayout.LayoutParams chLp = (LinearLayout.LayoutParams) mCenterHost.getLayoutParams();
        if (chLp.height != 0 || chLp.weight != 1f) {
            chLp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            chLp.height = 0;
            chLp.weight = 1f;
            mCenterHost.setLayoutParams(chLp);
        }

        int targetVfW = rootW;
        int targetVfH;
        if (mModel.aspectRatioMode == 2) {
            // 1:1 Square flush above Cupertino white dock
            targetVfH = Math.min(fullCenterH, rootW);
        } else if (mModel.aspectRatioMode == 0) {
            // 4:3 Standard flush above Cupertino white dock
            targetVfH = Math.min(fullCenterH, Math.round(rootW * 4f / 3f));
        } else {
            // 16:9 or Full Screen (Default matching PROTOTYPE2)
            targetVfH = fullCenterH;
        }

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) mViewfinderContainer.getLayoutParams();
        int targetGravity = (mModel.aspectRatioMode == 3 || mModel.aspectRatioMode == 1)
                ? Gravity.FILL : (Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        if (lp.width != targetVfW || lp.height != targetVfH || lp.gravity != targetGravity) {
            lp.width = targetVfW;
            lp.height = targetVfH;
            lp.gravity = targetGravity;
            mViewfinderContainer.setLayoutParams(lp);
        }

        rebuildWatermarkOverlay();
        configureTextureViewTransform(targetVfW, targetVfH);
        if (mGridLevelerView != null) mGridLevelerView.invalidate();
    }

    private void configureTextureViewTransform(int viewWidth, int viewHeight) {
        if (mTextureView == null || viewWidth <= 0 || viewHeight <= 0) return;
        int uprightBufW = Math.min(mPreviewBufferWidth, mPreviewBufferHeight);
        int uprightBufH = Math.max(mPreviewBufferWidth, mPreviewBufferHeight);
        if (uprightBufW <= 0 || uprightBufH <= 0) return;

        float bufferRatio = (float) uprightBufH / (float) uprightBufW;
        float viewRatio = (float) viewHeight / (float) viewWidth;

        android.graphics.Matrix matrix = new android.graphics.Matrix();
        float centerX = viewWidth / 2f;
        float centerY = viewHeight / 2f;
        if (Math.abs(viewRatio - bufferRatio) < 0.01f) {
            matrix.reset();
        } else if (viewRatio > bufferRatio) {
            float scaleX = viewRatio / bufferRatio;
            matrix.postScale(scaleX, 1.0f, centerX, centerY);
        } else {
            float scaleY = bufferRatio / viewRatio;
            matrix.postScale(1.0f, scaleY, centerX, centerY);
        }
        mTextureView.setTransform(matrix);
    }

    private boolean drawUnstretchedCameraFrame(Canvas destCanvas, int targetW, int targetH) {
        if (mTextureView == null || !mTextureView.isAvailable()) return false;
        Bitmap raw = mTextureView.getBitmap(targetW, targetH);
        if (raw == null) return false;
        try {
            int uprightBufW = Math.min(mPreviewBufferWidth, mPreviewBufferHeight);
            int uprightBufH = Math.max(mPreviewBufferWidth, mPreviewBufferHeight);
            float bufferRatio = (uprightBufW > 0 && uprightBufH > 0)
                    ? ((float) uprightBufH / (float) uprightBufW) : (4f / 3f);
            float targetRatio = (float) targetH / (float) Math.max(1, targetW);

            mCameraDrawMatrix.reset();
            float cx = targetW / 2f;
            float cy = targetH / 2f;
            if (Math.abs(targetRatio - bufferRatio) >= 0.01f) {
                if (targetRatio > bufferRatio) {
                    mCameraDrawMatrix.postScale(targetRatio / bufferRatio, 1.0f, cx, cy);
                } else {
                    mCameraDrawMatrix.postScale(1.0f, bufferRatio / targetRatio, cx, cy);
                }
            }
            destCanvas.drawBitmap(raw, mCameraDrawMatrix, mCameraDrawPaint);
            return true;
        } finally {
            if (!raw.isRecycled()) {
                raw.recycle();
            }
        }
    }

    // =========================================================================================
    // SHUTTER DISPATCHER: VIDEO RECORDING (MODE 0), PHOTO (MODE 1), ATTENDANCE (MODE 2)
    // =========================================================================================
    private void onShutterButtonClicked() {
        if (mCountdownActive) return;

        FirebaseAnalyticsManager.logButtonClick("btn_shutter", "mode", String.valueOf(mModel.cameraMode));
        FirebaseAnalyticsManager.logCameraCapture(
            mModel.cameraMode == 0 ? "video" : (mModel.cameraMode == 2 ? "attendance" : "photo"),
            mModel.resolutionLabel != null ? mModel.resolutionLabel : "FHD 1080P",
            String.valueOf(mModel.aspectRatioMode),
            mModel.activeTemplate != null ? mModel.activeTemplate.name : "Watermark"
        );
        AppPerformanceAndMemoryTracker.recordTaskEvent("camera_shutter", "capture", "mode_" + mModel.cameraMode, getTaskId());
        AppPerformanceAndMemoryTracker.recordMemorySnapshot("camera_capture_mode_" + mModel.cameraMode);

        if (mModel.cameraMode == 0) {
            if (!mIsRecordingVideo) {
                startVideoRecording();
            } else {
                stopVideoRecording();
            }
            return;
        }

        if (mModel.timerSeconds > 0) {
            mCountdownActive = true;
            runCountdownStep(mModel.timerSeconds);
        } else {
            captureWatermarkedPhoto();
        }
    }

    private void runCountdownStep(final int remaining) {
        if (!mCountdownActive || isFinishing()) {
            return;
        }
        if (remaining <= 0) {
            mCountdownActive = false;
            if (mTimerCountdownTv != null) mTimerCountdownTv.setVisibility(View.GONE);
            captureWatermarkedPhoto();
            return;
        }
        if (mTimerCountdownTv != null) {
            mTimerCountdownTv.setVisibility(View.VISIBLE);
            mTimerCountdownTv.setText(String.valueOf(remaining));
        }
        mUiHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                runCountdownStep(remaining - 1);
            }
        }, 1000);
    }

    private Bitmap captureFastWatermarkedVideoFrame() {
        try {
            int outW = 720;
            int outH = 960;
            Bitmap frame = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(frame);

            if (!drawUnstretchedCameraFrame(c, outW, outH)) {
                c.drawColor(0xFF000000);
            }

            if (mViewfinderContainer != null && mWatermarkCardContainer != null) {
                int vw = Math.max(1, mViewfinderContainer.getWidth());
                int vh = Math.max(1, mViewfinderContainer.getHeight());
                float sx = (float) outW / vw;

                c.save();
                c.scale(sx, sx);
                int virtW = vw;
                int virtH = Math.round(outH / sx);

                int cardW = mWatermarkCardContainer.getWidth();
                int cardH = mWatermarkCardContainer.getHeight();
                int pbW = (mPhotoByBadgeContainer != null) ? mPhotoByBadgeContainer.getWidth() : dp(64);
                int pbH = (mPhotoByBadgeContainer != null) ? mPhotoByBadgeContainer.getHeight() : dp(28);
                float s = mWatermarkCardContainer.getScaleX();
                float scaledW = cardW * s;
                float scaledH = cardH * s;

                boolean rightAnchored = (mModel.stampPositionIndex == 1 || mModel.stampPositionIndex == 3);
                boolean topAnchored = (mModel.stampPositionIndex == 2 || mModel.stampPositionIndex == 3);
                float baseWmX = rightAnchored ? (virtW - scaledW - dp(6)) : dp(6);
                float baseWmY = topAnchored ? dp(6) : (virtH - scaledH - dp(6));
                float wmX = clampFloat(baseWmX + mStampDragOffsetX, dp(4), virtW - scaledW - dp(4));
                float wmY = clampFloat(baseWmY + mStampDragOffsetY, dp(4), virtH - scaledH - dp(4));

                c.save();
                c.translate(wmX, wmY);
                c.scale(s, s, 0f, 0f);
                mWatermarkCardContainer.draw(c);
                c.restore();

                if (mTopLeftMapWidget != null && mTopLeftMapWidget.getVisibility() == View.VISIBLE) {
                    int mw = mTopLeftMapWidget.getWidth() > 0 ? mTopLeftMapWidget.getWidth() : dp(94);
                    int mh = mTopLeftMapWidget.getHeight() > 0 ? mTopLeftMapWidget.getHeight() : dp(94);
                    float mx = (mModel.stampPositionIndex == 2) ? (virtW - mw - dp(10)) : dp(10);
                    float my = dp(10);
                    c.save();
                    c.translate(mx, my);
                    OriginalDialogs.drawGoogleMapThumbnailCanvas(c, MainActivity.this, mw, mh, 6f, mModel);
                    c.restore();
                }

                if (mPhotoByBadgeContainer != null && mPhotoByBadgeContainer.getVisibility() == View.VISIBLE) {
                    float pbX = (mModel.stampPositionIndex == 1) ? dp(6) : (virtW - pbW - dp(6));
                    float pbY = virtH - pbH - dp(6);
                    c.save();
                    c.translate(pbX, pbY);
                    mPhotoByBadgeContainer.draw(c);
                    c.restore();
                }

                if (mModel.showPhotoCode) {
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                    p.setColor(0xDDFFFFFF);
                    p.setTextSize(dp(11));
                    p.setTypeface(mFontMono);
                    p.setShadowLayer(3f, 0f, 1f, 0xCC000000);
                    c.save();
                    c.translate(virtW - dp(10), virtH - pbH - dp(16));
                    c.rotate(-90f);
                    c.drawText("Photo Code: " + mModel.currentPhotoCode, 0, 0, p);
                    c.restore();
                }
                c.restore();
            }

            return frame;
        } catch (Throwable t) {
            return null;
        }
    }

    private void startVideoRecording() {
        if (mIsRecordingVideo) return;
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                && !mPendingVideoStartAfterMicPermission) {
            mPendingVideoStartAfterMicPermission = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 102);
            return;
        }
        mPendingVideoStartAfterMicPermission = false;
        startVideoRecordingInternal();
    }

    private void startVideoRecordingInternal() {
        if (mIsRecordingVideo) return;
        File dir = new File(getFilesDir(), "timenow_photos");
        if (!dir.exists()) dir.mkdirs();
        mVideoStartTimeMs = System.currentTimeMillis();
        mCurrentVideoFile = new File(dir, "TN_VID_" + mVideoStartTimeMs + ".mp4");
        if (!mVideoRecorderEngine.start(this, mCurrentVideoFile, 720, 960)) {
            Toast.makeText(this, "Unable to initialize video recorder", Toast.LENGTH_SHORT).show();
            return;
        }
        mIsRecordingVideo = true;
        if (!mVideoAdSuppressed) {
            mVideoAdSuppressed = true;
            AdsManager.pushAdSuppression();
        }
        if (mRecordDurationTv != null) {
            mRecordDurationTv.setText("00:01");
        }
        updateModeTabsUI();
        mUiHandler.removeCallbacks(mVideoFrameSampler);
        mUiHandler.post(mVideoFrameSampler);
    }

    private void stopVideoRecording() {
        if (!mIsRecordingVideo) return;
        mIsRecordingVideo = false;
        if (mVideoAdSuppressed) {
            mVideoAdSuppressed = false;
            AdsManager.popAdSuppression();
        }
        mUiHandler.removeCallbacks(mVideoFrameSampler);
        Bitmap lastFrame = captureFastWatermarkedVideoFrame();
        if (lastFrame != null) {
            mVideoRecorderEngine.submitFrame(lastFrame);
        }
        playShutterSound();
        updateModeTabsUI();

        mVideoRecorderEngine.stop(new VideoRecorderEngine.CompletionCallback() {
            @Override
            public void onRecordingSaved(final File mp4File, final Bitmap previewThumb, final int durationSec) {
                if (isFinishing() || isDestroyed()) {
                    if (previewThumb != null && !previewThumb.isRecycled()) previewThumb.recycle();
                    return;
                }
                if (previewThumb != null) {
                    WatermarkModel.CapturedPhoto saved = mModel.saveCapturedVideo(
                            MainActivity.this, previewThumb, mp4File, durationSec);
                    if (saved != null && mPreviewThumbIv != null) {
                        mPreviewThumbIv.setImageBitmap(previewThumb);
                        mAntiCodeVerticalTv.setText("Photo Code: " + mModel.currentPhotoCode);
                    }
                }
                exportRecordedMp4InBackground(mp4File);
                AdsManager.onMediaSaved(MainActivity.this, null);
            }

            @Override
            public void onRecordingFailed(String errorMsg) {
                Log.w("MainActivity", "Video recording failed: " + errorMsg);
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(MainActivity.this, "Video save failed: " + errorMsg, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void exportRecordedMp4InBackground(final File mp4File) {
        if (mp4File == null || !mp4File.exists() || mp4File.length() <= 0) {
            return;
        }
        mIoExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    WatermarkModel.exportVideoToSystemMediaStore(
                            MainActivity.this, mp4File, "TimeNow_VID_" + System.currentTimeMillis() + ".mp4");
                } catch (Throwable t) {
                    Log.w("MainActivity", "Export MP4 warning: " + t.getMessage(), t);
                }
            }
        });
    }

    private Bitmap renderCurrentCompositeBitmap(int w, int h, Bitmap customBaseBmp) {
        Bitmap baseBmp = customBaseBmp;
        if (baseBmp == null) {
            baseBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas cleanCanvas = new Canvas(baseBmp);
            if (!drawUnstretchedCameraFrame(cleanCanvas, w, h)) {
                cleanCanvas.drawColor(0xFF000000);
            }
        }
        Bitmap compositeBmp = baseBmp.copy(Bitmap.Config.ARGB_8888, true);
        Canvas compCanvas = new Canvas(compositeBmp);

        int cardW = mWatermarkCardContainer.getWidth();
        int cardH = mWatermarkCardContainer.getHeight();
        int pbW = (mPhotoByBadgeContainer != null) ? mPhotoByBadgeContainer.getWidth() : dp(64);
        int pbH = (mPhotoByBadgeContainer != null) ? mPhotoByBadgeContainer.getHeight() : dp(28);

        float maxAvailW = Math.max(dp(180), w - pbW - dp(24));
        float maxAvailH = Math.max(dp(140), h - dp(24));
        float s = mModel.stampScale;
        if (cardW > 0 && cardW * s > maxAvailW) {
            s = Math.min(s, maxAvailW / (float) cardW);
        }
        if (cardH > 0 && cardH * s > maxAvailH) {
            s = Math.min(s, maxAvailH / (float) cardH);
        }

        float scaledW = cardW * s;
        float scaledH = cardH * s;
        boolean rightAnchored = (mModel.stampPositionIndex == 1 || mModel.stampPositionIndex == 3);
        boolean topAnchored = (mModel.stampPositionIndex == 2 || mModel.stampPositionIndex == 3);

        // Flush at bottom-left by default ("mặc định căn lề trái sát chân ảnh"),
        // plus user drag offset (mStampDragOffsetX, mStampDragOffsetY) so dragged stamp bakes at the moved position!
        float baseWmX = rightAnchored ? (w - scaledW - dp(8)) : dp(8);
        float baseWmY = topAnchored ? dp(8) : (h - scaledH - dp(6));
        float dragOutX = mStampDragOffsetX;
        float dragOutY = mStampDragOffsetY;
        if (mDeviceOrientationDeg == 270) {
            dragOutX = mStampDragOffsetY;
            dragOutY = -mStampDragOffsetX;
        } else if (mDeviceOrientationDeg == 90) {
            dragOutX = -mStampDragOffsetY;
            dragOutY = mStampDragOffsetX;
        }
        float wmX = clampFloat(baseWmX + dragOutX, dp(4), w - scaledW - dp(4));
        float wmY = clampFloat(baseWmY + dragOutY, dp(4), h - scaledH - dp(4));

        compCanvas.save();
        compCanvas.translate(wmX, wmY);
        compCanvas.scale(s, s, 0f, 0f);
        mWatermarkCardContainer.draw(compCanvas);
        compCanvas.restore();

        if (mTopLeftMapWidget != null && mTopLeftMapWidget.getVisibility() == View.VISIBLE) {
            int mw = mTopLeftMapWidget.getWidth() > 0 ? mTopLeftMapWidget.getWidth() : dp(94);
            int mh = mTopLeftMapWidget.getHeight() > 0 ? mTopLeftMapWidget.getHeight() : dp(94);
            float mx = (mModel.stampPositionIndex == 2) ? (w - mw - dp(10)) : dp(10);
            float my = dp(10);
            compCanvas.save();
            compCanvas.translate(mx, my);
            OriginalDialogs.drawGoogleMapThumbnailCanvas(compCanvas, this, mw, mh, 6f, mModel);
            compCanvas.restore();
        }

        // Flush at bottom-right ("Photo by Time Now: Hiện thị và đóng sát chân bức ảnh căn lề phải")
        if (mPhotoByBadgeContainer != null && mPhotoByBadgeContainer.getVisibility() == View.VISIBLE) {
            float pbX = (mModel.stampPositionIndex == 1) ? dp(8) : (w - pbW - dp(8));
            float pbY = h - pbH - dp(6);
            compCanvas.save();
            compCanvas.translate(pbX, pbY);
            mPhotoByBadgeContainer.draw(compCanvas);
            compCanvas.restore();
        }

        if (mModel.showPhotoCode) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xDDFFFFFF);
            p.setTextSize(dp(11));
            p.setTypeface(mFontMono);
            p.setShadowLayer(3f, 0f, 1f, 0xCC000000);
            compCanvas.save();
            compCanvas.translate(w - dp(10), h - pbH - dp(18));
            compCanvas.rotate(-90f);
            compCanvas.drawText("Photo Code: " + mModel.currentPhotoCode, 0, 0, p);
            compCanvas.restore();
        }
        return compositeBmp;
    }

    private void captureWatermarkedPhoto() {
        playShutterSound();

        mShutterFlashView.setAlpha(0.85f);
        mShutterFlashView.animate().alpha(0f).setDuration(220).start();

        int portW = Math.max(720, mViewfinderContainer.getWidth());
        boolean isFullVf = (mModel.aspectRatioMode == 3 || mModel.aspectRatioMode == 1);
        int rawVfH = Math.max(960, mViewfinderContainer.getHeight());
        int portH = isFullVf ? Math.max(960, rawVfH - dp(164)) : rawVfH;

        Bitmap rawPortraitBmp = Bitmap.createBitmap(portW, portH, Bitmap.Config.ARGB_8888);
        Canvas cleanCanvas = new Canvas(rawPortraitBmp);

        if (!drawUnstretchedCameraFrame(cleanCanvas, portW, portH)) {
            cleanCanvas.drawColor(0xFF000000);
        }

        Bitmap cleanBmp = rawPortraitBmp;
        if (mDeviceOrientationDeg == 270 || mDeviceOrientationDeg == 90) {
            // Rotate captured photo into upright Landscape so width > height
            // and stamp is baked horizontally at bottom-left & Photo by Time Now at bottom-right!
            android.graphics.Matrix rotM = new android.graphics.Matrix();
            rotM.postRotate(mDeviceOrientationDeg == 270 ? -90f : 90f);
            cleanBmp = Bitmap.createBitmap(rawPortraitBmp, 0, 0, portW, portH, rotM, true);
        }

        Bitmap compositeBmp = renderCurrentCompositeBitmap(cleanBmp.getWidth(), cleanBmp.getHeight(), cleanBmp);

        WatermarkModel.CapturedPhoto saved = mModel.saveCapturedPhoto(this, compositeBmp, cleanBmp);
        if (saved != null && mPreviewThumbIv != null) {
            com.nextai.camera.notifications.WorkNotificationAnalytics.logPhotoCapturedIfAttributed(
                    this, mModel.activeTemplate != null ? mModel.activeTemplate.name : "Time&Location");
            mPreviewThumbIv.setImageBitmap(compositeBmp);
            mAntiCodeVerticalTv.setText("Photo Code: " + mModel.currentPhotoCode);
            if (!mShownSessionRatePopup && mModel.capturedPhotos.size() >= 2) {
                mShownSessionRatePopup = true;
                mUiHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!isFinishing()) {
                            OriginalDialogs.showRateUsGooglePlayDialog(MainActivity.this, mModel);
                        }
                    }
                }, 600);
            } else {
                AdsManager.onMediaSaved(this, null);
            }
        }
    }

    private void playShutterSound() {
        if (!mModel.shutterSoundEnabled) return;
        try {
            MediaPlayer mp = MediaPlayer.create(this, R.raw.camera);
            if (mp != null) {
                mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    @Override
                    public void onCompletion(MediaPlayer player) {
                        player.release();
                    }
                });
                mp.start();
            }
        } catch (Throwable soundErr) {
            Log.w("MainActivity", "Shutter sound playback warning: " + soundErr.getMessage());
        }
    }

    // =================================================================================
    // LIVE HARDWARE CAMERA2 ENGINE
    // =================================================================================
    private void requestCameraAndLocationPermissions() {
        if (Build.VERSION.SDK_INT < 23) return;
        java.util.List<String> needed = new java.util.ArrayList<String>();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA);
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO);
        }
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
            needed.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!needed.isEmpty()) {
            requestPermissions(needed.toArray(new String[0]), 101);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 102) {
            boolean micGranted = grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            mPendingVideoStartAfterMicPermission = false;
            if (!micGranted) {
                Toast.makeText(this, "Microphone permission denied — recording video without audio", Toast.LENGTH_SHORT).show();
            }
            startVideoRecordingInternal();
            return;
        }
        openCameraHardware();
        initLiveGpsListener();
        com.nextai.camera.notifications.WorkNotificationScheduler.ensureScheduled(this);
    }

    private void openCameraHardware() {
        if (mTextureView == null || !mTextureView.isAvailable()) return;
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        try {
            CameraManager mgr = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (mgr == null) return;
            String selectedCamId = null;
            int targetFacing = mUseFrontCamera ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK;
            for (String id : mgr.getCameraIdList()) {
                CameraCharacteristics cc = mgr.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == targetFacing) {
                    selectedCamId = id;
                    extractCameraCharacteristics(cc);
                    break;
                }
            }
            if (selectedCamId == null && mgr.getCameraIdList().length > 0) {
                selectedCamId = mgr.getCameraIdList()[0];
                extractCameraCharacteristics(mgr.getCameraCharacteristics(selectedCamId));
            }
            if (selectedCamId == null) return;

            mgr.openCamera(selectedCamId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice camera) {
                    mCameraDevice = camera;
                    startCameraPreviewSession();
                }
                @Override
                public void onDisconnected(CameraDevice camera) {
                    camera.close();
                    mCameraDevice = null;
                }
                @Override
                public void onError(CameraDevice camera, int error) {
                    camera.close();
                    mCameraDevice = null;
                }
            }, mUiHandler);
        } catch (Throwable camErr) {
            Log.w("MainActivity", "openCameraHardware warning: " + camErr.getMessage());
        }
    }

    private void extractCameraCharacteristics(CameraCharacteristics cc) {
        if (cc == null) return;
        mSensorActiveArraySize = cc.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
        Float maxDig = cc.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
        mMinHardwareZoomRatio = 1.0f;
        mMaxHardwareZoomRatio = (maxDig != null && maxDig > 1.0f) ? maxDig : 8.0f;
        mSupportsZoomRatioRange = false;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                android.util.Range<Float> zRange = cc.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
                if (zRange != null) {
                    mSupportsZoomRatioRange = true;
                    if (zRange.getLower() != null && zRange.getLower() > 0f) {
                        mMinHardwareZoomRatio = zRange.getLower();
                    }
                    if (zRange.getUpper() != null && zRange.getUpper() > 1.0f) {
                        mMaxHardwareZoomRatio = zRange.getUpper();
                    }
                }
            } catch (Throwable zoomErr) {
                Log.w("MainActivity", "Zoom ratio range unavailable: " + zoomErr.getMessage());
            }
        }
        selectOptimalPreviewSize(cc);
    }

    private float computeHardwareZoomRatio(float uiZoomLevel) {
        float z = clampFloat(uiZoomLevel, 0.6f, 4.0f);
        if (mMinHardwareZoomRatio <= 0.75f) {
            // Device logical camera natively supports optical ultra-wide (< 1.0f)
            float minOpt = Math.max(mMinHardwareZoomRatio, 0.6f);
            if (z <= 0.6f) return minOpt;
            if (z < 1.0f) {
                return minOpt + ((z - 0.6f) / 0.4f) * (1.0f - minOpt);
            }
            return clampFloat(z, 1.0f, mMaxHardwareZoomRatio);
        }
        // Standard camera sensor where hardware min zoom is 1.0f (e.g. Samsung Galaxy A07):
        // Map .6 (0.6f) -> 1.00f (full uncropped sensor, widest view)
        // Map 1.0x (1.0f) -> 1.45f (distinct 1x standard crop)
        // Map 2x (2.0f) -> 2.60f (distinct 2x telephoto crop)
        float hwZoom;
        if (z <= 0.6f) {
            hwZoom = 1.00f;
        } else if (z <= 1.0f) {
            hwZoom = 1.00f + ((z - 0.6f) / 0.4f) * 0.45f;
        } else if (z <= 2.0f) {
            hwZoom = 1.45f + (z - 1.0f) * 1.15f;
        } else {
            hwZoom = 2.60f + (z - 2.0f) * 1.10f;
        }
        return clampFloat(hwZoom, 1.00f, Math.max(2.0f, mMaxHardwareZoomRatio));
    }

    private void selectOptimalPreviewSize(CameraCharacteristics cc) {
        try {
            android.hardware.camera2.params.StreamConfigurationMap map =
                    cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if (map == null) return;
            android.util.Size[] sizes = map.getOutputSizes(SurfaceTexture.class);
            if (sizes == null || sizes.length == 0) return;

            android.util.Size best4x3 = null;
            long best4x3Area = 0;
            android.util.Size bestFallback = null;
            long bestFallbackArea = 0;

            for (android.util.Size s : sizes) {
                int w = s.getWidth();
                int h = s.getHeight();
                if (w > 1920 || h > 1920) continue;
                long area = (long) w * (long) h;
                float ratio = (float) Math.max(w, h) / (float) Math.max(1, Math.min(w, h));
                if (Math.abs(ratio - (4f / 3f)) < 0.03f) {
                    if (area > best4x3Area) {
                        best4x3Area = area;
                        best4x3 = s;
                    }
                }
                if (area > bestFallbackArea) {
                    bestFallbackArea = area;
                    bestFallback = s;
                }
            }

            android.util.Size chosen = (best4x3 != null) ? best4x3 : (bestFallback != null ? bestFallback : sizes[0]);
            mPreviewBufferWidth = chosen.getWidth();
            mPreviewBufferHeight = chosen.getHeight();
        } catch (Throwable sizeErr) {
            Log.w("MainActivity", "selectOptimalPreviewSize warning: " + sizeErr.getMessage());
        }
    }

    private void startCameraPreviewSession() {
        if (mCameraDevice == null || mTextureView == null || !mTextureView.isAvailable()) return;
        try {
            SurfaceTexture st = mTextureView.getSurfaceTexture();
            if (st == null) return;
            st.setDefaultBufferSize(mPreviewBufferWidth, mPreviewBufferHeight);
            configureTextureViewTransform(mTextureView.getWidth(), mTextureView.getHeight());
            if (mPreviewSurface != null) {
                try {
                    mPreviewSurface.release();
                } catch (Throwable surfErr) {
                    Log.w("MainActivity", "Preview surface release warning: " + surfErr.getMessage());
                }
            }
            mPreviewSurface = new Surface(st);

            mPreviewRequestBuilder = mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            mPreviewRequestBuilder.addTarget(mPreviewSurface);
            mPreviewRequestBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);

            mCameraDevice.createCaptureSession(Arrays.asList(mPreviewSurface), new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession session) {
                    mCaptureSession = session;
                    updateCameraPreviewSession();
                }
                @Override
                public void onConfigureFailed(CameraCaptureSession session) {
                    Log.w("MainActivity", "Camera capture session configuration failed");
                }
            }, mUiHandler);
        } catch (Throwable sessionErr) {
            Log.w("MainActivity", "startCameraPreviewSession warning: " + sessionErr.getMessage());
        }
    }

    private void updateCameraPreviewSession() {
        if (mCaptureSession == null || mCameraDevice == null) return;
        try {
            if (mPreviewSurface != null && mPreviewSurface.isValid()) {
                mPreviewRequestBuilder = mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                mPreviewRequestBuilder.addTarget(mPreviewSurface);
            }
            if (mPreviewRequestBuilder == null) return;

            mPreviewRequestBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            mPreviewRequestBuilder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
            mPreviewRequestBuilder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO);

            if (mModel.flashMode == 2) {
                mPreviewRequestBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH);
            } else {
                mPreviewRequestBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF);
            }

            float hwZoom = computeHardwareZoomRatio(mModel.zoomLevel);

            if (mSensorActiveArraySize != null) {
                int arrayLeft = mSensorActiveArraySize.left;
                int arrayTop = mSensorActiveArraySize.top;
                int w = mSensorActiveArraySize.width();
                int h = mSensorActiveArraySize.height();

                if (Build.VERSION.SDK_INT >= 30 && mSupportsZoomRatioRange && hwZoom < 1.0f) {
                    Rect fullRect = new Rect(arrayLeft, arrayTop, arrayLeft + w, arrayTop + h);
                    mPreviewRequestBuilder.set(CaptureRequest.SCALER_CROP_REGION, fullRect);
                    mPreviewRequestBuilder.set(CaptureRequest.CONTROL_ZOOM_RATIO, hwZoom);
                } else {
                    if (Build.VERSION.SDK_INT >= 30 && mSupportsZoomRatioRange) {
                        mPreviewRequestBuilder.set(CaptureRequest.CONTROL_ZOOM_RATIO, 1.0f);
                    }
                    int cropW = Math.max(64, Math.min(w, Math.round(w / hwZoom)));
                    int cropH = Math.max(64, Math.min(h, Math.round(h / hwZoom)));
                    cropW &= ~1;
                    cropH &= ~1;
                    int left = arrayLeft + ((w - cropW) / 2);
                    int top = arrayTop + ((h - cropH) / 2);
                    Rect cropRect = (hwZoom <= 1.001f)
                            ? new Rect(arrayLeft, arrayTop, arrayLeft + w, arrayTop + h)
                            : new Rect(left, top, left + cropW, top + cropH);
                    mPreviewRequestBuilder.set(CaptureRequest.SCALER_CROP_REGION, cropRect);
                }
            } else if (Build.VERSION.SDK_INT >= 30 && mSupportsZoomRatioRange) {
                mPreviewRequestBuilder.set(CaptureRequest.CONTROL_ZOOM_RATIO, hwZoom);
            }

            mCaptureSession.setRepeatingRequest(mPreviewRequestBuilder.build(), null, mUiHandler);
        } catch (Throwable reqErr) {
            Log.w("MainActivity", "updateCameraPreviewSession warning: " + reqErr.getMessage());
        }
    }

    private void closeCameraHardware() {
        try {
            if (mCaptureSession != null) {
                mCaptureSession.close();
                mCaptureSession = null;
            }
            if (mCameraDevice != null) {
                mCameraDevice.close();
                mCameraDevice = null;
            }
            if (mPreviewSurface != null) {
                mPreviewSurface.release();
                mPreviewSurface = null;
            }
        } catch (Throwable closeErr) {
            Log.w("MainActivity", "closeCameraHardware warning: " + closeErr.getMessage());
        }
    }

    private LocationListener mLiveLocationListener;
    private double mLastGeocodedLat = Double.NaN;
    private double mLastGeocodedLon = Double.NaN;

    private boolean isLocationFresher(Location candidate, Location currentBest) {
        if (candidate == null) return false;
        if (currentBest == null) return true;
        if (Build.VERSION.SDK_INT >= 17) {
            long candNanos = candidate.getElapsedRealtimeNanos();
            long bestNanos = currentBest.getElapsedRealtimeNanos();
            if (candNanos > 0 && bestNanos > 0 && Math.abs(candNanos - bestNanos) > 1_000_000_000L) {
                return candNanos > bestNanos;
            }
        }
        long timeDelta = candidate.getTime() - currentBest.getTime();
        if (Math.abs(timeDelta) > 15_000L) {
            return timeDelta > 0;
        }
        return candidate.getAccuracy() < currentBest.getAccuracy();
    }

    private void initLiveGpsListener() {
        try {
            if (Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                    && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                fetchNetworkIpLocationFallbackAsync();
                return;
            }
            final LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) {
                fetchNetworkIpLocationFallbackAsync();
                return;
            }

            // Pick the freshest known location across fused, network, gps, and passive providers
            String[] providers = new String[]{
                    "fused",
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.GPS_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
            };
            Location bestLoc = null;
            for (String p : providers) {
                try {
                    Location loc = lm.getLastKnownLocation(p);
                    if (isLocationFresher(loc, bestLoc)) {
                        bestLoc = loc;
                    }
                } catch (Throwable providerErr) {
                    Log.w("MainActivity", "LastKnownLocation provider " + p + " warning: " + providerErr.getMessage());
                }
            }

            if (bestLoc != null) {
                applyRealtimeLocationFix(bestLoc);
            } else {
                fetchNetworkIpLocationFallbackAsync();
            }

            // Register live LocationListener for continuous realtime updates
            if (mLiveLocationListener == null) {
                mLiveLocationListener = new LocationListener() {
                    @Override
                    public void onLocationChanged(Location location) {
                        if (location != null) {
                            applyRealtimeLocationFix(location);
                        }
                    }

                    @Override
                    public void onStatusChanged(String provider, int status, Bundle extras) {}

                    @Override
                    public void onProviderEnabled(String provider) {}

                    @Override
                    public void onProviderDisabled(String provider) {}
                };
            }
            try {
                lm.removeUpdates(mLiveLocationListener);
            } catch (Throwable remErr) {
                Log.w("MainActivity", "Location removeUpdates warning: " + remErr.getMessage());
            }

            String[] liveProviders = new String[]{
                    "fused",
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.GPS_PROVIDER
            };
            for (String lp : liveProviders) {
                try {
                    if (lm.isProviderEnabled(lp) || "fused".equals(lp)) {
                        lm.requestLocationUpdates(lp, 4000L, 3f, mLiveLocationListener);
                    }
                } catch (Throwable regErr) {
                    Log.w("MainActivity", "Location provider " + lp + " registration warning: " + regErr.getMessage());
                }
            }
        } catch (Throwable locErr) {
            Log.w("MainActivity", "initLiveGpsListener warning: " + locErr.getMessage());
        }
    }

    private void applyRealtimeLocationFix(final Location loc) {
        if (loc == null) return;
        final double lat = loc.getLatitude();
        final double lon = loc.getLongitude();
        if (lat == 0.0 && lon == 0.0) return;

        boolean coordsChanged = Math.abs(mModel.currentLat - lat) > 0.00005
                || Math.abs(mModel.currentLon - lon) > 0.00005;
        mModel.currentLat = lat;
        mModel.currentLon = lon;
        mModel.latLongLine = com.nextai.camera.location.LocationGeocodeHelper.formatCoordinates(lat, lon);
        if (loc.hasAccuracy() && loc.getAccuracy() > 0) {
            mModel.gpsAccuracyMeters = Math.max(3, Math.round(loc.getAccuracy()));
        }
        if (loc.hasAltitude() && loc.getAltitude() != 0) {
            mModel.altitudeLine = String.format(Locale.US, "%.1fm ASL", loc.getAltitude());
        }
        if (coordsChanged) {
            mModel.saveState(this);
            rebuildWatermarkOverlay();
        }

        boolean needGeocode = Double.isNaN(mLastGeocodedLat)
                || Math.abs(mLastGeocodedLat - lat) > 0.00025
                || Math.abs(mLastGeocodedLon - lon) > 0.00025;
        if (needGeocode) {
            reverseGeocodeAsync(lat, lon);
        }
    }

    private void reverseGeocodeAsync(final double lat, final double lon) {
        mLocationHelper.reverseGeocodeAsync(this, lat, lon,
                new com.nextai.camera.location.LocationGeocodeHelper.GeocodeCallback() {
                    @Override
                    public void onAddressResolved(double resolvedLat, double resolvedLon, String finalAddress) {
                        if (isFinishing() || isDestroyed()) return;
                        mLastGeocodedLat = resolvedLat;
                        mLastGeocodedLon = resolvedLon;
                        if (!finalAddress.equals(mModel.addressLine)) {
                            mModel.addressLine = finalAddress;
                            mModel.saveState(MainActivity.this);
                            rebuildWatermarkOverlay();
                        }
                    }
                });
    }

    private void fetchNetworkIpLocationFallbackAsync() {
        mLocationHelper.fetchIpLocationFallbackAsync(
                new com.nextai.camera.location.LocationGeocodeHelper.IpLocationCallback() {
                    @Override
                    public void onLocationResolved(double lat, double lon, String ipAddr) {
                        if (isFinishing() || isDestroyed()) return;
                        mModel.currentLat = lat;
                        mModel.currentLon = lon;
                        mModel.latLongLine = com.nextai.camera.location.LocationGeocodeHelper.formatCoordinates(lat, lon);
                        if (ipAddr != null && !ipAddr.isEmpty()) {
                            mModel.addressLine = ipAddr;
                        }
                        mModel.saveState(MainActivity.this);
                        rebuildWatermarkOverlay();
                        reverseGeocodeAsync(lat, lon);
                    }
                });
    }

    private void initOrientationSensorListener() {
        try {
            mOrientationListener = new android.view.OrientationEventListener(this, android.hardware.SensorManager.SENSOR_DELAY_UI) {
                @Override
                public void onOrientationChanged(int orientation) {
                    mRawSensorOrientationDeg = orientation;
                    if (orientation == android.view.OrientationEventListener.ORIENTATION_UNKNOWN) {
                        checkSystemUserRotationFallback();
                        return;
                    }
                    if (orientation >= 225 && orientation <= 315) {
                        updateDeviceOrientation(270);
                    } else if (orientation >= 45 && orientation <= 135) {
                        updateDeviceOrientation(90);
                    } else if (orientation <= 35 || orientation >= 325) {
                        updateDeviceOrientation(0);
                    }
                }
            };
            if (mOrientationListener.canDetectOrientation()) {
                mOrientationListener.enable();
            }
        } catch (Throwable orientErr) {
            Log.w("MainActivity", "Orientation listener init warning: " + orientErr.getMessage());
        }
        checkSystemUserRotationFallback();
    }

    private void checkSystemUserRotationFallback() {
        try {
            int sysRot = android.provider.Settings.System.getInt(
                    getContentResolver(), android.provider.Settings.System.USER_ROTATION, 0);
            if (sysRot == 1) {
                updateDeviceOrientation(270);
            } else if (sysRot == 3) {
                updateDeviceOrientation(90);
            } else if (mRawSensorOrientationDeg == -1) {
                updateDeviceOrientation(0);
            }
        } catch (Throwable rotErr) {
            Log.w("MainActivity", "System rotation fallback warning: " + rotErr.getMessage());
        }
    }

    private void updateDeviceOrientation(int newDeg) {
        if (mDeviceOrientationDeg == newDeg) return;
        mDeviceOrientationDeg = newDeg;
        float iconRot = (newDeg == 270) ? 90f : ((newDeg == 90) ? -90f : 0f);
        if (mFlashIv != null) mFlashIv.animate().rotation(iconRot).setDuration(180).start();
        if (mPreviewThumbIv != null) mPreviewThumbIv.animate().rotation(iconRot).setDuration(180).start();
        applySafeStampScaleAndPivot();
    }

    @Override
    protected void onResume() {
        super.onResume();
        FirebaseAnalyticsManager.logScreen("camera_screen_resume");
        if (mOrientationListener != null && mOrientationListener.canDetectOrientation()) {
            mOrientationListener.enable();
        }
        checkSystemUserRotationFallback();
        mUiHandler.post(mClockTicker);
        initLiveGpsListener();
        if (mTextureView != null && mTextureView.isAvailable()) {
            openCameraHardware();
        }
    }

    @Override
    protected void onPause() {
        if (mIsRecordingVideo) {
            stopVideoRecording();
        }
        if (mOrientationListener != null) {
            mOrientationListener.disable();
        }
        mUiHandler.removeCallbacks(mClockTicker);
        try {
            if (mLiveLocationListener != null) {
                LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
                if (lm != null) lm.removeUpdates(mLiveLocationListener);
            }
        } catch (Throwable t) {
            Log.w("MainActivity", "onPause location cleanup warning: " + t.getMessage(), t);
        }
        closeCameraHardware();
        super.onPause();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        handleHardwareBackPress();
    }

    private void registerHardwareBackHandler() {
        if (Build.VERSION.SDK_INT < 33 || mBackInvokedCallback != null) {
            return;
        }
        android.window.OnBackInvokedCallback callback = new android.window.OnBackInvokedCallback() {
            @Override
            public void onBackInvoked() {
                handleHardwareBackPress();
            }
        };
        mBackInvokedCallback = callback;
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
    }

    private void unregisterHardwareBackHandler() {
        if (Build.VERSION.SDK_INT >= 33 && mBackInvokedCallback != null) {
            try {
                getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                        (android.window.OnBackInvokedCallback) mBackInvokedCallback);
            } catch (Throwable t) {
                Log.w("MainActivity", "Unregister back callback warning: " + t.getMessage(), t);
            }
            mBackInvokedCallback = null;
        }
    }

    private void handleHardwareBackPress() {
        BackNavigationController.Decision decision = mBackNavController.resolveBackAction(
                mCountdownActive, mIsRecordingVideo, mModel.cameraMode);
        if (decision.action == BackNavigationController.BackAction.CANCEL_COUNTDOWN) {
            mCountdownActive = false;
            if (mTimerCountdownTv != null) mTimerCountdownTv.setVisibility(View.GONE);
            return;
        }
        if (decision.action == BackNavigationController.BackAction.STOP_VIDEO_RECORDING) {
            stopVideoRecording();
            return;
        }
        if (decision.action == BackNavigationController.BackAction.RESTORE_PREVIOUS_MODE) {
            applyCameraModeFromBack(decision.targetCameraMode);
            return;
        }
        ExitConfirmDialog.show(this, mModel, new Runnable() {
            @Override
            public void run() {
                finish();
            }
        });
    }

    private void applyCameraModeFromBack(int targetMode) {
        mModel.cameraMode = targetMode;
        if (targetMode == 2 && mModel.templates.size() > 1) {
            mModel.selectTemplate(mModel.templates.get(1));
        } else if (targetMode == 1 && "21".equals(mModel.activeTemplate.id) && !mModel.templates.isEmpty()) {
            mModel.selectTemplate(mModel.templates.get(0));
        }
        rebuildWatermarkOverlay();
        updateModeTabsUI();
    }

    @Override
    protected void onDestroy() {
        unregisterHardwareBackHandler();
        mBackNavController.clear();
        mIsRecordingVideo = false;
        if (mVideoAdSuppressed) {
            mVideoAdSuppressed = false;
            AdsManager.popAdSuppression();
        }
        mUiHandler.removeCallbacksAndMessages(null);
        mVideoRecorderEngine.release();
        if (mOrientationListener != null) {
            mOrientationListener.disable();
            mOrientationListener = null;
        }
        try {
            if (mLiveLocationListener != null) {
                LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
                if (lm != null) lm.removeUpdates(mLiveLocationListener);
                mLiveLocationListener = null;
            }
        } catch (Throwable t) {
            Log.w("MainActivity", "onDestroy location cleanup warning: " + t.getMessage(), t);
        }
        closeCameraHardware();
        mLocationHelper.shutdown();
        mIoExecutor.shutdownNow();
        if (isFinishing()) {
            PlayBillingManager.shutdown();
        }
        super.onDestroy();
    }
}
