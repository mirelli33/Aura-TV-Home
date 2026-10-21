# 🏗️ Arquitectura Técnica y Motor Material Design 3 (`com.gathin.tvhome`)

Este documento detalla la arquitectura interna del launcher, el motor de temas **Material Design 3 (Material You)**, las optimizaciones de rendimiento gráfico (GPU/CPU/RAM) para Android TV (específicamente procesadores Amlogic / MediaTek con 1.5 GB – 2 GB de RAM) y el sistema de servicios de accesibilidad para el mando a distancia de Xiaomi.

---

## 1. Diagrama de Componentes

```mermaid
flowchart TD
    subgraph UI["Capa de Interfaz (Material Design 3)"]
        MA["MainActivity.java\n(Home Screen, Hero, Top Pills, Popups M3)"]
        AA["AppAdapter.java\n(Grid & Dock RecyclerView + Caché Estático)"]
        DD["DockDecoration.java\n(Superficie Tonal M3 Surface Container)"]
        GV["GlassView.java\n(Anillo de Foco M3 + Halo Tonal)"]
        CD["ClockDream.java\n(Salvapantallas M3 Tonal Pill Clock)"]
        LSA["LauncherSettingsActivity.java\n(Ajustes en TV)"]
    end

    subgraph Engine["Motor Material You & Optimización"]
        MTH["MaterialThemeHelper.java\n• Paletas M3 (6 temas)\n• Renderizador RGB_565 + Dimmer\n• Optimizador RAM & Force-Stop\n• Temporizador Sleep\n• Estado AdGuard DNS + RAM"]
        CFG["Config.java\n(Preferencias y Configuración XML)"]
    end

    subgraph Services["Servicios de Sistema y Mando"]
        HKS["HomeKeyService.java\n(AccessibilityService: Botón Home & Botón Mi keyCode 192)"]
        IKS["InputKeyService.java\n(AccessibilityService: Selector HDMI)"]
    end

    MA --> AA
    MA --> DD
    MA --> GV
    MA --> MTH
    LSA --> MTH
    HKS --> MTH
    AA --> CFG
```

---

## 2. Módulos Principales en `app/src/main/java/com/gathin/tvhome/`

| Archivo | Responsabilidad Principal |
| :--- | :--- |
| `MainActivity.java` | Actividad principal (`CATEGORY_HOME`). Gestiona la barra superior de píldoras M3, el reloj/fecha/tiempo, la línea de estado M3, la cuadrícula de aplicaciones (`RecyclerView`), las animaciones físicas (`SpringAnimation`) del anillo de foco y los menús desplegables al mantener pulsado `OK`. |
| `MaterialThemeHelper.java` | Motor central **Material Design 3**. Genera fondos procedurales en `RGB_565` con atenuación (*dimmer*) integrada en el bitmap, escanea fotos personalizadas en `/sdcard/`, calcula la RAM disponible en tiempo real, libera procesos en segundo plano (`killBackgroundProcesses`), fuerza el cierre de apps colgadas, gestiona el temporizador de apagado y almacena la asignación del botón **Mi** (`keyCode 192`). |
| `AppAdapter.java` | Adaptador de las tarjetas de aplicaciones. Incluye **4 cachés estáticos concurrentes** (`CACHED_BANNERS`, `CACHED_ICONS`, `CACHED_AMBIENT`, `CACHED_LABELS`) para que al volver al inicio no se vuelva a consultar el `PackageManager` ni a muestrear píxeles de los iconos en el hilo principal. |
| `DockDecoration.java` | `RecyclerView.ItemDecoration` que dibuja la bandeja superior (*Dock*) con geometría Material 3 (`30dp` de radio, relleno `Surface Container High` `#DF1E1B26`, reflejo especular superior y borde de contorno de `1.5dp`) en solo **3 llamadas de dibujo GPU**. |
| `GlassView.java` | Vista superpuesta acelerada por hardware que dibuja el **Anillo de Enfoque Material 3** (`2.5dp` blanco luminoso + halo exterior lavanda `#38D0BCFF` + relleno tonal `#1AD0BCFF`) siguiendo el desplazamiento con físicas de muelle (`SpringAnimation`). |
| `HomeKeyService.java` | Servicio de accesibilidad ligero que intercepta `KEYCODE_ALL_APPS` (botón Home en mandos Xiaomi) para llevar siempre a `MainActivity`, e intercepta `keyCode = 192` (botón **Mi / PatchWall**) para abrir directamente la app elegida por el usuario (por defecto **Movistar Plus+** `com.movistarplus.androidtv`). |
| `ClockDream.java` | `DreamService` del sistema Android TV rediseñado como **Reloj Ambiental Material 3** dentro de una píldora tonal (`#E61D1B24`) con tipografía `sans-serif-light` de `92sp` y desplazamiento periódico anti-quemado. |

---

## 3. Optimizaciones de Rendimiento Aplicadas (Diagnóstico `dumpsys gfxinfo`)

Durante la auditoría de rendimiento en el televisor Xiaomi (`MiTV-MSSP2`, Android 9, 1.5 GB RAM), se detectó que el diseño original sufría un **45.77% de fotogramas con jank** y pausas de hasta **1850 ms** al pulsar el botón Home. Se aplicaron las siguientes soluciones arquitectónicas:

1. **Eliminación de recarga forzada en `onStop()`:**
   - *Problema:* `onStop()` marcaba `rebuildOnResume = true`, obligando a reconstruir toda la lista de aplicaciones, decodificar todos los banners APK y extraer colores dominantes cada vez que el usuario salía de una app y pulsaba Home.
   - *Solución:* Solo se recarga el `PackageManager` cuando realmente se instala, actualiza o desinstala un paquete (`PACKAGE_ADDED` / `PACKAGE_REMOVED`).
2. **Caché Estático de Recursos de Aplicaciones (`AppAdapter.java`):**
   - Los `Drawable` de banners/iconos, etiquetas y colores ambientales se guardan en `ConcurrentHashMap<String, ...>`, reduciendo el coste de `reload()` a casi cero.
3. **Reducción de Capas de Overdraw a Pantalla Completa (de 5 capas a 1 sola capa opaca `RGB_565`):**
   - *Problema:* La GPU Mali tenía que mezclar 5 capas translúcidas 1080p en cada fotograma (`root` + `SkyView` + `heroArt` con blur por CPU + `heroScrim` + `ambient` animado a 60fps con `ValueAnimator`).
   - *Solución:* `MaterialThemeHelper.renderWallpaperBitmap()` pre-renderiza el gradiente Material You y el porcentaje de oscurecimiento (*dimmer*) en un único `Bitmap` opaco de configuración `RGB_565` (2 bytes por píxel en lugar de 4), eliminando el *alpha blending* de fondo en cada frame.
4. **Eliminación de `requestLayout()` en navegación D-pad (`updateHeroDots()`):**
   - En lugar de mutar `LayoutParams` en cada cambio de foco (lo que disparaba una pasada completa de `measure`/`layout` en toda la jerarquía), los puntos indicadores usan escalado por GPU (`setScaleX`/`setScaleY`) y color de acento M3 (`#FFD0BCFF`).
