# Coc Pro local TEST build - PowerShell 5.1+
param([ValidateSet('app')][string]$Module='app')
$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$Project = Join-Path $Root '.'
if (-not (Test-Path (Join-Path $Project 'settings.gradle')) -and -not (Test-Path (Join-Path $Project 'settings.gradle.kts'))) { throw 'Wrong source branch or missing project' }
if (-not $env:ANDROID_HOME) { throw 'Set ANDROID_HOME to Android SDK directory' }
$Signer = Join-Path $env:ANDROID_HOME 'build-tools\35.0.0\apksigner.bat'
if (-not (Test-Path $Signer)) { throw 'Install Android SDK Build-Tools 35.0.0' }
if (-not (Test-Path (Join-Path $env:ANDROID_HOME 'platforms\android-35\android.jar'))) { throw 'Install Android SDK Platform 35' }
$null = Get-Command java,gradle -ErrorAction Stop
$Version = & gradle --version
if ($LASTEXITCODE -ne 0 -or ($Version -join "`n") -notmatch 'Gradle 8\.9(\s|$)') { throw 'Use Gradle 8.9' }
Push-Location $Project
try {
    & gradle --no-daemon ":${Module}:assembleDebug" ":${Module}:testDebugUnitTest" --stacktrace
    if ($LASTEXITCODE -ne 0) { throw 'Gradle failed; no APK delivered' }
    $Apk = Join-Path $Project "$Module\build\outputs\apk\debug\$Module-debug.apk"
    if (-not (Test-Path $Apk)) { throw "APK not found: $Apk" }
    & $Signer verify --print-certs $Apk
    if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed' }
    Get-FileHash -Algorithm SHA256 $Apk
    Write-Host "TEST ONLY (may use a different signing key): $Apk"
} finally { Pop-Location }
