param(
    [Parameter(Mandatory=$false)]
    [string]$TvIp = ""
)

if ($TvIp -eq "") {
    $localCfgPath = Join-Path $PSScriptRoot "devices.local.json"
    if (Test-Path $localCfgPath) {
        try {
            $cfg = Get-Content $localCfgPath -Raw | ConvertFrom-Json
            if ($cfg.ips -and $cfg.ips.Count -gt 0) { $TvIp = $cfg.ips[0].ToString() }
        } catch {}
    }
}

if ($TvIp -eq "") {
    Write-Host "Indica la IP de tu televisor: .\restore.ps1 -TvIp 192.168.1.100" -ForegroundColor Yellow
    exit 1
}

if ($TvIp -notmatch ":\d+$") { $TvIp = "$($TvIp):5555" }

$env:ANDROID_HOME = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$adb = if (Test-Path "$env:ANDROID_HOME\platform-tools\adb.exe") { "$env:ANDROID_HOME\platform-tools\adb.exe" } else { "adb" }

Write-Host "Conectando a $TvIp..." -ForegroundColor Cyan
& $adb connect $TvIp

$device = (& $adb -s $TvIp shell "getprop ro.product.device").Trim()
$model = (& $adb -s $TvIp shell "getprop ro.product.model").Trim()
Write-Host "Televisor detectado: $model ($device)" -ForegroundColor Green

# Reactivar el launcher original de Android TV / Google TV primero
Write-Host "Reactivando el launcher original..."
& $adb -s $TvIp shell "pm enable --user 0 com.google.android.tvlauncher 2>/dev/null || true"
& $adb -s $TvIp shell "pm enable --user 0 com.google.android.apps.tv.launcherx 2>/dev/null || true"
& $adb -s $TvIp shell "cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity 2>/dev/null || true"

# Detectar el respaldo pre-debloat más reciente del dispositivo
$latestPre = Get-ChildItem -Path (Join-Path $PSScriptRoot "backup") -Directory -Filter "pre_debloat_${device}_*" -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1

$deviceFallback = Get-ChildItem -Path (Join-Path $PSScriptRoot "backup") -Directory -Filter "${device}_*" -ErrorAction SilentlyContinue |
    Select-Object -First 1

$enabledFile = if ($latestPre -and (Test-Path (Join-Path $latestPre.FullName "packages_enabled.txt"))) {
    Join-Path $latestPre.FullName "packages_enabled.txt"
} elseif ($deviceFallback -and (Test-Path (Join-Path $deviceFallback.FullName "packages_enabled.txt"))) {
    Join-Path $deviceFallback.FullName "packages_enabled.txt"
} else {
    Join-Path $PSScriptRoot "backup\packages_enabled.txt"
}

Write-Host "Usando lista de restauración: $enabledFile" -ForegroundColor Yellow
if (Test-Path $enabledFile) {
    Get-Content $enabledFile | ForEach-Object {
        $pkg = ($_ -replace "^package:", "").Trim()
        if ($pkg) {
            Write-Host "Habilitando $pkg..."
            & $adb -s $TvIp shell "pm enable --user 0 $pkg" | Out-Null
        }
    }
}

# Restaurar DNS privado al modo seguro por defecto (opportunistic)
& $adb -s $TvIp shell "settings put global private_dns_mode opportunistic"

Write-Host "¡Restauración completada en $model ($device)!" -ForegroundColor Green
