# PROJECT_MEMORY.md — Operational Workspace Memory

> **Role**: Operational runtime context for active agents (`Development Workspace Standard V2.1.2`, Section 57.2).  
> **For Durable Error Memory**: See [`PROJECT_ERROR.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/PROJECT_ERROR.md).  
> **For Distilled Reusable Knowledge**: See [`ACQUIREMENTS.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md).

---

## 1. Active Project Context

- **Project Name**: **Time Now Camera** (`com.photo.gps.timenow`, `versionCode=10`, `versionName=3.0.7`; Java namespace `com.nextai.camera`; Original Timemark `v10.0.281` parity baseline + **PROTOTYPE2** Apple Cupertino Light UI in `WORKTREE1`)
- **Active Worktrees & Branches**:
  - **Root / Original Baseline**: [`CONVERT/`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT) (`main` @ `00ea804`)
  - **PROTOTYPE2 UI Worktree**: [`CONVERT/WORKTREE1/`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1) (branch `feat/prototype2-ui`, isolated UI integration, GA4 Telemetry/AdMob Revenue & Play Store `v3.0.7` release)
- **Workspace Profile**: `RECONSTRUCTION` + `PRODUCT` (`Design-Gated: true`)
- **Backend / CMS / Games Hub Port**: `4580` (`http://localhost:4580`)
- **Build Toolchain & Play Console Targets**:
  - **Android Targets**: SDK Build-Tools `34.0.0`, `targetSdkVersion=36`, `minSdkVersion=26`, Google Play Billing `9.1.0`, 16 KB page alignment (`7/7` ARM64 `.so` ELF `PT_LOAD p_align=0x4000`, APK ZIP & AAB `PAGE_ALIGNMENT_16K`).
  - **Play Console Subscriptions**: `timenow_premium` (`weekly`, 3-day free trial, `$3.99/Week`, default), `timenow_premium_monthly` (`monthly`, 5-day free trial, `$9.99/Month`), `timenow_premium_yearly` (`yearly`, 14-day free trial, `$49.99/Year`), policy URL `https://netvietgroups.com/policy`.
  - **JDK 17 Requirement**: Always set `$env:JAVA_HOME = "E:\AndroidSDK\jdk17\jdk-17.0.20.1+1"` and `$env:PATH = "E:\AndroidSDK\platform-tools;" + $env:PATH` before running `build_and_install_apk.ps1` (Unity's default OpenJDK 8 fails at `[4/7] d8` with `UnsupportedClassVersionError` class version `55.0` vs `52.0`).
- **Physical Test Devices (Verified via Wireless ADB TLS)**:
  1. **Samsung Galaxy A07 (`SM-A075F`)** — Android 16 (API 36), Serial `R83L80E1LXX`, Wireless ADB `192.168.1.10:5555` *(verified `WORKTREE1` `v3.0.1` `versionCode=4` deployed & visually verified with `0` crashes on `2026-11-20`)*.
  2. **Samsung Galaxy A50s (`SM-A507FN`)** — Android 11 (API 30), Serial `R58MA581ZZA`, Wireless ADB `192.168.1.2:35977` *(verified baseline on `2026-10-26`)*.
- **Workspace Isolation & Security Rules**:
  - Keep `CONVERT/apps/`, `CONVERT/PROTOTYPE/`, `CONVERT/PROTOTYPE2/`, and `E:/Decompiler/APP/IMAGE/Timemark/INFO/` isolated from `WORKTREE1/` UI integration.
  - Preserve the 100% pure `1:1` Original UI baseline in `CONVERT/apps/` (`main`) while iterating the PROTOTYPE2 Cupertino Light UI inside `CONVERT/WORKTREE1/` (`feat/prototype2-ui`).
  - Never commit or store live keys, private key material, or service-account JSON contents inside project-memory files (`PROJECT_MEMORY.md`, `TASK_LOG.md`, `PROJECT_ERROR.md`, `ACQUIREMENTS.md`).

---

## 2. Core Reconstructed & Active Subsystems

1. **PROTOTYPE2 Cupertino Light Android App (`CONVERT/WORKTREE1/apps/android/`, branch `feat/prototype2-ui`)**:
   - **Signed Play Console Release Artifacts (`v3.0.7`, `versionCode=10`, `2026-11-27`)**:
     - Release AAB (Play Console): [`com.photo.gps.timenow-v3.0.7-release.aab`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/build/outputs/bundle/release/com.photo.gps.timenow-v3.0.7-release.aab) (`7.86 MB`, `jar verified`; synchronized copy in [`CONVERT/INFO/`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/INFO/com.photo.gps.timenow-v3.0.7-release.aab)).
     - Release APK (ARM64): [`TimeNow-Release-v3.0.7-arm64.apk`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/build/outputs/apk/release/TimeNow-Release-v3.0.7-arm64.apk) (`10.41 MB`, `aapt2 dump badging`: `versionCode='10' versionName='3.0.7'`).
     - Google Play Store Graphic Sets (3 Approval Sets · 33 PNGs, `2026-11-28`): [`CONVERT/INFO/google-play-time-now/`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/INFO/google-play-time-now/) (`set-1-precision-blue`, `set-2-obsidian-pro`, `set-3-field-amber`, [`preview_3_sets.html`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/INFO/google-play-time-now/preview_3_sets.html), [`audit_manifest.json`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/INFO/google-play-time-now/audit_manifest.json) `33/33 PASS | 0 ERRORS`).
     - Build Script & Keystore: [`WORKTREE1/apps/android/build_and_install_apk.ps1`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/build_and_install_apk.ps1) (packages `assets/fonts`, `assets/watermark`, `assets/expresslogo`, `assets/flags`, `assets/notifications`, and `assets/i18n` into both APK and AAB) + [`nextai_debug.keystore`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/nextai_debug.keystore).
   - **Modular Production Architecture (`AGENTS.md` compliant, `13/13` Pure-JVM Unit Tests PASS)**:
     - **Design Tokens & Branding**: [`CupertinoUi.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/CupertinoUi.java) (`BRAND = 0xFF0066DC`, `STAMP_BRAND_BLUE = 0xFF2997FF`, `formatTimeNowBrand`, `highlightBrandTime`, `createCountryFlagView`, `RokuShimmerCtaButton`).
     - **GA4 Telemetry, Crashlytics & AdMob Revenue Attribution**: [`AnalyticsSchema.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/telemetry/AnalyticsSchema.java) (all 9 GA4 Admin Custom Dimensions aligned), [`TelemetryGuardPolicy.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/telemetry/TelemetryGuardPolicy.java) (blocks periodic `memory_metric`/`task_event` spam unless RAM > 80% or error), [`AdRevenueReporter.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/ads/AdRevenueReporter.java) (`OnPaidEventListener` → standard `ad_impression` across all 5 AdMob formats, guarded by `MANUAL_FIREBASE_AD_IMPRESSION`), Firebase Crashlytics `19.0.3` + `CrashlyticsSanitizer`, GA4 Audience `Real Users (Exclude IN2025)` (`properties/561596763/audiences/16425600599`).
     - **50-Language I18n**: [`I18n.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/I18n.java) (198 lines), [`I18nCatalogParser.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/i18n/I18nCatalogParser.java) (pure Java), [`assets/i18n/translations.json`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/assets/i18n/translations.json) (`50` languages × `112` keys), [`LanguagePickerDialog.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/ui/language/LanguagePickerDialog.java) + [`LanguageRowFactory.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/java/com/nextai/camera/ui/language/LanguageRowFactory.java) (live translation + RTL left-alignment fix).
     - **Onboarding & Navigation**: `com.nextai.camera.ui.onboarding.*` (`IntroSlidesDialog`, `IntroArtViews`, `IntroHeroStampBuilder`, `IntroIndustryStampBuilder`, `IntroSlideSpec` + 4 `res/drawable-xxhdpi/intro_demo_*.jpg` photos), `res/drawable/ic_splash_logo_inset.xml`, `com.nextai.camera.ui.common.*` (`BackNavigationController`, `ExitConfirmDialog`, `DialogInsetsHelper`).
     - **Monetization & Ads**: `com.nextai.camera.ui.paywall.*` (`PaywallDialog` with fixed `68dp` terms box, `PaywallPlanCardView`, `PaywallPlan`, `LimitedOfferDialog` → real Play Billing Paywall), `PlayBillingCatalog.java`, `PlayBillingManager.java`, `com.nextai.camera.ui.ads.AdsPolicyDialog`, `com.nextai.camera.ads.*` (`AdFrequencyPolicy`, `AdPreloadController`, `FullscreenAdPresenter`, `AdRevenueReporter`, `NativeAdCardHost`).
     - **365-Day Work Notifications & Firebase Tracking**: `com.nextai.camera.notifications.*` (`WorkNotificationPlan`, `WorkNotificationStore`, `WorkNotificationCatalog`, `WorkNotificationAnalytics`, `WorkNotificationScheduler`, `WorkNotificationReceiver`, `WorkNotificationRescheduleReceiver`) + [`time_now_notifications_365_days_en.json`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/src/main/assets/notifications/time_now_notifications_365_days_en.json) (365 days × 3 slots = 1,095 bodies).
     - **Deferred for `v3.1+`**: Teamspace B2B cloud sync / Google Sign-In / Checklist item UI remain intentionally hidden (`View.GONE` / early return) for Play `v3.0.x` releases; local PDF/Excel/KMZ/ZIP export & Attendance mode are active offline.
     - **Pure-JVM Automated Test Suites (`13/13 PASS`)**: `AnalyticsSchemaTest`, `TelemetryGuardPolicyTest`, `CrashlyticsSanitizerTest`, `LocationGeocodeHelperTest`, `MediaShareFileProviderTest`, `MessagingShareHelperTest`, `I18nCatalogTest`, `PlayBillingCatalogTest`, `PaywallPlanTest`, `AdFrequencyPolicyTest`, `BackNavigationControllerTest`, `IntroSlideSpecTest`, `WorkNotificationPlanTest`.

2. **Original Baseline Android App (`CONVERT/apps/android/`, branch `main`)**:
   - **Build Configuration**: Package `com.photo.gps.timenow` (`v3.0.0`, `versionCode=3`, API 36 / Play Billing `9.1.0` / 16 KB aligned, preserving the `1:1` Original UI `v10.0.281` asset baseline), built via [`build_and_install_apk.ps1`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/apps/android/build_and_install_apk.ps1) using persistent [`nextai_debug.keystore`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/apps/android/nextai_debug.keystore).
   - **Verified Live Hardware Screenshots**:
     - Samsung Galaxy A07 (`SM-A075F`): [`samsung_a07_original_camera.png`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/design/screenshots/samsung_a07_original_camera.png)
     - Samsung Galaxy A50s (`SM-A507FN`): [`samsung_a50_original_camera.png`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/design/screenshots/samsung_a50_original_camera.png)
   - **Authentic Decompiled Resources Integrated (`66` `.webp`/`.png` drawables + `16` fonts + `4` shutter MP3s)**:
     - Top Camera Bar (`view_preview_title_normal_global.xml`, `52dp` white bar): `home_tool_border_menu.png` + `vip_crown.webp`, `flash_off_dark.webp` / `flash_auto_dark.webp` / `flash_on_dark.webp`, Ratio pill (`3:4`, `9:16`, `1:1`, `Full` with `ratio_pop_view_*.webp`), `tool_border_safe_green.webp` (Verify Center), `img_camera_switch.webp`.
     - Live Camera2 Viewfinder (`activity_camera_preview.xml`): Real hardware `Camera2` preview + live `LocationManager` & `Geocoder` street address + draggable/clickable live watermark overlay (`BebasNeue.otf` / `Segment7Standard.otf` / `RobotoMono-Bold.ttf` + `ic_watermark_ltr.xml` + `Photo Code` strip) + zoom pills (`2`, `1x`, `.6`).
     - Bottom Camera Action Bar (`layout_preview_bottom_fun_global.xml` + `view_preview_bottom_camera_action_global.xml`): Mode strip (`Video`, `Photo`, `Attendance`, `Checklist`) and 4 bottom controls (`Preview` with live thumbnail, `Teamspace` `teamspace_shoot.webp`, `cam_shoot.webp` / `cam_shoot_video.webp` `80dp` shutter, `Templates` `icon_preview_folder.webp` + `"Watermark"`).
   - **Core Java/Kotlin Classes (`CONVERT/apps/android/app/src/main/java/com/nextai/camera/`)**:
     - [`NextAiApplication.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/apps/android/app/src/main/java/com/nextai/camera/NextAiApplication.java): Loads the 7 ARM64 `.so` libraries (`libjpeg.so`, `libmp3lame.so`, `libffmpeg.so`, `libxheymediav8.so`, `libxhey_videoedit.so`, `libnative-lib.so`, `libnnpackage-f99779bd.so`).
     - [`MainActivity.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/apps/android/app/src/main/java/com/nextai/camera/MainActivity.java): Implements the exact original `PreviewActivity` layout, Camera2 API capture, high-res bitmap watermark burning, `MediaPlayer` shutter sound, and live GPS geocoding.
     - [`WatermarkModel.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/apps/android/app/src/main/java/com/nextai/camera/WatermarkModel.java): Implements all 14 original Timemark templates from `default_watermarks_global.json` (`ID 34`, `map01`, `ID 21`, `ID 10`, `ID 120`, `ID 20`, `ID 80`, `dasher01`, `service01`, `ID 60`, `ID 130`, `ID 100`, `ID 90`, `ID 43`), field toggles, SHA-256 `Photo Code` generation, and `JpegPacker` (`XHEY1` magic trailer) lossless dual-stream JPEG packing/unpacking.
     - [`OriginalDialogs.java`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/apps/android/app/src/main/java/com/nextai/camera/OriginalDialogs.java): Implements the original dialogs/screens matching their decompiled XML layouts (`fragment_universal_watermark_list_global.xml`, `layout_watermark_edit_header_global.xml`, `setting_dialog_view_new.xml`, `ratio_setting_dialog_global.xml`, `layout_fragment_photo_verify.xml`, `fragment_layout_teamspace_home.xml`, `fragment_local_pic_preview.xml`, `activity_purchase.xml`).
     - Additional baseline modules: `PlayBillingManager.java`, `FirebaseAnalyticsManager.java`, `I18n.java`, `AppPerformanceAndMemoryTracker.java`, `TestAdManager.java`, `NextAiAdConfig.kt`.

3. **Interactive UI Design Studios (`CONVERT/PROTOTYPE/` & `CONVERT/PROTOTYPE2/`)**:
   - [`PROTOTYPE`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/PROTOTYPE/index.html) (`index.html`, `studio.css`, `studio.js`, `timenow_ui_structure.xml`, `48` `assets/flags/*.svg`): Upgraded interactive UI studio with diagonal plan card sheen animation, full Intro Slides drag/resize + image path replacement with frame fill, 48 real SVG flags, and persistent edits across F5 reloads.
   - [`PROTOTYPE2`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/PROTOTYPE2/index.html) (`index.html`, `studio.css`, `studio.js`, `timenow_ui_structure.xml`, `48` `assets/flags/*.svg`): Apple Cupertino Light redesigned & `/ui-ux-pro-max` (Package 1 + Package 2) + `/hallmark` polished studio serving as the canonical UI source for `WORKTREE1`.

4. **GA4 Analytics (`CONVERT/GA4/`)**:
   - [`pull_ga4_data.js`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/GA4/pull_ga4_data.js), JSON/CSV exports (`ga4_full_export.json`, `ga4_daily_trend.csv`, `ga4_events.csv`, `ga4_screens.csv`), [`BAO_CAO_PHAN_TICH_GA4.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/GA4/BAO_CAO_PHAN_TICH_GA4.md), and [`ga4_dashboard.html`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/GA4/ga4_dashboard.html).

5. **Native C++17 & Edge AI (`CONVERT/apps/android/app/src/main/cpp/` & `jniLibs/arm64-v8a/`)**:
   - 7 ARM64 `.so` libraries (`198` `STT_FUNC`, `159` `Java_*`, `sh_info = 6`, `0` stubs, 16 KB page aligned).
   - Real NCNN graph execution (`SteelDetect` rebar counting, `VLPR` license plate detection, `ZeroDCE` low-light enhancement, `WatermarkRemove`), `PaddleOCR`, `JpegPacker` EOI tail steganography, `Aegis` hardware anti-spoofing, and `.mcap` robotics muxer.

6. **Backend API, Admin CMS & OLTP/OLAP Database (`CONVERT/Backend/`)**:
   - TypeScript + Node.js server listening on port `4580`.
   - Serves all 177 `/next/*` API endpoints (`TodayApiService`, `ClusterApiService`, `EarnApiService`, `DualModeApiService`, `S3/OSS STS Token API`) wrapped in standard `BaseResponse<T>` (`{"code": 200, "msg": "success", "status": 0, "data": ...}`).
   - Relational OLTP schema (42 Room parity tables + server SaaS tables) + OLAP star-schema analytical cubes (`fact_photo_captures`, `fact_attendance_events`, `fact_revenue_transactions`, `fact_robotics_mcap_telemetry`).
   - Built-in Enterprise Admin CMS at `http://localhost:4580/cms`.

7. **Mini-Games Collection & HTML5 Web Game Hub (`CONVERT/games/`)**:
   - Dedicated `games/` directory containing 5 playable HTML5 Canvas mini-games (`rebar-tycoon`, `geo-patrol-defender`, `truth-detective`, `robo-hand-trainer`, `tower-crane-builder`) and the unified Web Game Hub (`CONVERT/games/index.html`) — kept cleanly separated from the camera UI baseline.
