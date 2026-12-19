param(
    [Parameter(Mandatory)]
    [ValidatePattern('^emulator-[0-9]+$')]
    [string] $Serial,
    [switch] $VerifyReview
)

$ErrorActionPreference = 'Stop'
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
$package = 'com.duycamel.penword.inkprobe'
function Invoke-ProbeDevice {
    $output = & $adb -s $Serial @args
    if ($LASTEXITCODE) { throw 'ADB command failed' }
    return ($output -join "`n").Trim()
}

if ((Invoke-ProbeDevice shell getprop ro.kernel.qemu) -ne '1') { throw 'Expected a dedicated AVD' }
if ((Invoke-ProbeDevice shell settings get global airplane_mode_on) -ne '1' -or
        (Invoke-ProbeDevice shell settings get global wifi_on) -ne '0') { throw 'Expected offline mode' }
if (Invoke-ProbeDevice shell pm list packages $package) { throw 'The probe package already exists' }
$apk = Join-Path $PSScriptRoot 'build\inkprobe.apk'
$installed = Invoke-ProbeDevice install -t $apk
if ($installed -notmatch 'Success') { throw 'Could not install the probe' }
try {
    $encoding = [Console]::OutputEncoding
    [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
    $review = if ($VerifyReview) { 'yes' } else { 'no' }
    $result = Invoke-ProbeDevice shell am instrument -w -e verifyReview $review "$package/.InkProbe"
    Write-Output $result
    if ($result -notmatch 'INSTRUMENTATION_CODE: -1' -or $result -notmatch 'candidate=') {
        throw 'Probe did not finish successfully'
    }
} finally {
    [Console]::OutputEncoding = $encoding
    Invoke-ProbeDevice uninstall $package
}
