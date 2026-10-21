param(
    [string]$TvIp = "192.168.68.57:5555"
)

Write-Host "Conectando a $TvIp..."
adb connect $TvIp

# Reactivar todos los paquetes que estaban originalmente habilitados
$enabledFile = Join-Path $PSScriptRoot "packages_enabled.txt"
if (Test-Path $enabledFile) {
    Get-Content $enabledFile | ForEach-Object {
        $pkg = ($_ -replace "^package:", "").Trim()
        if ($pkg) {
            Write-Host "Habilitando $pkg..."
            adb -s $TvIp shell "pm enable --user 0 $pkg"
        }
    }
}

# Restaurar el launcher original de Android TV
Write-Host "Restaurando launcher original..."
adb -s $TvIp shell "pm enable --user 0 com.google.android.tvlauncher"
adb -s $TvIp shell "cmd package set-home-activity com.google.android.tvlauncher/.MainActivity"

# Restaurar DNS privado al modo por defecto (opportunistic)
adb -s $TvIp shell "settings put global private_dns_mode opportunistic"

Write-Host "¡Restauración completada!"
