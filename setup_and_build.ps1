$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$ProjectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $ProjectRoot

Write-Host "=== IronLock Detox Setup & Build ===" -ForegroundColor Cyan

# 1. Install Android CLI if missing
$AndroidCliExe = Join-Path $env:USERPROFILE "AppData\AndroidCLI\android.exe"
if (-not (Get-Command android -ErrorAction SilentlyContinue) -and -not (Test-Path $AndroidCliExe)) {
    Write-Host "[1/5] Installing Android CLI..." -ForegroundColor Yellow
    $cmdPath = Join-Path $env:TEMP "android_cli_install.cmd"
    curl.exe -fsSL https://dl.google.com/android/cli/latest/windows_x86_64/install.cmd -o $cmdPath
    & cmd /c $cmdPath
}

$AndroidCmd = if (Get-Command android -ErrorAction SilentlyContinue) { "android" } else { $AndroidCliExe }
if (-not (Test-Path $AndroidCmd) -and -not (Get-Command android -ErrorAction SilentlyContinue)) {
    throw "Android CLI not found. Install manually from https://developer.android.com/tools"
}

# 2. Initialize & install required SDK packages
Write-Host "[2/5] Installing Android SDK (API 35, build-tools 35.0.0, platform-tools)..." -ForegroundColor Yellow
& $AndroidCmd init
& $AndroidCmd sdk install platform-tools platforms/android-35 build-tools/35.0.0

$SdkPath = if ($env:ANDROID_HOME -and (Test-Path $env:ANDROID_HOME)) {
    $env:ANDROID_HOME
} else {
    Join-Path $env:LOCALAPPDATA "Android\Sdk"
}
if (Test-Path $SdkPath) {
    $env:ANDROID_HOME = $SdkPath
    $escapedSdk = $SdkPath.Replace('\', '\\')
    "sdk.dir=$escapedSdk" | Set-Content -Path (Join-Path $ProjectRoot "local.properties") -Encoding ASCII
}

# 3. Ensure JDK 17 or 21 is available for Gradle 8.10.2 (Java 25 is too new for Gradle 8.10)
$ToolsDir = Join-Path $ProjectRoot ".tools"
New-Item -ItemType Directory -Force -Path $ToolsDir | Out-Null

$JavaVersionOut = (& cmd /c "java -version 2>&1") -join "`n"
if ($JavaVersionOut -match '"(17|21)\.') {
    Write-Host "[3/5] Compatible JDK detected." -ForegroundColor Green
} else {
    $JdkDir = Join-Path $ToolsDir "jdk-21"
    if (-not (Test-Path (Join-Path $JdkDir "bin\java.exe"))) {
        Write-Host "[3/5] Downloading portable Temurin JDK 21 for Gradle..." -ForegroundColor Yellow
        $JdkZip = Join-Path $ToolsDir "jdk21.zip"
        Invoke-WebRequest -Uri "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse" -OutFile $JdkZip -UseBasicParsing
        Expand-Archive -Path $JdkZip -DestinationPath $ToolsDir -Force
        $Extracted = Get-ChildItem $ToolsDir -Directory | Where-Object { $_.Name -like "jdk-21*" } | Select-Object -First 1
        if ($Extracted -and $Extracted.FullName -ne $JdkDir) {
            Rename-Item -Path $Extracted.FullName -NewName "jdk-21"
        }
        Remove-Item $JdkZip -Force -ErrorAction SilentlyContinue
    }
    $env:JAVA_HOME = $JdkDir
    $env:PATH = "$(Join-Path $JdkDir 'bin');$env:PATH"
}

# 4. Ensure Gradle 8.10.2 is available & build APK
$GradleDir = Join-Path $ToolsDir "gradle-8.10.2"
$GradleBat = Join-Path $GradleDir "bin\gradle.bat"
if (-not (Test-Path $GradleBat)) {
    Write-Host "[4/5] Downloading Gradle 8.10.2..." -ForegroundColor Yellow
    $GradleZip = Join-Path $ToolsDir "gradle.zip"
    Invoke-WebRequest -Uri "https://services.gradle.org/distributions/gradle-8.10.2-bin.zip" -OutFile $GradleZip -UseBasicParsing
    Expand-Archive -Path $GradleZip -DestinationPath $ToolsDir -Force
    Remove-Item $GradleZip -Force -ErrorAction SilentlyContinue
}

Write-Host "[5/5] Running unit tests and building Debug APK..." -ForegroundColor Yellow
& $GradleBat testDebugUnitTest assembleDebug

$ApkPath = Join-Path $ProjectRoot "app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $ApkPath) {
    Write-Host ""
    Write-Host "BUILD SUCCEEDED!" -ForegroundColor Green
    Write-Host "APK location: $ApkPath"
    Write-Host ""
    Write-Host "Next steps (with your phone connected via USB Debugging):" -ForegroundColor Cyan
    Write-Host "  1) Temporarily remove Google/work accounts from phone Settings > Passwords & accounts"
    Write-Host "  2) $SdkPath\platform-tools\adb.exe install -r `"$ApkPath`""
    Write-Host "  3) $SdkPath\platform-tools\adb.exe shell dpm set-device-owner com.ironlock.detox/.admin.IronLockDeviceAdminReceiver"
    Write-Host "  4) Sign back into your Google account and open IronLock Detox!"
} else {
    throw "APK was not generated. Check Gradle output above."
}
