<#
Signs the built github APK for a release: old key, new key and the lineage between them. Run after every build:
    .\scripts\sign_release.ps1
Only the APK it writes, app\build\outputs\signed\ZUDON-signed.apk, may be released.
Android 9 (SDK 28) and later see the new key, Android 8 the old one. Stops with an error if anything is wrong.
#>
param(
    [string]$KeyFolder = (Join-Path $env:USERPROFILE 'saiyanstrong-keys'),
    [string]$Apk,
    [string]$SignedApk
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'signing_tools.ps1')
if (-not $Apk) { $Apk = Join-Path $RepoRoot 'app\build\outputs\apk\github\release\app-github-release.apk' }
if (-not $SignedApk) { $SignedApk = Join-Path $RepoRoot 'app\build\outputs\signed\ZUDON-signed.apk' }
$unchecked = "$SignedApk.unchecked"

# An APK of an earlier release must never be taken for this one, also not one with the name from before v0.151.0.
$oldName = Join-Path $RepoRoot 'app\build\outputs\signed\SaiyanStrong-signed.apk'
foreach ($old in $SignedApk, $unchecked, $oldName) { if (Test-Path -LiteralPath $old) { Remove-Item -LiteralPath $old -Force } }

$keyFile = Join-Path $KeyFolder $KeyFileName
$passwordFile = Join-Path $KeyFolder $PasswordFileName
$lineageFile = Join-Path $KeyFolder $LineageFileName
foreach ($file in $Apk, $OldKeystore, $keyFile, $passwordFile, $lineageFile) {
    if (-not (Test-Path -LiteralPath $file)) { throw "Not found: $file" }
}

$oldCert = (Get-CertificateDigests $OldKeystore $OldAlias @('-storepass', $OldPassword)).SHA256
if ($oldCert -ne $OldCertSha256) { throw 'app\saiyanstrong.keystore is not the old key of the app.' }
$newCert = (Get-CertificateDigests $keyFile $NewAlias @('-storepass:file', $passwordFile)).SHA256
Assert-Lineage $lineageFile $newCert

$null = New-Item -ItemType Directory -Force -Path (Split-Path -Parent $SignedApk)
try {
    $null = Invoke-ApkSigner 'Signing' @(
        'sign', '--min-sdk-version', '26', '--rotation-min-sdk-version', '28', '--lineage', $lineageFile,
        '--v1-signing-enabled', 'false', '--v4-signing-enabled', 'false', '--out', $unchecked,
        '--ks', $OldKeystore, '--ks-key-alias', $OldAlias, '--ks-pass', "pass:$OldPassword",
        '--next-signer', '--ks', $keyFile, '--ks-key-alias', $NewAlias, '--ks-pass', "file:$passwordFile",
        $Apk)

    foreach ($sdk in 26, 28, 33, 35) {
        $lines = Invoke-ApkSigner "Checking for SDK $sdk" @(
            'verify', '--print-certs', '--min-sdk-version', "$sdk", '--max-sdk-version', "$sdk", $unchecked)
        $found = @($lines | ForEach-Object { if ($_ -match 'certificate SHA-256 digest: ([0-9a-f]{64})') { $Matches[1] } } | Select-Object -Unique)
        $name, $expected = if ($sdk -ge 28) { 'new key', $newCert } else { 'old key', $oldCert }
        if ($found.Count -ne 1 -or $found[0] -ne $expected) { throw "SDK ${sdk}: not signed with the $name." }
        Write-Host "SDK ${sdk}: $name, ok"
    }
    Move-Item -LiteralPath $unchecked -Destination $SignedApk
}
finally {
    if (Test-Path -LiteralPath $unchecked) { Remove-Item -LiteralPath $unchecked -Force }
}
Write-Host "Signed: $SignedApk"
Write-Host "SHA-256 of the file: $((Get-FileHash -LiteralPath $SignedApk -Algorithm SHA256).Hash.ToLowerInvariant())"
