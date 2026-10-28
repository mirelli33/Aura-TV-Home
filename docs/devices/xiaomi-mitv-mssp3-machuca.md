# 📺 Perfil Técnico — Xiaomi TV #2 (`MiTV-MSSP3` / `machuca`)

Ficha técnica, configuración de hardware y optimizaciones aplicadas en el segundo televisor Xiaomi del proyecto.

---

## 1. Especificaciones del Dispositivo

| Parámetro | Valor |
| :--- | :--- |
| **Modelo (`ro.product.model`)** | `MiTV-MSSP3` |
| **Codename (`ro.product.device`)** | `machuca` |
| **Plataforma / SoC (`ro.board.platform`)** | MediaTek / MStar `m7322` |
| **Sistema Operativo** | Android TV 9 (Pie · SDK 28) |
| **Resolución Física (`wm size`)** | `1920x1080` (`1080p` Full HD) |
| **Densidad de Pantalla (`wm density`)** | `320 dpi` (`xhdpi` · factor `2.0x`) |
| **Memoria RAM Total** | `1831 MB` (~2.0 GB RAM) |
| **Memoria RAM Libre tras Optimización** | `927 MB libres (51%)` *(frente a `83 MB` iniciales)* |
| **Dirección IP en Red Local** | `192.168.68.73:5555` *(anteriormente `192.168.68.57:5555`)* |
| **Carpeta de Copia de Seguridad** | [`backup/machuca_192.168.68.57/`](../../backup/machuca_192.168.68.57/) |

---

## 2. Aplicaciones Principales Instaladas

- **Streaming y Vídeo:** Netflix (`com.netflix.ninja`), Movistar Plus+ (`com.movistarplus.androidtv`), Max / HBO (`com.hbo_android_tv`), SkyShowtime (`com.skyshowtime.skyshowtime.google`), DAZN (`com.dazn`), RTVE Play (`com.rtve.androidtv`), Atresplayer (`com.antena3.atresplayer.tv`), Pluto TV (`tv.pluto.android`), YouTube (`com.google.android.youtube.tv`), SmartTube (`com.teamsmart.videomanager.tv`), Twitch (`tv.twitch.android.app`), Stremio (`com.stremio.one`), Plex (`com.plexapp.android`), VLC (`org.videolan.vlc`).
- **Música y Utilidades:** Spotify (`com.spotify.tv.android`), Send Files to TV (`com.yablio.sendfilestotv`), FX File Explorer (`nextapp.fx`).

---

## 3. Comandos de Despliegue y Restauración

```powershell
# Compilar e instalar la última versión en este televisor:
.\build-and-install.ps1 -TvIp "192.168.68.57:5555"

# Restaurar el estado de fábrica si se desea revertir:
.\restore.ps1 -TvIp "192.168.68.57:5555"
```
