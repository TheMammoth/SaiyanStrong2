<#
Checks a release APK of the new app before it goes online. Run it after .\gradlew assembleGithubRelease:
    .\scripts\check_release_apk.ps1
Package, version, not debuggable, signed with the new key and not with the old one, and the three values of
check_apk_config.py. One point wrong = error at the end: don't release.
#>
param([string]$Apk, [string]$KeyFolder)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'signing_tools.ps1')
if (-not $Apk) { $Apk = Join-Path $RepoRoot 'app\build\outputs\apk\github\release\app-github-release.apk' }
if (-not $KeyFolder) { $KeyFolder = $DefaultKeyFolder }
if (-not (Test-Path -LiteralPath $Apk)) { throw "Not found: $Apk" }
$Apk = (Resolve-Path -LiteralPath $Apk).ProviderPath

$script:wrong = 0
function Show-Check([string]$Name, [bool]$IsRight, [string]$Found) {
    if ($IsRight) { Write-Host "ok     $Name" } else { Write-Host "WRONG  ${Name}: $Found"; $script:wrong++ }
}

# What Gradle was told to build.
$gradle = Get-Content -Raw -LiteralPath (Join-Path $RepoRoot 'app\build.gradle.kts')
$versionCode = if ($gradle -match 'versionCode = (\d+)') { $Matches[1] } else { throw 'No versionCode in app\build.gradle.kts.' }
$versionName = if ($gradle -match 'versionName = "([^"]+)"') { $Matches[1] } else { throw 'No versionName in app\build.gradle.kts.' }

$badging = Invoke-Tool 'Reading the APK' (Get-BuildTool 'aapt2.exe') @('dump', 'badging', $Apk)
$package = "$($badging | Where-Object { $_ -like 'package:*' } | Select-Object -First 1)"
Show-Check 'package com.zudon.app' ($package -match " name='com\.zudon\.app'") $package
Show-Check "version $versionName ($versionCode)" ($package -match " versionCode='$versionCode' versionName='$([regex]::Escape($versionName))'") $package
Show-Check 'not debuggable' (-not ($badging -match 'application-debuggable')) 'anybody with a cable could read its data'

$certs = @()
try {
    $lines = Invoke-Tool 'Checking the signature' (Get-JavaTool 'java') @('-jar', (Get-BuildTool 'lib\apksigner.jar'), 'verify', '--print-certs', $Apk)
    $certs = @($lines | ForEach-Object { if ($_ -match 'certificate SHA-256 digest: ([0-9a-f]{64})') { $Matches[1] } } | Select-Object -Unique)
}
catch { Write-Host 'The signature is not valid, or there is none.' }
Show-Check 'signed with one key' ($certs.Count -eq 1) "$($certs.Count) keys"
Show-Check 'not the old key' ($certs -notcontains $OldCertSha256) 'this is the public key of the old app'

$keyFile = Join-Path $KeyFolder $KeyFileName
$passwordFile = Join-Path $KeyFolder $PasswordFileName
if ((Test-Path -LiteralPath $keyFile) -and (Test-Path -LiteralPath $passwordFile)) {
    $newCert = (Get-CertificateDigests $keyFile $passwordFile).SHA256
    Show-Check 'signed with the new key' ($certs.Count -eq 1 -and $certs[0] -eq $newCert) 'another key'
}
else { Show-Check 'signed with the new key' $false "there is no key in $KeyFolder" }

& python (Join-Path $PSScriptRoot 'check_apk_config.py') $Apk
Show-Check 'cloud values' ($LASTEXITCODE -eq 0) 'see the lines above'

if ($script:wrong -gt 0) { throw "$($script:wrong) wrong. Do not release this APK." }
Write-Host "All right: $Apk"
Write-Host "SHA-256 of the file: $((Get-FileHash -LiteralPath $Apk -Algorithm SHA256).Hash.ToLowerInvariant())"
