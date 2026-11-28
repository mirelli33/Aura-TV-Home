param(
    [string]$TvIp = "192.168.68.71:5555"
)

if ($TvIp -notmatch ":\d+$") { $TvIp = "$($TvIp):5555" }

Write-Host "Conectando a $TvIp..." -ForegroundColor Cyan
adb connect $TvIp

$device = (adb -s $TvIp shell "getprop ro.product.device").Trim()
$model = (adb -s $TvIp shell "getprop ro.product.model").Trim()
Write-Host "Televisor detectado: $model ($device)" -ForegroundColor Green

# Reactivar el launcher original de Android TV primero
Write-Host "Reactivando el launcher original..."
adb -s $TvIp shell "pm enable --user 0 com.google.android.tvlauncher"
adb -s $TvIp shell "cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity"

# Detectar la carpeta de respaldo por dispositivo (machuca vs volver) o el respaldo pre-debloat más reciente
$latestPre = Get-ChildItem -Path (Join-Path $PSScriptRoot "backup") -Directory -Filter "pre_debloat_${device}_*" -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1

$enabledFile = if ($latestPre -and (Test-Path (Join-Path $latestPre.FullName "packages_enabled.txt"))) {
    Join-Path $latestPre.FullName "packages_enabled.txt"
} elseif ($device -eq "machuca") {
    Join-Path $PSScriptRoot "backup\machuca_192.168.68.57\packages_enabled.txt"
} else {
    Join-Path $PSScriptRoot "backup\packages_enabled.txt"
}

Write-Host "Usando lista de restauración: $enabledFile" -ForegroundColor Yellow
if (Test-Path $enabledFile) {
    Get-Content $enabledFile | ForEach-Object {
        $pkg = ($_ -replace "^package:", "").Trim()
        if ($pkg) {
            Write-Host "Habilitando $pkg..."
            adb -s $TvIp shell "pm enable --user 0 $pkg" | Out-Null
        }
    }
}

# Restaurar DNS privado al modo seguro por defecto (opportunistic)
adb -s $TvIp shell "settings put global private_dns_mode opportunistic"

Write-Host "¡Restauración completada en $model ($device)!" -ForegroundColor Green
