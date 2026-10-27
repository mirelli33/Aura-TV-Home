# 📺 Gathin TV Home v2.1 — Material Design 3 + Free My TV Edition (Xiaomi TV Dual-Model)

Un launcher minimalista, ultrarrápido y 100% libre de publicidad que fusiona la estética y funciones de **`free-my-tv`** con el lenguaje visual **Material Design 3 (Material You)**, diseñado y adaptado automáticamente para distintos modelos de televisores **Android TV / Xiaomi TV (`MiTV-MSSP2` / `volver` 720p y `MiTV-MSSP3` / `machuca` 1080p)**.

Sustituye por completo el launcher pesado de fábrica y PatchWall, eliminando el lag, liberando cientos de MB de memoria RAM, añadiendo **Cartelera de Tendencias en directo (con detección inteligente de apps por televisor)**, **Clima y Ciclo Solar en tiempo real (Adra, Almería)** y herramientas avanzadas de optimización directamente desde el mando a distancia.

---

## 🖼️ Vista Previa en Televisores Xiaomi

### Versión 2.x (`Free My TV` + `Material Design 3`)
| Pantalla de Inicio v2.x (Cartelera + Clima Adra + Dock M3) | Centro de Control y Clima (`Free My TV Hub`) |
| :---: | :---: |
| ![Pantalla de Inicio v2.x](backup/screen_v2_fmtv_home.png) | ![Centro de Control y Clima v2.x](backup/screen_v2_fmtv_drawer.png) |

### Versión 1.0 (`v1.0.0` — Material Design 3 Clásico)
| Pantalla de Inicio Material Design 3 (`v1.0.0`) | Menú Contextual M3 (Manteniendo pulsado `OK`) |
| :---: | :---: |
| ![Pantalla de Inicio M3](backup/screen_m3_home.png) | ![Menú Contextual M3](backup/screen_m3_menu.png) |

---

## ✨ Características y Mejoras de la Versión 2.1 (`Free My TV` + `Material Design 3`)

### 1. 🎬 Cartelera de Tendencias Inteligente (4 Pestañas: `Explorar` · `Películas` · `Series` · `En directo`)
- **Adaptación Automática según el Modelo de TV:** El motor [`FreeMyTvRepository`](launcher/app/src/main/java/com/gathin/tvhome/FreeMyTvRepository.java) detecta dinámicamente qué plataformas están instaladas en cada televisor concreto (**Movistar Plus+, Max, Netflix, SkyShowtime, DAZN, RTVE Play, TDTChannels, Pluto TV, Stremio, Atresplayer**) y adapta tanto las insignias (`● MOVISTAR PLUS+`, `● SKYSHOWTIME`, `● TDTCHANNELS`, etc.) como la apertura directa al pulsar `OK`.
- **Nueva Pestaña `En directo`:** Tarjetas dedicadas para **Deportes en directo (LALIGA / Champions / F1)**, **Emisión en directo RTVE Play** y **Canales TDT en abierto (`TDTChannels` / `Pluto TV` / `Atresplayer`)**.
- **Modo Clásico Conmutable:** Puedes mostrar u ocultar la cartelera con un clic desde el menú manteniendo pulsado `OK`.

### 2. 🌤️ Clima en Tiempo Real y Ciclo Solar para Adra, Almería (`Open-Meteo`)
- **Píldora Meteorológica en Vivo (`☁️ Adra 21°C · Centro TV`):** Muestra la temperatura y el icono meteorológico actual de **Adra, Almería (`36.7496, -3.0206`)** directamente en el botón de acceso al Centro de Control, además del resumen completo en la cabecera superior.
- **Tema Automático de Ciclo Solar (`preset:solar`):** El fondo Material You cambia automáticamente según la hora real de amanecer y atardecer en Adra.

### 3. 🎛️ Centro de Control y Clima (`dialog_fmtv_drawer.xml`)
- **Reloj en palabras en español** (*"Las diez menos cuarto de la noche"*) al estilo `free-my-tv`.
- **Tarjeta Meteorológica Detallada (Adra, Almería):** Temperatura actual, máxima/mínima, amanecer/atardecer y previsión de las próximas 6 horas.
- **Diagnóstico Xiaomi TV en Vivo:** Memoria RAM libre (`MB` y `%`), almacenamiento disponible, verificación del escudo **AdGuard DNS** y modelo del televisor (`MiTV-MSSP2` / `MiTV-MSSP3`).
- **Accesos Directos Rápidos:** Botones para **🚀 Liberar RAM**, **📺 Entradas HDMI** y **📦 Todas las apps**.

### 4. 🌙 Salvapantallas Ambiental Mejorado (`ClockDream` v2.1)
- Además de la hora digital en píldora tonal M3 y la fecha, el salvapantallas ahora muestra el **reloj hablado en español** y el **clima actual + amanecer/atardecer en Adra**, desplazándose cada minuto para proteger el panel.

---

## 📺 Televisores Xiaomi Configurados y Soportados

| Televisor | Modelo / Codename / SoC | Resolución / RAM | Dirección IP en Red | Copia de Seguridad Inicial |
| :--- | :--- | :--- | :--- | :--- |
| **Xiaomi TV #1** | `MiTV-MSSP2` (`volver` · `m5621`) | 1280×720 (`720p`) · 1.5 GB RAM | `192.168.68.79:5555` *(antes `.75`)* | `backup/` |
| **Xiaomi TV #2** | `MiTV-MSSP3` (`machuca` · `m7322`) | 1920×1080 (`1080p`) · 2.0 GB RAM | `192.168.68.57:5555` | `backup/machuca_192.168.68.57/` |

---

## 🚀 Instalación y Actualización Automática (`build-and-install.ps1`)

El script `build-and-install.ps1` detecta automáticamente qué televisores Xiaomi están encendidos en la red local (o permite indicar una IP concreta):

```powershell
# Detectar y actualizar automáticamente todos los televisores Xiaomi encendidos:
.\build-and-install.ps1

# O indicar la IP de un televisor concreto:
.\build-and-install.ps1 -TvIp "192.168.68.79:5555"   # Xiaomi TV #1 (MiTV-MSSP2)
.\build-and-install.ps1 -TvIp "192.168.68.57:5555"   # Xiaomi TV #2 (MiTV-MSSP3)
```

---

## ⚙️ Integración Continua y Publicación Automática en GitHub (`.github/workflows/ci.yml`)

Cada vez que se sube un cambio a `main` o una etiqueta de versión (`v1.0.0`, `v2.0.0`, `v2.1.0`), **GitHub Actions** compila automáticamente el APK de lanzamiento (`GathinTVHome-release.apk`), ejecuta los tests unitarios y publica la **Release oficial en GitHub** con el instalador `.apk` adjunto listo para descargar.

---

## 📖 Documentación Técnica, Versiones y Manuales

- [**📋 Historial de Versiones (`CHANGELOG.md` — v1.0.0, v2.0.0, v2.1.0)**](CHANGELOG.md)
- [**📘 Documentación Completa de la Versión 1.0 (`docs/VERSION_1.0_DOCUMENTATION.md`)**](docs/VERSION_1.0_DOCUMENTATION.md)
- [**📗 Documentación Completa de la Versión 2.0 y 2.1 (`docs/VERSION_2.0_DOCUMENTATION.md`)**](docs/VERSION_2.0_DOCUMENTATION.md)
- [**🎮 Manual de Usuario y Controles del Mando (`docs/USER_GUIDE.md`)**](docs/USER_GUIDE.md)
- [**🏗️ Arquitectura Técnica y Motor Material Design 3 + Free My TV (`docs/ARCHITECTURE.md`)**](docs/ARCHITECTURE.md)
- [**⚡ Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad (`docs/TV_OPTIMIZATION_GUIDE.md`)**](docs/TV_OPTIMIZATION_GUIDE.md)
- [**📺 Perfil Técnico Xiaomi TV #1 — `MiTV-MSSP2` / `volver` (`docs/devices/xiaomi-mitv-mssp2-volver.md`)**](docs/devices/xiaomi-mitv-mssp2-volver.md)
- [**📺 Perfil Técnico Xiaomi TV #2 — `MiTV-MSSP3` / `machuca` (`docs/devices/xiaomi-mitv-mssp3-machuca.md`)**](docs/devices/xiaomi-mitv-mssp3-machuca.md)
