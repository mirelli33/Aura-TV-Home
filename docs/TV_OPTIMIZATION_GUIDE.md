# ⚡ Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad

Este documento recoge todas las optimizaciones a nivel de sistema aplicadas sobre el televisor **Xiaomi TV (`MiTV-MSSP2` / `volver`, Android TV 9)** para maximizar la velocidad, bloquear anuncios y telemetría, y proteger la red local.

---

## 1. Bloqueador de Anuncios y Telemetría a Nivel de Sistema (AdGuard DNS)

Se ha configurado el **DNS Privado (DNS-over-TLS)** nativo de Android 9 más los servidores DNS de respaldo hacia **AdGuard DNS**:

- **Hostname DNS Privado (`private_dns_specifier`):** `dns.adguard-dns.com`
- **Modo DNS Privado (`private_dns_mode`):** `hostname`
- **DNS Primario / Secundario IPv4:** `94.140.14.14` / `94.140.15.15`

### Comandos ADB de verificación:
```powershell
adb shell "settings get global private_dns_mode"
adb shell "settings get global private_dns_specifier"
```
El launcher verifica automáticamente esta configuración y muestra el indicador **`AdGuard DNS activo`** en la línea de estado Material 3 bajo el saludo principal.

---

## 2. Desactivación de Bloatware y Servicios Pesados (`optimize-tv.ps1`)

En televisores Android TV con **1.5 GB de RAM**, el launcher original de Google y los servicios de recomendaciones consumen más de 350 MB de RAM constantemente. Se han desactivado para el usuario `0` (`pm disable-user --user 0`):

- `com.google.android.tvlauncher` (Launcher original con banners publicitarios)
- `com.google.android.tvrecommendations` (Servicio de recomendaciones patrocinadas)
- `com.android.settings.intelligence` (Sugerencias en segundo plano de Ajustes, libera ~51 MB de RAM)
- Paquetes de telemetría, publicidad e informes de diagnóstico de Xiaomi (`mitv.service`, `Emagazine`, `AdService`, etc. incluidos en `optimize-tv.ps1`).

---

## 3. Mapeo del Botón Físico "Mi / PatchWall" (`keyCode 192`)

En los mandos Bluetooth e IR de Xiaomi TV:
- El botón **Mi** emite el código de tecla `keyCode = 192` (`KEYCODE_BUTTON_5`).
- Para que el firmware de Xiaomi envíe el evento `keyCode 192` al sistema en lugar de bloquearlo internamente, la propiedad global `patchwall_enable` debe estar activa:
  ```powershell
  adb shell "settings put global patchwall_enable true"
  ```
- El servicio de accesibilidad `com.gathin.tvhome/.HomeKeyService` intercepta `keyCode == 192` antes de que el sistema intente abrir PatchWall, y lanza la aplicación configurada en `MaterialThemeHelper.getMiButtonPackage(context)` (por defecto **Movistar Plus+** `com.movistarplus.androidtv`, modificable desde el menú contextual manteniendo pulsado `OK`).

---

## 4. Salvapantallas Material Design 3 (`ClockDream`)

Se ha configurado el servicio `com.gathin.tvhome/.ClockDream` como el salvapantallas oficial del televisor:
```powershell
adb shell "settings put secure screensaver_components com.gathin.tvhome/.ClockDream"
adb shell "settings put secure screensaver_enabled 1"
```

---

## 5. Cierre del Puerto ADB (`5555`) por Seguridad

Una vez finalizadas las actualizaciones o mantenimientos desde el PC, se recomienda cerrar la depuración por red o desconectar la sesión para que ningún otro dispositivo de la red Wi-Fi pueda enviar comandos al televisor:

- **Desde el televisor:** *Ajustes → Preferencias del dispositivo → Opciones de desarrollador → Depuración USB (Desactivar)*.
- **Desde PowerShell:** `adb disconnect`
