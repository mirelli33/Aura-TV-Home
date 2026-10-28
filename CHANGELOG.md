# 📋 Historial de Versiones (`CHANGELOG.md`) — Gathin TV Home

Registro completo de versiones, cambios arquitectónicos, mejoras de diseño y soporte de televisores Xiaomi en el proyecto **Gathin TV Home (`com.gathin.tvhome`)**.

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
