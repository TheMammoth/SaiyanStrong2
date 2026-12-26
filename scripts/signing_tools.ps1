# Shared by make_signing_key.ps1 and sign_release.ps1: names, tools, the old key. Runs nothing by itself.
# Works in Windows PowerShell 5.1 and in PowerShell 7. Keep it plain ASCII.

$KeyFileName = 'saiyanstrong-release.p12'
$PasswordFileName = 'saiyanstrong-release.password.txt'
$LineageFileName = 'saiyanstrong-release.lineage'
$NewAlias = 'saiyanstrong-release'

# The old key. It is in this public repo with its password: that's why there is a new one. Still needed for the lineage.
$RepoRoot = Split-Path -Parent $PSScriptRoot
$OldKeystore = Join-Path $RepoRoot 'app\saiyanstrong.keystore'
$OldAlias = 'saiyanstrong'
$OldPassword = 'saiyanstrong'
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

function Get-ApkSignerJar {
    $sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
    $newest = Get-ChildItem -LiteralPath (Join-Path $sdk 'build-tools') -Directory |
        Where-Object { $_.Name -match '^\d+\.\d+\.\d+$' -and (Test-Path (Join-Path $_.FullName 'lib\apksigner.jar')) } |
        Sort-Object { [version]$_.Name } | Select-Object -Last 1
    if (-not $newest) { throw 'apksigner not found. Are the Android build-tools installed?' }
    return Join-Path $newest.FullName 'lib\apksigner.jar'
}

# Runs a program, gives back its lines, stops when it fails.
function Invoke-Tool([string]$What, [string]$Program, [string[]]$Arguments) {
    $ErrorActionPreference = 'Continue'
    $lines = @(& $Program @Arguments 2>&1 | ForEach-Object { "$_" })
    if ($LASTEXITCODE -ne 0) { throw "$What failed:`n$($lines -join "`n")" }
    return $lines
}

function Invoke-ApkSigner([string]$What, [string[]]$Arguments) {
    Invoke-Tool $What (Get-JavaTool 'java') (@('-jar', (Get-ApkSignerJar)) + $Arguments)
}

# The certificate of a key: SHA-1 and SHA-256, small letters without colons.
function Get-CertificateDigests([string]$Keystore, [string]$Alias, [string[]]$PasswordArguments) {
    $lines = Invoke-Tool 'Reading the certificate' (Get-JavaTool 'keytool') (
        @('-list', '-v', '-keystore', $Keystore, '-alias', $Alias) + $PasswordArguments)
    $digests = @{}
    foreach ($name in 'SHA1', 'SHA256') {
        $line = $lines | Where-Object { $_ -match "^\s*${name}:\s*([0-9A-F:]+)\s*$" } | Select-Object -First 1
        if (-not $line) { throw "No $name in the certificate." }
        $digests[$name] = ($line -replace "^\s*${name}:\s*", '').Trim().Replace(':', '').ToLowerInvariant()
    }
    return $digests
}

# The lineage must go from the old key to the new one, and never allow a way back.
function Assert-Lineage([string]$Lineage, [string]$NewCertSha256) {
    $lines = Invoke-ApkSigner 'Reading the lineage' @('lineage', '--in', $Lineage, '--print-certs')
    $certs = @($lines | ForEach-Object { if ($_ -match 'certificate SHA-256 digest: ([0-9a-f]{64})') { $Matches[1] } })
    if (($certs -join ' ') -ne "$OldCertSha256 $NewCertSha256") { throw 'The lineage does not go from the old key to the new one.' }
    $rollback = @($lines | ForEach-Object { if ($_ -match 'rollback capability\s*: (\w+)') { $Matches[1] } })
    $installedData = @($lines | ForEach-Object { if ($_ -match 'installed data capability\s*: (\w+)') { $Matches[1] } })
    if ($rollback.Count -ne 2 -or $rollback[0] -ne 'false') { throw 'The lineage allows a rollback to the old key.' }
    if ($installedData.Count -ne 2 -or $installedData[0] -ne 'true') { throw 'The lineage does not allow an update over the old app.' }
}
