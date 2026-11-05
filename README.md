# 📺 Gathin TV Home v2.3.3 — Material Design 3 + Free My TV + Apple TV+ Dual-Layer Artwork + `ui-ux-pro-max` (Xiaomi TV Dual-Model)

Un launcher minimalista, ultrarrápido y 100% libre de publicidad que fusiona la estética y funciones de **`free-my-tv`** con el lenguaje visual **Material Design 3 (Material You)**, las físicas de **Apple Design (`apple-design`)** + **Emil Kowalski Design Engineering (`emil-design-eng`)** y los estándares de accesibilidad y contraste para TV de **`ui-ux-pro-max`** + **`impeccable`**, diseñado y adaptado automáticamente para distintos modelos de televisores **Android TV / Xiaomi TV (`MiTV-MSSP2` / `volver` 720p y `MiTV-MSSP3` / `machuca` 1080p)**.

Sustituye por completo el launcher pesado de fábrica y PatchWall, eliminando el lag, liberando cientos de MB de memoria RAM, añadiendo **Cartelera de Tendencias con Pósters Oficiales Verificados 1:1 (Doble Capa estilo Apple TV+)**, **Modal de Ficha Interactiva (Sinopsis + Tráiler + Apertura Directa)**, **Clima y Ciclo Solar en tiempo real (Adra, Almería)**, **animaciones por muelles a 60 FPS constantes** y herramientas avanzadas de optimización directamente desde el mando a distancia.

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

## ✨ Características y Mejoras de la Versión 2.3 (`Apple TV+ Artwork` + `ui-ux-pro-max` + `Emil Design` + `Free My TV`)

### 1. 🖼️ Motor de Carátulas Oficiales Verificadas 1:1 y Renderizado Doble Capa (`v2.3.0`)
- **Correspondencia Exacta Título ↔ Carátula:**
  - Las películas en tendencia obtienen su póster oficial en alta resolución (`600x900bb` vertical 2:3) y su sinopsis en español directamente de **Apple iTunes España**, mientras que las series obtienen sus pósters verificados de **TVMaze API**.
- **Caché en Disco Direccionada por Contenido (`cacheFileName(Pick)`):**
  - Cada tarjeta guarda su imagen usando su ID único más el hash de `título + URL`, garantizando que nunca se reutilicen miniaturas antiguas cuando cambian las tendencias.
- **Composición Cinemática de Doble Capa estilo Apple TV+ (`decodeScaledCard`):**
  - **Capa 1 (Fondo Atmosférico):** Textura suavizada y saturada extraída del propio póster + *scrim* tonal direccional para legibilidad ≥ 4.5:1.
  - **Capa 2 (Póster 2:3 Completo Sin Recortar):** Muestra el póster vertical íntegro a la derecha con esquinas redondeadas, sombra suave y borde especular, sin cortar caras ni logotipos.
- **Modal Interactivo de Ficha de Recomendación (`dialog_pick_details.xml`) y Botón `↻ Cambiar`:**
  - Al pulsar `OK` sobre una recomendación se abre su ficha completa con póster 2:3, valoración (`★ 8.8` / `Top #1 ES`), año, género, sinopsis completa en español y botones para **`▶ Abrir en [Plataforma]`**, **`🎬 Tráiler`** y **`↻ Otra sugerencia`**. Mantener pulsado `OK` abre directamente la plataforma en un solo paso.

### 2. 🎯 Ingeniería de Movimiento, Muelles `SpringAnimation` y `ui-ux-pro-max` (`v2.2` – `v2.3`)
- **Interpoladores Físicos Compartidos de Emil Kowalski (`EASE_OUT_EMIL` y `EASE_DRAWER_EMIL`):**
  - Enfoque de tarjetas e iconos del Dock con curva **`PathInterpolator(0.23f, 1f, 0.32f, 1f)` (`170 ms`)** estática compartida, eliminando la creación de objetos por cada pulsación del D-Pad y suprimiendo `.withLayer()` para evitar realojamientos de texturas GPU (*FBO thrashing*) en GPUs Mali-470 / Mali-G31.
- **Respuesta Táctil en el Mando a Distancia (`scale(0.97f)` al pulsar `OK`):**
  - Al presionar el botón central del mando (`KEYCODE_DPAD_CENTER` / `ENTER`), el icono o tarjeta enfocada se comprime sutilmente a `0.97f` en `95 ms` y recupera su escala de enfoque (`1.12f`) al soltar.
- **Menús Contextuales Conscientes del Origen (*Origin-Aware Popovers*), Visibilidad Completa (`v2.3.1`), Respuesta Ultra-Rápida de Cursor y Volumen (`v2.3.2`) y Centro TV con Curva `vaul`:**
  - Los menús emergentes (`showAnchoredGlassPopup` y `dropIn`) calculan dinámicamente `pivotX` y `pivotY` respecto al icono o botón desde el que se abren, escalan desde `0.95f → 1.0f` (`180 ms`), incorporan filas compactas (`28dp` / `13.5sp`) con contenedor `ScrollView` en `popup_inputs.xml` y ajustan su altura/posición a los límites de pantalla (`540dp`) para que todas las opciones al mantener pulsado `OK` se vean completas sin recortes.
  - En **`v2.3.2`**, toda la decodificación de pósters y composición de doble capa (`decodeScaledCard` / `createBlurredBackdrop`) se ejecuta de forma 100% asíncrona en segundo plano con *debounce* de `45 ms` en las pestañas y sin filtro IPC de accesibilidad sobre las teclas de volumen y dirección, logrando respuesta instantánea (`0% jank`) al mover el cursor o subir/bajar el volumen.
  - En **`v2.3.3`**, las miniaturas de recomendaciones aplican recorte geométrico redondeado por hardware (`ViewOutlineProvider` de `14dp` + `centerCrop`) con dimensiones 1:1 sin estiramiento, la cabecera de pestañas mantiene fija la píldora del clima sin desplazamientos ni recortes al escalar, y la ventana del **Centro de Control y Clima (`dialog_fmtv_drawer.xml`)** muestra completas todas las líneas de diagnóstico y las 6 horas de previsión meteorológica.
  - El **Centro de Control y Clima (`showFmtvDrawerDialog`)** emerge con la curva `vaul` de Emil (`PathInterpolator(0.32f, 0.72f, 0f, 1f)`, `210 ms`, `scale 0.96f → 1.0f`).
- **Transición Suave entre Pestañas de Cartelera (`140 ms`):**
  - Cambiar entre `Explorar`, `Películas`, `Series` y `En directo` realiza un micro-fundido y desplazamiento vertical (`alpha 0.35f → 1.0f`, `translationY 6dp → 0dp`) respetando el modo *Reducir movimiento*.

### 2. 🎬 Cartelera de Tendencias Inteligente (4 Pestañas: `Explorar` · `Películas` · `Series` · `En directo`)
- **Adaptación Automática según el Modelo de TV:** El motor [`FreeMyTvRepository`](launcher/app/src/main/java/com/gathin/tvhome/FreeMyTvRepository.java) detecta dinámicamente qué plataformas están instaladas en cada televisor concreto (**Movistar Plus+, Max, Netflix, SkyShowtime, DAZN, RTVE Play, TDTChannels, Pluto TV, Stremio, Atresplayer**) y adapta tanto las insignias (`● MOVISTAR PLUS+`, `● SKYSHOWTIME`, `● TDTCHANNELS`, etc.) como la apertura directa al pulsar `OK`.
- **Pestaña `En directo`:** Tarjetas dedicadas para **Deportes en directo (LALIGA / Champions / F1)**, **Emisión en directo RTVE Play** y **Canales TDT en abierto (`TDTChannels` / `Pluto TV` / `Atresplayer`)**.
- **Modo Clásico Conmutable:** Puedes mostrar u ocultar la cartelera con un clic desde el menú manteniendo pulsado `OK`.

### 3. 🌤️ Clima en Tiempo Real y Ciclo Solar para Adra, Almería (`Open-Meteo`)
- **Píldora Meteorológica en Vivo (`☁️ Adra 21°C · Centro TV`):** Muestra la temperatura y el icono meteorológico actual de **Adra, Almería (`36.7496, -3.0206`)** directamente en el botón de acceso al Centro de Control, además del resumen completo en la cabecera superior.
- **Tema Automático de Ciclo Solar (`preset:solar`):** El fondo Material You cambia automáticamente según la hora real de amanecer y atardecer en Adra.

### 4. 🎛️ Centro de Control y Clima (`dialog_fmtv_drawer.xml`) y Salvapantallas `ClockDream`
- **Reloj en palabras en español** (*"Las diez menos cuarto de la noche"*) al estilo `free-my-tv`.
- **Tarjeta Meteorológica Detallada (Adra, Almería)** y **Diagnóstico Xiaomi TV en Vivo** (RAM libre, almacenamiento, escudo **AdGuard DNS** y modelo del televisor).
- **Salvapantallas Ambiental Mejorado (`ClockDream` v2.2):** Hora digital en píldora tonal M3, fecha, reloj hablado en español y clima actual en Adra.

---

## 📺 Televisores Xiaomi Configurados y Soportados

| Televisor | Modelo / Codename / SoC | Resolución / RAM | Dirección IP en Red | Copia de Seguridad Inicial |
| :--- | :--- | :--- | :--- | :--- |
| **Xiaomi TV #1** | `MiTV-MSSP2` (`volver` · `m5621`) | 1280×720 (`720p`) · 1.5 GB RAM | `192.168.68.65:5555` *(antes `.79` / `.75`)* | `backup/` |
| **Xiaomi TV #2** | `MiTV-MSSP3` (`machuca` · `m7322`) | 1920×1080 (`1080p`) · 2.0 GB RAM | `192.168.68.73:5555` *(antes `.57`)* | `backup/machuca_192.168.68.57/` |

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

Cada vez que se sube un cambio a `main` o una etiqueta de versión (`v1.0.0`, `v2.0.0`, `v2.1.0`, `v2.2.0`), **GitHub Actions** compila automáticamente el APK de lanzamiento (`GathinTVHome-release.apk`), ejecuta los tests unitarios y publica la **Release oficial en GitHub** con el instalador `.apk` adjunto listo para descargar.

---

## 📖 Documentación Técnica, Versiones y Manuales

- [**📋 Historial de Versiones (`CHANGELOG.md` — v1.0.0, v2.0.0, v2.1.0, v2.2.0)**](CHANGELOG.md)
- [**📘 Documentación Completa de la Versión 1.0 (`docs/VERSION_1.0_DOCUMENTATION.md`)**](docs/VERSION_1.0_DOCUMENTATION.md)
- [**📗 Documentación Completa de las Versiones 2.0, 2.1 y 2.2 (`docs/VERSION_2.0_DOCUMENTATION.md`)**](docs/VERSION_2.0_DOCUMENTATION.md)
- [**🎮 Manual de Usuario y Controles del Mando (`docs/USER_GUIDE.md`)**](docs/USER_GUIDE.md)
- [**🏗️ Arquitectura Técnica y Motor Material Design 3 + Free My TV (`docs/ARCHITECTURE.md`)**](docs/ARCHITECTURE.md)
- [**⚡ Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad (`docs/TV_OPTIMIZATION_GUIDE.md`)**](docs/TV_OPTIMIZATION_GUIDE.md)
- [**📺 Perfil Técnico Xiaomi TV #1 — `MiTV-MSSP2` / `volver` (`docs/devices/xiaomi-mitv-mssp2-volver.md`)**](docs/devices/xiaomi-mitv-mssp2-volver.md)
- [**📺 Perfil Técnico Xiaomi TV #2 — `MiTV-MSSP3` / `machuca` (`docs/devices/xiaomi-mitv-mssp3-machuca.md`)**](docs/devices/xiaomi-mitv-mssp3-machuca.md)
