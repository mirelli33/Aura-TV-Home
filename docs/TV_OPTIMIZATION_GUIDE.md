# ⚡ Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad (`v2.0`)

Este documento recoge todas las optimizaciones a nivel de sistema aplicadas sobre los dos televisores **Xiaomi TV** configurados en el proyecto para maximizar la velocidad, bloquear anuncios y telemetría, y proteger la red local:

- **Xiaomi TV #1:** `MiTV-MSSP2` (`volver`, SoC `m5621`, 720p, Android TV 9, 1.5 GB RAM) — IP `192.168.68.79:5555` *(antes `.75`)*
- **Xiaomi TV #2:** `MiTV-MSSP3` (`machuca`, SoC `m7322`, 1080p, Android TV 9, 2.0 GB RAM) — IP `192.168.68.57:5555`

---

## 1. Bloqueador de Anuncios y Telemetría a Nivel de Sistema (AdGuard DNS)

Se ha configurado el **DNS Privado (DNS-over-TLS)** nativo de Android 9 hacia **AdGuard DNS** en ambos televisores:

- **Hostname DNS Privado (`private_dns_specifier`):** `dns.adguard-dns.com`
- **Modo DNS Privado (`private_dns_mode`):** `hostname`

### Comandos ADB de verificación:
```powershell
adb shell "settings get global private_dns_mode"
adb shell "settings get global private_dns_specifier"
```
El launcher verifica automáticamente esta configuración y muestra el indicador **`AdGuard DNS activo`** tanto en la cabecera superior como en el **Centro de Control y Clima (`🌤️ Clima y Centro TV`)**.

---

## 2. Desinstalación de Launchers Pesados y Desactivación de Bloatware

En televisores Android TV con 1.5 GB – 2 GB de RAM, el launcher original de Google, los servicios de PatchWall y launchers pesados de terceros consumen más de 350 MB de RAM constantemente.

### Acciones aplicadas en `MiTV-MSSP3` (`192.168.68.57`) y `MiTV-MSSP2` (`192.168.68.75`):
- **Eliminación de `com.spauldhaliwal.dispatch`** (en `MiTV-MSSP3`) y desactivación del launcher original `com.google.android.tvlauncher`.
- **Desactivación para el usuario `0` (`pm disable-user --user 0`):**
  - `com.google.android.tvlauncher` (Launcher original con banners publicitarios)
  - `com.google.android.tvrecommendations` (Servicio de recomendaciones patrocinadas)
  - `com.android.settings.intelligence` (Sugerencias en segundo plano de Ajustes, libera ~51 MB de RAM)
  - `com.mitv.tvhome.atv` y `com.mitv.tvhome.mitvplus` (Servicios residentes de Xiaomi TV Home / MiTV+)
  - `mitv.service`, `com.xiaomi.statistic`, `com.xiaomi.mitv.updateservice`, `com.android.dreams.basic`
- **Resultado medido en `MiTV-MSSP3` (`192.168.68.57`):** La memoria RAM libre disponible pasó inmediatamente de **83 MB** a más de **285 MB – 550 MB libres**.

---

## 3. Copias de Seguridad Iniciales (`backup/`) y Restauración (`restore.ps1`)

Antes de aplicar cualquier cambio, se realizó una auditoría y respaldo completo del estado original de ambos televisores:
- **`backup/`**: Estado inicial y capturas de `MiTV-MSSP2` (`192.168.68.75`).
- **`backup/machuca_192.168.68.57/`**: Estado inicial completo de `MiTV-MSSP3` (`getprop.txt`, `packages_enabled.txt`, `packages_disabled.txt`, `packages_thirdparty.txt`, `settings_global.txt`, `settings_secure.txt`, `settings_system.txt`).

Para revertir cualquiera de los televisores a su launcher original de fábrica en un solo paso:
```powershell
.\restore.ps1 -TvIp "192.168.68.57:5555"
```

---

## 4. Mapeo del Botón Físico "Mi / PatchWall" (`keyCode 192`)

En los mandos Bluetooth e IR de Xiaomi TV:
- El botón **Mi** emite el código de tecla `keyCode = 192` (`KEYCODE_BUTTON_5`).
- La propiedad global `patchwall_enable = true` mantiene activo el envío del evento desde el firmware del mando.
- El servicio `com.gathin.tvhome/.HomeKeyService` intercepta `keyCode == 192` y abre al instante la aplicación configurada (por defecto **Movistar Plus+** `com.movistarplus.androidtv`, personalizable manteniendo pulsado `OK` sobre cualquier app).

---

## 5. Salvapantallas Material Design 3 (`ClockDream`)

Configurado automáticamente por `build-and-install.ps1` como el protector de pantalla del sistema:
```powershell
adb shell "settings put secure screensaver_components com.gathin.tvhome/.ClockDream"
adb shell "settings put secure screensaver_enabled 1"
```
