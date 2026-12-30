<#
.SYNOPSIS
Tests the app and builds the signed release bundle for upload to Google Play.

.DESCRIPTION
Passwords are prompted for and only kept in this process. Values already set in the
GAZEMAZE_* environment variables are used instead of prompting.

.PARAMETER Keystore
Path to the upload keystore. Keep it outside the repository.

.PARAMETER KeyAlias
Name of the upload key inside the keystore.
#>
[CmdletBinding()]
param(
    [string]$Keystore = $env:GAZEMAZE_KEYSTORE,
    [string]$KeyAlias = $(if ($env:GAZEMAZE_KEY_ALIAS) { $env:GAZEMAZE_KEY_ALIAS } else { "upload" })
)

$ErrorActionPreference = "Stop"
$androidDir = Join-Path (Split-Path -Parent $PSScriptRoot) "android"
$bundle = Join-Path $androidDir "app\build\outputs\bundle\release\app-release.aab"

function Read-Password([string]$Prompt) {
    $secure = Read-Host $Prompt -AsSecureString
    return [Net.NetworkCredential]::new("", $secure).Password
}

$javaHome = $env:JAVA_HOME
if (-not $javaHome -or -not (Test-Path -LiteralPath (Join-Path $javaHome "bin\keytool.exe"))) {
    throw "Set JAVA_HOME to a JDK 17 folder."
}

if (-not $Keystore) {
    $Keystore = Read-Host "Path to the upload keystore (hint: <user>\.android\..)"
}
# Accepts a pasted path with quotes or %USERPROFILE%.
$Keystore = [Environment]::ExpandEnvironmentVariables($Keystore.Trim('"', "'", ' '))
if (-not $Keystore -or -not (Test-Path -LiteralPath $Keystore -PathType Leaf)) {
    throw "Upload keystore not found: '$Keystore' (hint: <user>\.android\..)"
}

# Fails within seconds on a wrong password or alias instead of after the build.
function Test-UploadKey {
    # Windows PowerShell would otherwise stop on keytool's error output.
    $ErrorActionPreference = "Continue"
    $output = & (Join-Path $javaHome "bin\keytool.exe") -list -keystore $env:GAZEMAZE_KEYSTORE `
        -storepass:env GAZEMAZE_KEYSTORE_PASSWORD -alias $env:GAZEMAZE_KEY_ALIAS 2>&1
    if ($LASTEXITCODE -ne 0) {
        throw "Cannot open the upload key: $($output -join ' ')"
    }
}

$names = "GAZEMAZE_KEYSTORE", "GAZEMAZE_KEYSTORE_PASSWORD",
    "GAZEMAZE_KEY_ALIAS", "GAZEMAZE_KEY_PASSWORD"
$previous = @{}
foreach ($name in $names) {
    $previous[$name] = [Environment]::GetEnvironmentVariable($name)
}

try {
    $env:GAZEMAZE_KEYSTORE = (Resolve-Path -LiteralPath $Keystore).ProviderPath
    $env:GAZEMAZE_KEY_ALIAS = $KeyAlias
    if (-not $env:GAZEMAZE_KEYSTORE_PASSWORD) {
        $env:GAZEMAZE_KEYSTORE_PASSWORD = Read-Password "Keystore password"
    }
    Test-UploadKey
    if (-not $env:GAZEMAZE_KEY_PASSWORD) {
        $keyPassword = ""
        # A PKCS12 keystore uses one password for the store and its keys.
        if ([IO.Path]::GetExtension($Keystore) -notin ".p12", ".pfx") {
            $keyPassword = Read-Password "Key password (Enter if same as keystore)"
        }
        $env:GAZEMAZE_KEY_PASSWORD =
            if ($keyPassword) { $keyPassword } else { $env:GAZEMAZE_KEYSTORE_PASSWORD }
    }

    # --no-daemon keeps the passwords out of a background Gradle process.
    & (Join-Path $androidDir "gradlew.bat") -p $androidDir --no-daemon testDebugUnitTest bundleRelease
    if ($LASTEXITCODE -ne 0) {
        throw "Release build failed. Do not upload an older bundle."
    }

    $verification = & (Join-Path $javaHome "bin\jarsigner.exe") "-J-Duser.language=en" -verify $bundle
    if ($LASTEXITCODE -ne 0 -or ($verification -join "`n") -notmatch "jar verified\.") {
        throw "Bundle signature verification failed: $($verification -join ' ')"
    }
} finally {
    foreach ($name in $names) {
        [Environment]::SetEnvironmentVariable($name, $previous[$name])
    }
}

$version = Get-Content (Join-Path $androidDir "app\build.gradle.kts") |
    Select-String 'version(Code|Name)\s*=' | ForEach-Object { $_.Line.Trim() }
Write-Host "`nSigned bundle ($($version -join ', ')):`n$bundle"
