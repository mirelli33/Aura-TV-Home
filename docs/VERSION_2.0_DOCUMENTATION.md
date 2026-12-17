# 📗 Documentación Completa — Evolución `v2.0` a `v3.1.0` (`Aura TV Home` + `TV Aura` + `Multi-Layout` + `Aura Lock` + `OTA GitHub`)

Este documento detalla la evolución funcional y técnica desde **`v2.0.0`** hasta **`v3.1.0`** de **Aura TV Home** y su app móvil **TV Aura**, fusionando **`CleanYourTV v3.5`**, **`tvOS-Launcher`**, **`free-my-tv`**, las mejores ideas de **`CleanMyTV`** y **Material Design 3**.

> 📌 Para la arquitectura actual y tabla completa de endpoints `:8765` de `v3.1.0`, consulta [`ARCHITECTURE.md`](ARCHITECTURE.md) y [`COMPARISON_AND_ROADMAP.md`](COMPARISON_AND_ROADMAP.md).

---

## 🖼️ Capturas Verificadas de la Versión 2.x (`MiTV-MSSP3` · 1080p)

| Pantalla Principal `v2.x` (Cartelera + Clima Adra + Dock M3) | Centro de Control y Clima (`Free My TV Hub`) |
| :---: | :---: |
| ![Pantalla Principal v2.x](../backup/screen_v2_fmtv_home.png) | ![Centro de Control y Clima v2.x](../backup/screen_v2_fmtv_drawer.png) |

---

## ✨ Novedades Principales de las Versiones 2.0 a 2.6.0

### 00. 📱 `TV Aura`, Auditoría Real, `NetCheck`, Look Sheet Remoto y Web PWA *"On-Air"* (`v2.6.0`)
- **App Móvil Rebrandeada a `TV Aura` (`TVAura-v2.6.0.apk`) + Web PWA [`companion.html`](../launcher/app/src/main/assets/companion.html):** Descubrimiento zero-config **mDNS/NSD (`_tvaura._tcp.`)**, Look Sheet remoto (columnas `4–8`, `glass`/`rim`/`halo`, Dock, Festivales, subida de foto wallpaper y **Watchdog de 90s**), apps reales dinámicas (`/api/apps`), **Backup/Restore JSON** (*Save a copy*), diagnóstico sanitizado (`/api/diagnostics`), atajos de teclado PC/Mac y **Token QR** opcional.
- **Privacidad y Seguridad Real ([`TvPrivacyAudit.java`](../launcher/app/src/main/java/com/gathin/tvhome/TvPrivacyAudit.java)):** Auditoría real de paquetes post-OTA vía `PackageManager`, test activo **`NetCheck`** contra trackers TV con servidores de control, semáforo **ADB `:5555` / `ro.adb.secure`**, rollback seguro de Private DNS a `opportunistic` y lectura real de overrides `SharedPreferences` en `Config.java`.
- **Scripts y Showcase Web:** `build-and-install.ps1` (`-DebloatXiaomi`, `-CheckAdbSecurity`, `-DisablePrivateDns`, subred dinámica), `restore.ps1` por dispositivo, [`docs/index.html`](index.html) (slider Before/After) y [`llms.txt`](../llms.txt).

### 0. 🌟 Suite Smart TV `v2.5.0` (`SmartTvFeatures`, `ScreensaverCanvasView`, `QrCode` y Optimización GPU Mali)
- **Optimización UI/UX y GPU Mali:** Eliminado el título duplicado en la Tarjeta Hero (`pickCard0`), `GlassView` en `LAYER_TYPE_NONE` (sin realojos de FBO), `SkyView` en `View.GONE` cuando `sky_intensity == 0`, caché de fondo en `MaterialThemeHelper`, fundido ambiental `transitionAmbient`, micro-interacciones homogéneas en modales (`1.045f` / `0.97f`), mapeo D-Pad proporcional (`2.1 : 1.0 : 1.0`) con memoria de columna, filas de popup ampliadas a `36dp / 14.5sp` y tinte dinámico Material You en pestañas.
- **Suite de Funciones `tvOS-Launcher`:** Selector Visual de Apps Recientes (cierre individual con `▲ Arriba`), Hub *"Seguir Viendo"*, Modo *"Pantalla Negra / Solo Audio"*, Buscador Universal con voz y catálogo *"¿Dónde ver?"*, Código QR ISO nativo para conectar el móvil (`http://<IP-TV>:8765`), Botón Mi multi-pulsación (`1x / 2x / 3x`) y 4 Perfiles de Usuario instantáneos.
- **Galería de 6 Salvapantallas (`ClockActivity` + `ScreensaverCanvasView`):** Navegable con `◀ Izq` / `▶ Der` (*Reloj M3*, *Lluvia Matrix*, *Synthwave 80s*, *Estanque Koi*, *Noticias RSS y Clima en Vivo* y *Marco de Fotos*) respetando el filtro de Modo Noche.
- **Centro TV Interactivo y Telemetría:** CPU % + Temperatura °C en vivo, AdGuard DNS en 1 Clic, Previsión de 5 días + Selector de Ciudad, Aviso de 60s antes del apagado Sleep (`+15 min`), Selector Bluetooth con batería % + *Quiet Guard Nocturno*, Estudio Visual de Dock/Cristal/Cielo/Festivales, Inspector de Hardware/Códecs/Mando, Reloj Mundial y Gestor de Archivos/USB.

### 0A. 🚀 Fusión Integral con `CleanYourTV v3.5`, 36 Add-ons y 29 Temas (`v2.4.0`)
- **68 Clases Java Nativas en `com.gathin.tvhome`:**
  - **Modo Nocturno Cálido y Horario Silencioso (`nightModeOverlay` + `MaterialThemeHelper`):** Integración directa del add-on [`night-mode`](../addons/night-mode/README.md) con **4 niveles de filtro ámbar anti-luz azul** (*Desactivado*, *Suave 25%*, *Cálido 45%*, *Noche Profunda 65%*), activación automática entre las `22:00` y las `07:00` y límite opcional del volumen del televisor al `30%` de madrugada.
  - **Panel Rápido de Auriculares Bluetooth y Audio (`drawerBtnBluetooth`):** Integración directa de [`bluetooth-headphones`](../addons/bluetooth-headphones/README.md) y [`audio-Switch`](../addons/audio-Switch/README.md) para consultar el estado de auriculares Bluetooth A2DP/LE en vivo y abrir con un clic el emparejamiento Bluetooth o la salida de audio.
  - **Marcador de Uso de Streaming (`Streaming Scoreboard`):** Integración del add-on [`streaming-scoreboard`](../addons/streaming-scoreboard/README.md) + `LastOpened.java`: contabiliza cada apertura y el tiempo relativo desde la última sesión de tus plataformas de streaming, mostrando el podio en vivo dentro del Centro de Control y Clima (`dialog_fmtv_drawer.xml`) y en el menú contextual.
  - **Reloj a Pantalla Completa al pulsar `Atrás` (`ClockActivity` + `ClockScene` + `ClockDream`):** Al pulsar el botón `Atrás` en la pantalla principal (o el botón **`🕒 Reloj M3`** del Centro TV) se abre la actividad de reloj ambiental a pantalla completa con píldora tonal M3, reloj hablado en español, clima de Adra, calendario secundario (*Hebreo*, *Islámico*, *Persa* o *Chino*) y prevención de quemado OLED.
  - **Modo Juego HDMI (`GameDay` + `Inputs`):** Reconocimiento automático de consolas conectadas por HDMI, halo de enfoque neón `GameDay`, banner de detección y arranque directo.
  - **Fondo Atmosférico según el Clima (`WallpaperMood`), Pósters de Cine (`MoviePoster`), Sonido Ambiental (`AmbientSound`) y Efectos D-Pad (`SoundEffects`):** Tinte atmosférico del fondo según el clima real, rotación de pósters TMDB de películas, generador procedural de lluvia/chimenea/olas para el salvapantallas y clics acústicos `AudioTrack` de baja latencia al navegar con el mando.
  - **Control Parental con PIN (`PinLock` + `PinDialog`), Copias de Seguridad (`BackupManager`), Limpiador de Caché (`CacheCleaner`), Test de Velocidad (`SpeedTest`) y Notas en Pantalla (`NotesOverlay`):** Seguridad por PIN de 4 dígitos para apps/HDMI, exportación/importación JSON de todos los ajustes, limpieza de caché y prueba de velocidad de red integrada.
  - **Sincronización Completa del Ecosistema `CleanYourTV`:** Se incluyen los **29 temas oficiales** en [`themes/`](../themes/README.md), los **36 add-ons** en [`addons/`](../addons/README.md) y las herramientas de auditoría en [`tools/`](../tools/README.md).

### 0B. 🖼️ Motor de Carátulas Verificadas 1:1, Renderizador Doble Capa Apple TV+ y Ficha Interactiva (`v2.3.0`)
- **Correspondencia Exacta entre Recomendación y Póster Oficial (`FreeMyTvRepository.java`):**
  - **Películas:** Obtienen su póster oficial en proporción vertical `2:3` (`600x900bb`) y su sinopsis oficial en español desde `itunes.apple.com/es/rss/topmovies`.
  - **Series:** Obtienen su póster oficial verificado de `TVMaze API`, con refresco en segundo plano.
  - **Caché Direccionada por Contenido (`cacheFileName(Pick)` en `fmtv_cards_v3`):** Cada archivo de caché combina el ID con un hash determinista de `título + URL`, garantizando que al cambiar el Top de películas nunca se reutilice una carátula anterior.
- **Renderizador Cinemático de Doble Capa estilo Apple TV+ (`decodeScaledCard`):**
  - **Capa 1 (Fondo Atmosférico):** Textura suavizada y saturada (`48×27` con *box-blur* de 2 pasadas) generada desde el propio póster, acompañada de un *scrim* direccional para asegurar contraste ≥ 4.5:1 (`ui-ux-pro-max`).
  - **Capa 2 (Póster 2:3 Sin Recortar):** Dibuja el póster vertical completo a la derecha con esquinas redondeadas, sombra suave y borde especular, evitando cortar rostros o títulos originales.
- **Modal Interactivo de Ficha de Recomendación (`dialog_pick_details.xml` & `showPickDetailsDialog`):**
  - Al pulsar `OK` sobre cualquier recomendación se muestra el póster 2:3 completo, plataforma, valoración (`★ 8.8` / `Top #1 ES`), año, género, sinopsis completa en español y botones para **`▶ Abrir en [Plataforma]`**, **`🎬 Tráiler`** y **`↻ Otra sugerencia`**. Mantener pulsado `OK` abre directamente la plataforma en un paso.

### 1. 🎯 Ingeniería de Movimiento y Rendimiento GPU (`v2.2.0` – `v2.4.0`)
- **Curva de Enfoque `EASE_OUT_EMIL` (`cubic-bezier(0.23, 1, 0.32, 1)`) sin FBO Thrashing (`AppAdapter.java`):**
  - El cambio de foco del mando a distancia utiliza una instancia estática compartida `PathInterpolator(0.23f, 1f, 0.32f, 1f)` (`170 ms` de entrada y `130 ms` de salida) sin invocar `.withLayer()` en cada transición, evitando la creación/destrucción de buffers de textura GPU en procesadores de TV con memoria compartida.
- **Microinteracción de Pulsación en el Mando (`scale(0.97f)`):**
  - Al mantener pulsado el botón central `OK` (`KEYCODE_DPAD_CENTER` / `ENTER`), la tarjeta enfocada responde con una compresión física a `0.97f` en `95 ms` y vuelve a su escala activa (`1.12f`) al soltar.
- **Popovers Conscientes del Origen y Visibilidad Completa sin Recortes (`showAnchoredGlassPopup`, `dropIn` y `popup_inputs.xml`):**
  - Los menús emergentes calculan su punto de pivote (`setPivotX` / `setPivotY`) sobre el elemento que los invocó y emergen desde `scale(0.95f)` en `180 ms`, con contenedor `ScrollView` y ajuste automático dentro del área segura de `540dp`.
- **Apertura del Centro TV con Curva `vaul` (`EASE_DRAWER_EMIL`):**
  - El panel `dialog_fmtv_drawer.xml` abre con `PathInterpolator(0.32f, 0.72f, 0f, 1f)` (`210 ms`, `scale 0.96f → 1.0f`).

### 2. 🎬 Cartelera de Tendencias `Free My TV` (`Explorar` · `Películas` · `Series` · `En directo`)
- **Ubicación:** Integrada entre la cabecera superior y el estante inferior (*Dock*), aprovechando el espacio central de la pantalla con 3 tarjetas cinematográficas:
  - **Tarjeta 0 (Izquierda, proporción `2.1x`):** Destacado principal panorámico.
  - **Tarjetas 1 y 2 (Derecha, proporción `1.0x` cada una):** Recomendaciones secundarias.
- **Adaptación Inteligente Multitelevisor:**
  - El launcher reasigna automáticamente la insignia superior izquierda de cada tarjeta y la aplicación que se abre al pulsar `OK` según las apps instaladas en cada TV (`MiTV-MSSP2` o `MiTV-MSSP3`).

### 3. 🌤️ Motor Meteorológico y Ciclo Solar en Adra, Almería
- **Coordenadas preconfiguradas:** **Adra, Almería, España (`lat=36.7496`, `lon=-3.0206`)** mediante `Open-Meteo`.
- **Indicadores en Tiempo Real:**
  - **Línea de estado en cabecera:** `☁️ Adra, Almería 21°C · Nublado (Máx 23° / Mín 16°) · RAM 927 MB libres (51%) · AdGuard DNS activo`.
  - **Píldora interactiva en la barra de pestañas:** `☁️ Adra 21°C · Centro TV`.
- **Tema `Ciclo Solar Automático` (`preset:solar`) + `WallpaperMood`:**
  - Calcula la posición del sol respecto a la hora real de amanecer (`sunrise`) y atardecer (`sunset`) en Adra y adapta la atmósfera visual.

### 4. 🎛️ Centro de Control y Clima (`dialog_fmtv_drawer.xml` v2.4.0)
Al pulsar sobre el botón **`☁️ Adra °C · Centro TV`** se abre el panel central con:
1. **Reloj en palabras en español (`MaterialThemeHelper.getSpanishSpokenTime()`)** (*"Las nueve y media de la noche"*).
2. **Tarjeta de Clima en Directo (Izquierda):** Temperatura gigante, condición meteorológica, máxima y mínima, hora de amanecer y atardecer en Adra y previsión hora a hora para las próximas 6 horas.
3. **Tarjeta de Diagnóstico Xiaomi TV + Streaming Scoreboard (Derecha):** Memoria RAM libre en MB y porcentaje, almacenamiento disponible en GB, verificación en vivo del escudo **AdGuard DNS**, modelo del televisor y **Marcador de Uso de Streaming (`📊 Uso Streaming`)**.
4. **Barra de Botones de Acción Rápida (`v2.4.0`):** `🚀 Liberar RAM`, `🌙 Filtro Noche`, `🎧 Audio BT`, `🕒 Reloj M3`, `📺 Entradas HDMI`, `📦 Todas las apps` y `Cerrar`.

---

## 💾 Respaldo del Estado Original del Televisor #2 (`MiTV-MSSP3` / `machuca`)

Todos los archivos de respaldo inicial tomados del segundo televisor (`192.168.68.57`) antes de optimizarlo están guardados en [`backup/machuca_192.168.68.57/`](../backup/machuca_192.168.68.57/):
- [`getprop.txt`](../backup/machuca_192.168.68.57/getprop.txt)
- [`packages_enabled.txt`](../backup/machuca_192.168.68.57/packages_enabled.txt)
- [`packages_disabled.txt`](../backup/machuca_192.168.68.57/packages_disabled.txt)
- [`packages_thirdparty.txt`](../backup/machuca_192.168.68.57/packages_thirdparty.txt)
- [`settings_global.txt`](../backup/machuca_192.168.68.57/settings_global.txt), [`settings_secure.txt`](../backup/machuca_192.168.68.57/settings_secure.txt), [`settings_system.txt`](../backup/machuca_192.168.68.57/settings_system.txt)
