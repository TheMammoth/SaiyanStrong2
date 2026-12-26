<#
Makes the private signing key of the new app (com.zudon.app), once. Orest runs this himself, in his own PowerShell window:
    .\scripts\make_signing_key.ps1
Asks for the password twice. Everything goes to %USERPROFILE%\zudon-keys. Never overwrites a key.
Step by step: docs\new_key_steps.md
#>
param([string]$KeyFolder)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'signing_tools.ps1')
if (-not $KeyFolder) { $KeyFolder = $DefaultKeyFolder }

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
$names = @($KeyFileName, $PasswordFileName)
foreach ($name in $names) {
    if (Test-Path -LiteralPath (Join-Path $KeyFolder $name)) { throw "There is already a $name in $KeyFolder. Nothing was changed." }
}
$keytool = Get-JavaTool 'keytool'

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

    $null = New-Item -ItemType File -Path $passwordFile
    Set-OnlyMe $passwordFile 'F'
    [IO.File]::WriteAllText($passwordFile, $password, [Text.Encoding]::ASCII)
    $password = $again = $null

    Write-Host 'Making the key ...'
    $null = Invoke-Tool 'Making the key' $keytool @(
        '-genkeypair', '-storetype', 'PKCS12', '-keystore', $keyFile, '-storepass:file', $passwordFile,
        '-alias', $KeyAlias, '-keyalg', 'RSA', '-keysize', '4096', '-sigalg', 'SHA256withRSA',
        '-validity', '10958', '-dname', 'CN=ZUDON')
    Set-OnlyMe $keyFile 'F'

    $digests = Get-CertificateDigests $keyFile $passwordFile
    foreach ($name in $names) { Move-Item -LiteralPath (Join-Path $work $name) -Destination $KeyFolder }
}
finally {
    # Only leftovers of this run: a finished key has been moved out by now.
    if (@($names | Where-Object { Test-Path -LiteralPath (Join-Path $KeyFolder $_) }).Count -in 0, 2) {
        Remove-Item -LiteralPath $work -Recurse -Force
    }
}

function Format-Digest([string]$Digest) { return ($Digest.ToUpperInvariant() -replace '(..)(?!$)', '$1:') }
Write-Host ''
Write-Host "SHA-1:   $(Format-Digest $digests.SHA1)"
Write-Host "SHA-256: $(Format-Digest $digests.SHA256)"
Write-Host "The key is in: $KeyFolder"
Write-Host 'Now copy this folder to a USB stick. Without this key and its password there can never be an update of the app.'
Write-Host 'Do not send it to anybody, and do not put it in the repo or in a cloud folder.'
Write-Host 'Next step: docs\new_key_steps.md, step 3.'
