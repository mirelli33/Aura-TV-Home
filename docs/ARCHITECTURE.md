# 🏗️ Arquitectura Técnica y Motor Material Design 3 + CleanYourTV v3.5 + Free My TV (`com.gathin.tvhome` v2.4.0)

Este documento detalla la arquitectura interna de **Gathin TV Home v2.4.0**, que combina el motor gráfico **Material Design 3 (Material You)**, la cartelera de tendencias con renderizado doble capa estilo Apple TV+ y el motor meteorológico/solar de **`free-my-tv`** con las **68 clases Java del motor `CleanYourTV v3.5`** y sus add-ons integrados, optimizado específicamente para procesadores Amlogic / MediaTek de televisores Xiaomi (`MiTV-MSSP2` y `MiTV-MSSP3`, 1.5 GB – 2 GB de RAM).

---

## 1. Diagrama de Componentes (`v2.4.0`)

```mermaid
flowchart TD
    subgraph UI["Capa de Interfaz (Material Design 3 + Free My TV + CleanYourTV v3.5)"]
        MA["MainActivity.java\n• Cabecera + Clima + Reloj/Calendario Secundario\n• Cartelera Tendencias Apple TV+ (4 pestañas)\n• Centro TV (RAM, Clima, Filtro Noche, Audio BT, Scoreboard)\n• Estante Dock + Rejilla + Modo Juego HDMI\n• Overlay Filtro Nocturno (nightModeOverlay)"]
        AA["AppAdapter.java\n(Grid & Dock RecyclerView + Curva EASE_OUT_EMIL + Badges)"]
        DD["DockDecoration.java\n(Superficie Tonal M3 Surface Container + GameDay)"]
        GV["GlassView.java\n(Anillo de Foco M3 + Halo Tonal / Neón GameDay)"]
        CA["ClockActivity.java + ClockDream.java + ClockScene.java\n(Reloj Pantalla Completa + Salvapantallas M3 + Audio Ambiental)"]
        LSA["LauncherSettingsActivity.java\n(Ajustes en TV + Selector de Tema M3)"]
    end

    subgraph Engine["Motores Material You, Clima, Tendencias y CleanYourTV v3.5"]
        FMTV["FreeMyTvRepository.java\n• Clima en vivo Adra, Almería (Open-Meteo)\n• Top Cine España (iTunes ES) + Series (TVMaze)\n• Renderizador Doble Capa Apple TV+ (RGB_565)"]
        MTH["MaterialThemeHelper.java\n• 7 Paletas M3 (incl. Ciclo Solar Automático)\n• Filtro Nocturno Ámbar (4 niveles + Horario Silencioso)\n• Panel Rápido Bluetooth Audio & Salida Sonido\n• Marcador de Uso Streaming (Scoreboard)\n• Reloj hablado en español + Optimizador RAM"]
        CYTV["Módulos CleanYourTV v3.5\n• WallpaperMood / MoviePoster / AmbientSound / SoundEffects\n• GameDay / Inputs /HdmiSwitchService / CecMonitor\n• PinLock / BackupManager / CacheCleaner / SpeedTest\n• SecondaryCalendar / LunarCalendar / UiFont / ClockFormat"]
        CFG["Config.java\n(Preferencias y Configuración XML completa v3.5)"]
    end

    subgraph Services["Servicios de Sistema y Mando Xiaomi"]
        HKS["HomeKeyService.java\n(AccessibilityService: Botón Home, Botón Mi keyCode 192, Long-Press Inputs)"]
        IKS["InputKeyService.java\n(AccessibilityService: Selector HDMI Directo)"]
        BR["BootReceiver.java\n(Auto-arranque en el encendido del TV)"]
    end

    MA --> AA
    MA --> DD
    MA --> GV
    MA --> CA
    MA --> MTH
    MA --> FMTV
    MA --> CYTV
    MTH --> FMTV
    LSA --> MTH
    HKS --> MTH
    AA --> CFG
```

---

## 2. Módulos Principales en `app/src/main/java/com/gathin/tvhome/` (68 Clases Java)

| Archivo / Familia | Responsabilidad Principal |
| :--- | :--- |
| [`MainActivity.java`](../launcher/app/src/main/java/com/gathin/tvhome/MainActivity.java) | Actividad principal (`HOME`). Gestiona la cabecera, la **Cartelera de Tendencias Apple TV+** (`Explorar`, `Películas`, `Series`, `En directo`), el **Centro de Control y Clima (`dialog_fmtv_drawer.xml`)**, el **Filtro Nocturno (`nightModeOverlay`)**, el **Modo Juego HDMI (`GameDay`)**, el estante *Dock* M3 y todos los menús contextuales. |
| [`FreeMyTvRepository.java`](../launcher/app/src/main/java/com/gathin/tvhome/FreeMyTvRepository.java) | Motor asíncrono sin claves API externas: descarga y cachea el clima y ciclo solar de **Adra, Almería** (`Open-Meteo`), combina el Top Películas de España (`iTunes ES`) y Series (`TVMaze`) con las plataformas instaladas y renderiza las tarjetas de doble capa en `Bitmap.Config.RGB_565`. |
| [`MaterialThemeHelper.java`](../launcher/app/src/main/java/com/gathin/tvhome/MaterialThemeHelper.java) | Motor de temas Material Design 3 (`preset:solar` de ciclo solar automático), renderizador `RGB_565`, reloj hablado en español, **Filtro Nocturno Ámbar + Horario Silencioso**, **Panel Rápido Bluetooth Audio**, **Marcador de Uso de Streaming (`Scoreboard`)**, optimizador de memoria RAM y mapeo del botón **Mi**. |
| [`AppAdapter.java`](../launcher/app/src/main/java/com/gathin/tvhome/AppAdapter.java) | Adaptador del `RecyclerView` con caché estático en memoria (`ConcurrentHashMap`), curva `EASE_OUT_EMIL`, insignias de notificaciones (`NotifListener`), etiquetas de estado y resaltado de la última app abierta. |
| [`ClockActivity.java`](../launcher/app/src/main/java/com/gathin/tvhome/ClockActivity.java), [`ClockDream.java`](../launcher/app/src/main/java/com/gathin/tvhome/ClockDream.java), [`ClockScene.java`](../launcher/app/src/main/java/com/gathin/tvhome/ClockScene.java) | Reloj ambiental a pantalla completa (lanzado con `Atrás` en Home o tras inactividad) y `DreamService` oficial con píldora tonal M3, reloj hablado en español, clima de Adra y desplazamiento anti-quemado. |
| [`GameDay.java`](../launcher/app/src/main/java/com/gathin/tvhome/GameDay.java), [`Inputs.java`](../launcher/app/src/main/java/com/gathin/tvhome/Inputs.java), [`HdmiSwitchService.java`](../launcher/app/src/main/java/com/gathin/tvhome/HdmiSwitchService.java) | Detección de entradas HDMI y consolas de videojuegos, halo de enfoque neón `GameDay` y conmutación directa de puertos HDMI/CEC. |
| [`WallpaperMood.java`](../launcher/app/src/main/java/com/gathin/tvhome/WallpaperMood.java), [`MoviePoster.java`](../launcher/app/src/main/java/com/gathin/tvhome/MoviePoster.java), [`AmbientSound.java`](../launcher/app/src/main/java/com/gathin/tvhome/AmbientSound.java), [`SoundEffects.java`](../launcher/app/src/main/java/com/gathin/tvhome/SoundEffects.java) | Tinte de fondo según el clima en vivo, pósters de cine TMDB como fondo de pantalla, audio ambiental relajante y efectos acústicos D-Pad por `AudioTrack`. |
| [`PinLock.java`](../launcher/app/src/main/java/com/gathin/tvhome/PinLock.java), [`BackupManager.java`](../launcher/app/src/main/java/com/gathin/tvhome/BackupManager.java), [`CacheCleaner.java`](../launcher/app/src/main/java/com/gathin/tvhome/CacheCleaner.java), [`SpeedTest.java`](../launcher/app/src/main/java/com/gathin/tvhome/SpeedTest.java) | Control parental por PIN de 4 dígitos, exportación/importación completa de ajustes en JSON, limpieza de caché y medidor de velocidad de red. |
| [`HomeKeyService.java`](../launcher/app/src/main/java/com/gathin/tvhome/HomeKeyService.java) | Servicio de accesibilidad ligero que intercepta el botón `Home`, la pulsación larga para entradas HDMI y el botón físico **Mi / PatchWall (`keyCode 192`)** del mando Xiaomi. |

---

## 3. Optimizaciones de Rendimiento Gráfico y Memoria (60 FPS en 1.5 GB – 2 GB RAM)

1. **Pre-renderizado en `RGB_565` (Fondos y Tarjetas de Tendencias):**
   - Tanto el fondo de pantalla Material You (`MaterialThemeHelper.renderWallpaperBitmap`) como las 3 tarjetas de la cartelera (`FreeMyTvRepository.getCardBitmap`) se decodifican y componen directamente sobre un `Bitmap` opaco `RGB_565` (2 bytes/píxel en lugar de 4 bytes/píxel), reduciendo a la mitad el ancho de banda de memoria de la GPU Mali.
2. **Caché de Doble Nivel (RAM + Disco Interno):**
   - Las portadas descargadas se guardan en `getCacheDir()/fmtv_cards_v3/*.jpg` direccionadas por hash de contenido y los bitmaps escalados se mantienen en un `ConcurrentHashMap` en memoria.
   - Los datos meteorológicos de Adra y la cartelera se persisten en `SharedPreferences` (`fmtv_m3_cache`), de modo que al encender el televisor la interfaz se muestra en **0 ms** sin esperar a la red.
3. **Filtro Nocturno de Cero Coste GPU (`nightModeOverlay`):**
   - El modo nocturno cálido utiliza una única vista `View` no enfocable con color ARGB precalculado sin shaders ni `RenderEffect`, manteniendo **60 FPS constantes** incluso en el modelo `MiTV-MSSP2` (1.5 GB RAM).
