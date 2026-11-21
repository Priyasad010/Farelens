<#
  Builds a new signed FareLens APK and prepares it for release, in one step.

  What it does:
    1. Raises versionCode by 1 (and sets versionName) in android/app/build.gradle.kts.
    2. Runs the unit tests and builds the signed release APK (restores the old version if the build fails).
    3. Copies the APK to backend/public/downloads/rideprofit.apk (the link drivers use).
    4. Writes backend/src/releaseInfo.ts, so the server tells installed apps "a newer version exists"
       without any change in the Vercel dashboard.

  It does NOT commit or push. Review, commit on dev, wait for CI, then merge into main: the push to main
  deploys the new APK and the update notice together.

  Usage (PowerShell, from the repository root):
    .\scripts\release.ps1 -VersionName 0.2.0
    .\scripts\release.ps1                 # versionName 0.1.0 becomes 0.1.1
    .\scripts\release.ps1 -SkipTests      # faster, only when you just ran the tests
#>
param(
    [string]$VersionName = '',
    [switch]$SkipTests
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$gradleFile = Join-Path $root 'android\app\build.gradle.kts'
$androidDir = Join-Path $root 'android'
$apkOut = Join-Path $androidDir 'app\build\outputs\apk\release\app-release.apk'
$apkDest = Join-Path $root 'backend\public\downloads\rideprofit.apk'
$infoFile = Join-Path $root 'backend\src\releaseInfo.ts'
$utf8 = New-Object System.Text.UTF8Encoding($false)

if (-not (Test-Path (Join-Path $androidDir 'keystore.properties'))) {
    throw 'android\keystore.properties is missing. Without the signing key the APK cannot update installed apps.'
}

# Gradle 8.9 needs JDK 17-22. Use the JDK 21 that Android Studio downloaded, if present.
$jdk = Join-Path $env:USERPROFILE '.jdks\jbr-21.0.11'
if (Test-Path $jdk) { $env:JAVA_HOME = $jdk }

$original = [System.IO.File]::ReadAllText($gradleFile)
if ($original -notmatch 'versionCode\s*=\s*(\d+)') { throw 'versionCode not found in build.gradle.kts' }
$newCode = [int]$Matches[1] + 1
if ($original -notmatch 'versionName\s*=\s*"([^"]+)"') { throw 'versionName not found in build.gradle.kts' }
$oldName = $Matches[1]
if (-not $VersionName) {
    $parts = $oldName.Split('.')
    $parts[$parts.Length - 1] = [string]([int]$parts[$parts.Length - 1] + 1)
    $VersionName = $parts -join '.'
}

$updated = [regex]::Replace($original, 'versionCode\s*=\s*\d+', "versionCode = $newCode")
$updated = [regex]::Replace($updated, 'versionName\s*=\s*"[^"]+"', "versionName = `"$VersionName`"")
[System.IO.File]::WriteAllText($gradleFile, $updated, $utf8)
Write-Host "Version: $oldName -> $VersionName (versionCode $newCode)"

Push-Location $androidDir
try {
    $tasks = @(':app:assembleRelease')
    if (-not $SkipTests) { $tasks = @(':app:testDebugUnitTest') + $tasks }
    & .\gradlew.bat @tasks --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Gradle failed (exit $LASTEXITCODE)" }
} catch {
    [System.IO.File]::WriteAllText($gradleFile, $original, $utf8)
    Write-Host 'Build failed: the version number was put back.' -ForegroundColor Red
    throw
} finally {
    Pop-Location
}

if (-not (Test-Path $apkOut)) { throw "APK not found: $apkOut" }
Copy-Item $apkOut $apkDest -Force

$info = @"
/**
 * The newest released app version. Written by scripts/release.ps1, so the APK in
 * backend/public/downloads and this number always change together.
 * GET /api/app-version offers an update to every app whose versionCode is lower.
 */
export const RELEASE = { versionCode: $newCode, versionName: '$VersionName' } as const;
"@
[System.IO.File]::WriteAllText($infoFile, $info, $utf8)

$size = [math]::Round((Get-Item $apkDest).Length / 1MB, 2)
Write-Host ''
Write-Host "Done. $VersionName (code $newCode), APK $size MB -> backend\public\downloads\rideprofit.apk" -ForegroundColor Green
Write-Host 'Next: commit on dev, wait for CI, then merge into main. The push deploys the APK and the update notice.'
