# 📺 Gathin TV Home v2.5.0 — CleanYourTV v3.5 + tvOS-Launcher Suite + 6 Salvapantallas + Material Design 3 + Free My TV (Xiaomi TV Dual-Model)

Un launcher minimalista, ultrarrápido y 100% libre de publicidad que fusiona el motor completo de **`CleanYourTV v3.5`** (**74+ clases Java**, **29 temas oficiales**, **36 add-ons modulares**) con las funciones estrella de **`tvOS-Launcher`** (**Selector Visual de Apps Recientes**, **Seguir Viendo**, **Modo Pantalla Negra / Solo Audio**, **Buscador Universal con Voz**, **Código QR Nativo de Emparejamiento**, **Botón Mi Multi-Pulsación 1x/2x/3x** y **Perfiles de Usuario**), la **Galería de 6 Salvapantallas Interactivos** (*Reloj M3, Matrix, Synthwave 80s, Estanque Koi, Noticias en Vivo y Marco de Fotos*), el **Inspector de Hardware/Códecs/Mando**, la estética **Material Design 3 (Material You)** + **`free-my-tv`** y optimizaciones específicas de GPU **Mali** para televisores **Android TV / Xiaomi TV (`MiTV-MSSP2` 720p y `MiTV-MSSP3` 1080p)**.

Sustituye por completo el launcher pesado de fábrica y PatchWall, eliminando el lag, liberando cientos de MB de memoria RAM, añadiendo **Cartelera de Tendencias con Pósters Oficiales Verificados 1:1 (Doble Capa estilo Apple TV+)**, **Modal de Ficha Interactiva**, **Clima de 5 Días con Selector de Ciudad**, **AdGuard DNS en 1 Clic**, **Filtro Nocturno Ámbar con Quiet Guard Bluetooth**, **Aviso de 60s de Temporizador Sleep**, **Monitor de CPU % + Temperatura °C** y una **App Móvil Companion nativa (`GathinTVPhone-v2.5.0.apk`)** + panel web en el puerto `:8765`.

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

## ✨ Características y Mejoras de la Versión 2.5.0 (`Smart TV Suite` + `Multi-Salvapantallas` + `GPU Mali` + `CleanYourTV v3.5` + `App Teléfono Android`)

### 🆕 Novedades Clave de `v2.5.0`
- **🎨 UI/UX & Rendimiento GPU Mali (`emil-design-eng` + `animate`):** Sin título duplicado en la Tarjeta Hero (`pickCard0`), `GlassView` acelerado por `RenderNode` (`LAYER_TYPE_NONE`), `SkyView` oculto (`GONE`) cuando `sky_intensity == 0`, caché de fondo en `MaterialThemeHelper`, fundido suave `transitionAmbient` en la Cartelera, mapeo D-Pad proporcional (`2.1 : 1.0 : 1.0`) con memoria de columna, popups 10-foot (`36dp / 14.5sp`) y pestañas teñidas dinámicamente con el tema Material You activo.
- **🚀 Funciones Estrella de `tvOS-Launcher` (`SmartTvFeatures.java`):**
  - **🗂️ Selector Visual de Apps Recientes** (`▲ Arriba` cierra procesos individualmente o *"Cerrar todas"*).
  - **🎬 Hub *"Seguir Viendo"*** para reanudar plataformas de streaming en 1 clic.
  - **🌑 Modo *"Pantalla Negra / Solo Audio"*** (apaga el panel manteniendo el sonido).
  - **🔎 Buscador Universal (Voz + Apps + *"¿Dónde ver?"*)**.
  - **📲 Código QR Nativo ISO** (`io.nayuki.qrcodegen`) para conectar cualquier móvil a `http://<IP-TV>:8765`.
  - **🎮 Botón Mi Multi-Pulsación (`1x / 2x / 3x`)** totalmente personalizable.
  - **👤 Perfiles de Usuario Instantáneos** (*Salón Principal*, *Cine Noche*, *Deportes y Directo*, *Infantil y Series*).
- **🖼️ Galería Multi-Salvapantallas (`ClockActivity` + `ScreensaverCanvasView.java`):** Pulsa `◀ Izq` / `▶ Der` dentro del salvapantallas para alternar en vivo entre **6 modos** (*Reloj M3 Clásico*, *Lluvia Matrix*, *Synthwave 80s*, *Estanque de Peces Koi*, *Noticias y Clima en Vivo* y *Marco de Fotos*) respetando el filtro nocturno.
- **🛡️ Centro TV Interactivo + Diagnóstico Avanzado:** **CPU % + Temperatura °C** en vivo, **AdGuard DNS en 1 Clic**, **Previsión de 5 Días + Selector de Ciudad**, **Aviso flotante de 60s (`+15 min`)** antes del apagado Sleep, **Auriculares Bluetooth con Batería % + *Quiet Guard Nocturno***, **Estudio Visual (Dock Glass/Single Row, Rim/Halo, Cielo Solar, Festivales Halloween/Diwali/Dussehra)**, **Inspector de Hardware/Códecs/Mando**, **Reloj Mundial** y **Gestor de Archivos/USB**.

### 0. 📱 App para Teléfono Android (`GathinTVPhone-v2.5.0.apk` + Panel Web Wi-Fi `:8765`)
Inspirada en la sección `/app/android` de `cleanyourtv-website` (*Connect · Analyse · Clean*), incluye un **módulo nativo para teléfonos Android ([`launcher/phone`](launcher/phone))** compilado en [`backup/GathinTVPhone-v2.5.0.apk`](backup/GathinTVPhone-v2.5.0.apk) y un servidor local ultrarrápido ([`PhoneCompanionServer.java`](launcher/app/src/main/java/com/gathin/tvhome/PhoneCompanionServer.java)) integrado en el launcher del televisor (ahora con telemetría CPU/Temperatura y accesos directos a Recientes, Seguir Viendo, Solo Audio, Perfiles, AdGuard DNS e Inspector TV):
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
  - **Modo Nocturno Cálido y Horario Silencioso (`nightModeOverlay` + `MaterialThemeHelper`):** Basado en el add-on [`night-mode`](addons/night-mode/README.md): filtro ámbar anti-luz azul con **4 niveles** (*Desactivado*, *Suave 25%*, *Cálido 45%*, *Noche Profunda 65%*), auto-activación opcional entre las `22:00` y las `07:00` y límite automático del volumen del televisor al `30%` de madrugada.
  - **Acceso Rápido a Auriculares Bluetooth y Salida de Audio (`drawerBtnBluetooth`):** Basado en [`bluetooth-headphones`](addons/bluetooth-headphones/README.md) y [`audio-Switch`](addons/audio-Switch/README.md): detecta en tiempo real si hay auriculares Bluetooth A2DP/LE conectados, muestra el estado en el Centro TV y abre con un clic el emparejamiento Bluetooth o los ajustes de sonido del televisor.
  - **Marcador de Uso de Streaming (`Streaming Scoreboard`):** Basado en [`streaming-scoreboard`](addons/streaming-scoreboard/README.md) + `LastOpened`: contabiliza aperturas y última sesión de tus plataformas (**Movistar Plus+, Max, Netflix, Prime Video, YouTube, Disney+, SkyShowtime, DAZN, RTVE Play, Stremio**) y muestra el ranking en el Centro de Control y en el menú contextual.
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

Cada vez que se sube un cambio a `main` o una etiqueta de versión (`v1.0.0` .. `v2.5.0`), **GitHub Actions** compila automáticamente los APKs de lanzamiento (`GathinTVHome-release.apk` y `GathinTVPhone-release.apk`), ejecuta la suite completa de **tests unitarios JUnit (45 suites de prueba)** y publica la **Release oficial en GitHub** con los instaladores `.apk` adjuntos listos para descargar.

---

## 📖 Documentación Técnica, Versiones, Temas y Add-ons

- [**📋 Historial de Versiones (`CHANGELOG.md` — v1.0.0 a v2.5.0)**](CHANGELOG.md)
- [**📘 Documentación Completa de la Versión 1.0 (`docs/VERSION_1.0_DOCUMENTATION.md`)**](docs/VERSION_1.0_DOCUMENTATION.md)
- [**📗 Documentación Completa de las Versiones 2.0 a 2.5.0 (`docs/VERSION_2.0_DOCUMENTATION.md`)**](docs/VERSION_2.0_DOCUMENTATION.md)
- [**🎮 Manual de Usuario y Controles del Mando (`docs/USER_GUIDE.md`)**](docs/USER_GUIDE.md)
- [**🏗️ Arquitectura Técnica y Motor Material Design 3 + CleanYourTV v3.5 + Free My TV (`docs/ARCHITECTURE.md`)**](docs/ARCHITECTURE.md)
- [**🎨 Catálogo de 29 Temas Oficiales (`themes/README.md`)**](themes/README.md)
- [**🧩 Catálogo de 36 Add-ons y Mejoras para Android TV (`addons/README.md`)**](addons/README.md)
- [**⚡ Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad (`docs/TV_OPTIMIZATION_GUIDE.md`)**](docs/TV_OPTIMIZATION_GUIDE.md)
- [**📺 Perfil Técnico Xiaomi TV #1 — `MiTV-MSSP2` / `volver` (`docs/devices/xiaomi-mitv-mssp2-volver.md`)**](docs/devices/xiaomi-mitv-mssp2-volver.md)
- [**📺 Perfil Técnico Xiaomi TV #2 — `MiTV-MSSP3` / `machuca` (`docs/devices/xiaomi-mitv-mssp3-machuca.md`)**](docs/devices/xiaomi-mitv-mssp3-machuca.md)
