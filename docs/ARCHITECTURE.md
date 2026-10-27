# 🏗️ Arquitectura Técnica y Motor Material Design 3 + Free My TV (`com.gathin.tvhome` v2.0)

Este documento detalla la arquitectura interna de **Gathin TV Home v2.0**, que combina el motor gráfico **Material Design 3 (Material You)** con la cartelera de tendencias y el motor meteorológico/solar de **`free-my-tv`**, optimizado específicamente para procesadores Amlogic / MediaTek de televisores Xiaomi (`MiTV-MSSP2` y `MiTV-MSSP3`, 1.5 GB – 2 GB de RAM).

---

## 1. Diagrama de Componentes (`v2.0.0`)

```mermaid
flowchart TD
    subgraph UI["Capa de Interfaz (Material Design 3 + Free My TV)"]
        MA["MainActivity.java\n• Cabecera + Estado M3\n• Cartelera Tendencias (3 tarjetas + 3 pestañas)\n• Cajón Clima Adra & Centro TV\n• Estante Dock + Rejilla"]
        AA["AppAdapter.java\n(Grid & Dock RecyclerView + Caché Estático)"]
        DD["DockDecoration.java\n(Superficie Tonal M3 Surface Container)"]
        GV["GlassView.java\n(Anillo de Foco M3 + Halo Tonal)"]
        CD["ClockDream.java\n(Salvapantallas M3 Tonal Pill Clock)"]
        LSA["LauncherSettingsActivity.java\n(Ajustes en TV)"]
    end

    subgraph Engine["Motores Material You, Clima y Tendencias"]
        FMTV["FreeMyTvRepository.java\n• Clima en vivo Adra, Almería (Open-Meteo)\n• Amanecer / Atardecer + Previsión 6h\n• Top Cine España (iTunes ES RSS) + Catálogo Streaming\n• Renderizador de Tarjetas RGB_565 + Caché Disco"]
        MTH["MaterialThemeHelper.java\n• 7 Paletas M3 (incl. Ciclo Solar Automático)\n• Renderizador RGB_565 + Dimmer\n• Reloj hablado en español\n• Optimizador RAM & Force-Stop\n• Temporizador Sleep & Estado AdGuard DNS"]
        CFG["Config.java\n(Preferencias y Configuración XML)"]
    end

    subgraph Services["Servicios de Sistema y Mando Xiaomi"]
        HKS["HomeKeyService.java\n(AccessibilityService: Botón Home & Botón Mi keyCode 192)"]
        IKS["InputKeyService.java\n(AccessibilityService: Selector HDMI)"]
    end

    MA --> AA
    MA --> DD
    MA --> GV
    MA --> MTH
    MA --> FMTV
    MTH --> FMTV
    LSA --> MTH
    HKS --> MTH
    AA --> CFG
```

---

## 2. Módulos Principales en `app/src/main/java/com/gathin/tvhome/`

| Archivo | Responsabilidad Principal |
| :--- | :--- |
| `MainActivity.java` | Actividad principal (`HOME`). Gestiona la cabecera, la **Cartelera de Tendencias Free My TV** (`Explorar`, `Películas`, `Series`), el **Centro de Control y Clima (`dialog_fmtv_drawer.xml`)**, el estante *Dock* M3 y la navegación D-pad. |
| `FreeMyTvRepository.java` | Motor asíncrono sin claves API externas: descarga y cachea el clima y ciclo solar de **Adra, Almería** (`Open-Meteo`), combina el Top Películas de España con el catálogo de plataformas instaladas (**Movistar Plus+, Max, Netflix, SkyShowtime, DAZN, RTVE Play**) y renderiza las tarjetas en `Bitmap.Config.RGB_565`. |
| `MaterialThemeHelper.java` | Motor de temas Material Design 3 (7 temas incluyendo `preset:solar` de ciclo solar automático), renderizador de fondos de una sola capa `RGB_565`, reloj hablado en español (`getSpanishSpokenTime()`), optimizador de memoria RAM y mapeo del botón **Mi**. |
| `AppAdapter.java` | Adaptador del `RecyclerView` con caché estático en memoria (`ConcurrentHashMap`) para iconos, banners, nombres y colores dominantes. |
| `DockDecoration.java` | `RecyclerView.ItemDecoration` que dibuja la bandeja *Dock* Material 3 (`Surface Container`, radio `30dp`, borde `Outline Variant`). |
| `GlassView.java` | Vista de enfoque animada por física de muelles (`SpringAnimation`) con anillo Material 3 (`2.5dp`) y halo tonal dinámico. |
| `ClockDream.java` | `DreamService` oficial de Android TV: salvapantallas con reloj M3 en píldora tonal y desplazamiento anti-quemado. |
| `HomeKeyService.java` | Servicio de accesibilidad ligero que intercepta el botón `Home` y el botón físico **Mi / PatchWall (`keyCode 192`)** del mando Xiaomi. |

---

## 3. Optimizaciones de Rendimiento Gráfico y Memoria (60 FPS en 1.5 GB – 2 GB RAM)

1. **Pre-renderizado en `RGB_565` (Fondos y Tarjetas de Tendencias):**
   - Tanto el fondo de pantalla Material You (`MaterialThemeHelper.renderWallpaperBitmap`) como las 3 tarjetas de la cartelera (`FreeMyTvRepository.getCardBitmap`) se decodifican y componen con sombreado e insignia de plataforma directamente sobre un `Bitmap` opaco `RGB_565` (2 bytes/píxel en lugar de 4 bytes/píxel), reduciendo a la mitad el ancho de banda de memoria de la GPU Mali.
2. **Caché de Doble Nivel (RAM + Disco Interno):**
   - Las portadas descargadas se guardan en `getCacheDir()/fmtv_cards/*.jpg` y los bitmaps ya escalados se mantienen en un `ConcurrentHashMap` en memoria.
   - Los datos meteorológicos de Adra y la cartelera se persisten en `SharedPreferences` (`fmtv_m3_cache`), de modo que al encender el televisor la interfaz se muestra en **0 ms** sin esperar a la red.
3. **Eliminación de recarga forzada en `onStop()` y Caché de `PackageManager`:**
   - Al pulsar el botón `Home`, el launcher responde en `<22ms` sin volver a consultar ni decodificar los recursos APK de las aplicaciones instaladas.
