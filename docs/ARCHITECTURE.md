# 🏗️ Arquitectura Técnica — Aura TV Home `v3.1.0` & TV Aura

Este documento detalla la arquitectura interna de **Aura TV Home `v3.1.0`** (`com.gathin.tvhome`) y su aplicación móvil **TV Aura** (`com.gathin.tvcompanion`), construidos en **Java 17 puro** (sin Kotlin runtime ni Jetpack Compose) para mantener un APK inferior a **8 MB**, arranque en frío instantáneo y **60 FPS constantes en navegación D-Pad** sobre televisores con `1 GB – 2 GB` de RAM y GPUs **ARM Mali**.

---

## 1. Diagrama de Subsistemas (`v3.1.0`)

```mermaid
flowchart TD
    subgraph TV["📺 Aura TV Home v3.1.0 (com.gathin.tvhome)"]
        MA["MainActivity.java\n• Ciclo HOME + Crossfade Fondo 350ms\n• Botón Mi 1x/2x/3x + Quiet Guard BT\n• Receptor dinámico USB externo"]
        LAY["AuraLayoutEngine.java + AuraFoldersManager.java\n• 4 Layouts: Cinema Hero, Carousel, Bento Grid, Zen Bauhaus\n• Barra de Carpetas + Auto-Agrupación Inteligente"]
        TG["ThemeGallery.java + MaterialThemeHelper.java\n• 37 Temas (26 Fondos HD Offline .webp/.jpg/.png)\n• 8 Paletas Material You (incl. PRESET_RACING #93)"]
        LOCK["AuraLockManager.java + HomeKeyService.java\n• PIN 4-6 dígitos (SHA-256 + Salt + Constant-Time)\n• Bloqueo en 1er/2º plano + Screen Time Parental"]
        NP["NowPlayingMonitor.java\n• MediaSession + AudioManager\n• AudioVisualizerView 5 barras @ 22 FPS Zero-Alloc"]
        PA["TvPrivacyAudit.java + MultiBrandDebloater.java\n• Auditoría PackageManager + NetCheck DNS\n• Perfiles Xiaomi/GoogleTV/TCL/Sony/Philips + Snapshot JSON"]
        OTA["OtaUpdater.java + UpdateFileProvider.java + FirmwareHandoverHelper.java\n• OTA GitHub Releases + Sideloader APK Streaming (80 MB)\n• Guía Home Chooser + Fallback nativo Sleep"]
        SS["ClockActivity + ScreensaverCanvasView\n• 6 Salvapantallas @ ~22 FPS Zero-Alloc"]
        PCS["PhoneCompanionServer.java (:8765)\n• mDNS (_tvaura._tcp.) + CORS RFC-1918\n• X-Aura-Token por defecto + Pairing en TV (/api/pair)\n• Look Sheet Watchdog 90s + PWA (companion.html)"]
    end

    subgraph Clients["📱 Clientes Locales LAN"]
        APP["TV Aura Android App\n(PhoneMainActivity.java)\n• mDNS + Emparejamiento 1-Toque\n• D-Pad + Trackpad + Sideload APK"]
        WEB["Panel Web PWA 'On-Air' (:8765)\n• Layouts, Carpetas, Temas y Debloat\n• Backup/Restore JSON + NetCheck"]
    end

    MA --> LAY
    MA --> TG
    MA --> LOCK
    MA --> NP
    MA --> PA
    MA --> OTA
    MA --> SS
    MA --> PCS
    PCS <-->|"HTTP REST + Streaming\nLAN Privada :8765"| APP
    PCS <-->|"HTML5 Zero-Deps\nLAN Privada :8765"| WEB
```

---

## 2. Módulos Clave del Launcher (`launcher/app/src/main/java/com/gathin/tvhome/`)

| Módulo | Responsabilidad Técnica |
| :--- | :--- |
| [`AuraLayoutEngine.java`](../launcher/app/src/main/java/com/gathin/tvhome/AuraLayoutEngine.java) | Motor estructural de **4 diseños** (*Cinema Hero*, *Carousel Showcase*, *Modular Bento Grid* y *Zen Bauhaus*). Desactiva automáticamente la descarga de pósters en los modos minimalistas para ahorrar RAM y ancho de banda. |
| [`AuraFoldersManager.java`](../launcher/app/src/main/java/com/gathin/tvhome/AuraFoldersManager.java) | Serializador JSON puro JVM, clasificador inteligente por paquete y barra horizontal 10-foot de carpetas sobre el `RecyclerView`. |
| [`AuraLockManager.java`](../launcher/app/src/main/java/com/gathin/tvhome/AuraLockManager.java) | Criptografía local SHA-256 con salt aleatorio de 96 bits y comparación en tiempo constante, teclado numérico D-Pad en pantalla, ventana temporal de sesión y cálculo diario de `Screen Time` vía `UsageStatsManager`. |
| [`NowPlayingMonitor.java`](../launcher/app/src/main/java/com/gathin/tvhome/NowPlayingMonitor.java) | Detección de sesión activa (`MediaSessionManager` / `AudioManager`) y vista `AudioVisualizerView` de 5 barras a ~22 FPS (`45 ms`) sin asignaciones por frame (`0 %` CPU en silencio). |
| [`MultiBrandDebloater.java`](../launcher/app/src/main/java/com/gathin/tvhome/MultiBrandDebloater.java) | Base de datos multi-marca de bloatware con notas de seguridad, creador de puntos de restauración JSON y generador estricto de comandos reversibles `pm disable-user --user 0`. |
| [`FirmwareHandoverHelper.java`](../launcher/app/src/main/java/com/gathin/tvhome/FirmwareHandoverHelper.java) | Receptor `ACTION_EXTERNAL_APPLICATIONS_AVAILABLE` para memorias USB, detector de retención de launcher Google TV en Skyworth/Coocaa y fallback escalonado de salvapantallas/sleep. |
| [`ThemeGallery.java`](../launcher/app/src/main/java/com/gathin/tvhome/ThemeGallery.java) & [`MaterialThemeHelper.java`](../launcher/app/src/main/java/com/gathin/tvhome/MaterialThemeHelper.java) | Catálogo de **37 temas** (26 fondos HD empaquetados offline `.webp`/`.jpg`/`.png` con `LruCache` y crossfade `CENTER_CROP` de 350 ms), 8 paletas Material You, sensor térmico/CPU y AdGuard DNS. |
| [`PhoneCompanionServer.java`](../launcher/app/src/main/java/com/gathin/tvhome/PhoneCompanionServer.java) | Servidor HTTP `:8765` con anuncio mDNS `_tvaura._tcp.`, seguridad `X-Aura-Token` activa por defecto, aprobación de emparejamiento en TV (`/api/pair`), filtro CORS LAN y subida de APKs en streaming. |
| [`OtaUpdater.java`](../launcher/app/src/main/java/com/gathin/tvhome/OtaUpdater.java) & [`UpdateFileProvider.java`](../launcher/app/src/main/java/com/gathin/tvhome/UpdateFileProvider.java) | Actualizador OTA contra GitHub Releases y `ContentProvider` de solo lectura restringido estrictamente a `AuraTVHome-update.apk` y `AuraTV-sideload.apk` con validación de firma mágica ZIP (`PK\x03\x04`). |

---

## 3. Especificación de la API Local `:8765` (`TV Aura Protocol v3.1`)

| Ruta | Método | Auth Token | Descripción |
| :--- | :---: | :---: | :--- |
| `/api/pair` | `POST` | Público *(Aprueba en TV)* | Muestra un diálogo interactivo en el televisor (`28 s` timeout) y devuelve el `X-Aura-Token` si el usuario pulsa *Permitir* con el mando. |
| `/api/status` | `GET` | Lectura LAN | Telemetría RAM/CPU/°C, clima, tema, layout activo, *Now Playing*, carpetas, `Screen Time`, auditoría de paquetes y semáforo ADB. |
| `/api/action` | `POST` | **Requerido** | Comandos D-Pad, volumen, abrir app (respeta `Aura Lock`), cambiar layout (`set_layout`), temas, dimmer, botón Mi y diálogos TV. |
| `/api/install-apk` | `POST` | **Requerido** | Recibe un `.apk` (`4 KB – 80 MB`) por streaming en bloques de `8 KB` (cero impacto en heap), verifica cabecera `PK\x03\x04` y abre `PackageInstaller`. |
| `/api/layouts` | `GET` | Lectura LAN | Lista los 4 layouts disponibles y cuál está activo. |
| `/api/folders` | `GET`/`POST` | **POST Requerido** | Lee carpetas o ejecuta operaciones `auto`, `create`, `toggle`, `delete`, `clear`. |
| `/api/applock` | `GET` | Lectura LAN | Estado del PIN, límite diario y desglose de minutos de uso por aplicación hoy. |
| `/api/debloat` | `GET`/`POST` | **POST Requerido** | Informe multi-marca en vivo, creación de punto de restauración JSON (`snapshot`) y conmutación segura de paquetes. |
| `/api/config` & `/api/confirm` | `POST` | **Requerido** | Aplica cambios del *Look Sheet* con reversión automática a los **90 segundos** si no se confirma. |
| `/api/wallpaper` | `POST` | **Requerido** | Subida directa de fondo personalizado (`<= 4 MB`). |
| `/api/netcheck` | `GET` | Lectura LAN | Sonda DNS activa contra dominios testigo y servidores reales de ACR/telemetría. |
| `/api/backup` & `/api/restore` | `GET`/`POST` | **POST Requerido** | Exportación e importación JSON completa (`tvaura-backup-v2`). |
| `/api/diagnostics` | `GET` | Lectura LAN | Diagnóstico técnico sanitizado (sin IPs, MACs ni tokens). |

---

## 4. Presupuesto de Rendimiento (Mali GPU & CI Gate)

- **Tamaño del APK TV:** Verificado automáticamente en `.github/workflows/ci.yml` para mantenerse siempre **`< 8 MB`** (actualmente ~3.4 MB con los 26 fondos HD offline incluidos).
- **Renderizado Zero-Alloc a 22 FPS:** Tanto `ScreensaverCanvasView` (6 salvapantallas) como `NowPlayingMonitor.AudioVisualizerView` preasignan estructuras geométricas y limitan su cadencia a `45 ms` (~22 FPS), evitando pausas de GC y sobrecalentamiento del SoC.
- **Firma Consistente para OTA:** `signingConfigs.release` soporta secretos de producción en CI (`AURA_KEYSTORE_BASE64`) con respaldo determinista al keystore del proyecto para garantizar actualizaciones OTA limpias.
