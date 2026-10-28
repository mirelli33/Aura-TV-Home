# 📺 Perfil Técnico — Xiaomi TV #1 (`MiTV-MSSP2` / `volver`)

Ficha técnica, configuración de hardware y optimizaciones aplicadas en el primer televisor Xiaomi del proyecto.

---

## 1. Especificaciones del Dispositivo

| Parámetro | Valor |
| :--- | :--- |
| **Modelo (`ro.product.model`)** | `MiTV-MSSP2` |
| **Codename (`ro.product.device`)** | `volver` |
| **Plataforma / SoC (`ro.board.platform`)** | MediaTek / MStar `m5621` (ARM Cortex-A7) |
| **Sistema Operativo** | Android TV 9 (Pie · SDK 28) |
| **Resolución Física (`wm size`)** | `1280x720` (`720p` HD) |
| **Densidad de Pantalla (`wm density`)** | `213 dpi` (`tvdpi` · factor `1.33125x`) |
| **Memoria RAM Total** | `1449 MB` (~1.5 GB RAM) |
| **Dirección IP en Red Local** | `192.168.68.65:5555` *(anteriormente `192.168.68.79` / `.75`)* |
| **Carpeta de Copia de Seguridad** | [`backup/`](../../backup/) |

---

## 2. Aplicaciones Principales Instaladas

- **Streaming y Vídeo:** Netflix (`com.netflix.ninja`), Movistar Plus+ (`com.movistarplus.androidtv`), SkyShowtime (`com.skyshowtime.skyshowtime.google`), DAZN (`com.dazn`), RTVE Play (`com.rtve.androidtv`), Pluto TV (`tv.pluto.android`), Mitele (`tv.accedo.mitele_xdk`), YouTube (`com.google.android.youtube.tv`), SmartTube (`org.smarttube.stable`), Twitch (`tv.twitch.android.app`), Stremio (`com.stremio.one`), Wiseplay (`com.wiseplay`), MX Player (`com.mxtech.videoplayer.ad`).
- **Televisión en Directo / TDT:** TDTChannels (`laquay.com.canalestdt`), Live TV (`com.mediatek.wwtv.tvcenter`).
- **Música y Utilidades:** Spotify (`com.spotify.tv.android`), Send Files to TV (`com.yablio.sendfilestotv`), File Commander (`com.mobisystems.fileman`).

---

## 3. Comandos de Despliegue y Restauración

```powershell
# Compilar e instalar la última versión en este televisor:
.\build-and-install.ps1 -TvIp "192.168.68.79:5555"

# Restaurar el estado de fábrica si se desea revertir:
.\restore.ps1 -TvIp "192.168.68.79:5555"
```
