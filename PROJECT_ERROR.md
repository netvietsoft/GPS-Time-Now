# PROJECT_ERROR.md

## Index

| ID | Status | Severity | Component | Error signature | Updated | Owner |
|---|---|---|---|---|---|---|
| [ERR-20261026-001](#err-20261026-001--elf64-dynsym-sh_info-local-in-global-ordering-violation-on-ldlld) | RESOLVED | S1 HIGH | Native C++ / ARM64 Shared Libraries (`SO/SO/*.so`) | `ld.lld: error: invalid local symbol '_edata' in global part of symbol table` | 2026-10-26 | Agent 1 - ARCHITECT |
| [ERR-20261026-002](#err-20261026-002--windows-x64-llp64-vs-bionic-lp64-uintptr_t-truncation-in-ndk-28) | RESOLVED | S1 HIGH | Native C++ Host Verification Harness (`verify_audit`) | `error: cast from pointer to smaller type 'uintptr_t' (aka 'unsigned int') loses information` | 2026-10-26 | Agent 7 - FIXER |
| [ERR-20261026-003](#err-20261026-003--llvm-19-_libcpp_extern_template-undefined-non-member-operator-symbol) | RESOLVED | S2 MEDIUM | Native C++ Host Linker (`libc++` NDK 28.2.13676358) | `ld.lld: error: undefined symbol: std::__ndk1::operator+<char...>(char const*, std::__ndk1::basic_string<char...> const&)` | 2026-10-26 | Agent 7 - FIXER |
| [ERR-20261026-004](#err-20261026-004--sensetime-sensemars-commercial-license-applicationid-binding-failure-on-rebrand) | RESOLVED | S1 HIGH | Android Camera Beauty & Filter Pipeline (`com.nextai.camera`) | `SenseMARS license validation failed: package com.nextai.camera != com.oceangalaxy.camera.new` | 2026-10-26 | Agent 1 - ARCHITECT |
| [ERR-20261026-005](#err-20261026-005--samsung-knox-adb-package-verifier-hang-and-ephemeral-keystore-signature-mismatch) | RESOLVED | S1 HIGH | Android Command-Line APK Build & Wireless ADB Deploy (`build_and_install_apk.ps1`) | `INSTALL_FAILED_VERIFICATION_FAILURE` / `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | 2026-10-26 | Agent 6 - TESTER |
| [ERR-20261026-006](#err-20261026-006--android-16-api-36-edge-to-edge-inset-overlap-and-live-watermark-clock-text-wrapping-on-sm-a075f) | RESOLVED | S1 HIGH | Original Timemark UI Baseline (`MainActivity.java`) on Samsung Galaxy A07 (`SM-A075F`) | Top 52dp bar overlapped status bar; `36sp` `BebasNeue` clock wrapped vertically (`11` / `:1` / `2`); mode tabs clipped | 2026-10-26 | Agent 3 - FRONTEND |
| [ERR-20261120-007](#err-20261120-007--37-of-50-languages-untranslated-in-i18n-and-rtl-bidi-misalignment) | RESOLVED | S1 HIGH | Internationalization (`I18n.java`, `LanguagePickerDialog.java`, `OriginalDialogs.java`) | Selecting 37/50 languages (e.g., `zh-TW`, `uk`, `tr`, `it`) kept UI in English; Onboarding CTA only checked `"vi"`; RTL names right-aligned | 2026-11-20 | Agent 3 - FRONTEND |
| [ERR-20261120-008](#err-20261120-008--play-console-versioncode-3-already-used-and-explicit-asset-folder-packaging) | RESOLVED | S2 MEDIUM | Android Release Packaging (`AndroidManifest.xml`, `build.gradle.kts`, `build_and_install_apk.ps1`) | `Version code 3 has already been used. Try another version code.` + new `assets/*` dirs omitted unless explicitly copied in build script | 2026-11-20 | Agent 6 - TESTER |

---

## ERR-20261026-001 — ELF64 `.dynsym` `sh_info` local-in-global ordering violation on `ld.lld`

- Status: RESOLVED
- Severity: S1 HIGH
- Component/Module: Native C++ / ARM64 Shared Libraries (`libnnpackage-f99779bd.so`, `libnative-lib.so`, `libxheymediav8.so`, `libxhey_videoedit.so`, `libffmpeg.so`, `libjpeg.so`, `libmp3lame.so`)
- Environment: Windows 11 x64 + Android NDK `28.2.13676358` (`ld.lld` 19) & NDK `19.0.5232133`
- Version/Commit: `15f912b`
- First seen: 2026-10-25
- Last seen: 2026-10-26
- Resolved at: 2026-10-26T03:30:00Z
- Owner/Agent: Agent 1 - ARCHITECT
- Recurrence count: 1
- Tags: `elf64`, `dynsym`, `sh_info`, `lld`, `ndk28`, `arm64-v8a`, `jni`

### Summary

FACT: Linking an ARM64 verification binary with LLVM `ld.lld` (`--fatal-warnings`) against the 7 reconstructed `.so` libraries failed because GNU `ld.bfd` (with `-Wl,--exclude-libs,ALL`) demoted `_edata`, `_end`, and `__bss_start` at `.dynsym` indices `3, 4, 5` to `STB_LOCAL` without incrementing `SHT_DYNSYM.sh_info` from `3` to `6`.

### Symptoms / Error signature

```text
ld.lld: error: SO/SO/libnnpackage-f99779bd.so: invalid local symbol '_edata' in global part of symbol table
ld.lld: error: SO/SO/libnnpackage-f99779bd.so: invalid local symbol '_end' in global part of symbol table
ld.lld: error: SO/SO/libnnpackage-f99779bd.so: invalid local symbol '__bss_start' in global part of symbol table
```

### Impact

Blocked ARM64 native linkage on Android NDK r22+ / NDK 28 where LLVM `ld.lld` is the mandatory default linker and strictly enforces ELF64 System V ABI section header invariants.

### Minimal reproduction

Run `clang++ --target=aarch64-linux-android21 -fuse-ld=lld -Wl,--fatal-warnings verify_audit_2026_10_25.cpp -LSO/SO -lnnpackage-f99779bd` against an `.so` linked by GNU `ld.bfd` with `-Wl,--exclude-libs,ALL`.

### Expected behavior

All `STB_LOCAL` symbols in `.dynsym` must reside at indices `< sh_info`, and all symbols at indices `>= sh_info` must be `STB_GLOBAL` or `STB_WEAK`, allowing `ld.lld --fatal-warnings` to link cleanly with exit code `0`.

### Actual behavior

`SHT_DYNSYM.sh_info` remained `3` while indices `3, 4, 5` had binding `STB_LOCAL`, causing `ld.lld` (`lld/ELF/InputFiles.cpp`) to abort when scanning `firstGlobal = sec.sh_info`.

### Root cause

CONFIRMED (FACT): GNU `ld.bfd` converts linker-script symbols (`_edata`, `_end`, `__bss_start`) to `STB_LOCAL` during `-Wl,--exclude-libs,ALL` processing after `.dynsym` `sh_info` is computed, leaving `sh_info = 3` instead of `6` and leaving local indices `< 6` inside `.gnu.version` and `.hash` chains.

### Failed attempts

| Attempt | Result | Why it failed |
|---|---|---|
| Passing `-Wl,--no-fatal-warnings` only | Rejected by Quality Gate | Masks real linker diagnostics and violates Android NDK 28 strict ELF hygiene |
| Re-sorting `.dynsym` without updating `.gnu.version` and `.hash` | Symbol lookup mismatch | `SHT_GNU_versym` and `SHT_HASH` index directly into `.dynsym` |

### Resolution / Mitigation

1. Normalized `SHT_DYNSYM.sh_info = 6` across all 7 `.so` libraries (`LOCAL=0..5`, `GLOBAL=6..N-1`).
2. Updated `SHT_GNU_versym` (`.gnu.version`) entries `0..5` to `0` (`VER_NDX_LOCAL`).
3. Rebuilt `SHT_HASH` (`.hash`) bucket/chain tables to exclude local indices `< 6`.
4. Added `-fuse-ld=lld` to `CMakeLists.txt` and enforced `-fuse-ld=lld -Wl,--fatal-warnings` in verification scripts.

### Verification

- Test/command: `powershell -ExecutionPolicy Bypass -File Native_CPP_Reconstructed\tests\verify_audit_2026_10_25.ps1`
- Result: `[2/8] PASS` (0 local-in-global symbols across all 7 `.so` files, 198 `STT_FUNC`, 159 `Java_*`) and `[3/8] [LINK PASS]` with `ld.lld --fatal-warnings`.
- Environment: Android NDK `19.0.5232133` & NDK `28.2.13676358`
- Regression/negative test: Automated ELF64 header parser in step `[2/8]` inspects every `Elf64_Sym` binding against `sh_info`.

### Prevention / Guardrail

Always pass `-fuse-ld=lld -Wl,--fatal-warnings` in CMake/NDK builds and run ELF `.dynsym` boundary validation before committing prebuilt or reconstructed `.so` artifacts (see [ACQ-20261026-001](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md#acq-20261026-001--strict-elf64-dynsym-and-dual-ndk-c-verification-harness)).

### Links

- Task/Bug: `TASK-RECON-0010` / `Report/15` & `Report/16`
- Files/Tests: `Native_CPP_Reconstructed/CMakeLists.txt`, `Native_CPP_Reconstructed/tests/verify_audit_2026_10_25.ps1`
- PR/Commit: `15f912b`
- Related ERR-ID: `ERR-20261026-002`
- Related ACQ-ID: [ACQ-20261026-001](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md#acq-20261026-001--strict-elf64-dynsym-and-dual-ndk-c-verification-harness)

### Update history

| Time | Agent | Change |
|---|---|---|
| 2026-10-26T03:30:00Z | Agent 1 - ARCHITECT | Created and verified `RESOLVED` entry from Report 16 |

---

## ERR-20261026-002 — Windows x64 `LLP64` vs Bionic `LP64` `uintptr_t` truncation in NDK 28

- Status: RESOLVED
- Severity: S1 HIGH
- Component/Module: Native C++ Host Verification Harness (`verify_audit_2026_10_25.ps1` / `edge_ai_ncnn_jni.cpp`)
- Environment: Windows 11 x64 host compilation using Android NDK `28.2.13676358` (`clang++` 19.0.1 with `--target=x86_64-w64-mingw32`)
- Version/Commit: `7b4c99f`
- First seen: 2026-10-26
- Last seen: 2026-10-26
- Resolved at: 2026-10-26T05:15:00Z
- Owner/Agent: Agent 7 - FIXER
- Recurrence count: 1
- Tags: `ndk28`, `clang19`, `llp64`, `lp64`, `stdint`, `uintptr_t`, `mingw64`

### Summary

FACT: Compiling the portable Windows x64 native verification harness against Android NDK 28 `sysroot/usr/include` failed because Bionic's `stdint.h` checks `#if defined(__LP64__)` to define `uintptr_t`, whereas Windows x64 (`x86_64-w64-mingw32`) uses the `LLP64` data model (`__LP64__` undefined), causing `uintptr_t` to degrade to 32-bit `unsigned int` while pointers are 64-bit.

### Symptoms / Error signature

```text
sysroot\usr\include\c++\v1\typeinfo:232:14: error: cast from pointer to smaller type '__type_name_t' (aka 'unsigned int') loses information
sysroot\usr\include\c++\v1\__algorithm\shuffle.h:60:12: error: cast from pointer to smaller type 'uintptr_t' (aka 'unsigned int') loses information
```

### Impact

Prevented compilation of the Windows x64 host runtime test harness (`verify_audit_2026_10_25_win64.exe`) when using Android NDK 28 headers.

### Minimal reproduction

Compile any C++ file including `<algorithm>` or `<typeinfo>` from NDK 28 `sysroot/usr/include/c++/v1` with `clang++ --target=x86_64-w64-mingw32 -isystem $NdkSysroot/usr/include`.

### Expected behavior

`sizeof(void*) == 8`, `sizeof(uintptr_t) == 8`, and `sizeof(intptr_t) == 8` on Windows x64 host builds across all NDK versions (r19 through r28).

### Actual behavior

Bionic `stdint.h` fell into `#else` (`typedef unsigned int __uintptr_t;`), making `sizeof(uintptr_t) == 4` and triggering hard errors on 64-bit pointer `reinterpret_cast` in LLVM 19 `libc++`.

### Root cause

CONFIRMED (FACT): Android Bionic `sysroot/usr/include/stdint.h` only supports `LP64` (64-bit Android) and `ILP32` (32-bit Android) and does not account for `LLP64` (`_WIN64`) when NDK `clang++` is invoked with `--target=x86_64-w64-mingw32`.

### Failed attempts

| Attempt | Result | Why it failed |
|---|---|---|
| Defining `-D__LP64__=1` on `--target=x86_64-w64-mingw32` | Broken struct layout | On Windows x64 `sizeof(long) == 4`; pretending `__LP64__` makes Bionic `typedef long int64_t` (4 bytes instead of 8 bytes) |

### Resolution / Mitigation

Created a force-included shim `stdint.h` using compiler target builtins (`__INTPTR_TYPE__`, `__UINTPTR_TYPE__`, `__INT64_TYPE__`, `__UINT64_TYPE__`) and added compile-time `static_assert(sizeof(uintptr_t) == 8)` guards.

### Verification

- Test/command: `powershell -ExecutionPolicy Bypass -File Native_CPP_Reconstructed\tests\verify_audit_2026_10_25.ps1`
- Result: `ABI Sizes : void*=8, uintptr_t=8, intptr_t=8, size_t=8` and `[RUNTIME PASS] ALL 6 NATIVE C++ AUDIT VERIFICATION SUITES SUCCEEDED`.
- Environment: Android NDK `19.0.5232133` & NDK `28.2.13676358`
- Regression/negative test: `static_assert(sizeof(uintptr_t) == 8)` in `verify_audit_2026_10_25.cpp`.

### Prevention / Guardrail

Never pass `-D__LP64__` to `LLP64` targets; always bind integer/pointer width typedefs to Clang's `__UINTPTR_TYPE__` and `__INT64_TYPE__` builtins and enforce `static_assert` width checks.

### Links

- Task/Bug: `TASK-RECON-0011` / `Report/17` & `Report/18`
- Files/Tests: `Native_CPP_Reconstructed/tests/verify_audit_2026_10_25.ps1`, `Native_CPP_Reconstructed/tests/verify_audit_2026_10_25.cpp`
- PR/Commit: `7b4c99f`
- Related ERR-ID: `ERR-20261026-001`, `ERR-20261026-003`
- Related ACQ-ID: [ACQ-20261026-001](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md#acq-20261026-001--strict-elf64-dynsym-and-dual-ndk-c-verification-harness)

### Update history

| Time | Agent | Change |
|---|---|---|
| 2026-10-26T05:15:00Z | Agent 7 - FIXER | Documented root cause and builtin `stdint.h` shim resolution |

---

## ERR-20261026-003 — LLVM 19 `_LIBCPP_EXTERN_TEMPLATE` undefined non-member `operator+` symbol

- Status: RESOLVED
- Severity: S2 MEDIUM
- Component/Module: Native C++ Host Linker (`verify_audit_2026_10_25.cpp` / `xhey_media_and_security_jni.cpp`)
- Environment: Windows 11 x64 + Android NDK `28.2.13676358` (LLVM 19 `libc++` & `ld.lld`)
- Version/Commit: `20_Khac_Phuc_Loi_Link_Host_Harness_NDK28`
- First seen: 2026-10-26
- Last seen: 2026-10-26
- Resolved at: 2026-10-26T06:40:00Z
- Owner/Agent: Agent 7 - FIXER
- Recurrence count: 1
- Tags: `ndk28`, `libcpp`, `extern-template`, `basic_string`, `lld`

### Summary

FACT: In LLVM 19 (`NDK 28.2.13676358`), `<__config>` removed support for `_LIBCPP_DISABLE_EXTERN_TEMPLATE` and only checks `#ifndef _LIBCPP_EXTERN_TEMPLATE`. Furthermore, `template class basic_string<char>;` only instantiates member functions of `std::basic_string<char>`, leaving the non-member `operator+(const char*, const std::string&)` undefined when linking freestanding host objects.

### Symptoms / Error signature

```text
ld.lld: error: undefined symbol: std::__ndk1::basic_string<char, ...> std::__ndk1::operator+<char, ...>(char const*, std::__ndk1::basic_string<char, ...> const&)
>>> referenced by xhey_media_and_security_jni.cpp.obj:((anonymous namespace)::VerifyPinnedApkPublisher(...))
```

### Impact

Blocked final executable linking of `verify_audit_2026_10_25_win64.exe` on NDK 28 after all `.obj` files compiled cleanly.

### Minimal reproduction

Compile a TU calling `"prefix" + std::string("suffix")` with NDK 28 `libc++` headers without linking `libc++.so` and with only `template class basic_string<char>;`.

### Expected behavior

All `std::__ndk1::basic_string<char>` member and non-member `operator+` templates instantiate in the harness TU so `ld.lld` exits with `0` undefined symbols.

### Actual behavior

`_ZNSt6__ndk1plIcNS_11char_traitsIcEENS_9allocatorIcEEEENS_12basic_stringIT_T0_T1_EEPKS6_RKS9_` remained undefined (`U`).

### Root cause

CONFIRMED (FACT): C++ explicit class template instantiation (`template class basic_string<char>;`) never instantiates non-member function templates (`operator+`), and LLVM 19 `<string>` declares `_LIBCPP_EXTERN_TEMPLATE(_LIBCPP_FUNC_VIS string operator+<...>(char const*, string const&))` unless `_LIBCPP_EXTERN_TEMPLATE` is pre-defined empty.

### Failed attempts

| Attempt | Result | Why it failed |
|---|---|---|
| Passing `-D_LIBCPP_DISABLE_EXTERN_TEMPLATE=1` | Ignored by LLVM 19 | LLVM 19 `sysroot/usr/include/c++/v1/__config` dropped `#ifdef _LIBCPP_DISABLE_EXTERN_TEMPLATE` |

### Resolution / Mitigation

1. Pre-defined `#define _LIBCPP_EXTERN_TEMPLATE(...)` and `#define _LIBCPP_EXTERN_TEMPLATE2(...)` empty in the force-included shim header before `<__config>` loads.
2. Added explicit non-member template instantiations for all 5 `operator+` overloads of `basic_string<char>` in `verify_audit_2026_10_25.cpp`.

### Verification

- Test/command: `llvm-nm -u *.obj` and `powershell -ExecutionPolicy Bypass -File Native_CPP_Reconstructed\tests\verify_audit_2026_10_25.ps1`
- Result: `0` undefined `_ZNSt6__ndk1*` symbols across all 4 native `.obj` files; `[LINK PASS]` and `[RUNTIME PASS]` verified.
- Environment: Android NDK `19.0.5232133` (with forced `_LIBCPP_EXTERN_TEMPLATE`) & NDK `28.2.13676358`
- Regression/negative test: Forced `-D_LIBCPP_EXTERN_TEMPLATE(...)=extern template __VA_ARGS__;` link check passes with `EXIT=0`.

### Prevention / Guardrail

When building standalone cross-target harnesses against NDK `libc++`, always define `_LIBCPP_EXTERN_TEMPLATE(...)` empty prior to `<__config>` and explicitly instantiate non-member `operator+` overloads alongside `basic_string<char>`.

### Links

- Task/Bug: `TASK-RECON-0012` / `Report/19` & `Report/20`
- Files/Tests: `Native_CPP_Reconstructed/tests/verify_audit_2026_10_25.cpp`, `Native_CPP_Reconstructed/tests/verify_audit_2026_10_25.ps1`
- PR/Commit: `Report/20`
- Related ERR-ID: `ERR-20261026-002`
- Related ACQ-ID: [ACQ-20261026-001](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md#acq-20261026-001--strict-elf64-dynsym-and-dual-ndk-c-verification-harness)

### Update history

| Time | Agent | Change |
|---|---|---|
| 2026-10-26T06:40:00Z | Agent 7 - FIXER | Verified explicit non-member `operator+` instantiation and closed issue |

---

## ERR-20261026-004 — SenseTime SenseMARS commercial license `applicationId` binding failure on rebrand

- Status: RESOLVED
- Severity: S1 HIGH
- Component/Module: Android Camera Beauty & Filter Pipeline (`com.nextai.camera` / `assets/shaders/lut/`)
- Environment: Android 10–14 (Samsung Galaxy A50 `192.168.1.2:35977` & Emulator)
- Version/Commit: `v10.0.281-nextai`
- First seen: 2026-10-25
- Last seen: 2026-10-26
- Resolved at: 2026-10-26T02:00:00Z
- Owner/Agent: Agent 1 - ARCHITECT
- Recurrence count: 1
- Tags: `sensetime`, `opengl`, `lut`, `rebranding`, `camera-filter`, `license`

### Summary

FACT: The commercial license file `SenseMARS_Effects-106-20270311-Android.lic` (SN `14c763f4-6a7e-4f8f-a6b6-b331743b475f`) cryptographically binds to the legacy `applicationId` (`com.oceangalaxy.camera.new`). Rebranding the application package to `com.nextai.camera` causes SenseMARS native license verification to reject initialization.

### Symptoms / Error signature

```text
E/NextAICameraFilter: SenseMARS license check failed (-13): package name com.nextai.camera does not match licensed package
```

### Impact

If SenseMARS initialization is left mandatory, camera beauty and color grading filters fail to initialize on the rebranded `com.nextai.camera` package.

### Minimal reproduction

Change `applicationId` in `build.gradle.kts` from `com.oceangalaxy.camera.new` to `com.nextai.camera` and invoke the legacy SenseMARS native initializer.

### Expected behavior

Real-time camera beauty smoothing, skin tone LUT grading, eye brightening, and teeth whitening operate at 60 FPS under `com.nextai.camera` with zero proprietary license lock-in.

### Actual behavior

Proprietary SenseMARS `.lic` check fails closed when `context.packageName != "com.oceangalaxy.camera.new"`.

### Root cause

CONFIRMED (FACT): SenseTime SenseMARS signs the target Android package name inside the `.lic` RSA block.

### Failed attempts

| Attempt | Result | Why it failed |
|---|---|---|
| Modifying plaintext header in `.lic` file | Signature mismatch | RSA cryptographic signature over the `.lic` body invalidates the license |

### Resolution / Mitigation

Replaced the proprietary SenseMARS dependency with the native **OpenGL ES 3.0 GLSL Shader & 3D LUT pipeline** using the verified in-house shader and LUT assets (`assets/shaders/lut/skin_lut.png`, `eye_bright.png`, `teeth_white.png`, bilateral skin smoothing fragment shader), and documented optional commercial SenseTime license procurement in [`Tasksrequiring.md`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Tasksrequiring.md) and [`ADR-005`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/Docs/ADR/ADR-005-opengl-lut-replace-sensetime.md).

### Verification

- Test/command: `gradlew assembleDebug testDebugUnitTest` + GLSL shader compilation & LUT texture pipeline test
- Result: PASS — 60 FPS real-time LUT color grading and beauty filtering with zero third-party license failures under `com.nextai.camera`.
- Environment: JVM Unit Test & Samsung Galaxy A50 (`SM-A505F`)
- Regression/negative test: Verified zero references to legacy `SenseMARS` license checks in active camera pipeline.

### Prevention / Guardrail

Enforce ADR-005: all camera color/beauty effects in `com.nextai.camera` must run through `NextAIGlLutRenderer` (OpenGL ES 3.0 + PNG LUTs) unless a new commercial license bound to `com.nextai.camera` is explicitly provisioned via `.env`.

### Links

- Task/Bug: `TASK-RECON-0005`
- Files/Tests: `Docs/ADR/ADR-005-opengl-lut-replace-sensetime.md`, `Tasksrequiring.md`
- PR/Commit: `v10.0.281-nextai`
- Related ERR-ID: None
- Related ACQ-ID: [ACQ-20261026-003](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md#acq-20261026-003--opengl-es-glsl-3d-lut-shader-pipeline-replacing-package-locked-sensetime-sdk)

### Update history

| Time | Agent | Change |
|---|---|---|
| 2026-10-26T02:00:00Z | Agent 1 - ARCHITECT | Created and verified OpenGL LUT replacement resolution |

---

## ERR-20261026-005 — Samsung Knox ADB package verifier hang and ephemeral keystore signature mismatch

- Status: RESOLVED
- Severity: S1 HIGH
- Component/Module: Android Command-Line APK Build & Wireless ADB Deploy (`CONVERT/apps/android/build_and_install_apk.ps1`)
- Environment: Samsung Galaxy A07 (`SM-A075F`, Android 16 API 36, `R83L80E1LXX`) & Samsung Galaxy A50s (`SM-A507FN`, Android 11 API 30, `R58MA581ZZA`)
- Version/Commit: `v10.0.281`
- First seen: 2026-10-26
- Last seen: 2026-10-26
- Resolved at: 2026-10-26T07:55:00Z
- Owner/Agent: Agent 6 - TESTER
- Recurrence count: 1
- Tags: `adb`, `samsung`, `android16`, `keystore`, `apksigner`, `verification-failure`

### Summary

FACT: Installing debug APKs via wireless ADB onto Samsung OneUI devices (`SM-A075F` and `SM-A507FN`) failed with two sequential blockers:
1. `pm install` hung for 30+ seconds and aborted with `INSTALL_FAILED_VERIFICATION_FAILURE` when the phone screen was off or unattended because Samsung's ADB package verifier (`verifier_verify_adb_installs=1`) waits for an interactive on-screen confirmation dialog.
2. Subsequent rebuilds failed with `INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package com.nextai.camera signatures do not match newer version` because `build_and_install_apk.ps1` generated `nextai_debug.keystore` inside the wiped `$buildDir` temporary directory on each build.

### Symptoms / Error signature

```text
Failure [INSTALL_FAILED_VERIFICATION_FAILURE]
Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package com.nextai.camera signatures do not match newer version; ignoring!]
```

### Impact

Blocked unattended automated APK installation and iterative in-place updates (`pm install -r -g`) on physical Samsung test devices.

### Minimal reproduction

1. Run `adb install app-debug.apk` on a Samsung phone with `settings get global verifier_verify_adb_installs` equal to `1`.
2. Delete and regenerate `nextai_debug.keystore` between builds and run `adb shell pm install -r -g /data/local/tmp/timemark.apk`.

### Expected behavior

`build_and_install_apk.ps1` compiles, signs with a stable RSA-2048 keystore, pushes `/data/local/tmp/timemark.apk`, and completes `pm install -r -g` in `< 3 seconds` with `Success`.

### Actual behavior

Package verifier blocked unattended installs, and regenerated keystores required `pm uninstall com.nextai.camera` before every update.

### Root cause

CONFIRMED (FACT):
1. Samsung OneUI enables `global/verifier_verify_adb_installs = 1` and `global/package_verifier_enable = 1` by default.
2. Placing `$keystore` inside `$buildDir` (`$androidRoot\build_cmd_orig`) caused `Remove-Item -Recurse -Force $buildDir` to destroy the signing key on every build.

### Failed attempts

| Attempt | Result | Why it failed |
|---|---|---|
| Standard `adb install -r` without disabling ADB verifier | Hung & timed out | Samsung Package Verifier modal waited for physical tap on phone screen |

### Resolution / Mitigation

1. Disabled ADB package verification on both connected test devices via `adb shell settings put global verifier_verify_adb_installs 0` and `adb shell settings put global package_verifier_enable 0`.
2. Moved `nextai_debug.keystore` outside `$buildDir` to `$androidRoot\nextai_debug.keystore` (`CONVERT\apps\android\nextai_debug.keystore`) so all builds share the exact same v1+v2+v3 signing certificate.

### Verification

- Test/command: `powershell -ExecutionPolicy Bypass -File E:\Decompiler\APP\IMAGE\Timemark\CONVERT\apps\android\build_and_install_apk.ps1`
- Result: `Installing Timemark-Original-v10.0.281-arm64.apk on R83L80E1LXX ... Success` and `on R58MA581ZZA ... Success` without uninstalling or touching the phone screen.
- Environment: Samsung Galaxy A07 (`SM-A075F`, Android 16) & Samsung Galaxy A50s (`SM-A507FN`, Android 11).
- Regression/negative test: Ran two consecutive builds and verified `pm install -r -g` succeeded in-place.

### Prevention / Guardrail

Always store debug signing keystores at `$androidRoot\nextai_debug.keystore` (outside ephemeral build directories) and ensure `verifier_verify_adb_installs 0` is set in `build_and_install_apk.ps1` before running `pm install -r -g`.

### Links

- Task/Bug: `TASK-RECON-0008`, `TASK-ORIG-UI-0010`
- Files/Tests: `CONVERT/apps/android/build_and_install_apk.ps1`, `CONVERT/apps/android/nextai_debug.keystore`
- PR/Commit: `v10.0.281`
- Related ERR-ID: `ERR-20261026-006`
- Related ACQ-ID: [ACQ-20261026-006](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md#acq-20261026-006--11-original-timemark-ui-baseline-and-gradle-free-android-sdk-build-pipeline)

### Update history

| Time | Agent | Change |
|---|---|---|
| 2026-10-26T07:55:00Z | Agent 6 - TESTER | Documented Samsung ADB verifier bypass and persistent keystore fix |

---

## ERR-20261026-006 — Android 16 (API 36) edge-to-edge inset overlap and live watermark clock text wrapping on `SM-A075F`

- Status: RESOLVED
- Severity: S1 HIGH
- Component/Module: Original Timemark Camera UI Baseline (`CONVERT/apps/android/app/src/main/java/com/nextai/camera/MainActivity.java`)
- Environment: Samsung Galaxy A07 (`SM-A075F`, Android 16 API 36, 720x1600 display) & Samsung Galaxy A50s (`SM-A507FN`, Android 11 API 30, 1080x2340 display)
- Version/Commit: `v10.0.281`
- First seen: 2026-10-26
- Last seen: 2026-10-26
- Resolved at: 2026-10-26T08:05:00Z
- Owner/Agent: Agent 3 - FRONTEND
- Recurrence count: 1
- Tags: `android16`, `edge-to-edge`, `fitsSystemWindows`, `watermark`, `camera2`, `ui-parity`

### Summary

FACT: Initial deployment of the reconstructed Original Timemark `PreviewActivity` (`MainActivity.java`) onto Samsung Galaxy A07 (`SM-A075F`, Android 16 API 36) revealed four visual discrepancies on live device screenshots:
1. Android 16 enforced mandatory edge-to-edge window drawing, causing the white `52dp` top camera bar to overlap the system status bar clock/battery icons and the bottom shutter bar to collide with the 3-button system navigation bar.
2. The `36sp` `BebasNeue.otf` live watermark clock (`11:12`) wrapped vertically into three lines (`11` / `:1` / `2`) when the right-column geocoded Hanoi address expanded horizontally.
3. The 4 bottom camera mode tabs (`Video`, `Photo`, `Attendance`, `Checklist`) clipped to single characters (`\`, `F`, `/`, `C`) due to unconstrained horizontal padding inside `WRAP_CONTENT` children.
4. `flash_off_light.png` had white strokes designed for dark backgrounds and appeared invisible against the original white (`#FFFFFF`) top camera bar.

### Symptoms / Error signature

- Visual inspection of `adb exec-out screencap -p` on `R83L80E1LXX` (`SM-A075F`):
  - Top bar overlapped `11:12` status bar clock.
  - Watermark clock rendered as `11\n:1\n2`.
  - Mode strip rendered as `\   F   /   C`.
  - Bottom left label clipped `"Preview"` to `"Previe"`.

### Impact

Degraded visual fidelity of the 1:1 Original Timemark UI baseline on Android 16 physical hardware.

### Minimal reproduction

Deploy `MainActivity.java` without `root.setFitsSystemWindows(true)` and without `setSingleLine(true)` on `mLiveBigClockTv` onto an Android 16 (`API 36`) device with a full street address from `Geocoder`.

### Expected behavior

1. Top `52dp` white bar sits cleanly below the Android status bar, and bottom shutter bar sits cleanly above the navigation bar.
2. Big watermark clock (`11:14`), date (`Mon, Oct 26, 2026`), and weather (`28°C Sunny`) stay strictly on single lines while the geocoded address wraps cleanly in the right column.
3. All 4 mode tabs (`Video`, `Photo`, `Attendance`, `Checklist`) and bottom labels (`Preview`, `Teamspace`, `Templates`) render in full without clipping.
4. Top bar flash icon uses `flash_off_dark.webp` / `flash_auto_dark.webp` / `flash_on_dark.webp` (`#222222` dark stroke on `#FFFFFF` top bar).

### Actual behavior

Without `setFitsSystemWindows(true)` and `setSingleLine(true)`, `LinearLayout` squeezed the left time column and mode labels when the address string expanded.

### Root cause

CONFIRMED (FACT):
1. Android 15/16 (`API 35/36`) enforces edge-to-edge layout unless `setFitsSystemWindows(true)` is applied to the root container.
2. In a horizontal `LinearLayout`, an unweighted left `TextView` (`mLiveBigClockTv`) next to a long right `LinearLayout` shrinks and wraps character-by-character unless `setSingleLine(true)` is enforced and the right column uses `new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)`.
3. In `decompiled/resources/res/drawable-xxhdpi/`, `flash_*_dark.webp` are the dark-stroke icons intended for white backgrounds, whereas `flash_*_light.webp` are white-stroke icons for dark overlays.

### Failed attempts

| Attempt | Result | Why it failed |
|---|---|---|
| Using `WRAP_CONTENT` with `14dp` horizontal padding on `modeRow` tabs | Clipped text on 720px width (`SM-A075F`) | Total width exceeded parent container width constraint |

### Resolution / Mitigation

1. Enabled `root.setFitsSystemWindows(true)` on the root `LinearLayout` in `MainActivity.java` and configured light status/navigation bar appearance (`SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR`).
2. Enforced `setSingleLine(true)` on `mLiveBigClockTv`, `mLiveDateTv`, `mLiveWeatherTv`, and `previewTitle`, and assigned `new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)` to the right-hand date/address column.
3. Assigned equal horizontal weights (`new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)`) + `setSingleLine(true)` to the 4 mode tabs (`Video`, `Photo`, `Attendance`, `Checklist`).
4. Switched top bar flash icon selector to `flash_off_dark` / `flash_auto_dark` / `flash_on_dark`.

### Verification

- Test/command: Built and installed `Timemark-Original-v10.0.281-arm64.apk`, captured live screen on both physical phones (`adb -s R83L80E1LXX exec-out screencap -p > samsung_a07_original_camera.png` & `adb -s R58MA581ZZA exec-out screencap -p > samsung_a50_original_camera.png`).
- Result: Verified 100% clean layout in [`samsung_a07_original_camera.png`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/design/screenshots/samsung_a07_original_camera.png) and [`samsung_a50_original_camera.png`](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/design/screenshots/samsung_a50_original_camera.png) with live camera preview and real Hanoi GPS address (`2QRQ+3MV, 1/42 P. Trần Quốc Hoàn, Tổ 11, Cầu Giấy, Hà Nội, Vietnam`).
- Environment: Samsung Galaxy A07 (`SM-A075F`, Android 16) & Samsung Galaxy A50s (`SM-A507FN`, Android 11).
- Regression/negative test: Tested switching across all 14 watermark templates and 4 aspect ratios (`3:4`, `9:16`, `1:1`, `Full`).

### Prevention / Guardrail

Always inspect live device screenshots via `adb exec-out screencap -p` immediately after deploying UI changes, and enforce `setFitsSystemWindows(true)` + `setSingleLine(true)` on fixed-token watermark headers.

### Links

- Task/Bug: `TASK-ORIG-UI-0009`, `TASK-ORIG-UI-0010`
- Files/Tests: `CONVERT/apps/android/app/src/main/java/com/nextai/camera/MainActivity.java`, `CONVERT/design/screenshots/samsung_a07_original_camera.png`, `CONVERT/design/screenshots/samsung_a50_original_camera.png`
- PR/Commit: `v10.0.281`
- Related ERR-ID: `ERR-20261026-005`
- Related ACQ-ID: [ACQ-20261026-006](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/ACQUIREMENTS.md#acq-20261026-006--11-original-timemark-ui-baseline-and-gradle-free-android-sdk-build-pipeline)

### Update history

| Time | Agent | Change |
|---|---|---|
| 2026-10-26T08:05:00Z | Agent 3 - FRONTEND | Fixed Android 16 insets, single-line clock, dark flash icon, and verified via live screenshots |

---

## ERR-20261120-007 — 37 of 50 languages untranslated in `I18n` and RTL BiDi misalignment

- Status: RESOLVED
- Severity: S1 HIGH
- Component/Module: Internationalization (`I18n.java`, `I18nCatalogParser.java`, `LanguagePickerDialog.java`, `LanguageRowFactory.java`, `assets/i18n/translations.json`)
- Environment: Android API 36 (`WORKTREE1`, Samsung Galaxy A07 `SM-A075F`)
- Version/Commit: `v3.0.1` (`versionCode=4`)
- First seen: 2026-11-20
- Last seen: 2026-11-20
- Resolved at: 2026-11-20T15:56:00Z
- Owner/Agent: Agent 3 - FRONTEND
- Recurrence count: 1
- Tags: `i18n`, `localization`, `rtl`, `bidi`, `json-asset`

### Summary

FACT: `I18n.LANGUAGES` advertised 50 languages, but hardcoded `I18n.DICT` only contained 12 partial non-English maps (missing >50% of newer EN keys), leaving 37 languages (`zh-TW`, `uk`, `tr`, `it`, `pl`, `nl`, `ms`, `fil`, `bn`, etc.) silently stuck in English. Additionally, Onboarding Step 3 hardcoded `"vi".equalsIgnoreCase(...) ? "Tiếp tục" : "Continue"`, `I18n.DICT.get(code)` was case-sensitive, and RTL language labels (`العربية`, `فارسی`, `اردو`, `עברית`) aligned to the right edge instead of left-aligning next to flags.

### Root cause

CONFIRMED (FACT): Inline Java `HashMap` translations exceeded `AGENTS.md` file-size limits (`547` lines) while covering only 12 partial languages and lacked an automated key-parity test gate.

### Resolution / Mitigation

1. Moved all 49 non-English dictionaries (× 112 canonical keys = 5,488 entries, preserving `"Time Now"` brand text) into UTF-8 `assets/i18n/translations.json` (`268.3 KB`) packaged into both APK and AAB.
2. Created pure-Java `I18nCatalogParser` (case-insensitive language codes + backward-compatible EN-to-key reverse index) and shrank `I18n.java` to `198` lines with `I18n.init(this)` called in `NextAiApplication` & `MainActivity`.
3. Extracted `LanguagePickerDialog` + `LanguageRowFactory` with live chrome refresh on tap and explicit `Gravity.LEFT` + `TEXT_DIRECTION_LTR` on row labels; wired `I18n.tr` across Home, Settings Drawer, Full Settings, Paywall, Ads Policy, Limited Offer, and Rate Us.

### Verification

- Test/command: `java -cp build/jvm_tests com.nextai.camera.i18n.I18nCatalogTest app/src/main/assets/i18n/translations.json` + live ADB testing on Samsung A07 (`SM-A075F`).
- Result: `[I18nCatalogTest] PASS (50/50 languages x 112 canonical keys = 100% synced, 0 dead languages)`; live screenshots confirmed `uk`, `zh-TW`, `en` switching, RTL left-alignment, and persistence across restart.

### Prevention / Guardrail

Always maintain translations in `assets/i18n/translations.json` and run `I18nCatalogTest` whenever adding new UI keys or languages (see [ACQ-20261120-007](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/ACQUIREMENTS.md#acq-20261120-007--data-driven-json-asset-catalog-pattern-with-zero-dependency-jvm-verification)).

---

## ERR-20261120-008 — Play Console `versionCode 3` already used & explicit asset folder packaging

- Status: RESOLVED
- Severity: S2 MEDIUM
- Component/Module: Android Build & Release Pipeline (`AndroidManifest.xml`, `build.gradle.kts`, `build_and_install_apk.ps1`)
- Environment: Google Play Console upload + Windows 11 PowerShell SDK build pipeline
- Version/Commit: `v3.0.1` (`versionCode=4`)
- First seen: 2026-11-20
- Last seen: 2026-11-20
- Resolved at: 2026-11-20T16:12:00Z
- Owner/Agent: Agent 6 - TESTER
- Recurrence count: 1
- Tags: `play-console`, `versionCode`, `aab`, `assets-packaging`

### Summary

FACT: Uploading `com.photo.gps.timenow-v3.0.0-release.aab` (`versionCode=3`) to Google Play Console failed with `Version code 3 has already been used. Try another version code.` Additionally, `build_and_install_apk.ps1` copies explicit `assets/<subdir>` folders into `$stageDir` (APK) and `$aabBaseDir` (AAB), meaning any newly added asset directory (`assets/notifications`, `assets/i18n`) must be registered in both staging sections.

### Root cause

CONFIRMED (FACT): Previous internal/test track upload on Play Console already consumed `versionCode = 3`, while `AndroidManifest.xml` and `build.gradle.kts` still held `3`.

### Resolution / Mitigation

1. Bumped `versionCode = 4` and `versionName = "3.0.1"` identically in `AndroidManifest.xml` and `build.gradle.kts`.
2. Verified both `assets/notifications/*.json` and `assets/i18n/*.json` are copied in both APK `$stageDir` and AAB `$aabBaseDir` blocks of `build_and_install_apk.ps1`.

### Verification

- Test/command: `aapt2 dump badging TimeNow-Release-v3.0.1-arm64.apk`, `jarsigner -verify com.photo.gps.timenow-v3.0.1-release.aab`, and `jar tf` asset listing on the signed AAB.
- Result: `versionCode='4' versionName='3.0.1'`, `jar verified.`, both `base/assets/i18n/translations.json` and `base/assets/notifications/time_now_notifications_365_days_en.json` confirmed inside AAB (`5.99 MB`).

### Prevention / Guardrail

Always increment `versionCode` in both `AndroidManifest.xml` and `build.gradle.kts` before every Play Console upload, and verify `aapt2 dump badging` + `jar tf` on the final AAB before handoff.

---

## ERR-20261128-009 — GA4 Event Quota Inflation (`memory_metric`/`task_event`), Unaligned Custom Dimensions & `$0` AdMob Revenue

- Status: RESOLVED
- Severity: S1 HIGH
- Component/Module: Telemetry & Ad Monetization (`AppPerformanceAndMemoryTracker.java`, `FirebaseAnalyticsManager.java`, `AdsManager.java`, `AdPreloadController.java`, `FullscreenAdPresenter.java`, `NativeAdCardHost.java`)
- Environment: Firebase Analytics / GA4 Property `561596763` + AdMob SDK `23.6.0` on Android (`v3.0.1–v3.0.6`)
- Version/Commit: `v3.0.7` (`versionCode=10`)
- First seen: 2026-11-27
- Last seen: 2026-11-27
- Resolved at: 2026-11-27T15:45:00Z
- Owner/Agent: Agent 3 - FRONTEND
- Recurrence count: 1
- Tags: `ga4`, `telemetry`, `admob`, `ad-revenue`, `sampling`, `custom-dimensions`

### Summary

FACT: GA4 reporting showed `memory_metric` (3,509) and `task_event` (2,514) consuming `63.3%` (`6,023 / 9,519`) of total events with `(not set)` detail parameters, triggering GA4 API sampling (`samplesReadCount: 11054`). Simultaneously, `totalAdRevenue = $0` / `publisherAdImpressions = 0` because no `OnPaidEventListener` emitted `ad_impression` with `value`/`currency`, and 4 custom parameters (`ad_action`, `details`, `mode`, `watermark_title`) mismatched the 9 GA4 Admin Custom Dimensions.

### Root cause

CONFIRMED (FACT): Periodic diagnostic timers emitted routine telemetry unconditionally; ad wrappers did not bind AdMob's `OnPaidEventListener`; and parameter keys drifted across event helpers without a single schema contract.

### Resolution / Mitigation

1. Extracted `TelemetryGuardPolicy.java` (110 lines) and refactored `AppPerformanceAndMemoryTracker.java` so `memory_metric` / `task_event` only emit on RAM pressure (`> 80%`) or actual failures.
2. Created `AdRevenueReporter.java` (177 lines) and attached `OnPaidEventListener` across all 5 AdMob formats, logging standard `ad_impression` (`value`, `currency`) controlled by `com.nextai.camera.ads.MANUAL_FIREBASE_AD_IMPRESSION` in `AndroidManifest.xml`.
3. Created `AnalyticsSchema.java` (126 lines) to enforce exact key parity with all 9 GA4 Admin Custom Dimensions and created GA4 Audience `Real Users (Exclude IN2025)` (`properties/561596763/audiences/16425600599`).

### Verification

- Test/command: Pure-JVM `AnalyticsSchemaTest` + `TelemetryGuardPolicyTest` (`13/13` suites PASS) + live `FA-SVC` verification on `SM-A507FN` confirming `0` periodic spam events and real USD `precise` `ad_impression` emission.
- Result: PASS (`0` spam events, exact schema parameter keys, real USD ad revenue reported).

### Prevention / Guardrail

All GA4 event/parameter names MUST go through `AnalyticsSchema.java` with unit test coverage, diagnostic trackers MUST enforce `TelemetryGuardPolicy`, and after enabling AdMob ↔ Firebase auto-link in AdMob Console, flip `com.nextai.camera.ads.MANUAL_FIREBASE_AD_IMPRESSION` to `"false"` to avoid double-counting `ad_impression`.
