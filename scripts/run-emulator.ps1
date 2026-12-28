<#
.SYNOPSIS
Creates the GazeMaze emulator if it does not exist yet, boots it, then builds, installs and
opens the app.

.PARAMETER FrontCamera
What the emulator's front camera shows. "emulated" is a synthetic scene without a face, so
the game falls back to touch steering. "webcam0" passes the PC's webcam through for real
eye tracking (list the available webcams with `emulator -webcam-list`).
#>
[CmdletBinding()]
param(
    [string]$AvdName = "GazeMaze_Pixel_7_API_35",
    [string]$SystemImage = "system-images;android-35;google_apis_playstore;x86_64",
    [string]$Device = "pixel_7",
    [string]$FrontCamera = "emulated"
)

$ErrorActionPreference = "Stop"
$androidDir = Join-Path (Split-Path -Parent $PSScriptRoot) "android"
$appId = "com.voswinck.gazemaze"

function Find-AndroidSdk {
    $candidates = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT)
    $localProperties = Join-Path $androidDir "local.properties"
    if (Test-Path $localProperties) {
        $sdkLine = Get-Content $localProperties | Where-Object { $_ -match '^sdk\.dir=' }
        if ($sdkLine) {
            $candidates += ($sdkLine -replace '^sdk\.dir=', '') -replace '\\([:\\])', '$1'
        }
    }
    $candidates += Join-Path $env:LOCALAPPDATA "Android\Sdk"
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate "platform-tools\adb.exe"))) {
            return $candidate
        }
    }
    throw "Android SDK not found. Set ANDROID_HOME or add sdk.dir to android\local.properties."
}

function Set-AvdSetting([string]$ConfigPath, [string]$Key, [string]$Value) {
    $pattern = '^' + [regex]::Escape($Key) + '\s*='
    $lines = @(Get-Content $ConfigPath | Where-Object { $_ -notmatch $pattern })
    Set-Content -Path $ConfigPath -Value ($lines + "$Key=$Value") -Encoding ascii
}

function Get-RunningSerial {
    foreach ($line in & $adb devices) {
        if ($line -match '^(emulator-\d+)\s+device$') {
            $serial = $Matches[1]
            $name = & $adb -s $serial emu avd name | Select-Object -First 1
            if ($name -and $name.Trim() -eq $AvdName) {
                return $serial
            }
        }
    }
    return $null
}

$sdk = Find-AndroidSdk
$env:ANDROID_HOME = $sdk
$adb = Join-Path $sdk "platform-tools\adb.exe"
$emulator = Join-Path $sdk "emulator\emulator.exe"

if ((& $emulator -list-avds) -notcontains $AvdName) {
    $imageDir = Join-Path $sdk ($SystemImage -replace ';', '\')
    if (-not (Test-Path $imageDir)) {
        throw "System image missing. Install it with: sdkmanager `"$SystemImage`""
    }
    Write-Host "Creating emulator $AvdName..."
    $avdManager = Join-Path $sdk "cmdline-tools\latest\bin\avdmanager.bat"
    "no" | & $avdManager create avd --name $AvdName --package $SystemImage --device $Device
    if ($LASTEXITCODE -ne 0) {
        throw "avdmanager could not create $AvdName."
    }

    $avdHome = if ($env:ANDROID_AVD_HOME) {
        $env:ANDROID_AVD_HOME
    } else {
        Join-Path $env:USERPROFILE ".android\avd"
    }
    $config = Join-Path $avdHome "$AvdName.avd\config.ini"
    # The game tracks the eyes through the front camera, which the device profile can leave off.
    Set-AvdSetting $config "hw.camera.front" "emulated"
    Set-AvdSetting $config "hw.camera.back" "emulated"
    Set-AvdSetting $config "hw.keyboard" "yes"
    Set-AvdSetting $config "hw.gpu.enabled" "yes"
    Set-AvdSetting $config "hw.ramSize" "2048M"
    Set-AvdSetting $config "hw.cpu.ncore" "2"
}

$serial = Get-RunningSerial
if (-not $serial) {
    Write-Host "Starting emulator $AvdName (front camera: $FrontCamera)..."
    Start-Process -FilePath $emulator -ArgumentList @("-avd", $AvdName, "-camera-front", $FrontCamera)
}

$deadline = (Get-Date).AddMinutes(8)
while ($true) {
    if (-not $serial) {
        $serial = Get-RunningSerial
    }
    if ($serial -and (& $adb -s $serial shell getprop sys.boot_completed | Select-Object -First 1) -eq "1") {
        break
    }
    if ((Get-Date) -gt $deadline) {
        throw "Emulator $AvdName did not finish booting in time."
    }
    Start-Sleep -Seconds 3
}
Write-Host "Emulator ready on $serial."

& (Join-Path $androidDir "gradlew.bat") -p $androidDir assembleDebug
if ($LASTEXITCODE -ne 0) {
    throw "Gradle build failed."
}

& $adb -s $serial install -r (Join-Path $androidDir "app\build\outputs\apk\debug\app-debug.apk")
if ($LASTEXITCODE -ne 0) {
    throw "Installing the app failed."
}
& $adb -s $serial shell am start -n "$appId/.MainActivity"
