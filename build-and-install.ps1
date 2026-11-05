param(
    [string]$TvIp = "",
    [switch]$InputKeyService,
    [switch]$HomeKeyService
)

$ErrorActionPreference = "Stop"
$javaBin = (Get-Command java).Source
$env:JAVA_HOME = Split-Path (Split-Path $javaBin -Parent) -Parent
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$adb = if (Test-Path "$env:ANDROID_HOME\platform-tools\adb.exe") { "$env:ANDROID_HOME\platform-tools\adb.exe" } else { "adb" }

Write-Host "Compilando launcher APK..." -ForegroundColor Cyan
Push-Location "$PSScriptRoot\launcher"
try {
    .\gradlew.bat assembleRelease --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Error al compilar con Gradle" }
} finally {
    Pop-Location
}

# Si no se especificó IP, buscar automáticamente los televisores Xiaomi conocidos o escanear el puerto 5555
$targetIps = @()
if ($TvIp -ne "") {
    if ($TvIp -notmatch ":\d+$") { $TvIp = "$($TvIp):5555" }
    $targetIps += $TvIp
} else {
    Write-Host "Buscando televisores Xiaomi en la red local (puerto ADB 5555)..." -ForegroundColor Yellow
    $jobs = 50..100 | ForEach-Object {
        $cand = "192.168.68.$_"
        $t = New-Object System.Net.Sockets.TcpClient
        [PSCustomObject]@{ Ip = $cand; Tcp = $t; Async = $t.BeginConnect($cand, 5555, $null, $null) }
    }
    Start-Sleep -Milliseconds 1200
    foreach ($j in $jobs) {
        try {
            if ($j.Async.IsCompleted -and $j.Tcp.Connected) {
                $targetIps += "$($j.Ip):5555"
            }
        } catch {} finally { $j.Tcp.Close() }
    }
}

if ($targetIps.Count -eq 0) {
    Write-Warning "No se detectó ningún televisor con el puerto 5555 abierto ahora mismo. Asegúrate de que el televisor esté encendido con Depuración USB activa."
    exit 1
}

$apk = "$PSScriptRoot\launcher\app\build\outputs\apk\release\app-release.apk"

foreach ($ip in $targetIps) {
    Write-Host "=====================================================" -ForegroundColor Cyan
    Write-Host " Desplegando Gathin TV Home en $ip..." -ForegroundColor Cyan
    Write-Host "=====================================================" -ForegroundColor Cyan
    & $adb connect $ip
    $model = (& $adb -s $ip shell "getprop ro.product.model").Trim()
    $device = (& $adb -s $ip shell "getprop ro.product.device").Trim()
    Write-Host "Modelo detectado: $model ($device)" -ForegroundColor Green

    $prevErr = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $adb -s $ip push $apk /data/local/tmp/tvhome.apk
    & $adb -s $ip shell "pm install -r /data/local/tmp/tvhome.apk; rm -f /data/local/tmp/tvhome.apk"
    & $adb connect $ip | Out-Null
    $setupCmd = @(
        "pm uninstall com.spauldhaliwal.dispatch >/dev/null 2>&1 || true",
        "pm grant com.gathin.tvhome android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true",
        "pm grant com.gathin.tvhome android.permission.READ_EXTERNAL_STORAGE 2>/dev/null || true",
        "am force-stop com.techgenius.tvoslauncher 2>/dev/null || true",
        "pm disable-user --user 0 com.techgenius.tvoslauncher 2>/dev/null || true",
        "pm uninstall com.techgenius.tvoslauncher >/dev/null 2>&1 || true",
        "pm enable --user 0 com.gathin.tvhome 2>/dev/null || true",
        "pm disable-user --user 0 com.google.android.tvlauncher 2>/dev/null || true",
        "cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity",
        "settings put global patchwall_enable true",
        "settings put secure screensaver_components com.gathin.tvhome/.ClockDream",
        "settings put secure screensaver_enabled 1",
        "settings put global private_dns_mode hostname",
        "settings put global private_dns_specifier dns.adguard-dns.com"
    ) -join "; "
    & $adb -s $ip shell $setupCmd
    if ($InputKeyService) {
        & $adb -s $ip shell "settings put secure enabled_accessibility_services com.gathin.tvhome/.InputKeyService:com.gathin.tvhome/com.gathin.tvhome.HomeKeyService; settings put secure accessibility_enabled 1"
    } elseif ($HomeKeyService) {
        & $adb -s $ip shell "settings put secure enabled_accessibility_services com.gathin.tvhome/com.gathin.tvhome.HomeKeyService; settings put secure accessibility_enabled 1"
    } else {
        # En televisores Xiaomi (MiTV-MSSP2 / MiTV-MSSP3), el filtro global de teclas de Accesibilidad
        # añade latencia de IPC a cada pulsación del mando (cursor y volumen). MainActivity ya captura
        # directamente el botón Mi (keyCode 192) y Settings sin necesidad de AccessibilityService.
        & $adb -s $ip shell "settings put secure enabled_accessibility_services ''; settings put secure accessibility_enabled 0"
    }
    & $adb -s $ip shell "cmd package compile -m speed -f com.gathin.tvhome; am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n com.gathin.tvhome/.MainActivity"
    $ErrorActionPreference = $prevErr
    Write-Host "¡Launcher actualizado y activo como pantalla de inicio en $model ($ip)!" -ForegroundColor Green
}
