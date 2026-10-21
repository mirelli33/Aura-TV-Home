# 📺 Gathin TV Home — Material Design 3 Android TV Launcher (Xiaomi TV Edition)

Un launcher minimalista, ultrarrápido y libre de publicidad diseñado con **Material Design 3 (Material You)** para televisores **Android TV / Xiaomi TV (`MiTV-MSSP2` / `volver`)**.

Inspirado en la estética limpia de `free-my-tv` y evolucionado hacia el lenguaje visual **Material Design 3 for TV**, este proyecto sustituye por completo el launcher pesado de fábrica y PatchWall, eliminando el lag, reduciendo el consumo de memoria RAM y añadiendo herramientas avanzadas de optimización y personalización directamente desde el mando a distancia.

---

## 🖼️ Vista Previa en Xiaomi TV (1080p)

| Pantalla de Inicio Material Design 3 | Menú Contextual (Manteniendo pulsado `OK`) |
| :---: | :---: |
| ![Pantalla de Inicio M3](backup/screen_m3_home.png) | ![Menú Contextual M3](backup/screen_m3_menu.png) |

---

## ✨ Características Principales

### 1. 🎨 Diseño Material Design 3 (Material You)
- **Superficies Tonales (`Surface Container`):** Bandeja principal (*Dock*) con radio de `30dp`, tarjetas de aplicaciones *squircle* de `20dp` y chips/píldoras de estado con bordes de `999dp` y acento dinámico.
- **Anillo de Enfoque Material 3 (`Focus Ring`):** Indicador de foco nítido de `2.5dp` con halo tonal suave al desplazarse con la cruceta del mando (D-pad).
- **Motor de Fondos de Pantalla y Temas Dinámicos:**
  - **6 temas Material You integrados** generados proceduralmente en formato `RGB_565` (mitad de consumo de VRAM, cero pixelación en 1080p):
    1. *Material You: Lavanda e Índigo (Predeterminado)*
    2. *Material You: Aurora Esmeralda*
    3. *Material You: Océano Abisal*
    4. *Material You: Atardecer Cálido*
    5. *Material You: Bosque Nocturno*
    6. *Material You: Negro Puro (OLED / Máximo Rendimiento)*
  - **Soporte para fotos personalizadas:** Carga automática de imágenes `.jpg`, `.png` o `.webp` desde `/sdcard/Pictures`, `/sdcard/Download`, `/sdcard/DCIM` o la carpeta del tema.
  - **Atenuación de fondo configurable (*Dimmer*):** Ajustable desde el mando entre `0%`, `20%`, `40%` y `65%`, pre-calculado directamente en el bitmap del fondo para evitar capas extra de *overdraw* en GPU.

### 2. ⚡ Optimización Extrema Anti-Lag (60 FPS Reales)
- **Cero Overdraw innecesario:** Eliminadas las capas translúcidas superpuestas a pantalla completa y el desenfoque por CPU en tiempo real durante el movimiento por las tarjetas.
- **Caché estático en RAM (`ConcurrentHashMap`):** Los iconos, banners, nombres de aplicaciones y colores dominantes se mantienen cacheados en memoria, evitando lecturas repetidas al `PackageManager` al pulsar el botón **Home** (reduciendo el tiempo de respuesta de `1850ms` a `<16ms`).
- **Compilación AOT (`speed`):** El paquete se compila de forma nativa en el televisor mediante `cmd package compile -m speed -f com.gathin.tvhome`.

### 3. 🛠️ Funciones Inteligentes Integradas (100% desde el mando)
Manteniendo pulsado el botón **OK** durante unos segundos sobre cualquier aplicación o en la pantalla principal se abre el **Menú Material 3** con:
- **🚀 Optimizar TV y liberar memoria RAM:** Cierra procesos residuales en segundo plano, ejecuta recolección de basura y muestra al instante cuántos MB de RAM se han liberado.
- **🛑 Reiniciar / Cerrar `[Aplicación]`:** Fuerza la detención (`forceStopPackage` + limpieza de procesos de fondo) de cualquier aplicación de streaming que se haya quedado colgada sin tener que entrar en los lentos ajustes del sistema.
- **🔄 Reordenar aplicaciones (Subir / Bajar / Mover al principio / Ocultar):** Cambia el orden de tus aplicaciones favoritas o mueve cualquiera a la primera posición del Dock con un clic.
- **📐 Diseño de rejilla en vivo:** Elige al vuelo cuántas aplicaciones ver en la bandeja superior (**4, 5, 6 o 7 columnas**) y cuántas filas mostrar debajo (**0 a 3 filas**).
- **🎯 Asignar botón Mi (PatchWall) del mando (`keyCode 192`):** Asigna el botón físico **Mi** del mando de Xiaomi a tu aplicación preferida (configurado por defecto para abrir **Movistar Plus+** `com.movistarplus.androidtv` de forma directa igual que los botones de Netflix o Prime Video).
- **⏱️ Temporizador de apagado (*Sleep Timer*):** Programa el apagado/reposo automático del televisor en **15, 30, 60, 90 o 120 minutos**, con cuenta atrás visible en la cabecera.
- **🌙 Salvapantallas Reloj Material 3 (`ClockDream`):** Reloj ambiental en formato píldora tonal M3 con movimiento anti-quemado de píxeles, activable al instante o como salvapantallas predeterminado del sistema.
- **📊 Barra de Estado Material 3 en Cabecera:** Muestra en tiempo real la **RAM libre (`MB` y `%`)**, el estado del bloqueador **AdGuard DNS activo** y el **Temporizador de apagado** sin consumir CPU en segundo plano.

---

## 📁 Estructura del Proyecto

```text
C:\Antigravity
├── launcher/                       # Proyecto Android Gradle (com.gathin.tvhome)
│   ├── app/src/main/
│   │   ├── AndroidManifest.xml     # Manifiesto (Launcher, HomeKeyService, InputKeyService, ClockDream)
│   │   ├── java/com/gathin/tvhome/ # Código fuente Java del Launcher y servicios
│   │   └── res/                    # Recursos, layouts y drawables Material Design 3
│   └── build.gradle                # Configuración de compilación Android SDK 35 (minSdk 26)
├── docs/                           # Documentación técnica y manual de usuario
│   ├── ARCHITECTURE.md             # Arquitectura interna, clases y optimizaciones de GPU/RAM
│   ├── USER_GUIDE.md               # Guía de uso desde el mando a distancia
│   └── TV_OPTIMIZATION_GUIDE.md    # Debloat de Xiaomi TV, AdGuard DNS y mapeo de botones
├── backup/                         # Capturas de pantalla verificadas en el televisor real
├── build-and-install.ps1           # Script automatizado de compilación Gradle + despliegue ADB
├── optimize-tv.ps1                 # Script de optimización del sistema y desactivación de bloatware
├── restore-tv.ps1                  # Script de restauración del estado de fábrica si se desea revertir
└── publish-to-github.ps1           # Asistente para publicar el repositorio en GitHub como privado
```

---

## 🚀 Instalación Rápida

1. Activa la **Depuración USB / ADB por red** en tu televisor Xiaomi (*Ajustes → Preferencias del dispositivo → Información → Compilación [pulsar 7 veces] → Opciones de desarrollador → Depuración USB*).
2. Ejecuta el script de compilación e instalación indicando la IP de tu televisor:
   ```powershell
   .\build-and-install.ps1 -TvIp "192.168.68.75:5555"
   ```
3. (Opcional) Ejecuta el script de optimización y limpieza del televisor:
   ```powershell
   .\optimize-tv.ps1
   ```

---

## 📖 Documentación Adicional

- [**Manual de Usuario y Controles del Mando (`docs/USER_GUIDE.md`)**](docs/USER_GUIDE.md)
- [**Arquitectura Técnica y Motor Material Design 3 (`docs/ARCHITECTURE.md`)**](docs/ARCHITECTURE.md)
- [**Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad (`docs/TV_OPTIMIZATION_GUIDE.md`)**](docs/TV_OPTIMIZATION_GUIDE.md)
