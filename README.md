# 📺 Aura TV Home `v3.1.4` + 📱 TV Aura Companion

[![CI & Release APK](https://github.com/mirelli33/Aura-TV-Home/actions/workflows/ci.yml/badge.svg)](https://github.com/mirelli33/Aura-TV-Home/actions/workflows/ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/mirelli33/Aura-TV-Home?label=Release&color=00E5FF)](https://github.com/mirelli33/Aura-TV-Home/releases/latest)
[![Android TV](https://img.shields.io/badge/Android%20TV%20%2F%20Google%20TV-8.0%2B%20(API%2026--34)-3DDC84?logo=android)](https://github.com/mirelli33/Aura-TV-Home)
[![APK Size](https://img.shields.io/badge/APK%20Size-%3C%208%20MB%20(Java%2017%20%2B%20R8)-7C4DFF)](launcher/app/build.gradle)
[![Unit Tests](https://img.shields.io/badge/JUnit%20Suites-53%20Passing-success)](launcher/app/src/test)

**Aura TV Home** es un launcher ultraligero, fluido y **100 % libre de publicidad** para **Android TV y Google TV** (optimizado para GPUs ARM Mali y televisores de `1 GB – 2 GB` de RAM), acompañado por **TV Aura**, su aplicación nativa Android y panel web PWA local (*"On-Air"* en `:8765`).

Fusiona el núcleo en Java puro de **`CleanYourTV v3.5`** (**85+ clases Java 17**, sin Kotlin stdlib ni Jetpack Compose, **36 add-ons modulares**) con **Material Design 3 (Material You)**, **4 Diseños Multi-Layout seleccionables** (*Cinema Hero, Carousel, Bento Grid y Zen Bauhaus*), **Carpetas Inteligentes de Apps**, **Control Parental `Aura Lock` (PIN SHA-256 + `Screen Time`)**, **37 Temas HD Offline con motor Crossfade**, **Sideloader remoto de APKs en streaming**, **Asistente Visual de Debloat Multi-Marca**, **6 Salvapantallas a 22 FPS** y **Actualizador OTA directo desde GitHub sin PC**.

---

## 🖼️ Vista Previa en Pantalla Real

| Pantalla de Inicio (`Cinema Hero` · Cartelera + Clima + Dock M3) | Centro de Control, Privacidad y Debloat (`Aura Control Hub`) |
| :---: | :---: |
| ![Pantalla de Inicio](backup/screen_v2_fmtv_home.png) | ![Centro de Control](backup/screen_v2_fmtv_drawer.png) |

---

## ✨ Pilares Principales de `Aura TV Home v3.1.4`

| Pilar | Qué incluye de serie |
| :--- | :--- |
| 📐 **4 Diseños Multi-Layout + Carpetas** | Alterna al instante entre **`🎬 Cinema Hero`** (Apple TV+ doble capa), **`🎠 Carousel Showcase`** (fila única + foco gigante), **`🍱 Modular Bento Grid`** (4 bloques interactivos: Clima, Audio, Tiempo y Sistema) y **`🏛️ Zen Bauhaus`** (arquitectónico minimalista con `0` peticiones de cartelera), más **barra de Carpetas de Apps** con auto-agrupación inteligente (*Streaming · TDT · Juegos · Utilidades*). |
| 🔒 **Aura Lock (PIN) & `Screen Time`** | Bloqueo de apps, Ajustes y Sideloader con **PIN de 4–6 dígitos (SHA-256 + salt)** operable con D-Pad o teclado numérico del mando, interceptación en segundo plano vía `AccessibilityService` y panel local de **Tiempo de Pantalla diario** con límites parentales sin telemetría externa. |
| 📱 **TV Aura Segura + Sideloader APK** | Descubrimiento **mDNS (`_tvaura._tcp.`)**, **Token QR activo por defecto**, **emparejamiento en 1 clic en la pantalla del TV (`/api/pair`)**, blindaje CORS anti-CSRF, **envío e instalación remota de archivos `.apk` en streaming (`<= 80 MB`)**, Look Sheet con **Watchdog de 90 s** y Backup/Restore JSON. |
| 🧹 **Debloat Multi-Marca & Soporte USB** | Catálogo visual seguro (`pm disable-user`, jamás `uninstall`) con detección automática de marca (**Xiaomi, Google TV/Chromecast, TCL, Sony BRAVIA, Philips, Hisense**) y puntos de restauración JSON, detección instantánea de **apps al conectar unidades USB** y asistente de rol *Home* predeterminado con protección para perfiles secundarios de Google TV. |
| 🎨 **37 Temas HD Offline + Audio Bars** | **26 fondos HD optimizados offline** en el APK (incl. **Marc Márquez #93 · MotoGP**), **8 paletas Material You**, **3 festivales animados**, crossfade `CENTER_CROP` de **350 ms**, píldora **`🎵 Now Playing`** y **barras ecualizadoras reactivas a 22 FPS** (*zero-alloc*). |
| 🛡️ **Privacidad `NetCheck` & OTA Público/Privado** | **AdGuard DNS en 1 clic** (rollback seguro a `opportunistic`), test activo **`NetCheck`** contra servidores ACR/telemetría, **Semáforo ADB `:5555`**, **6 Salvapantallas a 22 FPS**, salud nocturna (*Solo Audio Blackout*, *Filtro Ámbar*, *Quiet Guard BT*) y **OTA autónomo desde GitHub Releases (compatible con repositorios públicos y privados mediante Fine-Grained Read-Only PAT)**. |

---

## 🆕 Novedades de las Versiones `v2.9.0` → `v3.1.4`

- **🛠️ `v3.1.4` — Corrección Crítica de Inflado XML + Reglas R8 (`AudioVisualizerView` / `BauhausShapesView`):**
  - Añadidos constructores estándar `(Context, AttributeSet)` y regla explícita `-keep public class * extends android.view.View` en `proguard-rules.pro`, verificado en hardware real (`MiTV-MSSP2`, 0 crashes en `logcat`, servidor `:8765` activo).
- **🔑 `v3.1.2` & `v3.1.1` — Soporte OTA Directo para Repositorios Privados de GitHub y Firma Compatible `v2.x`:**
  - [`OtaUpdater.java`](launcher/app/src/main/java/com/gathin/tvhome/OtaUpdater.java) soporta **Fine-Grained Personal Access Tokens de solo lectura (`Contents: Read-only`)**, descargando assets binarios privados (`Accept: application/octet-stream`) con control manual de redirecciones hacia `objects.githubusercontent.com`, configuración remota desde **TV Aura** (`:8765`) y continuidad de certificado SHA-256 con instalaciones `v2.x` para actualización en caliente sin desinstalar.
- **🚀 `v3.1.0` — Motor Multi-Layout (4 Diseños), Carpetas de Apps, *Now Playing* 22 FPS y Debloat Studio Multi-Marca:**
  - Nuevos motores [`AuraLayoutEngine.java`](launcher/app/src/main/java/com/gathin/tvhome/AuraLayoutEngine.java), [`AuraFoldersManager.java`](launcher/app/src/main/java/com/gathin/tvhome/AuraFoldersManager.java), [`NowPlayingMonitor.java`](launcher/app/src/main/java/com/gathin/tvhome/NowPlayingMonitor.java) y [`MultiBrandDebloater.java`](launcher/app/src/main/java/com/gathin/tvhome/MultiBrandDebloater.java) sincronizados con **TV Aura** y el panel web `:8765`.
- **🛡️ `v3.0.0` — `Aura Lock` (PIN + `Screen Time`), Seguridad `:8765` por Defecto, Sideloader APK y Soporte USB:**
  - Control parental local en [`AuraLockManager.java`](launcher/app/src/main/java/com/gathin/tvhome/AuraLockManager.java), emparejamiento en pantalla `/api/pair` + filtro CORS LAN, subida streaming `/api/install-apk` y [`FirmwareHandoverHelper.java`](launcher/app/src/main/java/com/gathin/tvhome/FirmwareHandoverHelper.java) para pendrives USB y *Home Chooser*.
- **🎨 `v2.9.0` / `v2.9.1` — 37 Temas HD Offline Optimizados (`-1.5 MB`), Tema *Marc Márquez #93*, Crossfade y Firma OTA Unificada:**
  - Empaquetado offline instantáneo, transición de 350 ms, sanitización completa de scripts (`devices.local.json`) y firma `release` determinista entre compilaciones locales y GitHub Actions.

---

## ⚡ Instalación Rápida

### Opción A — Instalación Directa desde GitHub Releases (Sin Compilar)
1. Descarga **`AuraTVHome-release.apk`** (televisor) y **`TVAura-release.apk`** (móvil Android) desde [**Releases**](https://github.com/mirelli33/Aura-TV-Home/releases/latest).
2. Instala `AuraTVHome-release.apk` en tu Android TV / Google TV y selecciónalo como **Aplicación de Inicio (Siempre)**.
3. Abre **Centro TV → `📲 QR Móvil`** para enlazar **TV Aura** o cualquier navegador (`http://<IP_TV>:8765`), y usa **`🔄 Actualizar TV`** para futuras actualizaciones OTA sin ordenador.

### Opción B — Compilación y Despliegue Automático en Red Local (JDK 17 + Android SDK 34)

```powershell
# Windows (PowerShell): descubre automáticamente televisores en tu LAN o usa devices.local.json
.\build-and-install.ps1
.\build-and-install.ps1 -TvIp "192.168.1.100:5555"
```

```bash
# Linux / macOS (Bash)
TV_HOST=192.168.1.100 ./launcher/build-and-install.sh
```

> *Tip de privacidad para desarrolladores:* Copia [`devices.example.json`](devices.example.json) como `devices.local.json` (ignorado por Git) si quieres guardar las MACs o IPs fijas de tus televisores personales.

---

## 📺 Compatibilidad y Hardware Validado

Compatible con cualquier televisor, proyector o TV Box con **Android TV / Google TV 8.0+ (`API 26–34`)**. Validado intensivamente en hardware real de gama de entrada con GPU ARM Mali:

| Dispositivo | Codename / SoC | Resolución / RAM | Guía Técnica |
| :--- | :--- | :--- | :--- |
| **Xiaomi Mi TV P1 / 4A 32"** (`MiTV-MSSP2`) | `volver` · MediaTek `m5621` (Mali) | `1280×720` (`720p`) · 1.5 GB RAM | [`docs/devices/xiaomi-mitv-mssp2-volver.md`](docs/devices/xiaomi-mitv-mssp2-volver.md) |
| **Xiaomi Mi TV 4S / P1 FHD** (`MiTV-MSSP3`) | `machuca` · MediaTek `m7322` (Mali) | `1920×1080` (`1080p`) · 2.0 GB RAM | [`docs/devices/xiaomi-mitv-mssp3-machuca.md`](docs/devices/xiaomi-mitv-mssp3-machuca.md) |
| **TCL, Sony BRAVIA, Philips, Hisense, Chromecast…** | Multi-SoC (Amlogic / MediaTek / Realtek) | `720p` / `1080p` / `4K` | [`examples/`](examples/) · [`docs/devices/`](docs/devices/) |

---

## 📖 Documentación del Proyecto

- 🌐 [**Showcase Web Interactivo (*On-Air* Before/After)**](docs/index.html)
- 🔬 [**Comparativa Técnica con `CleanMyTV` y Hoja de Ruta (`v3.1.0`)**](docs/COMPARISON_AND_ROADMAP.md)
- 🏗️ [**Arquitectura Técnica (`v3.1.0`) — Multi-Layout, Seguridad `:8765`, Mali GPU y OTA**](docs/ARCHITECTURE.md)
- 🎮 [**Manual de Usuario y Controles del Mando a Distancia**](docs/USER_GUIDE.md)
- 🛡️ [**Guía de Optimización, Privacidad, `NetCheck` y AdGuard DNS**](docs/TV_OPTIMIZATION_GUIDE.md)
- 🎨 [**Catálogo de Temas Visuales**](themes/README.md) · 🧩 [**Catálogo de 36 Add-ons Modulares**](addons/README.md)
- 📋 [**Historial de Versiones (`CHANGELOG.md` — `v1.0.0` a `v3.1.4`)**](CHANGELOG.md)
- 🤝 [**Guía de Contribución (`CONTRIBUTING.md`)**](CONTRIBUTING.md) · 🔒 [**Política de Seguridad (`SECURITY.md`)**](SECURITY.md)
- 🤖 [**Resumen Estructurado para Asistentes IA (`llms.txt`)**](llms.txt)
