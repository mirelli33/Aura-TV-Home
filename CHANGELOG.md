# 📋 Historial de Versiones (`CHANGELOG.md`) — Aura TV Home

Registro completo de versiones, cambios arquitectónicos, mejoras de diseño y soporte de televisores Xiaomi en el proyecto **Aura TV Home** (anteriormente *Gathin TV Home*, paquete interno compatible `com.gathin.tvhome`).

---

## 🏷️ Versión 3.1.4 (`v3.1.4`) — Etiquetas de Versión 100 % Dinámicas en Toda la Interfaz
**Fecha:** 18 de diciembre de 2026

- **✨ Versión Dinámica Automática (`MaterialThemeHelper`, `ScreensaverCanvasView`, `companion.html`, `PhoneMainActivity`):** Sustituido el texto fijo `"Aura TV Home v2.8"` de la barra de estado principal y salvapantallas por lectura en tiempo real de `OtaUpdater.getInstalledVersionName(ctx)`, de modo que la pantalla principal del televisor, el Centro TV, el panel web `:8765` y la app móvil reflejen siempre la versión exacta instalada.

---

## 🛠️ Versión 3.1.3 (`v3.1.3`) — Corrección de Inflado XML en `release` (R8) + Verificación en Hardware Real
**Fecha:** 18 de diciembre de 2026

- **🐛 Corregido Crash de Pantalla Negra al Inflar `AudioVisualizerView` (`NowPlayingMonitor.java`, `AuraLayoutEngine.java`, `proguard-rules.pro`):** Añadidos constructores estándar `(Context, AttributeSet)` y `(Context, AttributeSet, int)` en `AudioVisualizerView` y `BauhausShapesView`, junto con regla explícita `-keep public class * extends android.view.View` para que R8 nunca elimine constructores XML en compilaciones `release`.
- **✅ Validado en Vivo sobre Xiaomi TV (`MiTV-MSSP2` · Android TV 9):** Arranque instantáneo sin errores en `logcat`, 530 MB de RAM libre y servidor `:8765` operativo con `Token QR` activo por defecto.

---

## 🔑 Versión 3.1.2 (`v3.1.2`) — Continuidad de Firma Criptográfica `v2.x` → `v3.x` para Actualización OTA Directa
**Fecha:** 17 de diciembre de 2026

- **✅ Compatibilidad 100 % de Firma en Actualizaciones OTA (`launcher/app/debug.keystore`):** Unificada la firma `release` local y de GitHub Actions con el certificado original SHA-256 (`0fcf3d98...`) empleado en `v2.8.0` y `v2.9.0`, permitiendo actualizar en 1 clic encima de cualquier instalación previa sin desinstalar ni perder datos (`INSTALL_FAILED_UPDATE_INCOMPATIBLE` resuelto).

---

## 🔐 Versión 3.1.1 (`v3.1.1`) — Soporte OTA en 1 Clic para Repositorios GitHub Privados
**Fecha:** 17 de diciembre de 2026

- **🔑 OTA Autenticado con Token de Solo Lectura (`OtaUpdater.java`):** Permite cambiar `mirelli33/Aura-TV-Home` a **modo Privado** manteniendo el botón **`🔄 Actualizar TV`** operativo al 100 %. Soporta *Fine-Grained Personal Access Tokens* con permiso exclusivo `Contents: Read-only`, descarga de assets privados vía API (`Accept: application/octet-stream`) y gestión manual de redirecciones `302` hacia `objects.githubusercontent.com` sin filtrar la cabecera `Authorization`.
- **📱 Configuración Remota sin Mando (`PhoneCompanionServer`, `companion.html`, `PhoneMainActivity`):** Nueva casilla de contraseña en **TV Aura** y en el panel web `:8765` (`cmd=set_github_pat` / `cmd=clear_github_pat`) que guarda el token en almacenamiento privado de la TV y solo expone su máscara (`github_pat_••••XXXX`).

---

## 🚀 Versión 3.1.0 (`v3.1.0`) — Motor Multi-Layout (4 Diseños), Carpetas de Apps, *Now Playing* 22 FPS y Debloat Studio Multi-Marca
**Fecha:** 15 de diciembre de 2026

- **📐 Motor Multi-Layout (`AuraLayoutEngine.java`):** Selector en vivo de **4 disposiciones de pantalla** (*`🎬 Cinema Hero`*, *`🎠 Carousel Showcase`*, *`🍱 Modular Bento Grid`* y *`🏛️ Zen Bauhaus Minimal`*) controlable desde Centro TV, Menú de Ajustes, app móvil **TV Aura** y panel web `:8765` (`/api/layouts`, `cmd=set_layout`). Los diseños minimalistas omiten automáticamente las peticiones de cartelera para ahorrar RAM en equipos de `1 GB`.
- **📁 Carpetas y Categorías de Aplicaciones (`AuraFoldersManager.java`):** Barra horizontal interactiva de carpetas sobre el estante principal, auto-agrupación inteligente en 1 clic (*Streaming · TDT y Directo · Juegos · Utilidades*), opción contextual *"📁 Añadir a Carpeta..."* al mantener pulsado `OK` y API completa `/api/folders`.
- **🎵 Píldora *Now Playing* y Visualizador Reactivo a 22 FPS (`NowPlayingMonitor.java`):** Lectura de reproducción activa (`MediaSessionManager` / `AudioManager`) y vista `AudioVisualizerView` de 5 barras sin asignaciones de memoria por frame (`0 %` CPU en reposo).
- **🧹 Asistente Visual de Debloat Multi-Marca (`MultiBrandDebloater.java`):** Detección automática de fabricante (**Xiaomi, Google TV/Chromecast, TCL, Sony BRAVIA, Philips, Hisense**), inspección en tiempo real de paquetes instalados, creación automática de puntos de restauración JSON y comandos estrictamente reversibles `pm disable-user --user 0`.

---

## 🛡️ Versión 3.0.0 (`v3.0.0`) — `Aura Lock` (PIN + `Screen Time`), Seguridad `:8765` por Defecto, Sideloader APK y Soporte USB
**Fecha:** 15 de diciembre de 2026

- **🔒 Control Parental Local `Aura Lock` & `Screen Time` (`AuraLockManager.java`):** Bloqueo de aplicaciones, Ajustes y Sideloader mediante **PIN de 4 a 6 dígitos (SHA-256 + salt aleatorio + verificación en tiempo constante)** con teclado D-Pad 10-foot, protección en segundo plano en `HomeKeyService` y panel diario de **Tiempo de Pantalla (`UsageStatsManager`)** con límites parentales.
- **🔐 Blindaje del Servidor `:8765` (`PhoneCompanionServer.java`):** Autenticación **`X-Aura-Token` activada por defecto** para todos los endpoints de escritura, nuevo flujo de **emparejamiento en 1 clic en pantalla del TV (`POST /api/pair`)** y política CORS restringida a orígenes LAN privados RFC-1918 contra ataques CSRF.
- **📦 Sideloader Remoto de APKs en Streaming (`POST /api/install-apk` + `UpdateFileProvider.java`):** Envío e instalación de paquetes `.apk` (`<= 80 MB`) desde **TV Aura** o cualquier navegador web mediante streaming directo a disco en bloques de `8 KB` (cero impacto en heap RAM) con verificación de cabecera mágica `PK\x03\x04`.
- **🔌 Detección Dinámica de USB y Salvaguardas Multi-Marca (`FirmwareHandoverHelper.java`):** Aparición inmediata de apps al montar memorias USB (`ACTION_EXTERNAL_APPLICATIONS_AVAILABLE`), guía *Home Chooser*, protección de perfiles secundarios Google TV en Skyworth/Coocaa y fallback nativo de reposo/sleep.

---

## ⚡ Versión 2.9.1 (`v2.9.1`) — Saneamiento de Privacidad, Firma OTA Determinista y Optimización de Fondos HD
**Fecha:** 15 de diciembre de 2026

- **🔑 Firma `release` Consistente Local ↔ GitHub Actions:** Configuración de `signingConfigs.release` con soporte para `AURA_KEYSTORE_BASE64` en GitHub Secrets y keystore compartido del repositorio para eliminar errores `INSTALL_FAILED_UPDATE_INCOMPATIBLE` al actualizar vía OTA.
- **🧹 Privacidad en Scripts y Clientes:** Extraídas direcciones MAC e IPs privadas de `build-and-install.ps1`, `restore.ps1`, `SmartTvFeatures.java` y `PhoneMainActivity.java`, añadiendo soporte para `devices.local.json` (ignorado por Git) con plantilla `devices.example.json`.
- **🖼️ Compresión de Fondos HD Offline (`-1.5 MB`) + Soporte WebP:** Optimización sin pérdida perceptual de `assets/themes/*` y soporte nativo `.webp` / `.jpg` / `.png` en `ThemeGallery.getBundledAssetPath`.

---

## 🚀 Versión 2.9.0 (`v2.9.0`) — Motor de Fondos HD Offline + Tema Oficial **Marc Márquez #93 · MotoGP** + Pulido Visual 10-Foot y TV Aura
**Fecha:** 29 de noviembre de 2026

- **🖼️ Corrección Integral del Cambio de Fondo de Pantalla al Elegir Tema:**
  - Los **26 fondos HD oficiales** (incluyendo el nuevo tema **Marc Márquez #93**) ahora van empaquetados offline dentro del APK (`assets/themes/`) para aplicarse al instante sin depender de descargas externas ni fallos silenciosos.
  - Nueva capa dedicada de fondo con `CENTER_CROP` (sin deformar fotos verticales) y **crossfade suave de 350 ms**, sustituyendo el scrim opaco `#heroScrim` que ocultaba los fondos por una viñeta direccional equilibrada.
  - Separación de la paleta Material You (`m3_color_palette`) respecto al archivo de fondo para que cada tema conserve sus colores de acento, `WeakReference` a la actividad viva tras `recreate()` y anulación automática de `WallpaperPlayer` heredado (`CHOICE_NONE`).
- **🏍️ Nuevo Tema Oficial `Marc Márquez #93 · MotoGP` (37 Temas HD):** Fondo cinematográfico 16:9 nocturno en circuito con superbike #93 rojo/carbono y nueva paleta Material You `PRESET_RACING` (carmesí + obsidiana + halo de foco).
- **🎨 Pulido UI 10-Foot y Rendimiento:**
  - Corregido el contraste blanco sobre blanco en todos los botones enfocados de modales y Control Hub (`SmartTvFeatures` y `dialog_fmtv_drawer.xml`).
  - Miniaturas HD reales con caché `LruCache` en la Galería Visual y en *"Mis Fotos"*, botón **"🎲 Sorpréndeme"**, acceso directo desde Ajustes del Launcher, píldoras superiores tintadas dinámicamente, transición suave de color en `GlassView`, base ahumada en `DockDecoration` sobre fondos claros, salvapantallas sincronizado (`ClockScene`) y renderizado sin asignaciones por frame en `ScreensaverCanvasView`.
- **📱 Paridad en TV Aura (App Móvil + Web PWA `:8765`):** Soporte de autenticación **Token QR (`X-Aura-Token`)**, galería categorizada completa de 37 temas con muestras de color, control deslizante de atenuación (*Dimmer* `0%–70%`), botón de tema aleatorio y sincronización en vivo del Look Sheet sin borrar fondos HD.

---

## 🚀 Versión 2.8.0 (`v2.8.0`) — Rebranding Completo a **Aura TV Home** + Ecosistema Unificado **TV Aura**
**Fecha:** 28 de noviembre de 2026

- **✨ Nueva Identidad Oficial `Aura TV Home`:** Actualizado el nombre visible de la aplicación (`app_name = Aura TV Home`), Centro de Control TV, ticker de salvapantallas, mensajes del actualizador OTA, API `/api/status` y `/api/diagnostics`, panel web `:8765` (`companion.html`), *User-Agent* HTTP, documentación (`README.md`, `docs/`, `llms.txt`, `docs/index.html`), scripts PowerShell (`build-and-install.ps1`, `publish-to-github.ps1`) y workflow CI/CD (`.github/workflows/ci.yml`).
- **📦 Artefactos y OTA Actualizados (`AuraTVHome-v2.8.0.apk` / `AuraTVHome-release.apk`):** El motor `OtaUpdater.java` prioriza `backup/AuraTVHome-<tag>.apk` y `AuraTVHome-release.apk` (manteniendo compatibilidad hacia atrás con versiones previas) y `UpdateFileProvider` sirve `AuraTVHome-update.apk`.
- **🔒 Cero Pérdida de Datos:** Se conserva el `applicationId` interno (`com.gathin.tvhome` y `com.gathin.tvcompanion`) para que la actualización sobre `v2.7.0` sea 100% transparente y conserve todos tus temas, botón Mi, perfiles y permisos OTA.

---

## 🚀 Versión 2.7.0 (`v2.7.0`) — Galería Visual de 36 Temas en la TV + Botón Mi Universal + Actualizador OTA desde GitHub
**Fecha:** 28 de noviembre de 2026

### 0. 🔄 Actualizador OTA Directo desde GitHub sin PC (`OtaUpdater.java` + `UpdateFileProvider.java`)
- **Botón `🔄 Actualizar TV` en la propia televisión:** Disponible en **Centro TV**, **Ajustes del Launcher** y remotamente desde **TV Aura** (`cmd=check_update`).
- **Comprobación y descarga en 1 clic (`mirelli33/Launcher-TV`):** Consulta la última versión publicada en GitHub, compara por semver contra la versión instalada, muestra las notas de la release y descarga el APK con progreso en vivo priorizando el APK firmado con clave consistente en `main/backup/GathinTVHome-<tag>.apk` (con fallback a `GathinTVHome-release.apk`).
- **Instalación nativa sin dependencias externas:** Usa un `ContentProvider` mínimo de solo lectura (`UpdateFileProvider`) + `REQUEST_INSTALL_PACKAGES` (preconcedido automáticamente en `build-and-install.ps1`) para abrir directamente el instalador nativo de Android TV sin necesidad de ordenador ni ADB.

### 1. 🎨 Galería Visual de Temas Integrada en la Televisión (`ThemeGallery.java`)
- **Selector Visual 10-Foot UI con 36 Temas + Mis Fotos:** Accesible directamente con el mando desde **Centro TV → `🎨 Galería de Temas`**, manteniendo pulsado `OK` en cualquier app, en Ajustes y desde **TV Aura** (app móvil y panel web `:8765`).
- **Tarjetas 16:9 con Vista Previa Real en Vivo:** Renderiza una miniatura vectorial de cada tema (degradado real, barra Dock, número de columnas, estilo de enfoque `glass`/`rim`/`halo` e insignia `✓ ACTIVO`) con pestañas filtrables: **✨ Todos (36)** · **🎨 Material You (7)** · **🖼️ CleanYourTV (26)** · **🎉 Festivales (3)** · **📷 Mis Fotos**.
- **Descarga Bajo Demanda de Fondos HD Reales:** Al aplicar cualquiera de los temas oficiales con arte HD (*Ambient Glass, Cinematic, Glass Gallery, Aurora, Aerial, Twilight, Storm, Red Rain, Ruska, Nature Calm, Ridgelines, Scenes, Stockholm, Sweden, Christmas, Istanbul, Retro, Blocky, Weeb, Halloween, Diwali, Dussehra*), el launcher aplica al instante su paleta + diseño y descarga automáticamente en segundo plano su fondo HD oficial desde GitHub (`themes/<tema>/...`), guardándolo en caché en la TV sin inflar el APK (`<700 KB`).
- **Integración Total con TV Aura (`:8765` + App Android):** Nuevos endpoints `GET /api/themes`, `cmd=theme_gallery` y `cmd=apply_theme&id=<tema>` para aplicar cualquiera de los 36 temas en 1 toque desde el móvil o PC.

### 2. 🎮 Botón Mi (`keyCode 192` · `1x / 2x / 3x`) Asignable a CUALQUIER App Instalada (`SmartTvFeatures.java`)
- **Selector Universal de Cualquier App Instalada (`showAnyAppPickerDialog`):** Dentro de **Centro TV → `🎮 Botón Mi`**, ahora cada nivel de pulsación (**`1x`**, **`2x`** y **`3x`**) incluye el botón **`📱 Elegir CUALQUIER App instalada...`** que despliega una cuadrícula de 3 columnas con **todas las aplicaciones instaladas en el televisor** (Android TV y sideloaded, ordenadas A→Z con icono real), no limitado a Live TV ni a accesos fijos.
- **Atajo Rápido en Pantalla Principal y en TV Aura:** Mantener pulsado **`OK`** sobre cualquier icono del inicio asigna inmediatamente esa app al botón **Mi (`1x`)** (y ofrece acceso directo al configurador `1x/2x/3x`). En **TV Aura** (app móvil) basta **mantener pulsado** cualquier app instalada (o pulsar **`🎯`** en el panel web `:8765`) para asignarla al botón **Mi** remotamente (`cmd=set_mi_key`).

---

## 🚀 Versión 2.6.0 (`v2.6.0`) — App Móvil **TV Aura**, Auditoría Real + `NetCheck`, Look Sheet Remoto, mDNS y Web PWA *"On-Air"*
**Fecha:** 28 de noviembre de 2026

### 1. 🐛 Correcciones Críticas Detectadas tras Auditar `cleanyourtv-website`
- **Overrides reales en `Config.java`:** `Config.load()` ahora lee desde `SharedPreferences` los cambios hechos en la TV o desde TV Aura para `columns` (`4–8`), `glass_style` (`glass`/`rim`/`halo`), `dock_glass`, `single_row`, `sky_intensity` y `festival` (`halloween`/`diwali`/`dussehra`), limpiándolos automáticamente en `syncThemeChoices()` cuando se empuja un tema externo.
- **Rollback seguro de Private DNS (`MaterialThemeHelper.java`):** Desactivar AdGuard DNS vuelve a `opportunistic` (en lugar de `off`) para evitar falsos *"Sin internet"* en Android TV.
- **Resolución unificada de paquetes de streaming (`resolveInstalledPackage`):** Unifica automáticamente variantes de Movistar Plus+ (`es.plus.yomvi` / `com.movistarplus.androidtv`), Max (`com.wbd.stream` / `com.hbo_android_tv`), RTVE Play (`com.rtve.androidtv` / `com.rtve.play`) y YouTube/SmartTube en TV, móvil y web.
- **Enlaces corregidos en `README.md`:** Actualizados los enlaces hacia las carpetas reales de `addons/` (`brightness`, `quiet-hours`, `headphones`, `scoreboard`).

### 2. 📱 Rebranding y Evolución de la App Móvil a **TV Aura (`TVAura-v2.6.0.apk`)** + Panel Web *"On-Air"* (`:8765`)
- **Descubrimiento Zero-Config mDNS / NSD (`_tvaura._tcp.`):** `PhoneCompanionServer` anuncia el televisor vía `NsdManager` y **TV Aura** lo descubre automáticamente sin escanear 254 IPs (manteniendo escaneo rápido como respaldo).
- **Look Sheet Remoto + Subida de Wallpaper + Watchdog de 90s (`/api/config`, `/api/confirm`, `/api/wallpaper`):** Cambia columnas (`4–8`), estilos de cristal/dock, cielo solar, festivales y **sube cualquier foto del teléfono o navegador como fondo de pantalla de la TV**, con reversión automática a los 90 s si no confirmas.
- **Apps Dinámicas (`/api/apps`) + Backup/Restore JSON (`/api/backup`, `/api/restore`) + Diagnóstico Sanitizado (`/api/diagnostics`):** Carga en tiempo real las apps realmente instaladas en tu televisor, permite guardar y restaurar copias JSON (*Save a copy*) y compartir diagnósticos sin IPs ni tokens.
- **Panel Web *"On-Air"* en [`launcher/app/src/main/assets/companion.html`](launcher/app/src/main/assets/companion.html):** Barra SMPTE `.stripe`, indicador `● ON AIR`, grid 2×2 de telemetría, 3 pestañas (*Mando · Estado/NetCheck · Look Sheet/Apps*), feedback `aria-live`, atajos de teclado en PC/Mac (Flechas + Enter + Esc) y bloqueo opcional por **Token QR** (`X-Aura-Token`).

### 3. 🛡️ Auditoría Real de Paquetes, `NetCheck` DNS y Seguridad ADB (`TvPrivacyAudit.java`)
- **Auditoría real (*Plan First* + Post-OTA):** Reemplaza el plan estático de `/api/status` por inspección real vía `PackageManager` (Anuncios, Telemetría Xiaomi/Alphonso/Statistic, Bloatware, PatchWall/MiTV+, Tus apps), mostrando alerta visual si una OTA reactiva paquetes.
- **Test Activo `NetCheck` (`/api/netcheck` e Inspector TV):** Comprueba servidores de control (Cloudflare/Wikipedia) para evitar falsos positivos offline y prueba en vivo el bloqueo DNS de `Alphonso ACR`, `Xiaomi Telemetry`, `MIUI Tracking`, `Google TV Ads` y `Samsung ACR`.
- **Semáforo de Seguridad ADB (`:5555` / `ro.adb.secure`):** Detecta si el puerto ADB Wi-Fi sigue expuesto en la red local e incluye acceso directo a los ajustes de privacidad para **eliminar el Advertising ID**.

### 4. 💻 Scripts, Showcase Web Estático y `llms.txt`
- **`build-and-install.ps1`:** Subred local dinámica, parámetros `-DebloatXiaomi` (con backup automático previo), `-DisablePrivateDns` (`opportunistic`) y `-CheckAdbSecurity`, verificación de conectividad DNS y copia de `GathinTVHome-v2.6.0.apk` + `TVAura-v2.6.0.apk`.
- **`restore.ps1`:** Selección automática de copia de respaldo por `ro.product.device` (`volver` / `machuca` o backup `pre_debloat_*` más reciente).
- **Web Estática [`docs/index.html`](docs/index.html) + [`llms.txt`](llms.txt):** Landing *"On-Air"* con comparativa interactiva **Before/After**, explorador filtrable con copia de comandos PowerShell y resumen estructurado `llms.txt`.

---

## 🚀 Versión 2.5.0 (`v2.5.0`) — Suite Smart TV (tvOS-Launcher + CleanYourTV v3.5), Galería Multi-Salvapantallas y Optimización GPU Mali
**Fecha:** 28 de noviembre de 2026

### 1. 🎨 Diseño UI/UX, Micro-interacciones y Rendimiento GPU Mali (`GlassView`, `MaterialThemeHelper`, `MainActivity`)
- **Eliminación de título duplicado en la Tarjeta Hero (`pickCard0`):** El título principal se muestra únicamente dentro del renderizado editorial de doble capa; debajo aparece un subtítulo limpio y la pista contextual (`"Pulsa OK para ficha y tráiler · Mantén OK para abrir en [Plataforma]"`).
- **Optimización de Overdraw y FBO en GPUs Mali (`MiTV-MSSP2` 720p y `MiTV-MSSP3` 1080p):**
  - `GlassView` pasa de `LAYER_TYPE_HARDWARE` fijo a `LAYER_TYPE_NONE` (aceleración nativa por `RenderNode` sin realojos de FBO).
  - `SkyView` se oculta con `View.GONE` (y omite `sky.update()`) cuando `sky_intensity == 0`.
  - Caché en memoria de fondo renderizado en `MaterialThemeHelper.renderWallpaperBitmap()` para evitar regeneraciones en cada refresco.
- **Transiciones Atmosféricas y Micro-interacciones Homogéneas:**
  - Al enfocar `pickCard0..2`, el fondo ambiental usa `transitionAmbient(accentColor)` con fundido suave en lugar de salto brusco.
  - Todos los botones y tarjetas interactivas de `dialog_fmtv_drawer.xml` y `dialog_pick_details.xml` incorporan `springScale(1.045f)` al enfocar y compresión táctil `0.97f` al pulsar `OK`.
- **Mapeo D-Pad Proporcional (`2.1 : 1.0 : 1.0`) con Memoria de Columna (`lastBillboardDockCol`):** Subir desde el Dock (5 columnas) hacia la Cartelera y volver a bajar regresa exactamente a la columna original esperada.
- **Legibilidad 10-Foot UI y Tinte Dinámico Material You:** Filas de menús emergentes ampliadas de `28dp / 13.5sp` a `36dp / 14.5sp`; las pestañas y píldoras de cabecera se tiñen dinámicamente con `palette.primaryAccent` del tema activo.

### 2. 🚀 Funciones Estrella Portadas de `tvOS-Launcher` (`SmartTvFeatures.java`, `io.nayuki.qrcodegen`)
- **🗂️ Selector Visual de Apps Recientes y Cierre Real (`showRecentAppsDialog`):** Mazo horizontal de tarjetas con indicador de RAM y CPU/Temperatura en vivo; pulsar `▲ Arriba` desliza y cierra el proceso individualmente (`killSingleApp`) o **"Cerrar todas y liberar RAM"**.
- **🎬 Hub *"Seguir Viendo"* (`showContinueWatchingDialog`):** Acceso directo en 1 clic a tus plataformas activas (Netflix, Movistar Plus+, Max, Prime Video, Disney+, SkyShowtime, YouTube, DAZN, RTVE Play, Stremio, Kodi) ordenadas por última sesión.
- **🌑 Modo *"Pantalla Negra / Solo Audio"* (`showBlackoutOverlay`):** Apaga visualmente el panel (`#000000` puro + brillo mínimo) sin cortar el sonido de música/YouTube/HDMI-CEC; cualquier tecla despierta al instante.
- **🔎 Buscador Universal con Voz y *"¿Dónde ver?"* (`showUniversalSearchDialog`):** Filtra apps instaladas en tiempo real, consulta catálogo online en español (películas/series) y permite dictado por voz o búsqueda en YouTube TV.
- **📲 Código QR Nativo en Pantalla (`QrCode` + `showCompanionQrDialog`):** Genera nativamente el código QR ISO de `http://<IP-TV>:8765` sin dependencias externas ni internet para emparejar el mando móvil al instante.
- **🎮 Remapeador Multi-Pulsación del Botón Mi (`1x / 2x / 3x`) (`handleMultiTapMiKey` + `showButtonMapperDialog`):** Configura 3 acciones distintas para 1, 2 o 3 pulsaciones seguidas del botón **Mi (`keyCode 192`)** (por defecto: `1x` Movistar Plus+, `2x` Apps Recientes, `3x` Pantalla Negra Solo Audio).
- **👤 Perfiles de Usuario Instantáneos (`showProfileSwitcherDialog`):** 4 perfiles rápidos (*Salón Principal*, *Cine Noche*, *Deportes y Directo*, *Infantil y Series*) que adaptan al instante el tema Material 3, el filtro nocturno y la pestaña de Cartelera.

### 3. 🧩 Código Oculto Activado + Integración Nativa de Add-ons (`ScreensaverCanvasView.java`, `ClockActivity.java`, `MainActivity.java`)
- **🌡️ Monitor de CPU % y Temperatura Térmica °C en Vivo (`MaterialThemeHelper.getCpuAndTempSummary()`):** Visible en la cabecera, Centro TV, Recientes, Inspector TV y App Móvil (`PhoneCompanionServer` + `PhoneMainActivity`).
- **🎨 Estudio Visual de Temas, Dock, Cristal, Cielo Astronómico y Festivales (`showThemeAndFestivalDialog`):** Selector integrado de anillo de enfoque (`glass` / `rim` / `halo`), Dock (`dock_glass` / sólido / `single_row` estilo Apple TV), Cielo Solar en tiempo real (`SkyView`) y skins festivos animados (**Halloween**, **Diwali**, **Dussehra**).
- **🖼️ Galería Multi-Salvapantallas en `ClockActivity` (`ScreensaverCanvasView.java`):** Cambia en vivo con `◀ Izq` / `▶ Der` entre **6 modos** respetando el filtro de Modo Noche:
  1. `🕒 Reloj Material 3 Clásico`
  2. `💻 Lluvia Matrix (Digital Rain)`
  3. `🌆 Synthwave 80s (Neon Dream)`
  4. `🐟 Estanque de Peces Koi`
  5. `📰 Noticias y Clima en Vivo` (RSS en español)
  6. `🖼️ Marco de Fotos (Photo Prints)` (efecto Ken Burns sobre tus fotos/fondos)
- **🔍 Inspector de Hardware, Códecs y Probador de Mando (`showTvInspectorDialog`):** Muestra resolución real, Hz, HDR/Dolby Vision, decodificadores hardware (**HEVC 10-bit, VP9, AV1, Dolby AC3/E-AC3**), temperatura CPU y probador en vivo de `keyCode`/`scanCode`.
- **🛡️ Tarjetas Interactivas en el Centro TV (`dialog_fmtv_drawer.xml`):**
  - **AdGuard DNS en 1 Clic:** Pulsa `OK` en la línea DNS para activar/desactivar `dns.adguard-dns.com` al instante (con concesión automática de `WRITE_SECURE_SETTINGS` en `build-and-install.ps1`).
  - **Previsión Meteorológica de 5 Días + Selector de Ciudad (`showWeatherForecastDialog`):** Pulsa `OK` en la tarjeta del clima para ver 5 días y cambiar entre Adra, Almería, Granada, Málaga, Madrid, Barcelona, Sevilla o Valencia.
  - **Aviso Flotante de 60s antes de Apagar (`showSleepWarningDialog`):** 1 minuto antes de expirar el temporizador Sleep aparece un aviso con botones **`+15 min`** y **`Cancelar`**.
  - **Auriculares Bluetooth con Batería % + *Quiet Guard Nocturno* (`showBluetoothQuickDialog` + `btQuietReceiver`):** Lista dispositivos emparejados con nivel de batería y silencia automáticamente el altavoz de la TV si se desconectan los auriculares de noche.
  - **Reloj Mundial y Gestor de Archivos/USB (`showWorldClockDialog`, `openFileManager`)** + **App Móvil Companion `v2.5.0`** (`GathinTVPhone-v2.5.0.apk` + panel web `:8765`) actualizada con controles remotos para Recientes, Seguir Viendo, Solo Audio, Perfiles, AdGuard DNS, Inspector TV y telemetría CPU/Temperatura.

---

## 🚀 Versión 2.4.0 (`v2.4.0`) — Fusión Integral CleanYourTV v3.5 + 36 Add-ons + 29 Temas + Funciones Avanzadas de Sala de Estar
**Fecha:** 15 de noviembre de 2026

### 1. Integración Completa del Motor `CleanYourTV v3.5` (38 Nuevas Clases Java + 22 Clases Actualizadas + 26 Idiomas)
- **🕰️ Salvapantallas en Vivo (`ClockActivity` + `ClockScene` + `ClockDream`) y Atajo con Botón `Atrás` (`back_opens_clock`):**
  - Nueva `ClockActivity` que permite activar el reloj ambiental, la frase de la hora hablada en español y el clima en vivo de Adra con solo pulsar **`Atrás` (`Back`)** en la pantalla de inicio, tras `10 minutos` de inactividad (`home_idle_clock_minutes`) o desde el botón **`🕰️ Reloj`** del Centro de Control.
  - Incluye físicas mejoradas de protección OLED (*burn-in drift*), soporte para estilos de reloj (`default`, `swiss` con segundero continuo, `word` de palabras iluminadas y `flip` de láminas divididas), fecha lunar opcional y fotos de fondo con pie de foto (`wallpaper_captions`).
- **🌅 Fondos con Estado de Ánimo Solar (`WallpaperMood`) y Pies de Foto (`WallpaperCaptions`):**
  - El reproductor de fondos (`WallpaperPlayer`) calcula ahora el amanecer y atardecer astronómicos reales (`Sun` / `WallpaperMood`) según las coordenadas configuradas (**Adra `36.7496, -3.0206`**) y rota automáticamente entre colecciones de imágenes de `morning`, `day`, `evening` y `night`.
- **🏟️ Panel Deportivo en Vivo (`GameDay`) + F1 (`RaceWeekend`) bajo el Reloj:**
  - Integración nativa de `GameDay.java` en `MainActivity`, que combina el calendario de Fórmula 1 (`race_calendar`) con marcadores y cuentas atrás de equipos deportivos (`addons/game-day/`) rotando con indicador de páginas (`racePager`).
- **🔌 Plegado Inteligente de Entradas HDMI (`InputFold` + `InputNames` + `InputSources` + `CoocaaSources` + `InputsRequestActivity`):**
  - Con `inputs_connected_only = true`, el menú **Entradas** muestra en primer plano únicamente los puertos HDMI con dispositivos conectados o activos por HDMI-CEC (limpiando nombres redundantes con `InputNames`), agrupando el resto bajo **"Más entradas"**.
  - Añade `InputsRequestActivity` para capturar el botón físico `Source / Input` del mando cuando `handle_view_inputs` está activo.
- **🚀 Abrir App al Encender o Despertar la TV (`OpenOnStart` + `LaunchActions` + `ServiceRepair`):**
  - Nuevo selector **"Abrir al iniciar"** en `LauncherSettingsActivity` para arrancar directamente en **Inicio** o en tu plataforma favorita (p. ej. Movistar Plus+ o TDTChannels) tras encender el televisor, con espera inteligente de red Wi-Fi (`open_on_start_network_wait`) y auto-reparación de servicios de accesibilidad (`ServiceRepair`).
- **🎨 Nuevas Opciones de Diseño, Rendimiento y Accesibilidad en Ajustes (`LauncherSettingsActivity`):**
  - Selector de **Idioma de la aplicación** (`LauncherLocale` con 26 idiomas incluidos Español de España y Catalán), **Formato de hora** (`ClockFormat`: sistema / 12h / 24h), **Disposición en una sola fila horizontal** (`single_row`), **Píldora VPN independiente** (`vpn_pill` + `VpnBadge`), **Botones superiores de solo icono** (`icon_only_buttons`), **Color de estado Wi-Fi** (`wifi_status_color`), **Resplandor de iconos** (`app_glow` / `glow_style`), **Calendario Lunar** (`Lunar.java`) y festivales animados (**Halloween** con `BatFlightView`, `JackOLanternDrawable`, `SpookyIconDrawable` y **Diwali** con `PetalShowerView`, `DiyaDrawable`).
  - Liberación inteligente de memoria (`MemoryTrimPolicy`) y refresco diferencial de iconos (`TileRefresh` + `ChangedPackages`) para mantener **0% jank** al volver de apps pesadas.

### 2. Mejoras de Add-ons Integradas Nativamente en el Launcher (`MaterialThemeHelper` + `dialog_fmtv_drawer.xml` + `MainActivity`)
- **🌙 Modo Noche Cálido + Volumen Nocturno Silencioso (`nightModeOverlay` + `drawerBtnNightMode`):**
  - Inspirado en los add-ons `night-mode` y `quiet-hours`: aplica un filtro ámbar cálido de baja fatiga visual (`2700K`) con tres modos (**Desactivado · Automático 22:00–07:00 · Activado**) y limita suavemente el volumen nocturno si supera el 35%.
- **🎧 Acceso Rápido y Estado de Auriculares Bluetooth (`drawerBtnBluetooth`):**
  - Inspirado en el add-on `headphones`: detecta en tiempo real si hay auriculares o barras de sonido Bluetooth A2DP/LE Audio conectados (mostrando su nombre en el botón `🎧 [Nombre]`) y abre con un clic el panel Bluetooth del televisor.
- **📊 Marcador Semanal de Uso de Streaming (`drawerScoreboardText`):**
  - Inspirado en el add-on `scoreboard`: calcula mediante `UsageStatsManager` las horas semanales de uso en tus plataformas de streaming instaladas y muestra el Top 3 directamente en el **Centro de Control y Clima**.
- **📦 Sincronización Completa del Ecosistema `CleanYourTV v3.5`:**
  - Incluidos los **29 temas oficiales** en `themes/`, los **36 add-ons modulares** en `addons/` y las herramientas actualizadas en `tools/`, junto con **40 suites de tests unitarios** verificados con JUnit 4.
- **🔘 Activación de Nuevos Botones en la Barra Superior y Despliegue Dual (`config.xml`, `activity_main.xml`, `MaterialThemeHelper.java`, `build-and-install.ps1`):**
  - Activados por defecto en `config.xml` el nuevo botón de **Biblioteca de Aplicaciones (`library_button = true`, `ic_apps_pill`)** y el botón directo de **Ajustes del Launcher (`launcher_settings_button = true`, `ic_home_settings_pill`)** en la barra superior de inicio.
  - Ampliado `trendingHeaderTitle` a `234dp` (`18.5sp`) en `activity_main.xml` para mostrar **"Deportes y TV en directo"** íntegro sin truncado (`...`), e incorporado indicador activo `v2.4 CleanYourTV` + estado de audio Bluetooth en la línea de estado superior sin solapar la fecha (`DOMINGO 15 DE NOVIEMBRE`).
  - Mejorado `build-and-install.ps1` con descubrimiento instantáneo por tabla ARP (MAC) y puerto `8765`, copia automática de `GathinTVHome-v2.4.0.apk` y `GathinTVPhone-v2.4.0.apk` a `backup/`, concesión automática de `GET_USAGE_STATS` para el marcador de streaming y reinicio limpio (`am force-stop` + `am start`) tras instalar en ambos televisores Xiaomi (`MiTV-MSSP2` en `.71` y `MiTV-MSSP3` en `.56`).
- **📱 Mejoras de Navegación, Trackpad de Gestos y Control Total en la App Móvil (`PhoneMainActivity.java`, `PhoneCompanionServer.java`, `MainActivity.java`):**
  - **Corrección 100% del desplazamiento Izquierda / Derecha (`LEFT` / `RIGHT`):** `MainActivity.onTileVerticalKey()`, los filtros/tarjetas de la Cartelera y el nuevo despachador `MainActivity.handleCompanionKey()` resuelven explícitamente el cambio de foco horizontal (`focusTile` + `focusSearch(FOCUS_LEFT / FOCUS_RIGHT)`) y enrutan eventos al diálogo o ventana emergente activa (`Centro TV`, `Ficha de Cartelera`, `Cajón de Apps`, `Entradas HDMI`), garantizando que las flechas `◀ Izq` y `▶ Der` funcionen en cualquier sección del launcher.
  - **Auto-Repetición al Mantener Pulsado (*Hold-to-Repeat*) y Pulsación Larga en `● OK`:** Mantener pulsado `◀`, `▶`, `▲`, `▼` o `Vol +/-` en la app móvil desplaza el foco continuamente cada `165 ms` con respuesta háptica; mantener pulsado `● OK` abre el menú contextual (`LONG_OK`) del icono o tarjeta enfocada en la TV.
  - **Nuevo Panel Táctil de Gestos (*Swipe Trackpad M3*):** Superficie táctil dedicada en la app móvil para deslizar en 4 direcciones (`◀ ▶ ▲ ▼`), tocar (`OK`) o mantener pulsado (`Menú`).
  - **Descubrimiento Multi-TV en Vivo + Barra de Accesos Rápidos TV + Control de Cartelera y Buscador YouTube TV:** Escaneo automático de todos los televisores Xiaomi activos en la red creando píldoras de cambio en 1 toque (`🟢 MiTV-MSSP2 (.71)`, `🟢 MiTV-MSSP3 (.56)`), barra visual de progreso de RAM, botones directos para abrir **`✨ Centro TV`**, **`⊞ Cajón Apps`**, **`🔌 HDMI / TV`**, **`⏱️ Sleep Timer`** y **`🔇 Silenciar`**, selector remoto de pestañas de la Cartelera (`Explorar`, `Películas`, `Series`, `Deportes`, `↻ Rotar`) y buscador directo en **YouTube TV**.

---

## 🎨 Versión 2.3.3 (`v2.3.3`) — Encuadre Geométrico 100% Redondeado de Miniaturas y Visibilidad Total de la Ventana del Clima
**Fecha:** 5 de noviembre de 2026

### Corrección de Encuadre de Miniaturas y Ventana/Píldora del Tiempo (`activity_main.xml`, `dialog_fmtv_drawer.xml`, `MainActivity.java`, `FreeMyTvRepository.java`)
- **🖼️ Recorte por Contorno Redondeado Exacto (`applyRoundedClip` + `scaleType="centerCrop"`):**
  - Se ha añadido un `ViewOutlineProvider` con `setClipToOutline(true)` y radio interno exacto de `14dp` (concordante con el borde exterior de `16dp` de `@drawable/fmtv_card_frame` menos los `2dp` de padding) a `pickImg0`, `pickImg1`, `pickImg2` y `pickDetailPoster`, eliminando por completo las 4 esquinas rectangulares del bitmap que sobresalían sobre el marco redondeado.
  - Se ha sustituido `android:scaleType="fitXY"` por `android:scaleType="centerCrop"` en `activity_main.xml` y ahora `bindTrendingPicks()` utiliza las dimensiones reales medidas de cada vista (`getWidth()` / `getHeight()`, con fallback exacto `404×132dp` y `190×132dp`), erradicando cualquier estiramiento horizontal o deformación de proporción en pósters y textos.
  - En `FreeMyTvRepository.decodeScaledCard()` y `drawEditorialLeftColumn()`, los pósters verticales utilizan una caja geométrica fija `2:3` (`0.675f`) y las tarjetas compactas (`pickCard1` y `pickCard2`) ajustan el ancho máximo de las píldoras de plataforma (`● SKYSHOWTIME`, `● MOVISTAR PLUS+`) y valoración (`★ 8.7 · 2024`) con margen de seguridad e indicador central de tipo/género (`SERIE` / `PELÍCULA`), evitando cualquier solapamiento con el póster.
- **🌤️ Corrección Integral de la Ventana del Clima y Centro de Control (`dialog_fmtv_drawer.xml`):**
  - **Eliminación del corte inferior en la tarjeta derecha (`ESTADO DEL TELEVISOR XIAOMI`):** La columna derecha tenía `android:layout_height="match_parent"` dentro de un `LinearLayout` horizontal `wrap_content`, lo que limitaba su altura a la de la tarjeta izquierda y cortaba por la mitad las líneas de **AdGuard DNS** y **Botón Mi del mando**. Ahora ambas tarjetas usan `android:layout_height="wrap_content"` con `android:minHeight="186dp"` simétrico.
  - **Previsión por horas completa sin recorte (`drawerWeatherHourly`):** Pasa de `singleLine="true"` a `maxLines="2"`, mostrando las 6 próximas horas completas de Adra sin truncarse al final.
  - **Cabecera compacta de una sola línea y `ScrollView` de seguridad:** El reloj hablado en español (`drawerSpokenClock`) y los 4 botones de acción rápida se mantienen en una sola línea limpia, envueltos en un `ScrollView` sin rebote.
- **🧭 Navegación de Pestañas sin Desplazamiento ni Recorte de la Píldora del Tiempo (`activity_main.xml`):**
  - La fila de cabecera de tendencias (`trendingHeaderTitle`, pestañas `Explorar` / `Películas` / `Series` / `En directo`, `↻ Cambiar` y `btnDrawerHub`) incorpora ahora `clipChildren="false"`, `clipToPadding="false"` y un ancho fijo de `196dp` para `trendingHeaderTitle`. Así, al desplazarse con el mando entre pestañas (cuyos títulos cambian de longitud entre *"Para esta noche"* y *"Deportes y TV en directo"*), la píldora del tiempo (`🌙 Adra 17°C · Centro TV`) permanece 100% fija en su sitio y nunca se recorta al escalar (`1.05f`).

---

## ⚡ Versión 2.3.2 (`v2.3.2`) — Optimización Ultra-Low-Latency de D-Pad, Volumen y Decodificación Asíncrona de Carátulas
**Fecha:** 5 de noviembre de 2026

### Corrección de Bloqueos al Mover el Cursor y Subir/Bajar Volumen (`FreeMyTvRepository.java`, `MainActivity.java`, `AppAdapter.java`, `HomeKeyService.java`, `build-and-install.ps1`)
- **🧵 Decodificación y Renderizado 100% Asíncronos Fuera del Hilo Principal (`FreeMyTvRepository.getCardBitmap` y `getPosterBitmap`):**
  - En `v2.3.0`/`v2.3.1`, cuando una carátula existía en disco pero aún no estaba en memoria RAM (`cardBitmaps`), `decodeScaledCard()` y `createBlurredBackdrop()` (con doble *box-blur* y conversión de píxeles) se ejecutaban síncronamente en el hilo UI al cambiar de pestaña (`Explorar`, `Películas`, `Series`, `En directo`), bloqueando el hilo principal entre `120 ms` y `300 ms` por tarjeta.
  - Ahora `getCardBitmap()` y `getPosterBitmap()` devuelven instantáneamente en `<1 ms` si no está en caché RAM y delegan toda lectura de disco, `BitmapFactory.decodeFile` y *box-blur* al pool de hilos en segundo plano (`executor`) con deduplicación (`pendingCardDecodes`) y límite de memoria (`RGB_565`).
- **⏱️ Debounce de `45 ms` al Desplazar el Cursor por las Pestañas (`MainActivity.setUpTrendingBillboard`):**
  - Mover el cursor rápidamente con el mando sobre `Explorar` → `Películas` → `Series` → `En directo` ya no dispara 4 reconstrucciones consecutivas de carátulas, sino que espera `45 ms` a que el cursor se detenga en la pestaña deseada.
- **🔊 Eliminación de Latencia Global en Teclas de Volumen y D-Pad (`HomeKeyService.java`, `MainActivity.handleSettingsKey`, `build-and-install.ps1`):**
  - Se desactiva por defecto la interceptación global de eventos de teclado mediante `AccessibilityService` (`flagRequestFilterKeyEvents` en `accessibility_enabled=0`), ya que en Android TV 9 (`MiTV-MSSP2` / `MiTV-MSSP3`) obligaba a `InputDispatcher` a esperar una llamada IPC en cada pulsación de volumen (`KEYCODE_VOLUME_UP` / `DOWN`) y flechas del mando.
  - `MainActivity.handleSettingsKey()` y `HomeKeyService.onKeyEvent()` incorporan un *fast-path* (`switch`) que devuelve `false` en tiempo constante `O(1)` para teclas de dirección, `OK`, `Back` y `Volumen`, manteniendo intacto el botón **Mi (`keyCode 192`)** hacia Movistar Plus+.
- **🎯 Escalado Ligero por `ViewPropertyAnimator` y Cero Sombras Dinámicas en Vivo (`MainActivity.springScale` y `AppAdapter.java`):**
  - Sustitución de la creación de objetos `SpringAnimation` en cada paso del cursor y eliminación de `setElevation()` / `translationZ` dinámicos durante el foco, reduciendo la regeneración de sombras vectoriales en GPUs `Mali-470` y `Mali-G31`.

---

## 🛠️ Versión 2.3.1 (`v2.3.1`) — Visibilidad Completa y Scroll en Menús Contextuales al Mantener `OK`
**Fecha:** 4 de noviembre de 2026

### Corrección de Menús Emergentes (`popup_inputs.xml`, `item_input.xml` y `MainActivity.java`)
- **📜 Contenedor `ScrollView` y Altura Adaptativa a Pantalla (`popup_inputs.xml`, `showAnchoredGlassPopup`, `dropIn`):**
  - Se ha envuelto la lista de opciones (`@+id/rows`) dentro de un `ScrollView` vertical sin rebote y se ha limitado dinámicamente la altura máxima (`popup.setHeight(Math.min(measuredHeight, maxH))`) respetando el margen seguro de `16dp` en resoluciones `720p` y `1080p` (`540dp` de alto en Android TV).
  - Calcula automáticamente la coordenada `Y` óptima (debajo, encima o centrada dentro de los límites de pantalla) para garantizar que el borde inferior del panel de cristal (`@drawable/glass_panel`) y las últimas opciones del menú nunca queden recortadas fuera de la pantalla.
- **📐 Filas Compactas de Alta Densidad y Navegación D-Pad Contenida (`addMenuTextRow`, `addSeparator`):**
  - Las filas de texto de los menús contextuales (`showTileMenu`, `showSettingsMenu` y submenús) utilizan una altura compacta de `28dp`, tipografía `13.5sp` con truncado limpio (`ellipsize="end"`) y separadores de `3dp`, permitiendo visualizar las **16 opciones + 4 separadores (`486dp` en total)** de una sola vez en pantallas de `540dp`.
  - Se bloquea el escape accidental del foco con el D-Pad en el primer y último elemento del menú (`DPAD_UP` / `DPAD_DOWN` / `DPAD_LEFT` / `DPAD_RIGHT`).

---

## 🎬 Versión 2.3.0 (`v2.3.0`) — Motor de Carátulas Verificadas + Renderizador Doble Capa Apple TV+ + Ficha Interactiva & `ui-ux-pro-max`
**Fecha:** 3 de noviembre de 2026

### Corrección Integral de Miniaturas y Caché (`FreeMyTvRepository.java` + `FreeMyTvRepositoryTest.java`)
- **🖼️ Correspondencia Exacta 1:1 entre Recomendación y Carátula Oficial:**
  - Sustitución de todas las URLs numéricas estáticas de TVMaze que causaban que películas y series (*Dune: Parte Dos*, *Querer*, *La Casa del Dragón*, *DAZN*, etc.) mostraran miniaturas de otras series no relacionadas.
  - Todas las películas cargan ahora sus pósters oficiales verificados en alta resolución (`600x900bb` vertical 2:3) desde el catálogo de **Apple iTunes España** y todas las series utilizan sus pósters oficiales verificados de **TVMaze API**, con refresco dinámico en segundo plano.
- **🔒 Caché en Disco Direccionada por Contenido (`cacheFileName(Pick)` en `fmtv_cards_v3`):**
  - El nombre de archivo en disco incluye el `id` único más un hash determinista de `title | imageUrl`, eliminando para siempre la colisión de `itunes_m_0.jpg` cuando cambiaba el Top de películas y limpiando automáticamente la carpeta antigua `fmtv_cards`.
- **🍎 Renderizador Cinemático de Doble Capa estilo Apple TV+ (`decodeScaledCard`):**
  - **Capa 1 (Fondo Atmosférico):** Textura suavizada y saturada (`48×27` con *box-blur* de 2 pasadas) extraída del propio póster + *scrim* direccional tonal para contraste ≥ 4.5:1.
  - **Capa 2 (Póster Oficial 2:3 Sin Recortar):** Dibuja el póster vertical completo a la derecha con esquinas redondeadas, sombra suave y borde especular de `1px`, evitando cortar caras o logotipos originales.
  - **Tarjetas Broadcast en Vivo (`renderLiveBroadcastCard`):** Las recomendaciones de `En directo` (*DAZN*, *RTVE Play*, *TDTChannels*, *Movistar Plus+*) renderizan una tarjeta de estudio televisivo con anillos vectoriales, insignia `● EN DIRECTO` y el icono oficial instalado en el televisor.

### Nuevas Funciones y Diseño (`apple-design`, `emil-design-eng`, `impeccable`, `ui-ux-pro-max`)
- **📋 Modal Interactivo de Ficha de Recomendación (`dialog_pick_details.xml` & `showPickDetailsDialog`):**
  - Al pulsar `OK` sobre cualquier tarjeta de recomendación se abre su ficha completa con el póster 2:3 sin recortar, plataforma, valoración (`★ 8.8` / `Top #1 ES`), año, género, **sinopsis completa en español** y 3 acciones directas:
    - **`▶ Ver en [Plataforma]`**: Abre directamente la app de streaming instalada (también accesible manteniendo pulsado `OK` desde la pantalla de inicio).
    - **`🎬 Ver Tráiler`**: Busca y reproduce el tráiler en español en YouTube TV / SmartTube.
    - **`↻ Otra sugerencia`**: Rota las recomendaciones en tiempo real sin salir de la ficha.
- **🔄 Botón Rápido `↻ Cambiar` en la Cabecera de Cartelera (`btnRotatePicks`):**
  - Permite rotar inmediatamente las 3 recomendaciones de la pestaña activa con un solo clic del mando y entrada escalonada (*stagger* de `42 ms` con `EASE_OUT_EMIL`).
- **🎯 Físicas `SpringAnimation` Interrumpibles y Anillo de Foco `ui-ux-pro-max` (`fmtv_card_frame.xml`):**
  - Movimiento con muelles críticamente amortiguados (`SpringForce.STIFFNESS_MEDIUM`, `DAMPING_RATIO_NO_BOUNCY`), respuesta táctil `scale(0.97f)` al pulsar `OK` y doble halo de enfoque de alto contraste para visión a 3 metros en paneles OLED/LED.

---

## 🎯 Versión 2.2.0 (`v2.2.0`) — Emil Kowalski Design Engineering + Origin-Aware Popovers + GPU Performance
**Fecha:** 28 de octubre de 2026

### Mejoras de Ingeniería de Diseño y Rendimiento (`emil-design-eng`, `improve-animations`, `animation-performance`)
- **⚡ Interpolador Estático Compartido `EASE_OUT_EMIL` y Eliminación de FBO Thrashing (`AppAdapter.java`):**
  - Sustitución de `new DecelerateInterpolator(1.5f)` y `.withLayer()` en cada cambio de foco del mando por una instancia única estática `PathInterpolator(0.23f, 1f, 0.32f, 1f)` (`170 ms` al enfocar, `130 ms` al desenfocar).
  - Evita la asignación y destrucción continua de *Hardware Layers* (FBOs) durante el desplazamiento rápido por el Dock en GPUs de gama de entrada (`Mali-470` en `MiTV-MSSP2` y `Mali-G31` en `MiTV-MSSP3`).
- **🎮 Respuesta Táctil en el Mando a Distancia (`scale(0.97f)` en `KEYCODE_DPAD_CENTER`):**
  - Al pulsar `OK` / `Enter` (`ACTION_DOWN`), la tarjeta del Dock se comprime instantáneamente a `0.97f` (`95 ms`) y se restaura a `1.12f` al soltar o cancelar, aportando una sensación física inmediata.
  - Respeta automáticamente la preferencia **Reducir movimiento (`reducedMotion`)** en la aparición de etiquetas de iconos.
- **🧭 Menús Contextuales Conscientes del Origen (*Origin-Aware Popovers* en `MainActivity.java`):**
  - `showAnchoredGlassPopup()` calcula dinámicamente `pivotX` y `pivotY` apuntando al icono o botón de origen que abrió el menú y ejecuta una entrada de `165 ms` desde `scale(0.95f)` con `EASE_OUT_EMIL`.
- **🎛️ Animación de Apertura del Centro TV con Curva `vaul` (`EASE_DRAWER_EMIL`):**
  - `showFmtvDrawerDialog()` incorpora la curva `cubic-bezier(0.32, 0.72, 0, 1)` (`210 ms`, `scale 0.96f → 1.0f`, `translationY 10dp → 0dp`).
- **🎬 Micro-transición entre Pestañas de Cartelera (`selectTrendingTab`):**
  - Al cambiar entre `Explorar`, `Películas`, `Series` y `En directo`, las 3 tarjetas de cartelera realizan un fundido cruzado sincronizado de `140 ms` (`alpha 0.35f → 1.0f` y `translationY 6dp → 0dp`).

---

## 🚀 Versión 2.1.0 (`v2.1.0`) — Edición Multitelevisor + Pestaña "En Directo" + Salvapantallas Clima
**Fecha:** 27 de octubre de 2026

### Nuevas Funciones y Mejoras de Diseño
- **📺 Nueva 4.ª Pestaña `En directo` en la Cartelera (`TAB_LIVE`):**
  - Añadida junto a `Explorar`, `Películas` y `Series` para ofrecer acceso directo visual a emisiones en vivo: **Deportes en directo (LALIGA / Champions / F1 en DAZN / Movistar+)**, **La 1, Teledeporte y Cine en directo (RTVE Play)** y **Canales TDT en abierto (`TDTChannels` / `Pluto TV` / `Atresplayer`)**.
- **🧠 Detección Inteligente de Plataformas por Modelo de Televisor (`FreeMyTvRepository`):**
  - El motor comprueba en tiempo real qué aplicaciones están instaladas en cada televisor concreto (`MiTV-MSSP2` vs `MiTV-MSSP3`) y adapta automáticamente la insignia (`● MOVISTAR PLUS+`, `● MAX`, `● SKYSHOWTIME`, `● TDTCHANNELS`, etc.) y la app de destino al pulsar `OK`.
- **☁️ Píldora Meteorológica Interactiva en Vivo (`☁️ Adra 21°C · Centro TV`):**
  - El botón del Centro de Control muestra en tiempo real el icono del cielo y la temperatura actual en **Adra, Almería** sin tener que abrir el panel.
- **🌙 Salvapantallas Ambiental Mejorado (`ClockDream` v2.1):**
  - Muestra la hora digital en píldora tonal M3, la fecha, el **reloj hablado en español** (*"Las diez menos cuarto de la noche"*) y el **clima actual + amanecer/atardecer en Adra**.
- **🔍 Despliegue Automático Multitelevisor (`build-and-install.ps1`):**
  - Escanea automáticamente los televisores Xiaomi activos en la red (`192.168.68.79` y `192.168.68.57`), desinstala launchers pesados (`Dispatch`) y despliega la actualización.

---

## 🌟 Versión 2.0.0 (`v2.0.0`) — Fusión `Free My TV` + `Material Design 3` (Adra Weather & Xiaomi MiTV-MSSP3)
**Fecha:** 27 de octubre de 2026

### Nuevas Funciones y Rediseño Visual
- **🎬 Cartelera de Tendencias ("Para esta mañana / tarde / noche"):**
  - Inspirada en `free-my-tv`, con 3 tarjetas en pantalla (1 tarjeta panorámica principal + 2 secundarias) renderizadas en formato `RGB_565` con caché en disco y memoria.
  - Combina el **Top Películas en España (iTunes ES RSS)** con un catálogo curado de plataformas de streaming en España.
  - Conmutable al instante desde el menú contextual (manteniendo pulsado `OK`) para alternar entre la vista con Cartelera (`v2.0`) y la vista clásica de solo estante (`v1.0`).
- **🌤️ Clima en Directo y Ciclo Solar para Adra, Almería (`Open-Meteo`):**
  - Integración meteorológica sin necesidad de claves API para **Adra, Almería (`lat=36.7496, lon=-3.0206`)**: temperatura actual, estado del cielo, máxima/mínima diaria, hora exacta de amanecer y atardecer y previsión de 6 horas.
  - **Nuevo Tema `Ciclo Solar Automático` (`preset:solar`):** Cambia automáticamente la paleta Material You según el día, el atardecer y la noche en Adra.
- **🎛️ Centro de Control y Clima (`dialog_fmtv_drawer.xml`):**
  - Incluye el **Reloj en palabras en español**, tarjeta detallada del clima en Adra, estado en vivo del televisor Xiaomi (RAM libre, almacenamiento interno, escudo AdGuard DNS, botón Mi) y accesos rápidos (`🚀 Liberar RAM`, `📺 Entradas HDMI`, `📦 Todas las apps`).
- **📺 Soporte y Optimización del 2.º Televisor Xiaomi (`MiTV-MSSP3` / `machuca` — `192.168.68.57`):**
  - Copia de seguridad inicial completa en `backup/machuca_192.168.68.57/`.
  - Desinstalación de `com.spauldhaliwal.dispatch` y desactivación de bloatware, aumentando la memoria RAM libre de **83 MB** a **927 MB libres (51%)**.

---

## 🎨 Versión 1.0.0 (`v1.0.0`) — Material Design 3 Android TV Launcher (Xiaomi MiTV-MSSP2 Edition)
**Fecha:** 21 de octubre de 2026

### Características Iniciales
- **Diseño Material Design 3 (Material You):**
  - Bandeja principal (*Dock*) tonal con radio `30dp`, tarjetas *squircle* de `20dp` y anillo de enfoque animado por muelles (`GlassView`).
  - **6 temas Material You procedurales (`RGB_565` de 1 sola capa a 60 FPS):** *Lavanda e Índigo*, *Aurora Esmeralda*, *Océano Abisal*, *Atardecer Cálido*, *Bosque Nocturno* y *Negro Puro OLED*, más soporte de fotos personalizadas y atenuador (*Dimmer* `0%–65%`).
- **Optimización Anti-Lag en `MiTV-MSSP2` (`volver` — `192.168.68.75` / `.79`):**
  - Caché estático en RAM (`ConcurrentHashMap`) en `AppAdapter.java`, reduciendo el tiempo de respuesta del botón `Home` de `1850ms` a `<16ms` y eliminando el 45.77% de fotogramas con jank.
- **Utilidades Inteligentes desde el Mando (Menú manteniendo pulsado `OK`):**
  - Liberador de memoria RAM y cierre forzado de aplicaciones bloqueadas.
  - Mapeo del botón físico **Mi / PatchWall (`keyCode 192`)** a **Movistar Plus+** mediante `HomeKeyService`.
  - Temporizador de apagado (*Sleep Timer* de 15 a 120 min) y salvapantallas `ClockDream`.
  - Bloqueador de publicidad y telemetría a nivel de sistema con **AdGuard DNS (`dns.adguard-dns.com`)**.
