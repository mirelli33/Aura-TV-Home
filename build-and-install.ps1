param(
    [string]$TvIp = "192.168.68.75:5555",
    [switch]$InputKeyService,
    [switch]$HomeKeyService
)

$ErrorActionPreference = "Stop"
$javaBin = (Get-Command java).Source
$env:JAVA_HOME = Split-Path (Split-Path $javaBin -Parent) -Parent
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

Write-Host "Compilando launcher APK..."
Push-Location "$PSScriptRoot\launcher"
try {
    .\gradlew.bat assembleRelease --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Error al compilar con Gradle" }
} finally {
    Pop-Location
}

Write-Host "Conectando a $TvIp..."
adb connect $TvIp

$apk = "$PSScriptRoot\launcher\app\build\outputs\apk\release\app-release.apk"
adb -s $TvIp push $apk /data/local/tmp/tvhome.apk
adb -s $TvIp shell "pm install -r /data/local/tmp/tvhome.apk; rm -f /data/local/tmp/tvhome.apk"
adb -s $TvIp shell "pm grant com.gathin.tvhome android.permission.ACCESS_FINE_LOCATION"
adb -s $TvIp shell "pm grant com.gathin.tvhome android.permission.READ_EXTERNAL_STORAGE"
adb -s $TvIp shell "cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity"
adb -s $TvIp shell "am start -W -n com.gathin.tvhome/.MainActivity"
adb -s $TvIp shell "cmd package compile -m speed -f com.gathin.tvhome"
adb -s $TvIp shell "pm disable-user --user 0 com.google.android.tvlauncher"
adb -s $TvIp shell "cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity"
adb -s $TvIp shell "settings put global patchwall_enable true"
adb -s $TvIp shell "settings put secure enabled_accessibility_services com.gathin.tvhome/com.gathin.tvhome.HomeKeyService"
adb -s $TvIp shell "settings put secure accessibility_enabled 1"
adb -s $TvIp shell "settings put secure screensaver_components com.gathin.tvhome/.ClockDream"
adb -s $TvIp shell "settings put secure screensaver_enabled 1"
adb -s $TvIp shell "settings put global private_dns_mode hostname"
adb -s $TvIp shell "settings put global private_dns_specifier dns.adguard-dns.com"

if ($InputKeyService) {
    adb -s $TvIp shell "settings put secure enabled_accessibility_services com.gathin.tvhome/.InputKeyService:com.gathin.tvhome/com.gathin.tvhome.HomeKeyService; settings put secure accessibility_enabled 1"
}

Write-Host "¡Launcher actualizado y activo como pantalla de inicio!"
