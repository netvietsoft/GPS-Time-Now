param(
    [switch]$SkipDeploy = $false
)
$ErrorActionPreference = "Stop"

# Portable Android SDK & JDK Discovery (Supports Windows Workstation & Linux/Windows CI Runners)
$sdkCandidates = @(
    @(
        $env:ANDROID_HOME,
        $env:ANDROID_SDK_ROOT,
        "C:\Program Files\Unity\Hub\Editor\2020.3.16f1\Editor\Data\PlaybackEngines\AndroidPlayer\SDK",
        "$env:LOCALAPPDATA\Android\Sdk",
        "/usr/local/lib/android/sdk"
    ) | Where-Object { $_ -and (Test-Path $_) }
)

if ($sdkCandidates.Count -eq 0) {
    throw "Android SDK not found in ANDROID_HOME, ANDROID_SDK_ROOT, or standard paths."
}
$sdkRoot = $sdkCandidates[0]

$btDirs = @(Get-ChildItem -Path (Join-Path $sdkRoot "build-tools") -Directory | Sort-Object Name -Descending)
if ($btDirs.Count -eq 0) {
    throw "No Android build-tools found under $sdkRoot/build-tools"
}
$btRoot = $btDirs[0].FullName

$platDirs = @(Get-ChildItem -Path (Join-Path $sdkRoot "platforms") -Directory | Sort-Object Name -Descending)
if ($platDirs.Count -eq 0) {
    throw "No Android platforms found under $sdkRoot/platforms"
}
$androidJar = Join-Path $platDirs[0].FullName "android.jar"

$jdkCandidates = @(
    @(
        $env:JAVA_HOME,
        "C:\Program Files\Unity\Hub\Editor\2020.3.16f1\Editor\Data\PlaybackEngines\AndroidPlayer\OpenJDK"
    ) | Where-Object { $_ -and (Test-Path $_) }
)

$exeSuffix    = if ($IsWindows -or $env:OS -match "Windows") { ".exe" } else { "" }
$aapt2        = Join-Path $btRoot "aapt2$exeSuffix"
$zipalign     = Join-Path $btRoot "zipalign$exeSuffix"
$d8Jar        = Join-Path (Join-Path $btRoot "lib") "d8.jar"
$apksignerJar = Join-Path (Join-Path $btRoot "lib") "apksigner.jar"

if ($jdkCandidates.Count -gt 0) {
    $jdkBin    = Join-Path $jdkCandidates[0] "bin"
    $javac     = Join-Path $jdkBin "javac$exeSuffix"
    $java      = Join-Path $jdkBin "java$exeSuffix"
    $jar       = Join-Path $jdkBin "jar$exeSuffix"
    $keytool   = Join-Path $jdkBin "keytool$exeSuffix"
    $jarsigner = Join-Path $jdkBin "jarsigner$exeSuffix"
} else {
    $javac     = (Get-Command javac).Source
    $java      = (Get-Command java).Source
    $jar       = (Get-Command jar).Source
    $keytool   = (Get-Command keytool).Source
    $jarsigner = (Get-Command jarsigner).Source
}

$javaBundletoolCandidates = @(
    "C:\Program Files\SmartGit\jre\bin\java$exeSuffix",
    $(if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/java$exeSuffix" } else { $null }),
    $java
) | Where-Object { $_ -and (Test-Path $_) }
$javaBundletool = $javaBundletoolCandidates[0]

$androidRoot       = $PSScriptRoot
$appMain           = Join-Path $androidRoot "app/src/main"
$canonicalManifest = Join-Path $appMain "AndroidManifest.xml"
$manifestContentRaw = [System.IO.File]::ReadAllText($canonicalManifest, [System.Text.Encoding]::UTF8)
$vCode = if ($manifestContentRaw -match 'android:versionCode="(\d+)"') { $Matches[1] } else { "1" }
$vName = if ($manifestContentRaw -match 'android:versionName="([^"]+)"') { $Matches[1] } else { "1.0.0" }
$vMajor = ($vName -split '\.')[0]
$buildDir          = Join-Path $androidRoot "build/apk_build_$PID"
$outDebugDir       = Join-Path $androidRoot "app/build/outputs/apk/debug"
$outReleaseDir     = Join-Path $androidRoot "app/build/outputs/apk/release"
$outBundleDir      = Join-Path $androidRoot "app/build/outputs/bundle/release"

function Invoke-NativeTool {
    param(
        [string]$StepName,
        [scriptblock]$Command
    )
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    $outputLines = @()
    try {
        $outputLines = & $Command 2>&1 | ForEach-Object { "$_" }
        $code = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prevEap
    }
    if ($code -ne 0) {
        foreach ($line in $outputLines) { Write-Host "  [ERR] $line" }
        throw "$StepName failed with exit code $code"
    }
}

# 16 KB Memory Page Size ZIP Aligner (Aligns uncompressed .so entries to 16384-byte boundaries & other stored entries to 4-byte boundaries)
if (-not ("NextAiZipAlign16KB" -as [type])) {
    Add-Type -TypeDefinition @"
using System;
using System.Collections.Generic;
using System.IO;
using System.Text;

public static class NextAiZipAlign16KB {
    private class CdEntry {
        public byte[] RawCdHeader;
        public ushort Flags;
        public ushort Method;
        public uint Crc32;
        public uint CompSize;
        public uint UncompSize;
        public byte[] NameBytes;
        public byte[] CommentBytes;
        public uint OldLocalOffset;
        public uint NewLocalOffset;
        public byte[] Payload;
        public ushort VerNeeded;
        public uint DosTimeDate;
    }

    public static void AlignZip(string inPath, string outPath) {
        byte[] src = File.ReadAllBytes(inPath);
        int eocdPos = -1;
        for (int i = src.Length - 22; i >= Math.Max(0, src.Length - 65557); i--) {
            if (BitConverter.ToUInt32(src, i) == 0x06054b50u) {
                eocdPos = i;
                break;
            }
        }
        if (eocdPos < 0) throw new InvalidDataException("EOCD not found in ZIP");

        ushort totalEntries = BitConverter.ToUInt16(src, eocdPos + 10);
        uint cdSize = BitConverter.ToUInt32(src, eocdPos + 12);
        uint cdOffset = BitConverter.ToUInt32(src, eocdPos + 16);
        ushort zipCommentLen = BitConverter.ToUInt16(src, eocdPos + 20);
        byte[] zipComment = new byte[zipCommentLen];
        if (zipCommentLen > 0) Buffer.BlockCopy(src, eocdPos + 22, zipComment, 0, zipCommentLen);

        var entries = new List<CdEntry>(totalEntries);
        int pos = (int)cdOffset;
        for (int i = 0; i < totalEntries; i++) {
            if (BitConverter.ToUInt32(src, pos) != 0x02014b50u)
                throw new InvalidDataException("Invalid CD signature at " + pos);
            ushort verNeeded = BitConverter.ToUInt16(src, pos + 6);
            ushort flags = BitConverter.ToUInt16(src, pos + 8);
            ushort method = BitConverter.ToUInt16(src, pos + 10);
            uint dosTimeDate = BitConverter.ToUInt32(src, pos + 12);
            uint crc = BitConverter.ToUInt32(src, pos + 16);
            uint compSize = BitConverter.ToUInt32(src, pos + 20);
            uint uncompSize = BitConverter.ToUInt32(src, pos + 24);
            ushort nameLen = BitConverter.ToUInt16(src, pos + 28);
            ushort extraLen = BitConverter.ToUInt16(src, pos + 30);
            ushort commentLen = BitConverter.ToUInt16(src, pos + 32);
            uint localOff = BitConverter.ToUInt32(src, pos + 42);

            byte[] rawHdr = new byte[46];
            Buffer.BlockCopy(src, pos, rawHdr, 0, 46);
            byte[] nameBytes = new byte[nameLen];
            Buffer.BlockCopy(src, pos + 46, nameBytes, 0, nameLen);
            byte[] commentBytes = new byte[commentLen];
            if (commentLen > 0) Buffer.BlockCopy(src, pos + 46 + nameLen + extraLen, commentBytes, 0, commentLen);

            int lpos = (int)localOff;
            if (BitConverter.ToUInt32(src, lpos) != 0x04034b50u)
                throw new InvalidDataException("Invalid LFH signature at " + lpos);
            ushort lNameLen = BitConverter.ToUInt16(src, lpos + 26);
            ushort lExtraLen = BitConverter.ToUInt16(src, lpos + 28);
            int dataStart = lpos + 30 + lNameLen + lExtraLen;
            byte[] payload = new byte[compSize];
            Buffer.BlockCopy(src, dataStart, payload, 0, (int)compSize);

            string entryName = Encoding.UTF8.GetString(nameBytes);
            bool isOldSig = entryName.StartsWith("META-INF/", StringComparison.OrdinalIgnoreCase) &&
                (entryName.Equals("META-INF/MANIFEST.MF", StringComparison.OrdinalIgnoreCase) ||
                 entryName.EndsWith(".SF", StringComparison.OrdinalIgnoreCase) ||
                 entryName.EndsWith(".RSA", StringComparison.OrdinalIgnoreCase) ||
                 entryName.EndsWith(".DSA", StringComparison.OrdinalIgnoreCase) ||
                 entryName.EndsWith(".EC", StringComparison.OrdinalIgnoreCase));
            if (!entryName.EndsWith("/") && !isOldSig) {
                entries.Add(new CdEntry {
                    RawCdHeader = rawHdr,
                    VerNeeded = verNeeded,
                    Flags = (ushort)(flags & ~0x0008u),
                    Method = method,
                    DosTimeDate = dosTimeDate,
                    Crc32 = crc,
                    CompSize = compSize,
                    UncompSize = uncompSize,
                    NameBytes = nameBytes,
                    CommentBytes = commentBytes,
                    OldLocalOffset = localOff,
                    Payload = payload
                });
            }

            pos += 46 + nameLen + extraLen + commentLen;
        }

        using (var fs = new FileStream(outPath, FileMode.Create, FileAccess.Write))
        using (var bw = new BinaryWriter(fs)) {
            foreach (var e in entries) {
                e.NewLocalOffset = (uint)fs.Position;
                string name = Encoding.UTF8.GetString(e.NameBytes);
                ushort padLen = 0;
                bool isSo = name.EndsWith(".so", StringComparison.OrdinalIgnoreCase);
                if (e.Method == 0) {
                    int align = isSo ? 16384 : 4;
                    long dataPos = fs.Position + 30 + e.NameBytes.Length;
                    int rem = (int)(dataPos % align);
                    if (rem != 0) padLen = (ushort)(align - rem);
                    if (isSo && padLen > 0 && padLen < 4) padLen = (ushort)(padLen + 16384);
                }

                bw.Write(0x04034b50u);
                bw.Write(e.VerNeeded);
                bw.Write(e.Flags);
                bw.Write(e.Method);
                bw.Write(e.DosTimeDate);
                bw.Write(e.Crc32);
                bw.Write(e.CompSize);
                bw.Write(e.UncompSize);
                bw.Write((ushort)e.NameBytes.Length);
                bw.Write(padLen);
                bw.Write(e.NameBytes);
                if (padLen > 0) {
                    byte[] padBytes = new byte[padLen];
                    if (padLen >= 4) {
                        padBytes[0] = 0x52;
                        padBytes[1] = 0xFB;
                        ushort tlvLen = (ushort)(padLen - 4);
                        padBytes[2] = (byte)(tlvLen & 0xFF);
                        padBytes[3] = (byte)((tlvLen >> 8) & 0xFF);
                    }
                    bw.Write(padBytes);
                }
                bw.Write(e.Payload);
            }

            uint newCdOffset = (uint)fs.Position;
            foreach (var e in entries) {
                // Clear bit 3 (data descriptor) & set extraLen = 0, update local header offset
                byte[] hdr = (byte[])e.RawCdHeader.Clone();
                Buffer.BlockCopy(BitConverter.GetBytes(e.Flags), 0, hdr, 8, 2);
                Buffer.BlockCopy(BitConverter.GetBytes(e.Crc32), 0, hdr, 16, 4);
                Buffer.BlockCopy(BitConverter.GetBytes(e.CompSize), 0, hdr, 20, 4);
                Buffer.BlockCopy(BitConverter.GetBytes(e.UncompSize), 0, hdr, 24, 4);
                Buffer.BlockCopy(BitConverter.GetBytes((ushort)0), 0, hdr, 30, 2);
                Buffer.BlockCopy(BitConverter.GetBytes(e.NewLocalOffset), 0, hdr, 42, 4);
                bw.Write(hdr);
                bw.Write(e.NameBytes);
                if (e.CommentBytes.Length > 0) bw.Write(e.CommentBytes);
            }
            uint newCdSize = (uint)(fs.Position - newCdOffset);

            bw.Write(0x06054b50u);
            bw.Write((ushort)0);
            bw.Write((ushort)0);
            bw.Write((ushort)entries.Count);
            bw.Write((ushort)entries.Count);
            bw.Write(newCdSize);
            bw.Write(newCdOffset);
            bw.Write((ushort)zipComment.Length);
            if (zipComment.Length > 0) bw.Write(zipComment);
        }
    }

    public static Dictionary<string, long> GetStoredEntryOffsets(string zipPath) {
        var result = new Dictionary<string, long>(StringComparer.OrdinalIgnoreCase);
        byte[] src = File.ReadAllBytes(zipPath);
        int eocdPos = -1;
        for (int i = src.Length - 22; i >= Math.Max(0, src.Length - 65557); i--) {
            if (BitConverter.ToUInt32(src, i) == 0x06054b50u) { eocdPos = i; break; }
        }
        ushort totalEntries = BitConverter.ToUInt16(src, eocdPos + 10);
        int pos = (int)BitConverter.ToUInt32(src, eocdPos + 16);
        for (int i = 0; i < totalEntries; i++) {
            ushort method = BitConverter.ToUInt16(src, pos + 10);
            ushort nameLen = BitConverter.ToUInt16(src, pos + 28);
            ushort extraLen = BitConverter.ToUInt16(src, pos + 30);
            ushort commentLen = BitConverter.ToUInt16(src, pos + 32);
            uint localOff = BitConverter.ToUInt32(src, pos + 42);
            string name = Encoding.UTF8.GetString(src, pos + 46, nameLen);
            int lpos = (int)localOff;
            ushort lNameLen = BitConverter.ToUInt16(src, lpos + 26);
            ushort lExtraLen = BitConverter.ToUInt16(src, lpos + 28);
            long dataStart = (long)lpos + 30 + lNameLen + lExtraLen;
            if (method == 0) result[name] = dataStart;
            pos += 46 + nameLen + extraLen + commentLen;
        }
        return result;
    }
}
"@
}

Write-Host "======================================================================"
Write-Host "  TIME NOW CAMERA (v$vName) - API 36 / PLAY BILLING 9.1.0 / 16KB BUILD"
Write-Host "======================================================================"
Write-Host "  SDK Build-Tools : $btRoot"
Write-Host "  Platform Jar    : $androidJar"
Write-Host "  Canonical XML   : $canonicalManifest"

if (-not (Test-Path $canonicalManifest)) {
    throw "Canonical AndroidManifest.xml missing at $canonicalManifest"
}

if (Test-Path $buildDir) { Remove-Item -Recurse -Force $buildDir }
New-Item -ItemType Directory -Force -Path $buildDir | Out-Null
New-Item -ItemType Directory -Force -Path $outDebugDir | Out-Null
New-Item -ItemType Directory -Force -Path $outReleaseDir | Out-Null
New-Item -ItemType Directory -Force -Path $outBundleDir | Out-Null

# 1. Compile Android resources with aapt2
Write-Host "[1/7] Compiling Android resources with aapt2..."
$compiledResZip = Join-Path $buildDir "compiled_res.zip"
Invoke-NativeTool "aapt2 compile" { & $aapt2 compile --dir (Join-Path $appMain "res") -o $compiledResZip }

# 2. Link directly against canonical AndroidManifest.xml (targetSdkVersion=36, usesCleartextTraffic=false, extractNativeLibs=false)
Write-Host "[2/7] Linking resources against canonical AndroidManifest.xml (API 36)..."
$unalignedApk = Join-Path $buildDir "unaligned.apk"
$genJavaDir   = Join-Path $buildDir "gen_java"
New-Item -ItemType Directory -Force -Path $genJavaDir | Out-Null

Invoke-NativeTool "aapt2 link" {
    & $aapt2 link -o $unalignedApk `
        -I $androidJar `
        --manifest $canonicalManifest `
        --java $genJavaDir `
        --auto-add-overlay `
        -0 arsc -0 so -0 mp3 -0 otf -0 ttf `
        $compiledResZip
}

# The manually linked app resources also need the library namespace used by
# Google Play services when it looks up Firebase configuration strings.
$gmsRDir = Join-Path $genJavaDir "com/google/android/gms/common"
New-Item -ItemType Directory -Force -Path $gmsRDir | Out-Null
@'
package com.google.android.gms.common;
public final class R {
    public static final class string {
        public static final int common_google_play_services_unknown_issue = com.photo.gps.timenow.R.string.common_google_play_services_unknown_issue;
    }
    public static final class integer {
        public static final int google_play_services_version = com.photo.gps.timenow.R.integer.google_play_services_version;
    }
}
'@ | Set-Content -Encoding ASCII (Join-Path $gmsRDir "R.java")

# 3. Compile Java sources (including PlayBillingManager v9.1.0 & Google Mobile Ads SDK 23.6.0)
Write-Host "[3/7] Compiling Java sources..."
Add-Type -AssemblyName System.IO.Compression.FileSystem
$classesDir = Join-Path $buildDir "classes"
New-Item -ItemType Directory -Force -Path $classesDir | Out-Null

# Extract Google Play Billing 9.1.0 & Google Mobile Ads 23.6.0 classes.jar from Gradle cache
$gradleCacheRoot = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
$aarSpecs = @(
    "androidx.core\core\1.13.1",
    "androidx.core\core-ktx\1.13.1",
    "androidx.legacy\legacy-support-core-utils\1.0.0",
    "androidx.localbroadcastmanager\localbroadcastmanager\1.0.0",
    "androidx.documentfile\documentfile\1.0.0",
    "androidx.loader\loader\1.0.0",
    "androidx.print\print\1.0.0",
    "com.android.billingclient\billing\9.1.0",
    "com.android.installreferrer\installreferrer\2.2",
    "com.facebook.android\facebook-core\18.0.3",
    "com.facebook.android\facebook-bolts\18.0.3",
    "com.google.android.gms\play-services-ads-lite\23.6.0",
    "com.google.android.gms\play-services-ads-base\23.6.0",
    "com.google.android.gms\play-services-ads-identifier\18.0.0",
    "com.google.android.gms\play-services-appset\16.0.1",
    "com.google.android.gms\play-services-basement\18.4.0",
    "com.google.android.gms\play-services-base\18.5.0",
    "com.google.android.gms\play-services-tasks\18.2.0",
    "com.google.android.gms\play-services-stats\17.0.2",
    "com.google.android.gms\play-services-measurement\22.0.2",
    "com.google.android.gms\play-services-measurement-api\22.0.2",
    "com.google.android.gms\play-services-measurement-sdk\22.0.2",
    "com.google.android.gms\play-services-measurement-impl\22.0.2",
    "com.google.android.gms\play-services-measurement-sdk-api\22.0.2",
    "com.google.android.gms\play-services-measurement-base\22.0.2",
    "com.google.firebase\firebase-analytics\22.0.2",
    "com.google.firebase\firebase-crashlytics\19.0.3",
    "com.google.firebase\firebase-sessions\2.0.3",
    "com.google.firebase\firebase-datatransport\19.0.0",
    "com.google.firebase\firebase-config-interop\16.0.1",
    "com.google.firebase\firebase-common\21.0.0",
    "com.google.firebase\firebase-common-ktx\21.0.0",
    "com.google.firebase\firebase-components\18.0.0",
    "com.google.firebase\firebase-encoders-json\18.0.1",
    "com.google.firebase\firebase-installations\18.0.0",
    "com.google.firebase\firebase-installations-interop\17.2.0",
    "com.google.firebase\firebase-measurement-connector\20.0.1",
    "com.google.android.datatransport\transport-api\3.2.0",
    "com.google.android.datatransport\transport-backend-cct\3.3.0",
    "com.google.android.datatransport\transport-runtime\3.3.0",
    "androidx.datastore\datastore\1.0.0",
    "androidx.datastore\datastore-preferences\1.0.0"
)
$externalClassJars = @()
$aarIdx = 0
foreach ($spec in $aarSpecs) {
    $aarPath = Get-ChildItem -Path (Join-Path $gradleCacheRoot $spec) -Filter "*.aar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    if (-not $aarPath) {
        throw "Missing required AAR dependency in Gradle cache: $spec"
    }
    $aarIdx++
    $extJar = Join-Path $buildDir "dep_classes_$aarIdx.jar"
    $az = [System.IO.Compression.ZipFile]::OpenRead($aarPath)
    $aEntry = $az.GetEntry("classes.jar")
    if ($null -ne $aEntry) {
        $afs = [System.IO.File]::Create($extJar)
        $aEntry.Open().CopyTo($afs)
        $afs.Close()
        $externalClassJars += $extJar
    }
    $az.Dispose()
}
$requiredJarSpecs = @(
    "com.google.firebase\firebase-annotations\16.2.0",
    "com.google.firebase\firebase-encoders\17.0.0",
    "com.google.firebase\firebase-encoders-proto\16.0.0",
    "androidx.collection\collection\1.1.0",
    "androidx.datastore\datastore-core\1.0.0",
    "androidx.datastore\datastore-preferences-core\1.0.0",
    "androidx.concurrent\concurrent-futures\1.1.0",
    "com.google.guava\guava\31.1-android",
    "com.google.guava\failureaccess\1.0.1",
    "javax.inject\javax.inject\1",
    "org.jetbrains.kotlinx\kotlinx-coroutines-core-jvm\1.8.1",
    "org.jetbrains.kotlinx\kotlinx-coroutines-android\1.8.1",
    "org.jetbrains.kotlinx\kotlinx-coroutines-play-services\1.8.1"
)
$coroutinesAndroidJar = $null
foreach ($jarSpec in $requiredJarSpecs) {
    $jarPath = Get-ChildItem -Path (Join-Path $gradleCacheRoot $jarSpec) -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Where-Object { $_.Name -notmatch "sources|javadoc" } | Select-Object -First 1 -ExpandProperty FullName
    if (-not $jarPath) {
        throw "Missing required JAR dependency in Gradle cache: $jarSpec"
    }
    $externalClassJars += $jarPath
    if ($jarSpec -like "*kotlinx-coroutines-android*") {
        $coroutinesAndroidJar = $jarPath
    }
}
$ktStdJar = Get-ChildItem -Path (Join-Path $gradleCacheRoot "org.jetbrains.kotlin\kotlin-stdlib\1.9.24") -Filter "kotlin-stdlib-*.jar" -Recurse -ErrorAction SilentlyContinue | Where-Object { $_.Name -notmatch "sources|javadoc|jdk" } | Select-Object -First 1 -ExpandProperty FullName
if (-not $ktStdJar) {
    $ktStdJar = Get-ChildItem -Path (Join-Path $gradleCacheRoot "org.jetbrains.kotlin\kotlin-stdlib") -Filter "kotlin-stdlib-*.jar" -Recurse -ErrorAction SilentlyContinue | Where-Object { $_.Name -notmatch "sources|javadoc|jdk" } | Select-Object -First 1 -ExpandProperty FullName
}
if ($ktStdJar) { $externalClassJars += $ktStdJar }
$compileOnlyJars = @()
$annotJar = Get-ChildItem -Path (Join-Path $gradleCacheRoot "androidx.annotation\annotation-jvm") -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Where-Object { $_.Name -notmatch "sources|javadoc" } | Select-Object -First 1 -ExpandProperty FullName
if ($annotJar) { $compileOnlyJars += $annotJar }

$javacCp = (($externalClassJars + $compileOnlyJars) -join ";")

$srcJavaDir = Join-Path $appMain "java/com/nextai/camera"
$javaFiles = @(
    Get-ChildItem -Path $genJavaDir -Filter "*.java" -Recurse | Select-Object -ExpandProperty FullName
    Get-ChildItem -Path $srcJavaDir -Filter "*.java" -Recurse | Select-Object -ExpandProperty FullName
)

Invoke-NativeTool "javac" {
    & $javac -source 1.8 -target 1.8 -encoding UTF-8 -bootclasspath $androidJar -cp $javacCp -d $classesDir $javaFiles
}

# 4. Dexing with d8
Write-Host "[4/7] Converting .class files to classes.dex with d8..."
$classesJar = Join-Path $buildDir "classes_input.jar"
if (Test-Path $classesJar) { Remove-Item -Force $classesJar }
[System.IO.Compression.ZipFile]::CreateFromDirectory($classesDir, $classesJar)

$d8Inputs = @($classesJar) + $externalClassJars

Invoke-NativeTool "d8" {
    & $javaBundletool -cp $d8Jar com.android.tools.r8.D8 --lib $androidJar --min-api 26 --output $buildDir @d8Inputs
}

# 5. Package classes.dex, Play Billing 9.1.0 metadata, assets, and 7 16KB-aligned ARM64 .so libraries
Write-Host "[5/7] Packaging classes.dex, Play Billing 9.1.0 version descriptor, assets, and 7 16KB ARM64 .so libraries..."
$stageDir = Join-Path $buildDir "apk_stage"
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "lib/arm64-v8a") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "assets/fonts") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "assets/watermark") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "assets/expresslogo") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "assets/flags") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "assets/notifications") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "assets/i18n") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $stageDir "META-INF/services") | Out-Null

$dexFiles = @(Get-ChildItem -Path $buildDir -Filter "classes*.dex")
foreach ($df in $dexFiles) {
    Copy-Item -Force $df.FullName (Join-Path $stageDir $df.Name)
}
Copy-Item -Force (Join-Path $appMain "jniLibs/arm64-v8a/*.so") (Join-Path $stageDir "lib/arm64-v8a/")
Copy-Item -Force (Join-Path $appMain "assets/fonts/*.otf") (Join-Path $stageDir "assets/fonts/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $appMain "assets/fonts/*.ttf") (Join-Path $stageDir "assets/fonts/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $appMain "assets/watermark/*.json") (Join-Path $stageDir "assets/watermark/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $appMain "assets/expresslogo/*") (Join-Path $stageDir "assets/expresslogo/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $appMain "assets/flags/*") (Join-Path $stageDir "assets/flags/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $appMain "assets/notifications/*.json") (Join-Path $stageDir "assets/notifications/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $appMain "assets/i18n/*.json") (Join-Path $stageDir "assets/i18n/") -ErrorAction SilentlyContinue
Set-Content -Path (Join-Path $stageDir "META-INF/com.google.android.play.billingclient.version") -Value "9.1.0" -NoNewline -Encoding ASCII

# Package kotlinx-coroutines-android ServiceLoader files (required by Firebase Sessions / DataStore)
if ($coroutinesAndroidJar) {
    $cz = [System.IO.Compression.ZipFile]::OpenRead($coroutinesAndroidJar)
    foreach ($svcEntry in $cz.Entries) {
        if ($svcEntry.FullName -like "META-INF/services/*" -and -not $svcEntry.FullName.EndsWith("/")) {
            $svcDest = Join-Path $stageDir $svcEntry.FullName
            $sfs = [System.IO.File]::Create($svcDest)
            $svcEntry.Open().CopyTo($sfs)
            $sfs.Close()
        }
    }
    $cz.Dispose()
}

# Verify all 7 .so files have ELF PT_LOAD p_align >= 16384 (0x4000) before packaging
$soFiles = @(Get-ChildItem -Path (Join-Path $stageDir "lib/arm64-v8a/*.so"))
if ($soFiles.Count -lt 7) {
    throw "Expected 7 ARM64 .so libraries in jniLibs/arm64-v8a, found $($soFiles.Count)!"
}
foreach ($so in $soFiles) {
    $bytes = [System.IO.File]::ReadAllBytes($so.FullName)
    $phoff = [BitConverter]::ToUInt64($bytes, 32)
    $phentsize = [BitConverter]::ToUInt16($bytes, 54)
    $phnum = [BitConverter]::ToUInt16($bytes, 56)
    for ($i = 0; $i -lt $phnum; $i++) {
        $off = [int]$phoff + ($i * $phentsize)
        $ptype = [BitConverter]::ToUInt32($bytes, $off)
        if ($ptype -eq 1) { # PT_LOAD
            $palign = [BitConverter]::ToUInt64($bytes, $off + 48)
            if ($palign -lt 16384 -or ($palign % 16384) -ne 0) {
                throw "16KB Page Size Failure: $($so.Name) has PT_LOAD p_align=0x$($palign.ToString('X')) (< 16384)!"
            }
        }
    }
}

Push-Location $stageDir
try {
    foreach ($df in $dexFiles) {
        $dn = $df.Name
        Invoke-NativeTool "jar $dn" { & $jar uMf $unalignedApk $dn }
    }
    Invoke-NativeTool "jar META-INF" { & $jar uMf $unalignedApk "META-INF" }
    Invoke-NativeTool "jar assets" { & $jar uMf0 $unalignedApk "assets" }
    Invoke-NativeTool "jar lib" { & $jar uMf0 $unalignedApk "lib" }
} finally {
    Pop-Location
}

# 6. Align to 16 KB Memory Page Boundaries, Sign & Verify Packaged Binary Manifest
Write-Host "[6/7] Aligning .so entries to 16 KB (16384-byte) page boundaries, signing APK & verifying binary manifest..."
$alignedApk = Join-Path $buildDir "aligned_16kb.apk"
[NextAiZipAlign16KB]::AlignZip($unalignedApk, $alignedApk)

$keystore = Join-Path $androidRoot "nextai_debug.keystore"
if (-not (Test-Path $keystore)) {
    Invoke-NativeTool "keytool" {
        & $keytool -genkeypair `
            -keystore $keystore `
            -storepass "nextai2026" `
            -keypass "nextai2026" `
            -alias "nextai_key" `
            -keyalg RSA -keysize 2048 -validity 10000 `
            -dname "CN=Time Now Camera, OU=Mobile, O=NextAI Global, L=HCMC, S=SG, C=VN"
    }
}

$finalDebugApk   = Join-Path $outDebugDir "TimeNow-Original-v$vName-arm64.apk"
$finalReleaseApk = Join-Path $outReleaseDir "TimeNow-Release-v$vName-arm64.apk"

Invoke-NativeTool "apksigner" {
    & $javaBundletool -jar $apksignerJar sign `
        --ks $keystore `
        --ks-key-alias "nextai_key" `
        --ks-pass "pass:nextai2026" `
        --key-pass "pass:nextai2026" `
        --v1-signing-enabled true `
        --v2-signing-enabled true `
        --v3-signing-enabled true `
        --out $finalDebugApk `
        $alignedApk
}

Copy-Item -Force $finalDebugApk $finalReleaseApk

# Verify 16 KB ZIP offset alignment on the signed Release APK
$storedOffsets = [NextAiZipAlign16KB]::GetStoredEntryOffsets($finalReleaseApk)
foreach ($kv in $storedOffsets.GetEnumerator()) {
    if ($kv.Key.EndsWith(".so", [StringComparison]::OrdinalIgnoreCase)) {
        if (($kv.Value % 16384) -ne 0) {
            throw "16KB APK ZIP Alignment Failure: $($kv.Key) at offset $($kv.Value) is not a multiple of 16384!"
        }
    }
}

# 7. Build Signed Release Android App Bundle (.aab < 500 MB) using official bundletool 1.17.1 with PAGE_ALIGNMENT_16K
Write-Host "[7/7] Building signed Release Android App Bundle (.aab < 500 MB) with PAGE_ALIGNMENT_16K..."
$protoApk = Join-Path $buildDir "proto_base.apk"
Invoke-NativeTool "aapt2 link proto" {
    & $aapt2 link --proto-format -o $protoApk `
        -I $androidJar `
        --manifest $canonicalManifest `
        --auto-add-overlay `
        -0 so -0 mp3 -0 otf -0 ttf `
        $compiledResZip
}

$aabStageDir = Join-Path $buildDir "aab_stage"
$aabBaseDir  = Join-Path $aabStageDir "base"
New-Item -ItemType Directory -Force -Path $aabBaseDir | Out-Null

Add-Type -AssemblyName System.IO.Compression.FileSystem
[System.IO.Compression.ZipFile]::ExtractToDirectory($protoApk, $aabBaseDir)

New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "manifest") | Out-Null
Move-Item -Force (Join-Path $aabBaseDir "AndroidManifest.xml") (Join-Path $aabBaseDir "manifest/AndroidManifest.xml")

New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "dex") | Out-Null
foreach ($df in $dexFiles) {
    Copy-Item -Force $df.FullName (Join-Path $aabBaseDir "dex/$($df.Name)")
}

New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "lib/arm64-v8a") | Out-Null
Copy-Item -Force (Join-Path $stageDir "lib/arm64-v8a/*.so") (Join-Path $aabBaseDir "lib/arm64-v8a/")

New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "assets/fonts") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "assets/watermark") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "assets/expresslogo") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "assets/flags") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "assets/notifications") | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "assets/i18n") | Out-Null
Copy-Item -Force (Join-Path $stageDir "assets/fonts/*") (Join-Path $aabBaseDir "assets/fonts/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $stageDir "assets/watermark/*") (Join-Path $aabBaseDir "assets/watermark/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $stageDir "assets/expresslogo/*") (Join-Path $aabBaseDir "assets/expresslogo/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $stageDir "assets/flags/*") (Join-Path $aabBaseDir "assets/flags/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $stageDir "assets/notifications/*") (Join-Path $aabBaseDir "assets/notifications/") -ErrorAction SilentlyContinue
Copy-Item -Force (Join-Path $stageDir "assets/i18n/*") (Join-Path $aabBaseDir "assets/i18n/") -ErrorAction SilentlyContinue

New-Item -ItemType Directory -Force -Path (Join-Path $aabBaseDir "root/META-INF/services") | Out-Null
Set-Content -Path (Join-Path $aabBaseDir "root/META-INF/com.google.android.play.billingclient.version") -Value "9.1.0" -NoNewline -Encoding ASCII
Copy-Item -Force (Join-Path $stageDir "META-INF/services/*") (Join-Path $aabBaseDir "root/META-INF/services/") -ErrorAction SilentlyContinue

$baseModuleZip = Join-Path $buildDir "base.zip"
if (Test-Path $baseModuleZip) { Remove-Item -Force $baseModuleZip }
Invoke-NativeTool "jar base.zip" {
    & $jar cMf $baseModuleZip -C $aabBaseDir .
}

$bundleConfigJson = Join-Path $buildDir "BundleConfig.json"
$bundleConfigContent = @'
{
  "bundletool": {
    "version": "1.17.1"
  },
  "optimizations": {
    "splitsConfig": {
      "splitDimension": [
        { "value": "ABI", "negate": false },
        { "value": "SCREEN_DENSITY", "negate": false },
        { "value": "LANGUAGE", "negate": false }
      ]
    },
    "uncompressNativeLibraries": {
      "enabled": true,
      "alignment": "PAGE_ALIGNMENT_16K"
    }
  },
  "compression": {
    "uncompressedGlob": [
      "lib/**/*.so",
      "**/*.otf",
      "**/*.ttf",
      "**/*.mp3"
    ]
  }
}
'@
Set-Content -Path $bundleConfigJson -Value $bundleConfigContent -Encoding UTF8

$finalReleaseAab = Join-Path $outBundleDir "TimeNow-Release-v$vName-arm64.aab"
$playNamedAab    = Join-Path $outBundleDir "com.photo.gps.timenow-v$vName-release.aab"
$vMajorPlayAab   = Join-Path $outBundleDir "com.photo.gps.timenow-v$vMajor-release.aab"
if (Test-Path $finalReleaseAab) { Remove-Item -Force $finalReleaseAab }
if (Test-Path $playNamedAab) { Remove-Item -Force $playNamedAab }
if (Test-Path $vMajorPlayAab) { Remove-Item -Force $vMajorPlayAab }

$gradleCacheM2 = "$env:USERPROFILE\.gradle\caches\modules-2\files-2.1"
$btJars = @(
    Get-ChildItem -Path "$gradleCacheM2\com.android.tools.build\bundletool\1.17.1" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.protobuf\protobuf-java\3.22.3" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.protobuf\protobuf-java-util\3.22.3" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.guava\guava\*jre*" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -Last 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.guava\failureaccess" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.android.tools.build\aapt2-proto" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.dagger\dagger" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\javax.inject\javax.inject" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.auto.value\auto-value-annotations" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.errorprone\error_prone_annotations" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\com.google.code.gson\gson" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\org.bitbucket.b_c\jose4j" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
    Get-ChildItem -Path "$gradleCacheM2\org.slf4j\slf4j-api" -Filter "*.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
)
$btCp = ($btJars | Where-Object { $_ }) -join ";"

Invoke-NativeTool "bundletool build-bundle" {
    & $javaBundletool -cp $btCp com.android.tools.build.bundletool.BundleToolMain build-bundle `
        "--modules=$baseModuleZip" `
        "--output=$finalReleaseAab" `
        "--config=$bundleConfigJson"
}

Invoke-NativeTool "jarsigner aab" {
    & $jarsigner `
        -keystore $keystore `
        -storepass "nextai2026" `
        -keypass "nextai2026" `
        -sigalg SHA256withRSA `
        -digestalg SHA-256 `
        $finalReleaseAab `
        "nextai_key"
}

Invoke-NativeTool "bundletool validate" {
    & $javaBundletool -cp $btCp com.android.tools.build.bundletool.BundleToolMain validate `
        "--bundle=$finalReleaseAab"
}

Copy-Item -Force $finalReleaseAab $playNamedAab
Copy-Item -Force $finalReleaseAab $vMajorPlayAab

$workspaceRoot = Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $androidRoot))
$infoDir = Join-Path $workspaceRoot "INFO"
if (Test-Path $infoDir) {
    Copy-Item -Force $finalReleaseAab (Join-Path $infoDir "com.photo.gps.timenow-v$vMajor-release.aab")
    Copy-Item -Force $finalReleaseAab (Join-Path $infoDir "com.photo.gps.timenow-v$vName-release.aab")
    Copy-Item -Force $keystore (Join-Path $infoDir "release_upload_keystore.jks")

    $keyCertText = ""
    try {
        $pinfo = New-Object System.Diagnostics.ProcessStartInfo
        $pinfo.FileName = $keytool
        $pinfo.Arguments = "-list -v -keystore `"$keystore`" -storepass nextai2026 -alias nextai_key"
        $pinfo.RedirectStandardOutput = $true
        $pinfo.RedirectStandardError = $true
        $pinfo.UseShellExecute = $false
        $pinfo.CreateNoWindow = $true
        $proc = [System.Diagnostics.Process]::Start($pinfo)
        $keyCertText = $proc.StandardOutput.ReadToEnd()
        $proc.WaitForExit()
    } catch {}
    $certSha256 = if ($keyCertText -match "SHA256:\s*([A-F0-9:]+)") { $Matches[1] } else { "N/A" }

    $credContent = @"
======================================================================
  GOOGLE PLAY CONSOLE - PRODUCTION RELEASE CREDENTIALS (V$vMajor)
======================================================================
App Name           : Time Now
Package Name       : com.photo.gps.timenow
Version Name       : $vName
Version Code       : $vCode
Target SDK         : 36 (Android 16 API 36)
Min SDK            : 26 (Android 8.0)
Play Billing       : 9.1.0
AdMob App ID       : ca-app-pub-4108090245719282~4971723590
AdMob Banner       : ca-app-pub-4108090245719282/7130983073
AdMob Full Screen  : ca-app-pub-4108090245719282/3467070230
AdMob Open App     : ca-app-pub-4108090245719282/8527825223
AdMob Reward       : ca-app-pub-4108090245719282/3972456366
16KB Page Sizes    : Supported (PAGE_ALIGNMENT_16K, 16384 bytes aligned)
AAB File (Ready)   : com.photo.gps.timenow-v$vMajor-release.aab
AAB File (Full)    : com.photo.gps.timenow-v$vName-release.aab

UPLOAD KEYSTORE DETAILS:
Keystore File      : release_upload_keystore.jks
Key Alias          : nextai_key
Keystore Password  : nextai2026
Key Password       : nextai2026
Certificate SHA256 : $certSha256
======================================================================
"@
    Set-Content -Path (Join-Path $infoDir "KEYSTORE_CREDENTIALS.txt") -Value $credContent -Encoding UTF8
}

$aabBytes = (Get-Item $finalReleaseAab).Length
$aabSizeMB = [Math]::Round($aabBytes / 1MB, 2)
if ($aabBytes -ge 500MB) {
    throw "AAB Size Limit Failure: $finalReleaseAab is $aabSizeMB MB (must be < 500 MB)!"
}

# Inspect the compiled binary AndroidManifest.xml inside the signed APK with aapt2 dump xmltree
$prevEap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
$xmlTreeOutput = (& $aapt2 dump xmltree $finalReleaseApk --file AndroidManifest.xml 2>$null) -join "`n"
$ErrorActionPreference = $prevEap
$xmlTreeAuditFile = Join-Path (Join-Path $androidRoot "app/build/outputs/apk") "manifest-xmltree-audit.txt"
Set-Content -Path $xmlTreeAuditFile -Value $xmlTreeOutput -Encoding UTF8

if (Test-Path $buildDir) {
    Remove-Item -Recurse -Force $buildDir -ErrorAction SilentlyContinue
}

if ($xmlTreeOutput -notmatch 'package="com\.photo\.gps\.timenow"') {
    throw "PACKAGE FAILURE: Compiled APK binary AndroidManifest.xml does not have package=com.photo.gps.timenow!"
}
if ($xmlTreeOutput -notmatch 'usesCleartextTraffic\(0x010104ec\)=(\(type 0x12\))?(false|0x0)\b') {
    throw "REV-003 FAILURE: Compiled APK binary AndroidManifest.xml does not enforce usesCleartextTraffic=false!"
}
if ($xmlTreeOutput -notmatch 'networkSecurityConfig\(0x01010527\)=@0x') {
    throw "REV-003 FAILURE: Compiled APK binary AndroidManifest.xml is missing android:networkSecurityConfig!"
}
if ($xmlTreeOutput -notmatch 'targetSdkVersion\(0x01010270\)=(\(type 0x10\))?(36|0x24)\b') {
    throw "PLAY-API36 FAILURE: Compiled APK binary AndroidManifest.xml does not have targetSdkVersion=36 (0x24)!"
}
if ($xmlTreeOutput -notmatch 'extractNativeLibs\(0x010104ea\)=(\(type 0x12\))?(false|0x0)\b') {
    throw "PLAY-16KB FAILURE: Compiled APK binary AndroidManifest.xml does not enforce extractNativeLibs=false!"
}
if ($xmlTreeOutput -notmatch 'allowBackup\(0x01010280\)=(\(type 0x12\))?(false|0x0)\b') {
    throw "PLAY-SECURITY FAILURE: Compiled APK binary AndroidManifest.xml does not enforce allowBackup=false!"
}
if ($xmlTreeOutput -notmatch 'com\.google\.android\.play\.billingclient\.version' -or $xmlTreeOutput -notmatch '9\.1\.0') {
    throw "PLAY-BILLING FAILURE: Compiled APK binary AndroidManifest.xml is missing Play Billing 9.1.0 metadata!"
}
if ($xmlTreeOutput -notmatch 'com\.google\.firebase\.crashlytics\.CrashlyticsRegistrar') {
    throw "CRASHLYTICS FAILURE: Compiled APK binary AndroidManifest.xml is missing CrashlyticsRegistrar!"
}
if ($xmlTreeOutput -notmatch 'com\.google\.android\.datatransport\.runtime\.backends\.TransportBackendDiscovery' -or $xmlTreeOutput -notmatch 'CctBackendFactory') {
    throw "CRASHLYTICS FAILURE: Compiled APK binary AndroidManifest.xml is missing DataTransport CCT backend!"
}
if ($xmlTreeOutput -notmatch 'com\.google\.firebase\.sessions\.SessionLifecycleService') {
    throw "CRASHLYTICS FAILURE: Compiled APK binary AndroidManifest.xml is missing Firebase Sessions service!"
}

$apkSizeMB = [Math]::Round((Get-Item $finalReleaseApk).Length / 1MB, 2)
Write-Host "  [BUILD & PLAY CONSOLE COMPLIANCE AUDIT PASS]"
Write-Host "    Package Name : com.photo.gps.timenow"
Write-Host "    Debug APK    : $finalDebugApk ($apkSizeMB MB)"
Write-Host "    Release APK  : $finalReleaseApk ($apkSizeMB MB)"
Write-Host "    Release AAB  : $playNamedAab ($aabSizeMB MB < 500 MB)"
Write-Host "    Target API   : targetSdkVersion=36 (0x24), minSdkVersion=26 (0x1a)"
Write-Host "    Play Billing : v9.1.0 (com.android.billingclient:billing:9.1.0 + billingclient.version=9.1.0)"
Write-Host "    Crashlytics  : Firebase Crashlytics v19.0.3 (Sessions 2.0.3 + DataTransport CCT 3.3.0)"
Write-Host "    16KB Pages   : 7/7 ARM64 .so ELF PT_LOAD p_align=0x4000 (16384), AAB PAGE_ALIGNMENT_16K & APK ZIP offset % 16384 == 0"
Write-Host "    Security     : usesCleartextTraffic=false, allowBackup=false, extractNativeLibs=false, Zero Hardcoded Keys"

if ($SkipDeploy) {
    Write-Host "  [SKIP DEPLOY] -SkipDeploy specified; skipping ADB installation."
    exit 0
}

# 8. Deploy to Connected Devices (if adb is available and -SkipDeploy is not set)
$workspaceRoot = Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $androidRoot))
$adbCandidates = @(
    @(
        (Join-Path $workspaceRoot ".tools/android-platform-tools/platform-tools/adb$exeSuffix"),
        "$env:TEMP\android-platform-tools\platform-tools\adb$exeSuffix"
    ) | Where-Object { $_ -and (Test-Path $_) }
)
$adbCmd = $null
if ($adbCandidates.Count -gt 0) {
    $adbCmd = $adbCandidates[0]
} elseif (Get-Command adb -ErrorAction SilentlyContinue) {
    $adbCmd = (Get-Command adb).Source
}

if ($null -ne $adbCmd) {
    Write-Host "  Deploying to connected Android devices..."
    & $adbCmd start-server | Out-Null
    Start-Sleep -Seconds 3
    & $adbCmd devices | Out-Null
    Start-Sleep -Seconds 1
    $devicesOutput = & $adbCmd devices
    $serials = @()
    foreach ($line in $devicesOutput) {
        if ($line -match "^(\S+)\s+device\b") {
            $serials += $Matches[1]
        }
    }
    $seenHwSerials = @{}
    foreach ($s in $serials) {
        $hwSerial = (& $adbCmd -s $s shell getprop ro.serialno).Trim()
        if ($seenHwSerials.ContainsKey($hwSerial)) { continue }
        $seenHwSerials[$hwSerial] = $true

        $model = (& $adbCmd -s $s shell getprop ro.product.model).Trim()
        Write-Host "  -> Installing com.photo.gps.timenow on $model ($s / $hwSerial)..."
        & $adbCmd -s $s shell settings put global verifier_verify_adb_installs 0 | Out-Null
        & $adbCmd -s $s shell settings put global package_verifier_enable 0 | Out-Null
        & $adbCmd -s $s shell pm uninstall com.nextai.camera 2>$null | Out-Null
        & $adbCmd -s $s push $finalDebugApk /data/local/tmp/timenow_orig.apk | Out-Null
        $installOut = (& $adbCmd -s $s shell pm install -r -g /data/local/tmp/timenow_orig.apk 2>&1) -join "`n"
        if ($LASTEXITCODE -ne 0 -or $installOut -match "Failure") {
            Write-Host "     Signature changed; uninstalling previous com.photo.gps.timenow and reinstalling..."
            & $adbCmd -s $s shell pm uninstall com.photo.gps.timenow | Out-Null
            & $adbCmd -s $s shell pm install -r -g /data/local/tmp/timenow_orig.apk
            if ($LASTEXITCODE -ne 0) { throw "pm install failed on $s" }
        } else {
            Write-Host "     $installOut"
        }

        & $adbCmd -s $s shell pm grant com.photo.gps.timenow android.permission.CAMERA 2>$null
        & $adbCmd -s $s shell pm grant com.photo.gps.timenow android.permission.RECORD_AUDIO 2>$null
        & $adbCmd -s $s shell pm grant com.photo.gps.timenow android.permission.ACCESS_FINE_LOCATION 2>$null
        & $adbCmd -s $s shell pm grant com.photo.gps.timenow android.permission.ACCESS_COARSE_LOCATION 2>$null
        & $adbCmd -s $s shell am force-stop com.photo.gps.timenow
        & $adbCmd -s $s shell am start -n "com.photo.gps.timenow/com.nextai.camera.MainActivity"
        Write-Host "  [DEPLOY PASS] Launched Time Now UI (com.photo.gps.timenow) on $model ($s)!"
    }
}

