<#
Makes the private signing key of the app, once. Orest runs this himself, in his own PowerShell window:
    .\scripts\make_signing_key.ps1
Asks for the password twice. Everything goes to %USERPROFILE%\saiyanstrong-keys. Never overwrites a key.
#>
param([string]$KeyFolder = (Join-Path $env:USERPROFILE 'saiyanstrong-keys'))

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'signing_tools.ps1')

function ConvertTo-PlainText([Security.SecureString]$Secret) {
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Secret)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}

# Only this Windows user can open it, nothing is taken over from the folder above.
function Set-OnlyMe([string]$Path, [string]$Rights) {
    $me = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    $null = Invoke-Tool 'Protecting the files' "$env:SystemRoot\System32\icacls.exe" @($Path, '/inheritance:r', '/grant:r', "*${me}:$Rights")
}

$KeyFolder = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($KeyFolder)
if ("$KeyFolder\".StartsWith("$RepoRoot\", [StringComparison]::OrdinalIgnoreCase)) { throw 'The key must not be inside the repo.' }
$names = @($KeyFileName, $PasswordFileName, $LineageFileName)
foreach ($name in $names) {
    if (Test-Path -LiteralPath (Join-Path $KeyFolder $name)) { throw "There is already a $name in $KeyFolder. Nothing was changed." }
}
$keytool = Get-JavaTool 'keytool'
$null = Get-ApkSignerJar

$password = ConvertTo-PlainText (Read-Host 'New password (at least 12 characters)' -AsSecureString)
$again = ConvertTo-PlainText (Read-Host 'The same password again' -AsSecureString)
if ($password -cne $again) { throw 'The two passwords are not the same. Nothing was made.' }
if ($password.Length -lt 12) { throw 'The password is too short: at least 12 characters. Nothing was made.' }
if ($password -cnotmatch '^[!-~]+$') { throw 'Use only plain letters, digits and signs, no spaces and no special letters. Nothing was made.' }

# Made in a folder of its own, moved to its place only when everything is right.
if (-not (Test-Path -LiteralPath $KeyFolder)) {
    $null = New-Item -ItemType Directory -Path $KeyFolder
    Set-OnlyMe $KeyFolder '(OI)(CI)F'
}
$work = Join-Path $KeyFolder ('unfinished-' + [guid]::NewGuid().ToString('N'))
$null = New-Item -ItemType Directory -Path $work
try {
    Set-OnlyMe $work '(OI)(CI)F'
    $keyFile = Join-Path $work $KeyFileName
    $passwordFile = Join-Path $work $PasswordFileName
    $lineageFile = Join-Path $work $LineageFileName

    $null = New-Item -ItemType File -Path $passwordFile
    Set-OnlyMe $passwordFile 'F'
    [IO.File]::WriteAllText($passwordFile, $password, [Text.Encoding]::ASCII)
    $password = $again = $null

    Write-Host 'Making the key ...'
    $null = Invoke-Tool 'Making the key' $keytool @(
        '-genkeypair', '-storetype', 'PKCS12', '-keystore', $keyFile, '-storepass:file', $passwordFile,
        '-alias', $NewAlias, '-keyalg', 'RSA', '-keysize', '4096', '-sigalg', 'SHA256withRSA',
        '-validity', '10958', '-dname', 'CN=SaiyanStrong')
    Set-OnlyMe $keyFile 'F'
    $null = Invoke-ApkSigner 'Making the lineage' @(
        'rotate', '--out', $lineageFile,
        '--old-signer', '--ks', $OldKeystore, '--ks-key-alias', $OldAlias, '--ks-pass', "pass:$OldPassword",
        '--set-installed-data', 'true', '--set-rollback', 'false',
        '--new-signer', '--ks', $keyFile, '--ks-key-alias', $NewAlias, '--ks-pass', "file:$passwordFile")

    $digests = Get-CertificateDigests $keyFile $NewAlias @('-storepass:file', $passwordFile)
    Assert-Lineage $lineageFile $digests.SHA256
    foreach ($name in $names) { Move-Item -LiteralPath (Join-Path $work $name) -Destination $KeyFolder }
}
finally {
    # Only leftovers of this run: a finished key has been moved out by now.
    if (@($names | Where-Object { Test-Path -LiteralPath (Join-Path $KeyFolder $_) }).Count -in 0, 3) {
        Remove-Item -LiteralPath $work -Recurse -Force
    }
}

function Format-Digest([string]$Digest) { return ($Digest.ToUpperInvariant() -replace '(..)(?!$)', '$1:') }
Write-Host ''
Write-Host "SHA-1:   $(Format-Digest $digests.SHA1)"
Write-Host "SHA-256: $(Format-Digest $digests.SHA256)"
Write-Host "Back up this folder: $KeyFolder"
