# Docs/rules.md — Canonical Engineering, Architecture & Governance Rules

> **Authority**: Together with [`AGENTS.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/AGENTS.md), this file is the **Canonical Runtime Law** of the **Time Now** (`com.photo.gps.timenow`) workspace.

---

## 1. Framework & Active Single-Source-of-Truth Architecture

- **Android Client (`apps/android/`)**:
  - Canonical Package / Application ID: `com.photo.gps.timenow` (versionCode `3`, versionName `"3.0.0"`, `minSdk = 26`, `compileSdk / targetSdk = 36`).
  - Language & Build Stack: **Java 8** (`VERSION_1_8`) built directly by `build_and_install_apk.ps1` (`aapt2` + `javac` + `d8` + `apksigner` + `bundletool` with 16KB alignment), matching `app/build.gradle.kts`.
  - UI & Modular Packages: Pure Android Views + centralized `CupertinoUi` design tokens, modularized into `com.nextai.camera.ui.paywall.*` (`PaywallDialog`, `PaywallPlanCardView`, `PaywallPlan`, `DialogInsetsHelper`) and `com.nextai.camera.media.*` (`VideoRecorderEngine`, `AudioEncoderLoop`).
  - Camera & Media Pipeline: **Android Camera2 API** + streaming H.264 `MediaCodec` `Surface` + AAC-LC `AudioEncoderLoop` (`MediaMuxer`, zero raw `Bitmap` buffering in RAM).
  - Monetization & Analytics: **Google Play Billing Library v9.1.0** (`PlayBillingManager` + `PlayBillingCatalog`), **Google Mobile Ads SDK v23.x** (`AdsManager`), **Firebase Analytics** (`FirebaseAnalyticsManager` reading `res/values/strings.xml`), and **Meta/Facebook SDK v18.0.3** (`FacebookAnalyticsManager`).
- **Native 16KB Prebuilts (`jniLibs/arm64-v8a/`)**:
  - 7 16KB-aligned ARM64 `.so` libraries packaged for Play Console compliance; not loaded eagerly at cold start unless explicitly invoked.

---

## 2. Mandatory Identity & Configuration Consistency Rules

1. **Single Active Codebase**: Maintain one compiled Java codebase and one canonical version (`versionCode = 3`, `versionName = "3.0.0"`, `com.photo.gps.timenow`) across `AndroidManifest.xml`, `app/build.gradle.kts`, `build_and_install_apk.ps1`, and documentation. Never leave dead/uncompiled Kotlin/Compose files alongside active Java sources.
2. **Product & SKU Identifiers**:
   - Application ID: `com.photo.gps.timenow`
   - Product Title: **Time Now** / **Time Now Plus**
   - Play Billing SKUs: `nextai_timenow_plus_weekly`, `nextai_timenow_plus_monthly`, `nextai_timenow_plus_annual`, `nextai_timenow_plus_lifetime`, `nextai_teamspace_biz_*`.

---

## 3. Advertising, Privacy & Secrets Hygiene Rules

1. **Production AdMob IDs**: `AdsManager.java` and `AndroidManifest.xml` maintain consistent production AdMob App ID (`ca-app-pub-4108090245719282~4971723590`) and unit IDs with no `Test*` production class names or debug test-suite UI.
2. **No Hardcoded Secrets or LAN Endpoints**: Never hardcode Firebase API keys, private `.pem`/`.jks` passwords, fake order IDs, or developer LAN IPs (`192.168.x.x`) in Java/Kotlin source files. Store Firebase configuration only in generated/standard `res/values/strings.xml`.
3. **Production Checklists**: Store signing credentials and Play Console setup references stay outside APK source in [`Tasksrequiring.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/Tasksrequiring.md) / Play Console config.

---

## 4. Coding, Naming & Documentation Conventions

- **Naming**:
  - Variables, functions, methods: `camelCase`
  - Classes, Jetpack Compose `@Composable` functions, TypeScript interfaces/types: `PascalCase`
  - Constants & SQLite/Room table names: `UPPER_SNAKE_CASE` or exact Room v61 parity snake_case (`new_watermarks_table`, `team_space_entry`, etc.)
- **Comments & Docstrings (AGENTS.md Rule #15)**:
  - Write JSDoc/KDoc for public APIs, complex business rules, cryptographic/steganographic algorithms (`JpegPacker`, `Aegis`), and non-obvious architectural decisions.
  - Comments must explain **WHY**, contracts, and edge-case risks — never repeat what the code already states.
- **Forbidden Libraries**:
  - Do not use `moment.js`, `com.secneo.apkwrapper.*`, or package-locked SenseTime `.lic` loaders (`ERR-20261026-004`).

---

## 5. Error Handling, Testing & Project Knowledge Loop

1. **Search Before Fixing**: When encountering any build, linker, runtime, or test error, agents MUST search [`PROJECT_ERROR.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/PROJECT_ERROR.md) and [`ACQUIREMENTS.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md) first.
2. **Never Weaken Tests**: Never delete, skip, or alter expected test assertions just to make a test suite green.
3. **Loop Guard**: If an issue cannot be resolved after **3 attempts** (or `max_fix_cycles: 5` in automated loops), stop immediately and report `[NEED_HUMAN_INTERVENTION]`.
4. **Update Project Memory**: Update `PROJECT_ERROR.md` and `ACQUIREMENTS.md` in the same commit whenever a reusable root cause or architectural optimization is verified.
5. **Commit Format**: Use `type(scope): subject` or `[TASK-ID][agent-name] Summary` and never report fabricated test results.

---

## 6. Hard Engineering Law — Anti-Vibe-Code, Dev Readability & Architecture Refactor Gate

1. **Zero Vibe-Code Monoliths (Readability Caps)**:
   - **File/Class Cap**: Target `<= 350` lines, hard limit **`<= 500` lines**. Never add new features or large UI flows inline inside legacy monoliths (`OriginalDialogs.java`, `MainActivity.java`, `WatermarkModel.java`) — extract dedicated feature classes/dialogs/renderers instead.
   - **Function/Method Cap**: Target `<= 40` lines, hard limit **`<= 80` lines**, nesting depth **`<= 3`**. Use early returns and cohesive named helpers.
   - **Honest Naming & Centralized Design Tokens**: Name classes/IDs accurately (never `Test*` for live production code). Keep colors, spacing, corner shapes (`dp`, `rounded`, `Theme`/`CupertinoUi`) and UI strings (`strings.xml`/i18n) centralized — never duplicate UI helpers or mix hardcoded bilingual UI strings.
2. **Logic Correctness, Runtime Safety & Production Hygiene**:
   - **No Swallowed Exceptions**: Empty `catch` blocks or `catch (Throwable ignored)` are forbidden in business logic, Camera/Media, IO, Network, Billing, and Persistence. Log with contextual tags and handle explicit safe fallbacks.
   - **Zero Production Mocks / Dev Endpoints / Unbounded Logs**: Never ship stubbed purchases (`PlayBillingManager` fake order IDs), hardcoded LAN IPs (`192.168.x.x`), hardcoded secrets/API keys, or uncapped log files in release paths.
   - **Lifecycle & Memory Discipline**: Cancel all `Handler`, `Animator`, `Listener`, `Camera2`, `AudioRecord`, and thread pools in `onDestroy()` / `onDismiss()`. Avoid unmanaged `new Thread(...)` spawns, multi-hundred raw `Bitmap` lists in RAM (stream media instead to prevent OOM), or cold-start loading of unreferenced `.so` native libraries.
3. **Single Source of Truth Architecture & Testability**:
   - Maintain **1 active build pipeline, 1 active language UI stack, and consistent `versionCode`/`packageName`** across scripts, manifests, Gradle, and docs (eliminate split-brain uncompiled dead code).
   - Separate **UI**, **State/ViewModel** (encapsulated fields), **Domain/Engine**, and **Data/Repository** layers so core business logic has deterministic unit tests.
4. **Mandatory Pre-Edit Architecture Gate**:
   - Before adding new features or modifying touched subsystems, agents MUST inspect architectural conformance against rules 6.1–6.3 and **report P0/P1/P2 refactor items to the user** before expanding technical debt.
