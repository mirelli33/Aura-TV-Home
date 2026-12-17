# 🔬 Comparativa Técnica con `CleanMyTV` y Hoja de Ruta Ejecutada (`v3.1.0`)

Este documento analiza la relación arquitectónica y funcional entre **[`mirelli33/Aura-TV-Home`](https://github.com/mirelli33/Aura-TV-Home)** y **[`wingedpanther/cleanmytv`](https://github.com/wingedpanther/cleanmytv)**, detallando cómo **Aura TV Home `v3.1.0`** incorpora lo mejor de ambos enfoques sin renunciar a su filosofía **100 % autónoma desde el televisor y el móvil (cero PC diario)** y su presupuesto ultraligero (`< 8 MB` en Java 17 puro).

---

## 1. Arquitectura Comparada

```mermaid
flowchart LR
    subgraph CMTV["💻 CleanMyTV (wingedpanther)"]
        E["App Escritorio\n(Electron + React 19)"] -->|"ADB Wi-Fi\n548 modelos"| D["Debloater PC\n+ Restore Points"]
        E -->|"Instala home.apk"| H1["CleanMyTV Home\n• Multi-Layout + Carpetas\n• App Lock PIN + Screen Time\n• Visualizador de Audio"]
    end

    subgraph AURA["📺📱 Aura TV Home v3.1.0 (mirelli33)"]
        TV["Aura TV Home v3.1.0\n• 4 Layouts (Hero, Carousel, Bento, Bauhaus)\n• Carpetas Inteligentes + USB Auto-Detect\n• Aura Lock (PIN SHA-256) + Screen Time\n• 37 Temas HD Offline + Audio Bars 22fps\n• Debloat Studio Multi-Marca + NetCheck\n• OTA GitHub directo en TV"] <-->|"HTTP :8765 + mDNS\nToken QR por defecto\n+ Pairing en TV"| MOB["TV Aura (App Android)\n+ Web PWA 'On-Air'\n• Mando D-Pad + Trackpad\n• Sideloader APK Streaming\n• Look Sheet 90s Watchdog\n• Backup/Restore JSON"]
    end
```

---

## 2. Matriz Comparativa (`Aura TV Home v3.1.0` vs `CleanMyTV v0.15.3`)

| Capacidad | `Aura TV Home v3.1.0` | `CleanMyTV v0.15.3` | Estado en `Aura v3.1.0` |
| :--- | :--- | :--- | :---: |
| **Gestión sin Ordenador** | App nativa Android **TV Aura** + PWA `:8765` con mDNS y QR + **OTA directo desde GitHub**. | Requiere app de escritorio Electron (Win/Mac/Linux) para setup y gestión remota. | ✅ Ventaja nativa Aura |
| **Diseños de Inicio (*Layouts*)** | **4 Layouts:** *Cinema Hero (Apple TV+)*, *Carousel Showcase*, *Modular Bento Grid* y *Zen Bauhaus*. | **9 Layouts:** *Shelf, Carousel, Fan, Grid 12×6, Glass, Bauhaus, Split, Rail, Teletext*. | ✅ Implementado (`AuraLayoutEngine`) |
| **Carpetas y Categorías** | **Barra de Carpetas** sobre el estante + auto-clasificador inteligente en 1 clic y API `/api/folders`. | Carpetas y filas con nombre propio editables con `@dnd-kit`. | ✅ Implementado (`AuraFoldersManager`) |
| **Bloqueo PIN y Control Parental** | **`Aura Lock` (PIN 4–6 dígitos SHA-256 + salt)** + bloqueo en segundo plano (`HomeKeyService`) + **`Screen Time` diario**. | App Lock con PIN local + límites diarios de Screen Time vía Accesibilidad. | ✅ Implementado (`AuraLockManager`) |
| **Sideloading Remoto de APKs** | **Subida en streaming (`<= 80 MB`, cero heap RAM)** desde móvil o navegador web (`POST /api/install-apk`). | Sideloading por ADB Wi-Fi desde la app de escritorio. | ✅ Implementado (`UpdateFileProvider`) |
| **Debloat Multi-Marca Seguro** | **Debloat Studio** en TV y móvil (Xiaomi, Google TV, TCL, Sony, Philips, Hisense) con snapshot JSON y `pm disable-user`. | 548 perfiles de TV en asistente gráfico de escritorio con puntos de restauración. | ✅ Implementado (`MultiBrandDebloater`) |
| **Audio Reactivo y *Now Playing*** | Píldora **`🎵 Now Playing`** (`MediaSession`) + **barras ecualizadoras a 22 FPS** (*zero-alloc*) + **Modo Solo Audio (*Blackout*)**. | Barras reactivas al audio con `RECORD_AUDIO` + tarjeta *Now Playing*. | ✅ Implementado (`NowPlayingMonitor`) |
| **Temas, Clima y Salvapantallas** | **37 Temas HD Offline**, crossfade 350 ms, **Clima 5 días**, **6 Salvapantallas 22 FPS**, Filtro Ámbar y *Quiet Guard BT*. | Temas comunitarios (*Glass, Aurora, Blocky*), clima básico y pase de fotos. | ✅ Ventaja nativa Aura |
| **USB y Salvaguardas Firmware** | Detección instantánea de **apps en USB**, guía *Home Chooser*, protección Skyworth/Coocaa y fallback nativo de reposo. | Detección USB al montar, retención de launcher Google TV en perfiles secundarios y fallback sleep. | ✅ Implementado (`FirmwareHandoverHelper`) |

---

## 3. Fases Completadas en el Repositorio (`v2.9.1` → `v3.1.0`)

1. **Fase 1 (`v2.9.1` — Saneamiento, Firma OTA y Optimización HD):**
   - Eliminadas direcciones MAC e IPs privadas de scripts y app móvil, añadiendo soporte opcional para `devices.local.json` (ignorado por Git) con plantilla [`devices.example.json`](../devices.example.json).
   - Configurada firma `release` determinista en [`launcher/app/build.gradle`](../launcher/app/build.gradle), [`launcher/phone/build.gradle`](../launcher/phone/build.gradle) y [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) (compatible con `AURA_KEYSTORE_BASE64` en GitHub Secrets y keystore compartido de respaldo para evitar `INSTALL_FAILED_UPDATE_INCOMPATIBLE`).
   - Re-codificados los fondos HD offline ahorrando **> 1.5 MB** y habilitada resolución automática `.webp` / `.jpg` / `.png` en `ThemeGallery`.
2. **Fase 2 (`v3.0.0` — Seguridad `:8765`, Sideloader APK, USB y `Aura Lock`):**
   - `X-Aura-Token` activado **por defecto** en todos los endpoints mutables, diálogo de emparejamiento en pantalla (`POST /api/pair`) y política CORS restringida a red local privada RFC-1918.
   - Sideloader APK en streaming sin consumo de heap (`POST /api/install-apk`) con verificación de cabecera mágica ZIP/APK (`PK\x03\x04`).
   - `AuraLockManager` con PIN SHA-256 + salt, teclado D-Pad 10-foot y panel local `Screen Time`.
3. **Fase 3 (`v3.1.0` — Multi-Layout, Carpetas, *Now Playing* y Debloat Multi-Marca):**
   - 4 diseños estructurales en `AuraLayoutEngine`, carpetas dinámicas en `AuraFoldersManager`, visualizador de audio de 5 barras a 22 FPS en `NowPlayingMonitor` y asistente `MultiBrandDebloater`.
