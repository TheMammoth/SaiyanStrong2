# Shared by make_signing_key.ps1 and check_release_apk.ps1: names and tools. Runs nothing by itself.
# Works in Windows PowerShell 5.1 and in PowerShell 7. Keep it plain ASCII.

# app/build.gradle.kts uses the same names.
$KeyFileName = 'zudon-release.p12'
$PasswordFileName = 'zudon-release.password.txt'
$KeyAlias = 'zudon-release'
$DefaultKeyFolder = Join-Path $env:USERPROFILE 'zudon-keys'

$RepoRoot = Split-Path -Parent $PSScriptRoot
# The certificate of the old app. Its key is public, so the new app must never be signed with it.
$OldCertSha256 = '59ae14f6fdc33da9f4492b89c7a783980541e04becd2903fe2c76147c80728c7'

function Get-JavaTool([string]$Name) {
    if ($env:JAVA_HOME) {
        $path = Join-Path $env:JAVA_HOME "bin\$Name.exe"
        if (Test-Path -LiteralPath $path) { return $path }
    }
    $command = Get-Command "$Name.exe" -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $command) { throw "$Name.exe not found. Is Java installed?" }
    return $command.Source
}

# The path of a file in the newest Android build-tools, like 'aapt2.exe' or 'lib\apksigner.jar'.
function Get-BuildTool([string]$File) {
    $sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
    $newest = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Directory |
        Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' -and (Test-Path (Join-Path $_.FullName $File)) } |
        Sort-Object { [version]$_.Name } | Select-Object -Last 1
    if (-not $newest) { throw "$File not found. Are the Android build-tools installed?" }
    return Join-Path $newest.FullName $File
}

# Runs a program, gives back its lines, stops when it fails.
function Invoke-Tool([string]$What, [string]$Program, [string[]]$Arguments) {
    $ErrorActionPreference = 'Continue'
    $lines = @(& $Program @Arguments 2>&1 | ForEach-Object { "$_" })
    if ($LASTEXITCODE -ne 0) { throw "$What failed:`n$($lines -join "`n")" }
    return $lines
}

# The certificate of a key: SHA-1 and SHA-256, small letters without colons. The password is only read by keytool.
function Get-CertificateDigests([string]$Keystore, [string]$PasswordFile) {
    $lines = Invoke-Tool 'Reading the certificate' (Get-JavaTool 'keytool') @(
        '-list', '-v', '-keystore', $Keystore, '-alias', $KeyAlias, '-storepass:file', $PasswordFile)
    $digests = @{}
    foreach ($name in 'SHA1', 'SHA256') {
        $line = $lines | Where-Object { $_ -match "^\s*${name}:\s*([0-9A-F:]+)\s*$" } | Select-Object -First 1
        if (-not $line) { throw "No $name in the certificate." }
        $digests[$name] = ($line -replace "^\s*${name}:\s*", '').Trim().Replace(':', '').ToLowerInvariant()
    }
    return $digests
}
