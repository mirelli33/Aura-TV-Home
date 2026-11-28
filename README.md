# 📺 Aura TV Home v2.8.0 + 📱 TV Aura — Galería Visual de 36 Temas en TV + Botón Mi Universal + OTA GitHub + CleanYourTV v3.5 + NetCheck (Xiaomi TV Dual-Model)

Un launcher minimalista, ultrarrápido y 100% libre de publicidad que fusiona el motor completo de **`CleanYourTV v3.5`** (**75+ clases Java**, **29 temas oficiales**, **36 add-ons modulares**) con las funciones estrella de **`tvOS-Launcher`**, auditoría real de privacidad (**`TvPrivacyAudit` + `NetCheck` DNS + Semáforo ADB `:5555`**), la **Galería de 6 Salvapantallas Interactivos** (*Reloj M3, Matrix, Synthwave 80s, Estanque Koi, Noticias en Vivo y Marco de Fotos*), el **Inspector de Hardware/Códecs/Mando**, la estética **Material Design 3 (Material You)** + **`free-my-tv`** y la app móvil **TV Aura (`TVAura-v2.8.0.apk`)** con descubrimiento automático **mDNS/NSD**, **Look Sheet remoto** (subida de foto de fondo + columnas `4–8` + Watchdog 90s), **Backup/Restore JSON** y panel web **"On-Air"** (`:8765`) para **Xiaomi TV (`MiTV-MSSP2` 720p y `MiTV-MSSP3` 1080p)**.

Sustituye por completo el launcher pesado de fábrica y PatchWall, eliminando el lag, liberando cientos de MB de memoria RAM, añadiendo **Cartelera de Tendencias con Pósters Oficiales Verificados 1:1 (Doble Capa estilo Apple TV+)**, **Modal de Ficha Interactiva**, **Clima de 5 Días con Selector de Ciudad**, **AdGuard DNS en 1 Clic (rollback seguro `opportunistic`)**, **Filtro Nocturno Ámbar con Quiet Guard Bluetooth**, **Aviso de 60s de Temporizador Sleep** y **Monitor de CPU % + Temperatura °C**.

---

## 🖼️ Vista Previa en Televisores Xiaomi

### Versión 2.x (`Free My TV` + `Material Design 3` + `CleanYourTV v3.5`)
| Pantalla de Inicio v2.x (Cartelera + Clima Adra + Dock M3) | Centro de Control y Clima (`Free My TV Hub`) |
| :---: | :---: |
| ![Pantalla de Inicio v2.x](backup/screen_v2_fmtv_home.png) | ![Centro de Control y Clima v2.x](backup/screen_v2_fmtv_drawer.png) |

### Versión 1.0 (`v1.0.0` — Material Design 3 Clásico)
| Pantalla de Inicio Material Design 3 (`v1.0.0`) | Menú Contextual M3 (Manteniendo pulsado `OK`) |
| :---: | :---: |
| ![Pantalla de Inicio M3](backup/screen_m3_home.png) | ![Menú Contextual M3](backup/screen_m3_menu.png) |

---

## ✨ Características y Mejoras de la Versión 2.8.0 (`Aura TV Home` + `Galería de 36 Temas en TV` + `Botón Mi Universal` + `OTA GitHub` + `TV Aura`)

### 🆕 Novedades Clave de `v2.8.0` / `v2.7.0`
- **✨ Identidad Unificada `Aura TV Home` + `TV Aura` (`v2.8.0`):** Renombrado integral del launcher (`AuraTVHome-v2.8.0.apk`), pantalla del televisor, Centro TV, salvapantallas, panel web `:8765`, documentación y GitHub Actions manteniendo 100% compatibilidad de actualización directa sobre instalaciones previas (`com.gathin.tvhome`) sin perder ajustes ni perfiles.
- **🎨 Galería Visual de 36 Temas Directamente en la TV ([`ThemeGallery.java`](launcher/app/src/main/java/com/gathin/tvhome/ThemeGallery.java)):** Cambia de tema en 1 clic con el mando a distancia desde **Centro TV → `🎨 Galería de Temas`** o manteniendo pulsado `OK`. Incluye vistas previas 16:9 en vivo para **7 paletas Material You**, **26 temas CleanYourTV**, **3 festivales animados** (*Halloween, Diwali, Dussehra*) y **Mis Fotos**, aplicando al instante paleta, columnas, dock, cristal y descargando bajo demanda el fondo HD oficial desde GitHub sin inflar el APK. También controlable desde **TV Aura** (`/api/themes`, `cmd=apply_theme`).
- **🎮 Botón Mi (`1x / 2x / 3x`) Asignable a CUALQUIER App Instalada ([`SmartTvFeatures.java`](launcher/app/src/main/java/com/gathin/tvhome/SmartTvFeatures.java)):** Pulsa **`📱 Elegir CUALQUIER App instalada...`** en el configurador del botón Mi para asignar `1x`, `2x` o `3x` a **cualquier aplicación instalada en tu TV** (streaming, reproductores, juegos, utilidades, apps sideloaded), o mantén pulsado **`OK`** sobre cualquier app de la pantalla de inicio (o mantén pulsada cualquier app en **TV Aura**).
- **🔄 Actualizador OTA Directo desde GitHub sin PC ([`OtaUpdater.java`](launcher/app/src/main/java/com/gathin/tvhome/OtaUpdater.java) + [`UpdateFileProvider.java`](launcher/app/src/main/java/com/gathin/tvhome/UpdateFileProvider.java)):** Botón **`🔄 Actualizar TV`** en Centro TV, Ajustes y **TV Aura** que comprueba `mirelli33/Aura-TV-Home`, muestra las notas de la versión, descarga el APK con progreso en vivo y lanza el instalador de Android TV directamente con el mando.

### 🆕 Novedades de `v2.6.0` (incluidas)
- **📱 Nueva App Móvil Rebrandeada: `TV Aura` (`TVAura-v2.6.0.apk`) + Panel Web *"On-Air"* (`:8765`):**
  - **Descubrimiento automático mDNS / NSD (`_tvaura._tcp.`):** Detecta tus Xiaomi TV al instante sin escanear 254 IPs (con fallback automático).
  - **Look Sheet remoto con Vista Previa 16:9 + Watchdog de 90s:** Cambia columnas (`4–8`), estilo de cristal (`glass`/`rim`/`halo`), Dock (`Cristal`/`Sólido`/`1 Fila`), Cielo Solar, Festivales (`Halloween`/`Diwali`/`Dussehra`), temas M3 y **sube cualquier foto del móvil como fondo de pantalla de la TV (`POST /api/wallpaper`)** con reversión automática a los 90 s si no confirmas.
  - **Apps Reales Dinámicas (`/api/apps`) + Panel Web PWA *"On-Air"* ([`companion.html`](launcher/app/src/main/assets/companion.html)):** Barra SMPTE `.stripe`, badge `● ON AIR`, grid 2×2 de telemetría, 3 pestañas (*Mando · Estado/NetCheck · Look Sheet/Apps*), feedback `aria-live`, atajos de teclado en PC/Mac (Flechas + Enter + Esc) y bloqueo opcional por **Token QR**.
  - **Backup / Restore JSON en 1 Toque (*"Save a copy"*):** Exporta y restaura toda la configuración de tu launcher (`/api/backup`, `/api/restore`) y comparte diagnósticos sanitizados (`/api/diagnostics`) sin IPs ni claves.
- **🛡️ Auditoría Real de Paquetes (*Plan First* + Post-OTA) + `NetCheck` DNS + Semáforo ADB (`TvPrivacyAudit.java`):**
  - Sustituye los contadores estáticos por lectura real en vivo vía `PackageManager` (avisando si una OTA reactiva anuncios o telemetría Xiaomi).
  - **Test Activo `NetCheck`:** Comprueba servidores de control (Cloudflare/Wikipedia) y verifica bloqueo real de trackers (`Alphonso ACR`, `Xiaomi Telemetry`, `MIUI Tracking`, `Google TV Ads`, `Samsung ACR`) desde el Inspector TV, **TV Aura** y `:8765`.
  - **Semáforo de Seguridad ADB (`:5555` / `ro.adb.secure`)** + acceso directo a *Eliminar Advertising ID* + rollback seguro de Private DNS a `opportunistic` + corrección de overrides `SharedPreferences` en `Config.java` para `glass_style`, `dock_glass`, `single_row`, `sky_intensity` y `festival`.
- **💻 Scripts y Showcase Estático:** `build-and-install.ps1` con `-DebloatXiaomi`, `-CheckAdbSecurity`, `-DisablePrivateDns` y detección dinámica de subred; `restore.ps1` por `ro.product.device`; mini web estática [`docs/index.html`](docs/index.html) con slider **Before/After** y [`llms.txt`](llms.txt).

### 0. 📱 App Móvil **TV Aura** (`TVAura-v2.8.0.apk` + Panel Web Wi-Fi `:8765`)
Módulo nativo para teléfonos Android ([`launcher/phone`](launcher/phone)) compilado en [`backup/TVAura-v2.8.0.apk`](backup/TVAura-v2.8.0.apk) y servidor local ([`PhoneCompanionServer.java`](launcher/app/src/main/java/com/gathin/tvhome/PhoneCompanionServer.java)) integrado en el launcher del televisor:
- **Paso 1 · Conectar y Cambiar de TV en 1 Toque (`Multi-TV Auto-Discovery`):** Escanea automáticamente tu red Wi-Fi al abrir la app para detectar todos tus televisores Xiaomi encendidos (`MiTV-MSSP2` en `.71` y `MiTV-MSSP3` en `.56`, o cualquier IP de la red) y crea píldoras dinámicas (`🟢 MiTV-MSSP2 (.71)`, `🟢 MiTV-MSSP3 (.56)`) con barra de progreso visual de memoria RAM.
- **Paso 2 · Mando Táctil con Auto-Repetición, Trackpad de Gestos M3 y Accesos Directos TV:**
  - Cruceta táctil D-Pad (`Arriba`, `Abajo`, `Izquierda`, `Derecha`, `OK`, `Atrás`, `Home`, `Volumen +/-`) con **auto-repetición continua al mantener pulsado**, **pulsación larga en `● OK`** para abrir el menú contextual del icono/tarjeta y enrutamiento inteligente a diálogos (`Centro TV`, `Cajón de Apps`, `Entradas HDMI`, `Ficha de Cartelera`).
  - **Panel Táctil de Gestos (*Swipe Trackpad*):** Desliza el dedo en cualquier dirección (`◀ ▶ ▲ ▼`) para navegar sin mirar la pantalla, toca para `OK` o mantén pulsado para abrir el menú contextual.
  - **Barra de Accesos Directos del Launcher:** Botones dedicados para alternar **`✨ Centro TV`**, **`⊞ Cajón Apps`**, **`🔌 HDMI / TV`**, **`⏱️ Temporizador Sleep`**, **`🔇 Silenciar`** y **`☰ Menú App`**.
- **Paso 3 · Control de Cartelera y Buscador Rápido de YouTube TV:**
  - Cambia desde el móvil la categoría activa de la Cartelera de la TV (**`🎬 Explorar`**, **`🍿 Películas`**, **`📺 Series`**, **`🔴 Deportes / Directo`** o **`↻ Rotar Recomendaciones`**) y escribe cualquier término para buscarlo directamente en **YouTube TV**.
- **Paso 4 · Analizar, Limpiar (`Make it clean`), Hoja de Aspecto (`Look Sheet`) y Lanzador en 1 Toque:**
  - Muestra en el móvil el estado en vivo del televisor (RAM libre, espacio en GB, escudo **AdGuard DNS**, clima de **Adra**, temporizador Sleep y marcador de streaming) junto al botón verde **`✨ Limpiar y Optimizar TV (Make it clean)`**.
  - Selector en vivo de **Temas Material Design 3** (*Ciclo Solar Adra*, *Lavanda M3*, *Aurora Esmeralda*, *Negro OLED*), **Filtro Nocturno Cálido (`0%–65%`)**, **Auriculares Bluetooth** y apertura en 1 toque de **Movistar Plus+, Netflix, Max, Prime Video, SkyShowtime, Disney+, DAZN, RTVE Play, YouTube, TDTChannels, Pluto TV y Stremio**.
- **Acceso Web Universal sin instalar nada:** También puedes abrir `http://<IP-DE-TU-TV>:8765` (por ejemplo `http://192.168.68.71:8765` o `http://192.168.68.56:8765`) desde el navegador de cualquier móvil Android o iPhone.

### 1. 🚀 Motor Completo `CleanYourTV v3.5` + 36 Add-ons + 29 Temas (`v2.4.0`)
- **68 Clases Java Integradas en `com.gathin.tvhome`:**
  - **Reloj a Pantalla Completa (`ClockActivity` + `ClockScene` + `ClockDream`):** Al pulsar el botón **`Atrás` (`Back`)** en la pantalla de inicio (o **`🕒 Reloj M3`** en el Centro TV) se lanza inmediatamente el reloj ambiental a pantalla completa con píldora tonal M3, hora hablada en español (*"Las diez menos cuarto de la noche"*), clima actual en Adra, calendario secundario (hebreo, islámico, persa o chino) y desplazamiento anti-quemado OLED.
  - **Modo Nocturno Cálido y Horario Silencioso (`nightModeOverlay` + `MaterialThemeHelper`):** Basado en los add-ons [`brightness`](addons/brightness/README.md) y [`quiet-hours`](addons/quiet-hours/README.md): filtro ámbar anti-luz azul con **4 niveles** (*Desactivado*, *Suave 25%*, *Cálido 45%*, *Noche Profunda 65%*), auto-activación opcional entre las `22:00` y las `07:00` y límite automático del volumen del televisor al `35%` de madrugada.
  - **Acceso Rápido a Auriculares Bluetooth y Quiet Guard (`drawerBtnBluetooth`):** Basado en [`headphones`](addons/headphones/README.md): detecta auriculares Bluetooth A2DP/LE con nivel de batería %, silencia automáticamente la TV si se desconectan de noche y abre el panel Bluetooth en un toque.
  - **Marcador de Uso de Streaming (`Streaming Scoreboard`):** Basado en [`scoreboard`](addons/scoreboard/README.md) + `LastOpened`: contabiliza aperturas y última sesión de tus plataformas y muestra el ranking en el Centro de Control.
  - **Modo Juego Automático HDMI (`GameDay` + `Inputs`):** Detecta consolas (PS5, Xbox, Switch, Steam Deck) conectadas por HDMI, aplica un halo neón dedicado, muestra un banner al encender la consola y permite conmutar con un botón.
  - **Fondo Atmosférico según el Clima (`WallpaperMood`) + Pósters de Películas (`MoviePoster`) + Sonido Ambiental (`AmbientSound`) + Efectos D-Pad (`SoundEffects`):** El fondo se tiñe sutilmente según si llueve, nieva o está despejado en Adra, permite rotar pósters de cine TMDB como fondo, reproducir lluvia/chimenea/olas con el salvapantallas y activar clics acústicos `AudioTrack` de latencia cero al mover el mando.
  - **Control Parental con PIN (`PinLock` + `PinDialog`), Perfiles Ocultos, Copias de Seguridad (`BackupManager`), Limpiador de Caché (`CacheCleaner`) y Medidor de Red (`SpeedTest`):** Protege apps o entradas HDMI con PIN de 4 dígitos, exporta/importa toda tu configuración en JSON y mide la velocidad de descarga real desde la TV.
  - **Catálogo Oficial de 29 Temas (`themes/`) y 36 Add-ons (`addons/`):** Incluye los 29 temas de [`themes/`](themes/README.md) (OLED Pitch Black, Retro CRT, Pixel Arcade, Vaporwave, Cyberpunk, Studio Ghibli, Art Deco, etc.) y las 36 guías paso a paso en [`addons/`](addons/README.md) (SmartTube, Jellyfin, Kodi, Tailscale, Moonlight, Steam Link, RetroArch, Stremio, Control de Padres, Botones del Mando, etc.).

### 2. 🖼️ Motor de Carátulas Oficiales Verificadas 1:1 y Renderizado Doble Capa (`v2.3.0` – `v2.4.0`)
- **Correspondencia Exacta Título ↔ Carátula:**
  - Las películas en tendencia obtienen su póster oficial en alta resolución (`600x900bb` vertical 2:3) y su sinopsis en español directamente de **Apple iTunes España**, mientras que las series obtienen sus pósters verificados de **TVMaze API**.
- **Caché en Disco Direccionada por Contenido (`cacheFileName(Pick)`):**
  - Cada tarjeta guarda su imagen usando su ID único más el hash de `título + URL`, garantizando que nunca se reutilicen miniaturas antiguas cuando cambian las tendencias.
- **Composición Cinemática de Doble Capa estilo Apple TV+ (`decodeScaledCard`):**
  - **Capa 1 (Fondo Atmosférico):** Textura suavizada y saturada extraída del propio póster + *scrim* tonal direccional para legibilidad ≥ 4.5:1.
  - **Capa 2 (Póster 2:3 Completo Sin Recortar):** Muestra el póster vertical íntegro a la derecha con esquinas redondeadas, sombra suave y borde especular, sin cortar caras ni logotipos.
- **Modal Interactivo de Ficha de Recomendación (`dialog_pick_details.xml`) y Botón `↻ Cambiar`:**
  - Al pulsar `OK` sobre una recomendación se abre su ficha completa con póster 2:3, valoración (`★ 8.8` / `Top #1 ES`), año, género, sinopsis completa en español y botones para **`▶ Abrir en [Plataforma]`**, **`🎬 Tráiler`** y **`↻ Otra sugerencia`**. Mantener pulsado `OK` abre directamente la plataforma en un solo paso.

### 3. 🎯 Ingeniería de Movimiento, Muelles `SpringAnimation` y `ui-ux-pro-max` (`v2.2` – `v2.4`)
- **Interpoladores Físicos Compartidos de Emil Kowalski (`EASE_OUT_EMIL` y `EASE_DRAWER_EMIL`):**
  - Enfoque de tarjetas e iconos del Dock con curva **`PathInterpolator(0.23f, 1f, 0.32f, 1f)` (`170 ms`)** estática compartida, eliminando la creación de objetos por cada pulsación del D-Pad y suprimiendo `.withLayer()` para evitar realojamientos de texturas GPU (*FBO thrashing*) en GPUs Mali-470 / Mali-G31.
- **Respuesta Táctil en el Mando a Distancia (`scale(0.97f)` al pulsar `OK`):**
  - Al presionar el botón central del mando (`KEYCODE_DPAD_CENTER` / `ENTER`), el icono o tarjeta enfocada se comprime sutilmente a `0.97f` en `95 ms` y recupera su escala de enfoque (`1.12f`) al soltar.
- **Menús Contextuales Conscientes del Origen (*Origin-Aware Popovers*), Visibilidad Completa y Respuesta Ultra-Rápida de Cursor y Volumen:**
  - Los menús emergentes (`showAnchoredGlassPopup` y `dropIn`) calculan dinámicamente `pivotX` y `pivotY` respecto al icono o botón desde el que se abren, escalan desde `0.95f → 1.0f` (`180 ms`), incorporan filas compactas (`28dp` / `13.5sp`) con contenedor `ScrollView` en `popup_inputs.xml` y ajustan su altura/posición a los límites de pantalla (`540dp`).
  - Toda la decodificación de pósters y composición de doble capa (`decodeScaledCard` / `createBlurredBackdrop`) se ejecuta de forma 100% asíncrona en segundo plano con *debounce* de `45 ms` en las pestañas y recorte geométrico redondeado por hardware (`ViewOutlineProvider` de `14dp` + `centerCrop`).
  - El **Centro de Control y Clima (`showFmtvDrawerDialog`)** emerge con la curva `vaul` de Emil (`PathInterpolator(0.32f, 0.72f, 0f, 1f)`, `210 ms`, `scale 0.96f → 1.0f`).

### 4. 🎬 Cartelera de Tendencias Inteligente (4 Pestañas: `Explorar` · `Películas` · `Series` · `En directo`)
- **Adaptación Automática según el Modelo de TV:** El motor [`FreeMyTvRepository`](launcher/app/src/main/java/com/gathin/tvhome/FreeMyTvRepository.java) detecta dinámicamente qué plataformas están instaladas en cada televisor concreto (**Movistar Plus+, Max, Netflix, SkyShowtime, DAZN, RTVE Play, TDTChannels, Pluto TV, Stremio, Atresplayer**) y adapta tanto las insignias (`● MOVISTAR PLUS+`, `● SKYSHOWTIME`, `● TDTCHANNELS`, etc.) como la apertura directa al pulsar `OK`.
- **Pestaña `En directo`:** Tarjetas dedicadas para **Deportes en directo (LALIGA / Champions / F1)**, **Emisión en directo RTVE Play** y **Canales TDT en abierto (`TDTChannels` / `Pluto TV` / `Atresplayer`)**.
- **Modo Clásico Conmutable:** Puedes mostrar u ocultar la cartelera con un clic desde el menú manteniendo pulsado `OK`.

### 5. 🌤️ Clima en Tiempo Real y Ciclo Solar para Adra, Almería (`Open-Meteo`)
- **Píldora Meteorológica en Vivo (`☁️ Adra 21°C · Centro TV`):** Muestra la temperatura y el icono meteorológico actual de **Adra, Almería (`36.7496, -3.0206`)** directamente en el botón de acceso al Centro de Control, además del resumen completo en la cabecera superior.
- **Tema Automático de Ciclo Solar (`preset:solar`) + Tinte Climático (`WallpaperMood`):** El fondo Material You cambia automáticamente según la hora real de amanecer y atardecer en Adra y puede reflejar el estado del cielo en directo.

---

## 📺 Televisores Xiaomi Configurados y Soportados

| Televisor | Modelo / Codename / SoC | Resolución / RAM | Dirección IP en Red | Copia de Seguridad Inicial |
| :--- | :--- | :--- | :--- | :--- |
| **Xiaomi TV #1** | `MiTV-MSSP2` (`volver` · `m5621`) | 1280×720 (`720p`) · 1.5 GB RAM | `192.168.68.71:5555` *(antes `.65` / `.79`)* | `backup/` |
| **Xiaomi TV #2** | `MiTV-MSSP3` (`machuca` · `m7322`) | 1920×1080 (`1080p`) · 2.0 GB RAM | `192.168.68.56:5555` *(antes `.73` / `.57`)* | `backup/machuca_192.168.68.57/` |

---

## 🚀 Instalación y Actualización Automática (`build-and-install.ps1`)

El script `build-and-install.ps1` detecta automáticamente qué televisores Xiaomi están encendidos en la red local (o permite indicar una IP concreta):

```powershell
# Detectar y actualizar automáticamente todos los televisores Xiaomi encendidos:
.\build-and-install.ps1

# O indicar la IP de un televisor concreto:
.\build-and-install.ps1 -TvIp "192.168.68.71:5555"   # Xiaomi TV #1 (MiTV-MSSP2)
.\build-and-install.ps1 -TvIp "192.168.68.56:5555"   # Xiaomi TV #2 (MiTV-MSSP3)
```

---

## ⚙️ Integración Continua y Publicación Automática en GitHub (`.github/workflows/ci.yml`)

Cada vez que se sube un cambio a `main` o una etiqueta de versión (`v1.0.0` .. `v2.8.0`), **GitHub Actions** compila automáticamente los APKs de lanzamiento (`AuraTVHome-release.apk` y `TVAura-release.apk`), ejecuta la suite completa de **tests unitarios JUnit (47 suites de prueba)** y publica la **Release oficial en GitHub** con los instaladores `.apk` adjuntos listos para descargar.

---

## 📖 Documentación Técnica, Showcase Web, Versiones, Temas y Add-ons

- [**🌐 Showcase Web Estático *On-Air* (`docs/index.html` — Before/After + Explorador)**](docs/index.html)
- [**🤖 Resumen para Asistentes IA (`llms.txt`)**](llms.txt)
- [**📋 Historial de Versiones (`CHANGELOG.md` — v1.0.0 a v2.6.0)**](CHANGELOG.md)
- [**📘 Documentación Completa de la Versión 1.0 (`docs/VERSION_1.0_DOCUMENTATION.md`)**](docs/VERSION_1.0_DOCUMENTATION.md)
- [**📗 Documentación Completa de las Versiones 2.0 a 2.6.0 (`docs/VERSION_2.0_DOCUMENTATION.md`)**](docs/VERSION_2.0_DOCUMENTATION.md)
- [**⚡ Guía de Optimización, Privacidad, NetCheck y Seguridad Xiaomi TV (`docs/TV_OPTIMIZATION_GUIDE.md`)**](docs/TV_OPTIMIZATION_GUIDE.md)
- [**🎮 Manual de Usuario y Controles del Mando (`docs/USER_GUIDE.md`)**](docs/USER_GUIDE.md)
- [**🏗️ Arquitectura Técnica y Motor Material Design 3 + CleanYourTV v3.5 + Free My TV (`docs/ARCHITECTURE.md`)**](docs/ARCHITECTURE.md)
- [**🎨 Catálogo de 29 Temas Oficiales (`themes/README.md`)**](themes/README.md)
- [**🧩 Catálogo de 36 Add-ons y Mejoras para Android TV (`addons/README.md`)**](addons/README.md)
- [**⚡ Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad (`docs/TV_OPTIMIZATION_GUIDE.md`)**](docs/TV_OPTIMIZATION_GUIDE.md)
- [**📺 Perfil Técnico Xiaomi TV #1 — `MiTV-MSSP2` / `volver` (`docs/devices/xiaomi-mitv-mssp2-volver.md`)**](docs/devices/xiaomi-mitv-mssp2-volver.md)
- [**📺 Perfil Técnico Xiaomi TV #2 — `MiTV-MSSP3` / `machuca` (`docs/devices/xiaomi-mitv-mssp3-machuca.md`)**](docs/devices/xiaomi-mitv-mssp3-machuca.md)
