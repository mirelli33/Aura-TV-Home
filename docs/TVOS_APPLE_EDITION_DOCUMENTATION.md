# 🍎 Documentación Completa — tvOS Launcher · Apple Liquid Glass Edition (`v2.4.0`)

> **Repositorio Privado Independiente en GitHub:** `https://github.com/mirelli33/tvOS-Launcher-Apple-Edition`  
> **Directorio Local:** `C:\Antigravity\TV OS\tvOS-Launcher`  
> **Paquete Android (`applicationId`):** `com.techgenius.tvoslauncher` (100% independiente de `com.gathin.tvhome`)  
> **Instalador Autónomo:** `C:\Antigravity\TV OS\tvOS-Launcher\build-and-install.ps1`

---

## 🎯 1. Objetivo y Aislamiento Total

Esta edición toma como base el proyecto **[`techgenius1/tvOS-Launcher`](https://github.com/techgenius1/tvOS-Launcher)** y le incorpora las mejores capacidades del ecosistema español y las skills de diseño e ingeniería (**`impeccable`**, **`emil-design-eng`** y **`design-system`**), manteniendo **total independencia** respecto a tu proyecto principal (`Gathin TV Home` en `C:\Antigravity\launcher`):

- **No modifica ni sobrescribe `com.gathin.tvhome`:** Utiliza su propio paquete (`com.techgenius.tvoslauncher`), su propio compilador sin Gradle (`build.ps1`) y su propio instalador autónomo (`TV OS\tvOS-Launcher\build-and-install.ps1`).
- **Modo Paralelo o Modo Home:** Por defecto, `TV OS\tvOS-Launcher\build-and-install.ps1` instala `tvOS Launcher v2.4.0` en paralelo para que puedas abrirlo y probarlo cuando quieras sin alterar tu pantalla de inicio actual, o bien activarlo como Home predeterminado pasando `-SetDefaultHome`.

---

## 📊 2. Tabla de Mejoras de Ingeniería de Diseño (`emil-design-eng` — Before / After)

| Before | After | Why |
| --- | --- | --- |
| `v.animate().withLayer().scaleX(1.13f)...setInterpolator(LIFT)` en iconos del Dock y tarjetas (`SceneHome.java`) | `v.animate().scaleX(1.13f)...setDuration(175).setInterpolator(EASE_OUT_EMIL)` sin `.withLayer()` | `.withLayer()` obliga a crear y destruir un *Hardware Layer* (FBO) en cada paso del mando, provocando tirones en GPUs `Mali-470` (`MiTV-MSSP2`) y `Mali-G31` (`MiTV-MSSP3`). La curva `cubic-bezier(0.23, 1, 0.32, 1)` ofrece respuesta inmediata a 60 fps. |
| Sin respuesta táctil al pulsar `OK` (`KEYCODE_DPAD_CENTER`) | Compresión física `scale(0.96f)` en `85 ms` en `ACTION_DOWN` y restauración en `ACTION_UP` | Aporta confirmación física inmediata al pulsar el botón central del mando a distancia en iconos del Dock, píldoras y tarjetas. |
| Cabecera estática `"Keep watching"` con 3 tarjetas demo fijas (`Severance`, `The Bear`, `ABC IVIEW`) | Cabecera interactiva con píldoras de cristal (`Seguir viendo`, `Películas`, `Series`, `En directo`, `↻ Cambiar`) y entrada escalonada (`38 ms` stagger) | Permite explorar cine, series y canales TDT/deportes en directo de España con inversión de foco blanco/negro estilo Apple tvOS 26. |
| Pulsar `OK` en una tarjeta abría directamente una app sin mostrar sinopsis ni opciones | Abre la **Ficha Interactiva Apple TV+ (`showWatchCardDetailsSheet`)** con curva `vaul` (`cubic-bezier(0.32, 0.72, 0, 1)`), sinopsis en español, valoración, tráiler y lanzamiento directo | Permite consultar la ficha completa, ver el tráiler en SmartTube/YouTube o rotar sugerencias antes de abrir la plataforma. |
| Proveedores y región fijados a India (`country: "IN"`, `JioHotstar`, `ZEE5`, `SonyLIV`) en `Suggestions.java` | Región dinámica (`ES` / `es-ES`) y plataformas de España (`Netflix`, `Prime Video`, `Disney+`, `Movistar Plus+`, `Max`, `Apple TV+`, `SkyShowtime`, `RTVE Play`, `Atresplayer`, `Filmin`) | Adapta automáticamente las recomendaciones y la prioridad del Dock (`DEFAULT_ORDER`) a las aplicaciones reales instaladas en tus televisores Xiaomi. |
| Rutas sin entrecomillar en `@build\sources.txt` dentro de `build.ps1` | Entrecomillado POSIX automático y autodetección de JDK / Android SDK en `build.ps1` y `build-and-install.ps1` | Garantiza compilación limpia en rutas con espacios (`C:\Antigravity\TV OS\tvOS-Launcher`). |

---

## ✨ 3. Características Principales de `tvOS Launcher v2.4.0`

1. **Motor Óptico `LiquidGlass` (`MainActivity.LiquidGlass` & `Ui.glassBackdrop`):**
   - Genera una textura refractiva en segundo plano (`192×108 px`, saturación `1.6x`, *box-blur* de 3 pasadas) que alimenta en tiempo real el Dock, las píldoras superiores, las tarjetas del estante y los menús contextuales, con lente perimetral (`1.04x`), bisel especular diagonal de 5 paradas y ajuste automático según la luminancia del fondo (`luminanceBehind`).
2. **Escenas Multicapa con Profundidad (`Night Scenes`) y Modo `Classic`:**
   - 5 escenas con máscara de recorte frontal `.webp` (*Night*, *Golden Hour*, *Waterline*, *Fog*, *Rainforest Dawn*) donde las montañas y el paisaje pasan por delante del reloj gigante de cristal, más soporte para hasta 5 fondos personalizados.
3. **Estante Interactivo `Para ti` con 4 Categorías y Ficha Apple TV+ (`SceneHome.java`):**
   - Píldoras **`Seguir viendo`**, **`Películas`**, **`Series`**, **`En directo`** y botón **`↻ Cambiar`**.
   - Ficha modal en cristal líquido con sinopsis en español y botones **`▶ Ver ahora`**, **`🎬 Ver Tráiler`** y **`↻ Otra sugerencia`**.
4. **Herramientas Integradas sin PC:**
   - **Control Center** deslizable en el lateral derecho, **Recent Apps / RAM Cleaner**, **Button Mapper (`1x / 2x / 3x`)**, **Editor Interactivo de Iconos (`JPG / PNG / ICO`)** y **CleanYourTV Debloater** (341 modelos de TV).

---

## 🚀 4. Comandos de Compilación e Instalación Independiente

### Opción A: Instalar en paralelo en tu TV (sin cambiar tu launcher predeterminado actual)
```powershell
cd "C:\Antigravity\TV OS\tvOS-Launcher"
powershell -ExecutionPolicy Bypass -File .\build-and-install.ps1
```

### Opción B: Instalar y activar como pantalla de inicio (Home)
```powershell
cd "C:\Antigravity\TV OS\tvOS-Launcher"
powershell -ExecutionPolicy Bypass -File .\build-and-install.ps1 -SetDefaultHome
```

### Opción C: Volver a dejar `Gathin TV Home` (`com.gathin.tvhome`) como predeterminado en cualquier momento
```powershell
cd "C:\Antigravity"
powershell -ExecutionPolicy Bypass -File .\build-and-install.ps1
```
