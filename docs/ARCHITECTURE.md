# 🏗️ Arquitectura Técnica — Aura TV Home v2.8.0 & TV Aura (`com.gathin.tvhome` + `com.gathin.tvcompanion`)

Este documento detalla la arquitectura interna de **Aura TV Home v2.8.0** y la app companion **TV Aura**, combinando **Material Design 3**, **`CleanYourTV v3.5`**, la suite **`tvOS-Launcher`**, galería visual de 36 temas (`ThemeGallery.java`), actualizador OTA desde GitHub (`OtaUpdater.java`), auditoría real de privacidad (`TvPrivacyAudit.java`), **mDNS/NSD (`_tvaura._tcp.`)**, **Look Sheet remoto con Watchdog de 90s** y el panel web *"On-Air"* (`assets/companion.html`), optimizado para GPUs Mali en Xiaomi TV (`MiTV-MSSP2` 720p y `MiTV-MSSP3` 1080p).

---

## 1. Diagrama de Componentes (`v2.5.0`)

```mermaid
flowchart TD
    subgraph UI["Capa de Interfaz (Material Design 3 + Free My TV + CleanYourTV v3.5)"]
        MA["MainActivity.java\n• Cabecera + Clima + CPU/Temp + Mapeo D-Pad Proporcional\n• Cartelera Tendencias Apple TV+ (sin título duplicado)\n• Centro TV Interactivo (AdGuard 1-Clic, 5-Días, Quiet Guard)\n• Estante Dock + Overlay Filtro Nocturno + Quiet Guard Receiver"]
        STV["SmartTvFeatures.java\n• Recientes + Seguir Viendo + Solo Audio (Blackout)\n• Buscador Universal + QR Nativo + Botón Mi 1x/2x/3x\n• Perfiles + Estudio Estilo/Festivales + Inspector TV\n• Clima 5 Días + BT Batería/Quiet Guard + Aviso Sleep 60s"]
        AA["AppAdapter.java\n(Grid & Dock RecyclerView + Curva EASE_OUT_EMIL)"]
        DD["DockDecoration.java\n(Superficie Tonal M3 Surface Container)"]
        GV["GlassView.java\n(Anillo de Foco M3 · LAYER_TYPE_NONE RenderNode Mali)"]
        CA["ClockActivity.java + ClockScene.java + ScreensaverCanvasView.java\n(Galería 6 Salvapantallas: Reloj M3, Matrix, Synthwave, Koi, Noticias, Fotos)"]
        PCS["PhoneCompanionServer.java + PhoneMainActivity.java\n(Servidor HTTP :8765 + App Móvil Android + Web Controller)"]
    end

    subgraph Engine["Motores Material You, Clima, QR y CleanYourTV v3.5"]
        FMTV["FreeMyTvRepository.java\n• Clima 5 días y selector ciudad (Open-Meteo)\n• Top Cine España (iTunes ES) + Series (TVMaze)\n• Renderizador Doble Capa Apple TV+ (RGB_565)"]
        MTH["MaterialThemeHelper.java\n• 7 Paletas M3 + Caché de Fondo RGB_565\n• CPU % + Sensor Térmico °C + AdGuard DNS 1-Clic\n• Filtro Nocturno Ámbar + Audio BT + Scoreboard + RAM"]
        QR["io.nayuki.qrcodegen\n(QrCode / QrSegment / BitBuffer — QR ISO nativo sin deps)"]
        CFG["Config.java\n(Preferencias y Configuración XML completa v3.5)"]
    end

    MA --> STV
    MA --> AA
    MA --> DD
    MA --> GV
    MA --> CA
    MA --> PCS
    MA --> MTH
    MA --> FMTV
    STV --> QR
    STV --> MTH
    STV --> FMTV
    PCS --> STV
    PCS --> MTH
    AA --> CFG
```

---

## 2. Módulos Principales en `app/src/main/java/com/gathin/tvhome/` (`v2.5.0`)

| Archivo / Familia | Responsabilidad Principal |
| :--- | :--- |
| [`MainActivity.java`](../launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java) | Actividad principal (`HOME`). Gestiona la cabecera, Cartelera Apple TV+ con mapeo D-Pad proporcional (`2.1:1:1`) y memoria de columna, Centro TV interactivo, tinte Material You dinámico en pestañas, `Quiet Guard` Bluetooth receiver, aviso Sleep 60s y delegación multi-pulsación del botón Mi (`1x/2x/3x`). |
| [`SmartTvFeatures.java`](../launcher/app/src/main/java/com/gathin/tvhome/SmartTvFeatures.java) | Suite completa de funciones Smart TV: Recientes (`DPAD_UP` kill), Seguir Viendo, Pantalla Negra Solo Audio, Buscador Universal voz/catálogo, Modal QR nativo, Remapeador Botón Mi `1x/2x/3x`, Perfiles de usuario, Estudio Visual (Glass/Dock/Sky/Festivales), Inspector de Hardware/Códecs/Mando, Clima 5 días + ciudades, Audio BT + Quiet Guard, Reloj Mundial y Archivos/USB. |
| [`ScreensaverCanvasView.java`](../launcher/app/src/main/java/com/gathin/tvhome/ScreensaverCanvasView.java) & [`ClockActivity.java`](../launcher/app/src/main/java/com/gathin/tvhome/ClockActivity.java) | Galería de 6 salvapantallas a ~22 FPS optimizados para GPU Mali (Reloj M3, Lluvia Matrix, Synthwave 80s, Estanque de Peces Koi, Noticias RSS en español y Marco de Fotos Ken Burns) conmutables con `◀` / `▶` y compatibles con el filtro nocturno. |
| [`io.nayuki.qrcodegen`](../launcher/app/src/main/java/io/nayuki/qrcodegen/QrCode.java) | Motor puro Java de generación de códigos QR ISO/IEC 18004 sin dependencias externas para el emparejamiento móvil instantáneo. |
| [`FreeMyTvRepository.java`](../launcher/app/src/main/java/com/gathin/tvhome/FreeMyTvRepository.java) | Motor asíncrono sin claves API externas: clima en vivo con ciudad configurable (`Open-Meteo`), Top Películas España (`iTunes ES`), Series (`TVMaze`) y renderizador doble capa `RGB_565`. |
| [`MaterialThemeHelper.java`](../launcher/app/src/main/java/com/gathin/tvhome/MaterialThemeHelper.java) | Motor Material Design 3 con caché de bitmap `RGB_565`, lectura en vivo de **CPU % y temperatura °C**, conmutador **AdGuard DNS en 1 clic**, Filtro Nocturno Ámbar, Audio Bluetooth, Scoreboard y optimizador RAM. |
| [`GlassView.java`](../launcher/app/src/main/java/com/gathin/tvhome/GlassView.java) | Anillo de foco M3 (`glass`, `rim`, `halo`) con `LAYER_TYPE_NONE` (aceleración nativa por `RenderNode` sin realojos FBO en GPUs Mali). |
| [`OtaUpdater.java`](../launcher/app/src/main/java/com/gathin/tvhome/OtaUpdater.java) & [`UpdateFileProvider.java`](../launcher/app/src/main/java/com/gathin/tvhome/UpdateFileProvider.java) | Motor de auto-actualización OTA directo desde GitHub (`mirelli33/Aura-TV-Home`), descarga con progreso y proveedor `ContentProvider` mínimo de solo lectura para lanzar el instalador nativo de Android TV sin PC. |
| [`ThemeGallery.java`](../launcher/app/src/main/java/com/gathin/tvhome/ThemeGallery.java) | Galería Visual 10-Foot UI integrada en la TV con **36 temas** (7 Material You + 26 CleanYourTV + 3 Festivales) + Mis Fotos, vistas previas vectoriales 16:9 y descarga bajo demanda de fondos HD desde GitHub. |
| [`TvPrivacyAudit.java`](../launcher/app/src/main/java/com/gathin/tvhome/TvPrivacyAudit.java) | Auditoría real de paquetes vía `PackageManager` (detector post-OTA), test activo **`NetCheck`** con servidores de control + trackers reales TV y semáforo de seguridad **ADB (`:5555` / `ro.adb.secure`)**. |
| [`PhoneCompanionServer.java`](../launcher/app/src/main/java/com/gathin/tvhome/PhoneCompanionServer.java), [`companion.html`](../launcher/app/src/main/assets/companion.html) & [`PhoneMainActivity.java`](../launcher/phone/src/main/java/com/gathin/tvcompanion/PhoneMainActivity.java) | Servidor HTTP `:8765` + anuncio mDNS (`_tvaura._tcp.`) + API completa (`/api/status`, `/api/netcheck`, `/api/apps`, `/api/config`, `/api/confirm`, `/api/wallpaper`, `/api/backup`, `/api/restore`, `/api/diagnostics`) + PWA Web *On-Air* + app Android nativa **`TVAura-v2.6.0.apk`**. |

---

## 3. Optimizaciones de Rendimiento Gráfico y Memoria (60 FPS en 1.5 GB – 2 GB RAM)

1. **Pre-renderizado en `RGB_565` (Fondos y Tarjetas de Tendencias):**
   - Tanto el fondo de pantalla Material You (`MaterialThemeHelper.renderWallpaperBitmap`) como las 3 tarjetas de la cartelera (`FreeMyTvRepository.getCardBitmap`) se decodifican y componen directamente sobre un `Bitmap` opaco `RGB_565` (2 bytes/píxel en lugar de 4 bytes/píxel), reduciendo a la mitad el ancho de banda de memoria de la GPU Mali.
2. **Caché de Doble Nivel (RAM + Disco Interno):**
   - Las portadas descargadas se guardan en `getCacheDir()/fmtv_cards_v3/*.jpg` direccionadas por hash de contenido y los bitmaps escalados se mantienen en un `ConcurrentHashMap` en memoria.
   - Los datos meteorológicos de Adra y la cartelera se persisten en `SharedPreferences` (`fmtv_m3_cache`), de modo que al encender el televisor la interfaz se muestra en **0 ms** sin esperar a la red.
3. **Filtro Nocturno de Cero Coste GPU (`nightModeOverlay`):**
   - El modo nocturno cálido utiliza una única vista `View` no enfocable con color ARGB precalculado sin shaders ni `RenderEffect`, manteniendo **60 FPS constantes** incluso en el modelo `MiTV-MSSP2` (1.5 GB RAM).
