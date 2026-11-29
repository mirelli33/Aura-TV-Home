param(
    [string]$TvIp = "",
    [switch]$InputKeyService,
    [switch]$HomeKeyService,
    [switch]$DebloatXiaomi,
    [switch]$DisablePrivateDns,
    [switch]$CheckAdbSecurity
)

$ErrorActionPreference = "Stop"
$appVersion = "2.9.0"
$javaBin = (Get-Command java).Source
$env:JAVA_HOME = Split-Path (Split-Path $javaBin -Parent) -Parent
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$adb = if (Test-Path "$env:ANDROID_HOME\platform-tools\adb.exe") { "$env:ANDROID_HOME\platform-tools\adb.exe" } else { "adb" }

Write-Host "Compilando Aura TV Home y app móvil TV Aura (v$appVersion)..." -ForegroundColor Cyan
Push-Location "$PSScriptRoot\launcher"
try {
    .\gradlew.bat assembleRelease --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Error al compilar con Gradle" }
} finally {
    Pop-Location
}

$apk = "$PSScriptRoot\launcher\app\build\outputs\apk\release\app-release.apk"
$phoneApk = "$PSScriptRoot\launcher\phone\build\outputs\apk\release\phone-release.apk"
if (Test-Path $apk) {
    Copy-Item -Force $apk "$PSScriptRoot\backup\AuraTVHome-v$appVersion.apk"
}
if (Test-Path $phoneApk) {
    Copy-Item -Force $phoneApk "$PSScriptRoot\backup\TVAura-v$appVersion.apk"
}

function Get-LocalSubnetPrefix {
    try {
        $ipObj = Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
            Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" -and $_.PrefixOrigin -ne "WellKnown" } |
            Select-Object -First 1
        if ($ipObj -and $ipObj.IPAddress -match "^(\d+\.\d+\.\d+)\.\d+$") {
            return $Matches[1]
        }
    } catch {}
    return "192.168.68"
}

# Si no se especificó IP, descubrir los televisores Xiaomi por ARP (MAC) y puerto TV Aura 8765 en la subred local dinámica
$targetIps = @()
if ($TvIp -ne "") {
    if ($TvIp -notmatch ":\d+$") { $TvIp = "$($TvIp):5555" }
    $targetIps += $TvIp
} else {
    Write-Host "Buscando televisores Xiaomi en la red local..." -ForegroundColor Yellow
    $arpLines = arp -a
    foreach ($line in $arpLines) {
        if ($line -match "^\s*(\d+\.\d+\.\d+\.\d+)\s+([0-9a-fA-F\-]{17})\s+") {
            $ipAddr = $Matches[1]
            $mac = $Matches[2].ToLower()
            if ($mac -eq "04-7a-0b-1c-bf-fa" -or $mac -eq "d4-5e-ec-96-b1-36") {
                $candidate = "$($ipAddr):5555"
                if ($targetIps -notcontains $candidate) { $targetIps += $candidate }
            }
        }
    }
    if ($targetIps.Count -eq 0) {
        $prefix = Get-LocalSubnetPrefix
        Write-Host "Escaneando subred activa $prefix.0/24 (puerto TV Aura 8765)..." -ForegroundColor DarkCyan
        $jobs = 2..254 | ForEach-Object {
            $cand = "$prefix.$_"
            $t = New-Object System.Net.Sockets.TcpClient
            [PSCustomObject]@{ Ip = $cand; Tcp = $t; Async = $t.BeginConnect($cand, 8765, $null, $null) }
        }
        Start-Sleep -Milliseconds 1200
        foreach ($j in $jobs) {
            try {
                if ($j.Async.IsCompleted -and $j.Tcp.Connected) {
                    $candidate = "$($j.Ip):5555"
                    if ($targetIps -notcontains $candidate) { $targetIps += $candidate }
                }
            } catch {} finally { $j.Tcp.Close() }
        }
    }
}

foreach ($ip in $targetIps) {
    Write-Host "=====================================================" -ForegroundColor Cyan
    Write-Host " Desplegando Aura TV Home v$appVersion en $ip..." -ForegroundColor Cyan
    Write-Host "=====================================================" -ForegroundColor Cyan
    $prevErr = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    & $adb disconnect | Out-Null
    Start-Sleep -Milliseconds 300
    & $adb connect $ip
    $model = (& $adb -s $ip shell "getprop ro.product.model").Trim()
    $device = (& $adb -s $ip shell "getprop ro.product.device").Trim()
    $adbSecure = (& $adb -s $ip shell "getprop ro.adb.secure").Trim()
    Write-Host "Modelo detectado: $model ($device) · ro.adb.secure=$adbSecure" -ForegroundColor Green
    if ($adbSecure -eq "0") {
        Write-Host "⚠️ AVISO SEGURIDAD: ro.adb.secure=0 (ADB sin clave RSA). Cierra la depuración en la TV tras actualizar." -ForegroundColor Yellow
    }

    & $adb -s $ip install -r $apk
    & $adb connect $ip | Out-Null

    if ($DebloatXiaomi) {
        $stamp = Get-Date -Format "yyyyMMdd-HHmm"
        $bkDir = Join-Path $PSScriptRoot "backup\pre_debloat_${device}_$stamp"
        New-Item -ItemType Directory -Force -Path $bkDir | Out-Null
        & $adb -s $ip shell "pm list packages -e" | Out-File -Encoding UTF8 (Join-Path $bkDir "packages_enabled.txt")
        Write-Host "💾 Respaldo previo guardado en $bkDir" -ForegroundColor DarkGreen

        $debloatPkgs = @(
            "com.google.android.tvrecommendations",
            "com.android.settings.intelligence",
            "com.mitv.tvhome.atv",
            "com.mitv.tvhome.mitvplus",
            "mitv.service",
            "com.xiaomi.statistic",
            "com.xiaomi.mitv.updateservice",
            "com.alphonso.pulse",
            "tv.alphonso.service",
            "com.glance.tv",
            "com.sensara.tv"
        )
        foreach ($pkg in $debloatPkgs) {
            & $adb -s $ip shell "pm disable-user --user 0 $pkg 2>/dev/null || true" | Out-Null
        }
        Write-Host "🧹 Debloat idempotente Xiaomi completado (reversible con restore.ps1)." -ForegroundColor Green
    }

    $dnsCmd = if ($DisablePrivateDns) {
        "settings put global private_dns_mode opportunistic"
    } else {
        "settings put global private_dns_mode hostname; settings put global private_dns_specifier dns.adguard-dns.com"
    }

    $setupCmd = @(
        "pm uninstall com.spauldhaliwal.dispatch >/dev/null 2>&1 || true",
        "pm grant com.gathin.tvhome android.permission.ACCESS_FINE_LOCATION 2>/dev/null || true",
        "pm grant com.gathin.tvhome android.permission.READ_EXTERNAL_STORAGE 2>/dev/null || true",
        "pm grant com.gathin.tvhome android.permission.WRITE_SECURE_SETTINGS 2>/dev/null || true",
        "appops set com.gathin.tvhome GET_USAGE_STATS allow 2>/dev/null || true",
        "appops set com.gathin.tvhome REQUEST_INSTALL_PACKAGES allow 2>/dev/null || true",
        "am force-stop com.techgenius.tvoslauncher 2>/dev/null || true",
        "pm disable-user --user 0 com.techgenius.tvoslauncher 2>/dev/null || true",
        "pm uninstall com.techgenius.tvoslauncher >/dev/null 2>&1 || true",
        "pm enable --user 0 com.gathin.tvhome 2>/dev/null || true",
        "pm disable-user --user 0 com.google.android.tvlauncher 2>/dev/null || true",
        "cmd package set-home-activity --user 0 com.gathin.tvhome/.MainActivity",
        "settings put global patchwall_enable true",
        "settings put secure screensaver_components com.gathin.tvhome/.ClockDream",
        "settings put secure screensaver_enabled 1",
        $dnsCmd
    ) -join "; "
    & $adb -s $ip shell $setupCmd

    # Verificación rápida de conectividad DNS desde la TV
    $dnsPing = (& $adb -s $ip shell "ping -c 1 -W 2 1.1.1.1 >/dev/null 2>&1 && echo OK || echo FAIL").Trim()
    if ($dnsPing -ne "OK") {
        Write-Host "⚠️ Sin respuesta a 1.1.1.1 tras configurar DNS. Si la TV indica 'Sin internet', ejecuta .\build-and-install.ps1 -TvIp $ip -DisablePrivateDns" -ForegroundColor Yellow
    }

    if ($InputKeyService) {
        & $adb -s $ip shell "settings put secure enabled_accessibility_services com.gathin.tvhome/.InputKeyService:com.gathin.tvhome/com.gathin.tvhome.HomeKeyService; settings put secure accessibility_enabled 1"
    } elseif ($HomeKeyService) {
        & $adb -s $ip shell "settings put secure enabled_accessibility_services com.gathin.tvhome/com.gathin.tvhome.HomeKeyService; settings put secure accessibility_enabled 1"
    } else {
        & $adb -s $ip shell "settings put secure enabled_accessibility_services ''; settings put secure accessibility_enabled 0"
    }
    & $adb -s $ip shell "cmd package compile -m speed -f com.gathin.tvhome"
    & $adb -s $ip shell "am force-stop com.gathin.tvhome"
    & $adb -s $ip shell "am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n com.gathin.tvhome/.MainActivity"
    & $adb disconnect $ip | Out-Null

    if ($CheckAdbSecurity) {
        $hostOnly = $ip -replace ":\d+$", ""
        $tcp = New-Object System.Net.Sockets.TcpClient
        try {
            $ar = $tcp.BeginConnect($hostOnly, 5555, $null, $null)
            if ($ar.AsyncWaitHandle.WaitOne(1000) -and $tcp.Connected) {
                Write-Host "🟡 Puerto ADB 5555 sigue ABIERTO en $hostOnly. Desactiva Depuración USB en Ajustes de la TV cuando termines." -ForegroundColor Yellow
            } else {
                Write-Host "🟢 Puerto ADB 5555 CERRADO en $hostOnly." -ForegroundColor Green
            }
        } catch {
            Write-Host "🟢 Puerto ADB 5555 CERRADO en $hostOnly." -ForegroundColor Green
        } finally {
            $tcp.Close()
        }
    }

    $ErrorActionPreference = $prevErr
    Write-Host "¡Aura TV Home v$appVersion actualizado y activo en $model ($ip)!" -ForegroundColor Green
}
& $adb kill-server | Out-Null
