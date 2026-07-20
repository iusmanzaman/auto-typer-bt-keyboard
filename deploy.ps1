# Build, install, and launch the app on a connected device.
#
# Usage:
#   .\deploy.ps1                       # uses the only connected device
#   .\deploy.ps1 -Device 192.168.1.50:40123   # wireless device (adb connect target)
#
# Requires: JAVA_HOME pointing at a JDK 17+ (e.g. Android Studio's bundled JBR),
# and adb on PATH or ANDROID_HOME / ANDROID_SDK_ROOT set.
param(
    [string]$Device = ""
)

$ErrorActionPreference = "Stop"
$pkg = "com.autotyper.btkeyboard"

# Locate adb: prefer PATH, then ANDROID_HOME / ANDROID_SDK_ROOT.
$adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
if (-not $adb) {
    $sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { $env:ANDROID_SDK_ROOT }
    if ($sdk) { $adb = Join-Path $sdk "platform-tools\adb.exe" }
}
if (-not $adb -or -not (Test-Path $adb)) { throw "adb not found. Add it to PATH or set ANDROID_HOME." }

Write-Host "==> Building debug APK..." -ForegroundColor Cyan
& ".\gradlew.bat" assembleDebug
if ($LASTEXITCODE -ne 0) { throw "Build failed" }

$target = @()
if ($Device) {
    & $adb connect $Device | Out-Null
    $target = @("-s", $Device)
}

Write-Host "==> Installing..." -ForegroundColor Cyan
& $adb @target install -r "app\build\outputs\apk\debug\app-debug.apk"

Write-Host "==> Launching..." -ForegroundColor Cyan
& $adb @target shell am start -n "$pkg/.MainActivity"
Write-Host "Done." -ForegroundColor Green
