param(
    [string]$TvIp = "192.168.68.57:5555"
)

Write-Host "Conectando a $TvIp..."
adb connect $TvIp

# Reactivar el launcher original de Android TV primero
Write-Host "Reactivando el launcher original..."
adb -s $TvIp shell "pm enable --user 0 com.google.android.tvlauncher"
adb -s $TvIp shell "cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity"

# Reactivar todos los paquetes que estaban originalmente habilitados
$enabledFile = if ($TvIp -like "*192.168.68.57*") {
    Join-Path $PSScriptRoot "backup\machuca_192.168.68.57\packages_enabled.txt"
} else {
    Join-Path $PSScriptRoot "backup\packages_enabled.txt"
}
if (Test-Path $enabledFile) {
    Get-Content $enabledFile | ForEach-Object {
        $pkg = ($_ -replace "^package:", "").Trim()
        if ($pkg) {
            Write-Host "Habilitando $pkg..."
            adb -s $TvIp shell "pm enable --user 0 $pkg"
        }
    }
}

# Restaurar DNS privado al modo por defecto (opportunistic)
adb -s $TvIp shell "settings put global private_dns_mode opportunistic"

Write-Host "¡Restauración completada!"
