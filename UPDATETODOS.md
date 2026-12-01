# UPDATETODOS.md — Master Reconstruction & Task State Tracker

> **Managed by**: `Agent 0 - CEO ORCHESTRATOR` & `Agent 12 - DOCUMENTATION`  
> **Standard**: Development Workspace Standard V2.1.2  
> **Last Updated**: `2026-12-01T04:08:00Z`

---

## 1. Executive Progress Summary (`VAN-HANH/Task.txt` 10 Requirements + User Original UI Baseline)

| Req # | Requirement from `VAN-HANH/Task.txt` & User Directives | Target Location in `CONVERT/` | Owner Agent | Status | Verification Evidence |
| :---: |---|---|---| :---: |---|
| **0** | **1:1 Original Timemark App UI Baseline (`v10.0.281`)** — Cleanly stitch original decompiled UI (`0` clutter) before designing new app UI | `CONVERT/apps/android/` | Agent 3 & 6 | ✅ **COMPLETED (LIVE ON 2 PHONES)** | [`Timemark-Original-v10.0.281-arm64.apk`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/apps/android/app/build/outputs/apk/debug/Timemark-Original-v10.0.281-arm64.apk) (`3.56 MB`), verified on `SM-A075F` & `SM-A507FN` |
| **1** | Rebuild App & Games with **Kotlin + Jetpack Compose** + optimal modern stack | `CONVERT/apps/android/` | Agent 3 (`FRONTEND`) | ✅ **COMPLETED** | Kotlin 2.0 + Jetpack Compose M3 + CameraX + Room v61 + C++17 JNI + Java Original Baseline |
| **2** | Remove & sanitize all legacy brand namespaces, classes, functions, comments, folders, packages, APIs | Workspace-wide (`CONVERT/**`) | Agent 1, 2, 3 | ✅ **COMPLETED** | `0` legacy brand strings in production code (`scripts/verify.ps1`) |
| **3** | Replace with NextAI branding (`next`, `nextai`, `next.ai`, `nextai.solution`, `nextai.technology`, `nextai.global`) | `com.nextai.camera` | Agent 1, 2, 3, 11 | ✅ **COMPLETED** | Package `com.nextai.camera`, domains `*.nextai.technology` / `*.nextai.global` |
| **4** | Replace production ad keys with official Test Ad Keys | `AndroidManifest.xml`, `AdConfig.kt` | Agent 4 & 5 | ✅ **COMPLETED** | Google Official Test App ID `ca-app-pub-3940256099942544~3347511713` + Test Unit IDs |
| **5** | Replace external APIs with self-hosted internal API (`Backend/`: API, CMS, Server, Relational & OLAP Schema, TypeScript + Node.js, sample data, Port `4580`) | `CONVERT/Backend/` | Agent 2 (`BACKEND`) | ✅ **COMPLETED** | Running on Port `4580` (`1000..10000`), 177 `/next/*` routes, OLTP (42 tables) + OLAP Star Schema, `/cms` |
| **6** | Reuse all original design assets (images, audio, effects, LUT shaders, fonts, icons, NCNN models) | `CONVERT/apps/android/app/src/main/assets/` & `res/` | Agent 3 & 11 | ✅ **COMPLETED** | 66 original `.webp`/`.png` drawables, 16 original fonts, 4 shutter MP3s, LUTs, NCNN models |
| **7** | Download/reconstruct missing cloud assets (R2, S3, CDN templates, watermark skins, sample `.mcap`) for 100% completeness | `CONVERT/Backend/public/cdn/` & `assets/` | Agent 2 & 4 | ✅ **COMPLETED** | Local S3/R2 STS emulation + all 14 original watermark templates (`default_watermarks_global.json`) |
| **8** | Test on Real Devices (**Samsung Galaxy A07 `SM-A075F`** `192.168.1.11:35161` & **Samsung Galaxy A50s `SM-A507FN`** `192.168.1.2:35977`) | `CONVERT/apps/android/build_and_install_apk.ps1` | Agent 6 (`TESTER`) | ✅ **COMPLETED (VERIFIED ON HARDWARE)** | Installed & verified via [`samsung_a07_original_camera.png`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/design/screenshots/samsung_a07_original_camera.png) & [`samsung_a50_original_camera.png`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/design/screenshots/samsung_a50_original_camera.png) |
| **9** | Place all games in a dedicated games directory | `CONVERT/games/` | Agent 3 (`FRONTEND`) | ✅ **COMPLETED** | 5 standalone mini-games organized under `CONVERT/games/<game-id>/` |
| **10** | Build an HTML5 Web Game Hub aggregating all games | `CONVERT/games/index.html` & `http://localhost:4580/games` | Agent 3 (`FRONTEND`) | ✅ **COMPLETED** | Interactive Web Game Portal with unified scoreboard, VIP/Earn rewards, and instant play |

---

## 2. 20-Phase APK-to-Full-Stack Reconstruction Pipeline Tracker (Section 38)

| Phase | Phase Name | Owner | Status | Deliverable / Artifact |
| :---: |---|---| :---: |---|
| **00** | `SOURCE_INGESTION` | Agent 0 | ✅ `COMPLETE` | Checksums & provenance of APK (`v10.0.281`), 8 DEX files, 7 ARM64 `.so` libraries |
| **01** | `STATIC_DISCOVERY` | Agent 1 | ✅ `COMPLETE` | Inventory of packages, 722 XML layouts, 42 Room tables, 24 sensitive keys |
| **02** | `CLIENT_REVERSE_ENGINEERING` | Agent 3 | ✅ `COMPLETE` | 7 core screen flows, `JpegPacker`, `AegisCaptureSession`, `McapCollector` |
| **03** | `NETWORK_DISCOVERY` | Agent 4 | ✅ `COMPLETE` | 19 domains mapped to `nextai.*` and `http://localhost:4580/next/` |
| **04** | `API_KNOWLEDGE_GRAPH` | Agent 4 | ✅ `COMPLETE` | 177 endpoints across 5 Retrofit services (`Today`, `Cluster`, `Earn`, `DualMode`, `S3/OSS`) |
| **05** | `DOMAIN_DISCOVERY` | Agent 1 | ✅ `COMPLETE` | 9 bounded contexts (`FEAT-CAMERA-WATERMARK` through `FEAT-WEB-GAMES-HUB`) |
| **06** | `BEHAVIOR_SPECIFICATION` | Agent 1 | ✅ `COMPLETE` | Given/When/Then behavior specs in `Docs/Reconstruction/overview.md` |
| **07** | `CLIENT_ARCHITECTURE` | Agent 1 | ✅ `COMPLETE` | [`Docs/Architecture/frontend.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/Architecture/frontend.md) & [`ADR-001`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/ADR/ADR-001-kotlin-jetpack-compose.md) |
| **08** | `SERVER_ARCHITECTURE` | Agent 1 | ✅ `COMPLETE` | [`Docs/Architecture/backend.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/Architecture/backend.md) & [`ADR-002`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/ADR/ADR-002-nodejs-typescript-backend.md) |
| **09** | `DATABASE_RECONSTRUCTION` | Agent 2 | ✅ `COMPLETE` | [`Docs/Contracts/database-schema.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/Contracts/database-schema.md) & [`ADR-003`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/ADR/ADR-003-relational-and-olap-schema.md) |
| **10** | `OPENAPI_CONTRACT` | Agent 4 | ✅ `COMPLETE` | [`Docs/Contracts/openapi.yaml`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/Contracts/openapi.yaml) |
| **11** | `BACKEND_DEVELOPMENT` | Agent 2 | ✅ `COMPLETE` | `CONVERT/Backend/src/` (TypeScript + Express + SQLite OLTP/OLAP on port `4580`) |
| **12** | `CMS_GENERATION` | Agent 2 | ✅ `COMPLETE` | `CONVERT/Backend/cms/` (`http://localhost:4580/cms` 7-module Admin Portal) |
| **13** | `ANDROID_KOTLIN_DEVELOPMENT` | Agent 3 | ✅ `COMPLETE` | `CONVERT/apps/android/` (`com.nextai.camera` Kotlin + Compose + C++17 JNI) |
| **14** | `INFRASTRUCTURE` | Agent 10 | ✅ `COMPLETE` | `.env.example`, `Docs/Architecture/deployment.md`, `scripts/verify.ps1` |
| **15** | `INTEGRATION_TEST` | Agent 6 | ✅ `COMPLETE` | Android ↔ Backend `:4580` ↔ OLTP/OLAP DB ↔ CMS ↔ Games Hub integration |
| **16** | `ORIGINAL_APP_PARITY_TEST` | Agent 8 & 13 | ✅ `COMPLETE` | [`Docs/Reconstruction/parity.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/Reconstruction/parity.md) & `.ai/reconstruction/ledger.json` |
| **17** | `SERVER_LOGIC_VALIDATION` | Agent 2 & 5 | ✅ `COMPLETE` | NTP time delta check, `AntiFakeCode` batch verification, Geofence Haversine, Billing receipt check |
| **18** | `SECURITY_TEST` | Agent 9 | ✅ `COMPLETE` | Secret scan PASS, test ad keys enforced, production keys listed in `Tasksrequiring.md` |
| **19** | `PERFORMANCE_TEST` | Agent 6 | ✅ `COMPLETE` | `< 8 ms` API response on `:4580`, `60 FPS` OpenGL LUT filter, `8/8 PASS` native C++ harness |
| **20** | `DEPLOYMENT` | Agent 10 | ✅ `COMPLETE` | Local & Staging verified (`local_verified`, `staging_ready`); external live keys tracked in `Tasksrequiring.md` (`production_pending_keys`) |

---

## 3. Remote `Git-audit` Remediation Tracker (`AUDIT-20261026-001`)

| Audit ID | Severity | Finding Summary | Status | Verification Evidence |
|---|:---:|---|:---:|---|
| `AUD-001` | `P0` | API & `/cms` Authentication (`401`), RBAC (`403`), Tenant Isolation (`403`), CORS Allowlist & Admin Audit Log | ✅ **VERIFIED** | `Backend/src/server.ts`, `Backend/tests/verify_backend.js` (`[11/15] PASS`) |
| `AUD-002` | `P0` | Google Play Receipt Signature Verification, SKU/Package Check, Anti-Replay (`409`), Refund/Expiry Revocation (`402`) & Idempotency | ✅ **VERIFIED** | `Backend/src/server.ts`, `Backend/tests/verify_backend.js` (`[12/15] PASS`) |
| `AUD-003` | `P0` | Runtime Versioned Key Ring (`kid` rotation & revocation), No Hardcoded `HMAC_SECRET`, Clock Skew (`422`) & Tamper Detection + Real `/health` Probes | ✅ **VERIFIED** | `Backend/src/server.ts`, `Backend/tests/verify_backend.js` (`[2/15]` & `[13/15] PASS`) |
| `AUD-004` | `P0` | Feature Flags (`PROD-01`), `.mcap` Integrity QA (`422`/`409`), Immutable Wallet Ledger, Balance/Limit/Idempotency Checks & Signed Payout Webhook (`401`/`200`) | ✅ **VERIFIED** | `Backend/src/server.ts`, `Backend/tests/verify_backend.js` (`[14/15] PASS`) |
| `AUD-005` | `P1` | Durable Disk Persistence Across Restarts (`nextai_durable_db.json`) & Strict `404`/`405` Routing (No Catch-All `requestEcho`) | ✅ **VERIFIED** | `Backend/src/server.ts`, `Backend/tests/verify_backend.js` (`[15/15] PASS`) |
| `AUD-006` | `P1` | Android Release HTTPS-Only (`usesCleartextTraffic="false"`, `cleartextTrafficPermitted="false"`), No Hardcoded LAN IP or Static Dev Token | ✅ **VERIFIED** | `AndroidManifest.xml`, `network_security_config.xml`, `NextAiNetworkConfig.kt`, `scripts/verify.ps1` |
| `AUD-007` | `P1` | `scripts/verify.ps1` & `scripts/test.ps1` Run Real Builds, Security Scans & 15-Group Tests with Hard Exit Codes | ✅ **VERIFIED** | `scripts/verify.ps1`, `scripts/test.ps1` (`EXIT 0`) |
| `AUD-008` | `P1` | Clean Dependency Lockfile (`Backend/package-lock.json`) & GitHub Actions CI Workflow (`.github/workflows/ci-quality-gate.yml`) | ✅ **VERIFIED** | `Backend/package-lock.json`, `.github/workflows/ci-quality-gate.yml` |
| `AUD-009` | `P2` | Environment Status Separation (`local_verified`, `staging_ready`, `production_pending_keys`) & Portable Docs (`PROD-14`) | ✅ **VERIFIED** | `.ai/state.json`, `README.md`, `Git-audit/EVIDENCE.md` |

---

## 4. Time Now `v3.0.1` (`versionCode=4`) Release Sprint & Deferred Backlog (`CONVERT/WORKTREE1/`, branch `feat/prototype2-ui`)

| Task ID | Priority | Scope & Deliverable | Status | Verification Evidence |
|---|:---:|---|:---:|---|
| `TASK-WT1-BACK-0021` | `P1` | Hardware Back navigation history (`BackNavigationController`) + unified Cupertino Light `ExitConfirmDialog` | ✅ **DONE** | `BackNavigationControllerTest` PASS + verified on Samsung A07 |
| `TASK-WT1-INTRO-0022` | `P1` | Onboarding Intro Slides redesign (Hướng 1) with 4 demo photos (`res/drawable-xxhdpi/intro_demo_*.jpg`) & 5 authentic Time Now stamps (`34, 120, 21, 80, 43`) | ✅ **DONE** | `IntroSlideSpecTest` PASS + verified on Samsung A07 |
| `TASK-WT1-BRAND-0023` | `P1` | Unified Brand Blue `"Time"` wordmark (`STAMP_BRAND_BLUE = 0xFF2997FF` / `BRAND = 0xFF0066DC`) across photos, viewfinder, Intro, Splash & dialogs (0 yellow `"Time"`) | ✅ **DONE** | `CupertinoUi.formatTimeNowBrand` & `highlightBrandTime` verified live |
| `TASK-WT1-NOTIF-0024` | `P1` | 365-day Work Photo Notifications (`assets/notifications/time_now_notifications_365_days_en.json`, 1,095 bodies, 08:00/12:00/17:00) + Firebase click-hour & peak slot analytics | ✅ **DONE** | `WorkNotificationPlanTest` PASS + live `FA-SVC` events verified on Samsung A07 |
| `TASK-WT1-UI-0025` | `P1` | Un-zoomed Splash icon (`ic_splash_logo_inset.xml` 26% inset), top-anchored `AdsPolicyDialog` + `NativeAdCardHost` (clean white card, no blue top line), Paywall card spacing & fixed `68dp` Terms box | ✅ **DONE** | Verified `0px` CTA shift & clean Native Ad card on Samsung A07 |
| `TASK-WT1-SUB-0026` | `P0` | Play Billing subscriptions matching `CONVERT/info/Subcription.txt` (`timenow_premium` weekly `$3.99/Week`, `timenow_premium_monthly` `$9.99/Month`, `timenow_premium_yearly` `$49.99/Year`), `LimitedOfferDialog` → real `PaywallDialog`, English persona names, Brand Blue Home `Plus` button | ✅ **DONE** | `PlayBillingCatalogTest` & `PaywallPlanTest` PASS + verified on Samsung A07 |
| `TASK-WT1-I18N-0027` | `P0` | Complete 50-language I18n synchronization (`assets/i18n/translations.json`: 50 langs × 112 keys, `0` dead languages), modular `I18nCatalogParser` + `LanguagePickerDialog` + `LanguageRowFactory` (live switching + RTL left-alignment fix), shrunk `I18n.java` (`547→198` lines) & `OriginalDialogs.java` (`-374` lines) | ✅ **DONE** | `I18nCatalogTest` PASS (`50/50 × 112`) + verified `uk`, `zh-TW`, `en` on Samsung A07 |
| `TASK-WT1-REL-0028` | `P0` | Signed Play Console Release Build **`v3.0.1` (`versionCode=4`)** (`targetSdk=36`, Play Billing `9.1.0`, 16 KB aligned, `0` LAN/mock/test IDs, `7/7` JVM tests PASS) | ✅ **DONE** | [`com.photo.gps.timenow-v3.0.1-release.aab`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/apps/android/app/build/outputs/bundle/release/com.photo.gps.timenow-v3.0.1-release.aab) (`5.99 MB`, `jar verified`) + synced copy in `CONVERT/INFO/` |
| `TASK-WT1-NEXT-0029` | `P2` | **Deferred (`v3.1+`)**: Full Teamspace B2B integration (Android Checklist item UI, Project/Member CRUD, Google Sign-In/OTP, real Cloud upload S3/Drive/OneDrive, Backend production deployment — currently hidden `View.GONE` for Play v3.0.1) | ⏸️ **DEFERRED** | Audited in `OriginalDialogs.java`, `MainActivity.java`, `WatermarkModel.java`, `Backend/src/server.ts` |
| `TASK-WT1-NEXT-0030` | `P2` | **Optional AdMob Follow-up**: Create dedicated Native Advanced Ad Unit ID in AdMob Console to replace current `300x250 MEDIUM_RECTANGLE` fallback in `AndroidManifest.xml` (`NATIVE_ADVANCED_AD_UNIT_ID`) | ⏸️ **PENDING_CONFIG** | Current Banner fallback verified working in `NativeAdCardHost.java` |

---

## 5. Time Now `v3.0.7` (`versionCode=10`) Telemetry, Ad Revenue, Crashlytics/QA & Google Play Store Assets (`CONVERT/WORKTREE1/`, branch `feat/prototype2-ui`)

| Task ID | Priority | Scope & Deliverable | Status | Verification Evidence |
|---|:---:|---|:---:|---|
| `TASK-WT1-CRASH-0030` | `P0` | Firebase Crashlytics SDK (`19.0.3`) + `CrashlyticsSanitizer`, optional `android.hardware.screen.portrait` (`required="false"`), remove `Replay feature guide` & redundant saved notifications, white video snap icon, Splash ad preload + App Open Ad + Intro interstitials + `AdsPolicyDialog` spacing | ✅ **DONE** | `CrashlyticsSanitizerTest` PASS + Play Console manifest availability verified |
| `TASK-WT1-QA-0031` | `P0` | Automated & real-device QA on `SM-A507FN` fixing 5 bugs (Android 16 Startup ANR, `AdsPolicyDialog` button clip, Paywall subtitle truncation, `MessagingShareHelper` single-item fallback, `MapTileLoader` `hl=vi` + cache integrity) | ✅ **DONE** | Verified live on `SM-A507FN` with `0` crashes |
| `TASK-WT1-TEL-0032` | `P0` | Cut `memory_metric` & `task_event` GA4 spam (`63.3%` volume causing API sampling) via `TelemetryGuardPolicy.java` & refactored `AppPerformanceAndMemoryTracker.java` (emit only on RAM > 80% / failures) | ✅ **DONE** | `TelemetryGuardPolicyTest` PASS (`13/13` JVM tests PASS) |
| `TASK-WT1-ADREV-0033` | `P0` | Wire `AdRevenueReporter.java` (`OnPaidEventListener` → standard `ad_impression` with `value`/`currency`) across all 5 AdMob formats + `MANUAL_FIREBASE_AD_IMPRESSION` manifest flag | ✅ **DONE** | Live USD `precise` `ad_impression` events verified on `SM-A507FN` |
| `TASK-WT1-GA4-0034` | `P1` | Align all 9 GA4 Admin Custom Dimensions (`AnalyticsSchema.java` + `FirebaseAnalyticsManager.java`), create GA4 Audience `Real Users (Exclude IN2025)` (`properties/561596763/audiences/16425600599`), build signed Release **`v3.0.7` (`versionCode=10`)** AAB (`7.86 MB`) & APK (`10.41 MB`) | ✅ **DONE** | `AnalyticsSchemaTest` PASS, `jarsigner` + `aapt2` verified, synced to `CONVERT/INFO/` |
| `TASK-WT1-ASO-0035` | `P1` | Design & audit **3 complete Google Play Store asset sets (33 PNGs)** for **Time Now** (`set-1-precision-blue`, `set-2-obsidian-pro`, `set-3-field-amber` — Icon `512×512`, Cover `1024×500`, 5 Mobile `1080×1920`, 4 Tablet `1920×1080`, `preview_3_sets.html`, `audit_manifest.json`) | ✅ **DONE (AWAITING SELECTION)** | [`preview_3_sets.html`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/INFO/google-play-time-now/preview_3_sets.html) & `audit_manifest.json` (`33/33 PASS | 0 ERRORS`) |
| `TASK-WT1-NEXT-0031` | `P1` | **Play Console & AdMob Console Ops**: Select winning store graphic set (Bộ 1 / 2 / 3) to upload on Google Play Console, confirm AdMob ↔ Firebase auto-link (then flip `MANUAL_FIREBASE_AD_IMPRESSION="false"` to avoid 2× `ad_impression`), and disable `first_open` as Key Event in GA4 Admin | ⏳ **PENDING_USER_ACTION** | Ready in `CONVERT/INFO/google-play-time-now/` & `AndroidManifest.xml` |
