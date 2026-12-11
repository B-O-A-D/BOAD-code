# Requires PowerShell 7 and an Android emulator with an older B.O.A.D. APK already protecting it.
# Enable just the transport under test, then pass a newer APK signed with the same key.
[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [ValidatePattern('^emulator-[0-9]+$')]
    [string]$Serial,

    [Parameter(Mandatory)]
    [string]$UpdatedApk,

    [Parameter(Mandatory)]
    [ValidateSet('WiFi', 'Mobile')]
    [string]$Transport,

    [string]$Adb = 'adb'
)

$ErrorActionPreference = 'Stop'
$package = 'com.ba.protector'
$apk = (Resolve-Path -LiteralPath $UpdatedApk).Path
$adbPath = (Get-Command $Adb -CommandType Application).Source

function Invoke-Emulator {
    $output = & $adbPath -s $Serial @args
    if ($LASTEXITCODE -ne 0) { throw "ADB failed running $($args -join ' ')" }
    $output
}

function Get-VersionCode {
    $details = (Invoke-Emulator shell dumpsys package $package) -join "`n"
    $version = [regex]::Match($details, '(?m)^\s+versionCode=([0-9]+)\b')
    if (-not $version.Success) { throw "Could not read the installed B.O.A.D. version." }
    [int]$version.Groups[1].Value
}

function Test-VpnActive {
    $vpn = (Invoke-Emulator shell dumpsys vpn_management) -join "`n"
    $vpn -match '(?m)^\s*Active package name: com\.ba\.protector\s*$' -and
        $vpn -match '(?m)^\s*Active vpn type: 1\s*$'
}

function Assert-Internet {
    # A hostname and an HTTP response exercise both DNS and a connection to an allowed host.
    $request = "printf 'GET /generate_204 HTTP/1.0\r\nHost: connectivitycheck.gstatic.com\r\n\r\n' | toybox nc -w 4 -W 4 connectivitycheck.gstatic.com 80"
    if (-not ((Invoke-Emulator shell $request) -match '^HTTP/1\.[01] 204\b')) {
        throw "The $Transport Internet probe did not receive HTTP 204."
    }
}

if ((Invoke-Emulator shell getprop ro.kernel.qemu).Trim() -ne '1') {
    throw 'Use a disposable Android emulator.'
}
$wifiEnabled = (Invoke-Emulator shell settings get global wifi_on).Trim() -eq '1'
$mobileEnabled = (Invoke-Emulator shell settings get global mobile_data).Trim() -eq '1'
if ($wifiEnabled -ne ($Transport -eq 'WiFi') -or $mobileEnabled -ne ($Transport -eq 'Mobile')) {
    throw "Enable only $Transport before running the test."
}
$networks = Invoke-Emulator shell dumpsys connectivity
$transportPattern = if ($Transport -eq 'WiFi') { 'ni\{WIFI CONNECTED' } else { 'ni\{MOBILE\[[^\]]+\] CONNECTED' }
if (-not ($networks -match $transportPattern)) {
    throw "The emulator has no connected $Transport network."
}
if (-not (Test-VpnActive)) { throw 'Turn on protection in the older build before testing.' }

$previousVersion = Get-VersionCode
Invoke-Emulator shell input keyevent KEYCODE_HOME
Assert-Internet

$startInfo = [Diagnostics.ProcessStartInfo]::new($adbPath)
foreach ($argument in '-s', $Serial, 'install', '-r', $apk) { $startInfo.ArgumentList.Add($argument) }
$startInfo.UseShellExecute = $false
$startInfo.CreateNoWindow = $true
$startInfo.RedirectStandardOutput = $true
$startInfo.RedirectStandardError = $true
$elapsed = [Diagnostics.Stopwatch]::StartNew()
$installation = [Diagnostics.Process]::Start($startInfo)
$samples = 0
try {
    $installOutput = $installation.StandardOutput.ReadToEndAsync()
    $installError = $installation.StandardError.ReadToEndAsync()
    do {
        Assert-Internet
        $samples++
        if ($installation.HasExited) {
            if ($installation.ExitCode -ne 0) { throw "APK installation failed: $($installError.Result) $($installOutput.Result)" }
            if (Test-VpnActive) { break }
        }
        if ($elapsed.Elapsed.TotalSeconds -ge 90) {
            throw "The VPN did not return in the background on $Transport."
        }
        Start-Sleep -Milliseconds 250
    } while ($true)
} finally {
    $installation.Dispose()
}

$installedVersion = Get-VersionCode
if ($installedVersion -le $previousVersion) { throw 'Test APK must have a greater version code.' }
Assert-Internet
"$Transport passed. VPN restored in the background for $previousVersion -> $installedVersion in $([Math]::Round($elapsed.Elapsed.TotalSeconds, 1))s. Internet probes passed during the update ($samples) and after it."
