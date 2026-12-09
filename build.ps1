# Build a signed APK without Gradle.
#
# Requirements:
#   - JDK 17            (set $env:JAVA_HOME)
#   - Android SDK       (set $env:ANDROID_SDK_ROOT, needs build-tools 34.0.0 + platform android-34)
#
# Usage:
#   .\build.ps1
#   .\build.ps1 -BuildTools "35.0.0"
#   .\build.ps1 -Keystore "D:\keys\my.jks" -StorePass "mypass"
#
# Release: keep keystore.jks next to this script and back it up. Losing it means
# you can no longer publish updates to the same app on the store.
# Version code / name are read from AndroidManifest.xml, so bump them there only.

param(
    [string]$BuildTools = "34.0.0",
    [string]$Sdk,
    [string]$Keystore,
    [string]$StorePass = $env:JIANMIAN_STOREPASS
)

# 签名密码不写入仓库：用环境变量 JIANMIAN_STOREPASS 或 -StorePass 传入
if ([string]::IsNullOrEmpty($StorePass)) {
    throw "Signing password not set. Use: `$env:JIANMIAN_STOREPASS='...'; .\build.ps1  or  .\build.ps1 -StorePass '...'"
}

$ErrorActionPreference = 'Stop'

$proj = $PSScriptRoot

if (-not $Sdk) {
    if ($env:ANDROID_SDK_ROOT) { $Sdk = $env:ANDROID_SDK_ROOT }
    elseif ($env:ANDROID_HOME) { $Sdk = $env:ANDROID_HOME }
    else { $Sdk = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
}

if (-not $env:JAVA_HOME) {
    throw "JAVA_HOME is not set. Point it at a JDK 17 installation."
}

$bt         = Join-Path $Sdk "build-tools\$BuildTools"
$aapt2      = Join-Path $bt "aapt2.exe"
$d8         = Join-Path $bt "d8.bat"
$zipAlign   = Join-Path $bt "zipalign.exe"
$apkSigner  = Join-Path $bt "apksigner.bat"
$androidJar = Join-Path $Sdk "platforms\android-34\android.jar"
$javac      = Join-Path $env:JAVA_HOME "bin\javac.exe"
$keytool    = Join-Path $env:JAVA_HOME "bin\keytool.exe"
$jarTool    = Join-Path $env:JAVA_HOME "bin\jar.exe"

foreach ($tool in @($aapt2, $d8, $zipAlign, $apkSigner, $javac, $keytool, $jarTool, $androidJar)) {
    if (-not (Test-Path -LiteralPath $tool)) {
        throw "Missing tool: $tool`nCheck ANDROID_SDK_ROOT / build-tools $BuildTools / platform android-34."
    }
}

# ---- read version from the manifest so there is a single source of truth ----
$manifestPath = Join-Path $proj "AndroidManifest.xml"
$manifestText = Get-Content -LiteralPath $manifestPath -Raw -Encoding UTF8

if ($manifestText -match 'android:versionCode="(\d+)"') { $versionCode = [int]$Matches[1] } else { $versionCode = 1 }
if ($manifestText -match 'android:versionName="([^"]+)"') { $versionName = $Matches[1] } else { $versionName = "1.0" }

$build = Join-Path $proj "build"
$dist  = Join-Path $proj "dist"
if (Test-Path -LiteralPath $build) { Remove-Item -LiteralPath $build -Recurse -Force }
New-Item -ItemType Directory -Force -Path $build, "$build\gen", "$build\classes", "$build\dex", $dist | Out-Null

Write-Output "[1/7] compile resources"
& $aapt2 compile --dir (Join-Path $proj "res") -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Output "[2/7] link resources"
& $aapt2 link -o "$build\base.apk" -I $androidJar --manifest $manifestPath --java "$build\gen" `
    --min-sdk-version 26 --target-sdk-version 34 `
    --version-code $versionCode --version-name $versionName `
    "$build\res.zip" --auto-add-overlay
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Output "[3/7] compile java"
$srcs = @()
$srcs += (Get-ChildItem -Recurse (Join-Path $proj "src") -Filter *.java | ForEach-Object { $_.FullName })
$srcs += (Get-ChildItem -Recurse "$build\gen" -Filter *.java | ForEach-Object { $_.FullName })
& $javac -encoding UTF-8 -source 11 -target 11 -nowarn -classpath $androidJar -d "$build\classes" $srcs
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Output "[4/7] dex"
& $jarTool cf "$build\classes.jar" -C "$build\classes" .
& $d8 --lib $androidJar --min-api 26 --output "$build\dex" "$build\classes.jar"
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Output "[5/7] put dex into apk"
Copy-Item -LiteralPath "$build\base.apk" -Destination "$build\unsigned.apk" -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$build\unsigned.apk", 'Update')
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$build\dex\classes.dex", "classes.dex", 'Optimal') | Out-Null
$zip.Dispose()

Write-Output "[6/7] align + sign"
& $zipAlign -f 4 "$build\unsigned.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

if (-not $Keystore) { $Keystore = Join-Path $proj "keystore.jks" }
if (-not (Test-Path -LiteralPath $Keystore)) {
    throw "Release keystore not found: $Keystore`nPut your release keystore.jks here (or pass -Keystore). Never publish with a throwaway key."
}

$final = Join-Path $dist "JianMian_v$versionName.apk"
& $apkSigner sign --ks $Keystore --ks-pass "pass:$StorePass" --key-pass "pass:$StorePass" `
    --v1-signing-enabled true --v2-signing-enabled true --out $final "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

Write-Output "[7/7] verify"
& $apkSigner verify --print-certs $final
$size = [math]::Round((Get-Item -LiteralPath $final).Length / 1KB, 1)
Write-Output "OK -> $final ($size KB, versionCode $versionCode, versionName $versionName)"
