# 📗 Documentación Completa — Versiones 2.0 a 2.3.3 (`Free My TV` + `Material Design 3` + `Apple TV+ Artwork` + `ui-ux-pro-max`)

Este documento detalla todas las novedades visuales, funcionales y técnicas introducidas en las versiones **`v2.0.0`**, **`v2.1.0`**, **`v2.2.0`**, **`v2.3.0`**, **`v2.3.1`**, **`v2.3.2`** y **`v2.3.3`** de **Gathin TV Home**, que fusionan el diseño del proyecto **`free-my-tv`** con el motor **Material Design 3 (Material You)**, aplican las skills de **Apple Design (`apple-design`)**, **Emil Kowalski Design Engineering (`emil-design-eng`)**, **Animation Performance (`animation-performance`)**, **`impeccable`** y **`ui-ux-pro-max`**, y ofrecen soporte dual para tus dos televisores Xiaomi (**`MiTV-MSSP2`** y **`MiTV-MSSP3`**).

---

## 🖼️ Capturas Verificadas de la Versión 2.x (`MiTV-MSSP3` · 1080p)

| Pantalla Principal `v2.x` (Cartelera + Clima Adra + Dock M3) | Centro de Control y Clima (`Free My TV Hub`) |
| :---: | :---: |
| ![Pantalla Principal v2.x](../backup/screen_v2_fmtv_home.png) | ![Centro de Control y Clima v2.x](../backup/screen_v2_fmtv_drawer.png) |

---

## ✨ Novedades Principales de las Versiones 2.0 / 2.1 / 2.2 / 2.3

### 0. 🖼️ Motor de Carátulas Verificadas 1:1, Renderizador Doble Capa Apple TV+ y Ficha Interactiva (`v2.3.0`)
- **Correspondencia Exacta entre Recomendación y Póster Oficial (`FreeMyTvRepository.java`):**
  - Eliminadas las URLs numéricas estáticas que provocaban discrepancias entre títulos y miniaturas.
  - **Películas:** Obtienen su póster oficial en proporción vertical `2:3` (`600x900bb`) y su sinopsis oficial en español desde `itunes.apple.com/es/rss/topmovies`.
  - **Series:** Obtienen su póster oficial verificado de `TVMaze API`, con refresco en segundo plano.
  - **Caché Direccionada por Contenido (`cacheFileName(Pick)` en `fmtv_cards_v3`):** Cada archivo de caché combina el ID con un hash determinista de `título + URL`, garantizando que al cambiar el Top de películas nunca se reutilice una carátula anterior.
- **Renderizador Cinemático de Doble Capa estilo Apple TV+ (`decodeScaledCard`):**
  - **Capa 1 (Fondo Atmosférico):** Textura suavizada y saturada (`48×27` con *box-blur* de 2 pasadas) generada desde el propio póster, acompañada de un *scrim* direccional para asegurar contraste ≥ 4.5:1 (`ui-ux-pro-max`).
  - **Capa 2 (Póster 2:3 Sin Recortar):** Dibuja el póster vertical completo a la derecha con esquinas redondeadas, sombra suave y borde especular, evitando cortar rostros o títulos originales.
- **Modal Interactivo de Ficha de Recomendación (`dialog_pick_details.xml` & `showPickDetailsDialog`):**
  - Al pulsar `OK` sobre cualquier recomendación se muestra el póster 2:3 completo, plataforma, valoración (`★ 8.8` / `Top #1 ES`), año, género, sinopsis completa en español y botones para **`▶ Abrir en [Plataforma]`**, **`🎬 Tráiler`** y **`↻ Otra sugerencia`**. Mantener pulsado `OK` abre directamente la plataforma en un paso.
- **Botón `↻ Cambiar` y Muelles `SpringAnimation` (`ui-ux-pro-max` + `apple-design`):**
  - Botón `↻ Cambiar` en la cabecera de la cartelera con animación escalonada (*stagger* de `42 ms`), muelles críticamente amortiguados (`SpringForce.STIFFNESS_MEDIUM`, `DAMPING_RATIO_NO_BOUNCY`) y doble halo de foco de alto contraste en `fmtv_card_frame.xml`.

### 1. 🎯 Ingeniería de Movimiento y Rendimiento GPU (`v2.2.0` — Skills `emil-design-eng`, `improve-animations`, `animation-performance`)
- **Curva de Enfoque `EASE_OUT_EMIL` (`cubic-bezier(0.23, 1, 0.32, 1)`) sin FBO Thrashing (`AppAdapter.java`):**
  - El cambio de foco del mando a distancia utiliza una instancia estática compartida `PathInterpolator(0.23f, 1f, 0.32f, 1f)` (`170 ms` de entrada y `130 ms` de salida) sin invocar `.withLayer()` en cada transición, evitando la creación/destrucción de buffers de textura GPU en procesadores de TV con memoria compartida.
- **Microinteracción de Pulsación en el Mando (`scale(0.97f)`):**
  - Al mantener pulsado el botón central `OK` (`KEYCODE_DPAD_CENTER` / `ENTER`), la tarjeta enfocada responde con una compresión física a `0.97f` en `95 ms` y vuelve a su escala activa (`1.12f`) al soltar.
- **Popovers Conscientes del Origen y Visibilidad Completa sin Recortes (`showAnchoredGlassPopup`, `dropIn` y `popup_inputs.xml` — `v2.2.0` / `v2.3.1`):**
  - Los menús emergentes calculan su punto de pivote (`setPivotX` / `setPivotY`) sobre el elemento que los invocó y emergen desde `scale(0.95f)` en `180 ms`.
  - En **`v2.3.1`**, el menú contextual al mantener pulsado `OK` incorpora un contenedor `ScrollView`, filas compactas de `28dp` (`13.5sp`), separadores de `3dp` y ajuste automático de altura y coordenada `Y` dentro del área segura de `540dp`, garantizando que las 16 opciones se muestren completas en pantalla sin cortarse al final.
  - En **`v2.3.2`**, se garantiza respuesta instantánea del mando a distancia y del control de volumen: `getCardBitmap()` y `getPosterBitmap()` procesan los archivos de caché y el *box-blur* de forma 100% asíncrona fuera del hilo UI (`RGB_565`), las pestañas incorporan *debounce* de `45 ms`, se eliminan las sombras dinámicas por fotograma (`setElevation` / `translationZ`) y se desactiva el filtro global de teclado por accesibilidad (`accessibility_enabled=0`) para que `InputDispatcher` procese el volumen y el D-Pad con latencia cero.
  - En **`v2.3.3`**, se perfecciona el encuadre geométrico 100% redondeado de las miniaturas (`ViewOutlineProvider` de `14dp` con `setClipToOutline(true)`, `scaleType="centerCrop"`, resolución 1:1 con el tamaño real medido de la vista y separación limpia entre insignias y póster 2:3), se fija el ancho del título de sección (`196dp`) con `clipChildren="false"` para que la píldora del tiempo (`🌙 Adra 17°C · Centro TV`) nunca se desplace ni se corte al navegar por las pestañas, y se corrige la altura de las tarjetas en `dialog_fmtv_drawer.xml` (`wrap_content` + `minHeight="186dp"` + `maxLines="2"` en previsión horaria) para que jamás se corte ninguna línea del clima ni del estado del televisor.
- **Apertura del Centro TV con Curva `vaul` (`EASE_DRAWER_EMIL`):**
  - El panel `dialog_fmtv_drawer.xml` abre con `PathInterpolator(0.32f, 0.72f, 0f, 1f)` (`210 ms`, `scale 0.96f → 1.0f`).
- **Transición Cruzada entre Pestañas de Cartelera (`140 ms`):**
  - Cambiar entre `Explorar`, `Películas`, `Series` y `En directo` anima suavemente las 3 tarjetas (`alpha 0.35f → 1.0f`, `translationY 6dp → 0dp`) respetando el modo *Reducir movimiento*.

### 2. 🎬 Cartelera de Tendencias `Free My TV` (`Explorar` · `Películas` · `Series` · `En directo`)
- **Ubicación:** Integrada entre la cabecera superior y el estante inferior (*Dock*), aprovechando el espacio central de la pantalla con 3 tarjetas cinematográficas:
  - **Tarjeta 0 (Izquierda, proporción `2.1x`):** Destacado principal panorámico.
  - **Tarjetas 1 y 2 (Derecha, proporción `1.0x` cada una):** Recomendaciones secundarias.
- **Fuentes de Datos Combinadas (`FreeMyTvRepository.java`):**
  - **Top Películas en España en vivo:** Consulta asíncrona al feed oficial `itunes.apple.com/es/rss/topmovies` con carátulas de alta definición (`800x450`).
  - **Catálogo de Series, Cine y Directos en España:** Vinculado dinámicamente a las plataformas instaladas en cada televisor (**Movistar Plus+, Max, Netflix, SkyShowtime, DAZN, RTVE Play, TDTChannels, Pluto TV, Atresplayer, Stremio**).
- **Adaptación Inteligente Multitelevisor (`v2.1.0`):**
  - Si un televisor tiene instaladas unas plataformas distintas al otro (por ejemplo, `MiTV-MSSP3` tiene **Max** y **Atresplayer**, mientras que `MiTV-MSSP2` tiene **TDTChannels** y **Mitele**), el launcher reasigna automáticamente la insignia superior izquierda de cada tarjeta y la aplicación que se abre al pulsar `OK`.

### 3. 🌤️ Motor Meteorológico y Ciclo Solar en Adra, Almería
- **Coordenadas preconfiguradas:** **Adra, Almería, España (`lat=36.7496`, `lon=-3.0206`)** mediante la API abierta de `Open-Meteo` (sin necesidad de registro ni claves API).
- **Indicadores en Tiempo Real:**
  - **Línea de estado en cabecera:** `☁️ Adra, Almería 21°C · Nublado (Máx 23° / Mín 16°) · RAM 927 MB libres (51%) · AdGuard DNS activo`.
  - **Píldora interactiva en la barra de pestañas:** `☁️ Adra 21°C · Centro TV`.
- **Tema `Ciclo Solar Automático` (`preset:solar`):**
  - Calcula la posición del sol respecto a la hora real de amanecer (`sunrise`) y atardecer (`sunset`) en Adra:
    - **Día:** Azul cielo sereno y acentos claros.
    - **Atardecer (±45 min de la puesta de sol):** Tonos cálidos terracota y ámbar.
    - **Noche:** Índigo abisal oscuro para máximo confort visual nocturno.

### 4. 🎛️ Centro de Control y Clima (`dialog_fmtv_drawer.xml`)
Al pulsar sobre el botón **`☁️ Adra °C · Centro TV`** (o desde el menú manteniendo pulsado `OK` → **`Panel Clima (Adra) y Estado del TV`**) se abre el panel central con:
1. **Reloj en palabras en español (`MaterialThemeHelper.getSpanishSpokenTime()`):** Muestra la hora expresada de forma natural (*"Las nueve y media de la noche"*, *"Las diez menos cuarto de la noche"*).
2. **Tarjeta de Clima en Directo (Izquierda):** Temperatura gigante, condición meteorológica, máxima y mínima, hora de amanecer y atardecer en Adra y previsión hora a hora para las próximas 6 horas.
3. **Tarjeta de Diagnóstico Xiaomi TV (Derecha):** Memoria RAM libre en MB y porcentaje, almacenamiento disponible en GB, verificación en vivo del escudo **AdGuard DNS** y modelo del televisor.
4. **Barra de Botones de Acción Rápida:** `🚀 Liberar RAM` (limpia la memoria y actualiza el contador en vivo sin cerrar el panel), `📺 Entradas HDMI`, `📦 Todas las apps` y `Cerrar`.

### 5. 🌙 Salvapantallas `ClockDream` v2.1+ con Clima y Reloj Hablado
- El protector de pantalla oficial incluye ahora el reloj digital gigante en píldora M3, la fecha, el **reloj hablado en español** y la línea meteorológica de **Adra, Almería**.

---

## 💾 Respaldo del Estado Original del Televisor #2 (`MiTV-MSSP3` / `machuca`)

Todos los archivos de respaldo inicial tomados del segundo televisor (`192.168.68.57`) antes de optimizarlo están guardados en [`backup/machuca_192.168.68.57/`](../backup/machuca_192.168.68.57/):
- [`getprop.txt`](../backup/machuca_192.168.68.57/getprop.txt)
- [`packages_enabled.txt`](../backup/machuca_192.168.68.57/packages_enabled.txt)
- [`packages_disabled.txt`](../backup/machuca_192.168.68.57/packages_disabled.txt)
- [`packages_thirdparty.txt`](../backup/machuca_192.168.68.57/packages_thirdparty.txt)
- [`settings_global.txt`](../backup/machuca_192.168.68.57/settings_global.txt), [`settings_secure.txt`](../backup/machuca_192.168.68.57/settings_secure.txt), [`settings_system.txt`](../backup/machuca_192.168.68.57/settings_system.txt)
