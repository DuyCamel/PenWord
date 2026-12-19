$ErrorActionPreference = 'Stop'
$sdk = Join-Path $env:ANDROID_HOME 'platforms\android-35\android.jar'
$tools = Join-Path $env:ANDROID_HOME 'build-tools\34.0.0'
$key = Join-Path $env:USERPROFILE '.android\debug.keystore'
$out = Join-Path $PSScriptRoot 'build'
if (!(Test-Path -LiteralPath $key)) { throw 'Install the debug app with its default Android debug keystore first.' }
New-Item -Path $out -ItemType Directory -Force | Out-Null
Push-Location -LiteralPath $out
try {
    & "$env:JAVA_HOME\bin\javac.exe" --release 8 -encoding UTF-8 -cp $sdk -d . ..\InkProbe.java ..\ReviewProbe.java
    if ($LASTEXITCODE) { throw 'javac failed' }
    $classes = 'com\duycamel\penword\inkprobe'
    & "$tools\d8.bat" --lib $sdk --min-api 26 --output . "$classes\InkProbe.class" "$classes\ReviewProbe.class"
    if ($LASTEXITCODE) { throw 'd8 failed' }
    & "$tools\aapt.exe" package -f -M ..\AndroidManifest.xml -I $sdk -F probe.apk
    if ($LASTEXITCODE) { throw 'aapt package failed' }
    & "$tools\aapt.exe" add probe.apk classes.dex
    if ($LASTEXITCODE) { throw 'aapt add failed' }
    & "$tools\zipalign.exe" -f 4 probe.apk aligned.apk
    if ($LASTEXITCODE) { throw 'zipalign failed' }
    # Standard Android debug key only. Never request a release key.
    & "$tools\apksigner.bat" sign --ks $key --ks-pass pass:android --out inkprobe.apk aligned.apk
    if ($LASTEXITCODE) { throw 'debug signing failed' }
    & "$tools\apksigner.bat" verify inkprobe.apk
    if ($LASTEXITCODE) { throw 'signature verification failed' }
} finally {
    Pop-Location
}
