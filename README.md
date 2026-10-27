# 📺 Gathin TV Home v2.0 — Material Design 3 + Free My TV Edition (Xiaomi TV)

Un launcher minimalista, ultrarrápido y 100% libre de publicidad que fusiona la estética y funciones de **`free-my-tv`** con el lenguaje visual **Material Design 3 (Material You)** para televisores **Android TV / Xiaomi TV (`MiTV-MSSP2` y `MiTV-MSSP3`)**.

Sustituye por completo el launcher pesado de fábrica y PatchWall, eliminando el lag, liberando cientos de MB de memoria RAM, añadiendo **Cartelera de Tendencias en directo**, **Clima y Ciclo Solar en tiempo real (Adra, Almería)** y herramientas avanzadas de optimización directamente desde el mando a distancia.

---

## 🖼️ Vista Previa en Xiaomi TV (1080p)

### Versión 2.0 (`v2.0.0` — Free My TV + Material Design 3)
| Pantalla de Inicio v2.0 (Cartelera + Clima Adra + Dock M3) | Centro de Control y Clima (`Free My TV Hub`) |
| :---: | :---: |
| ![Pantalla de Inicio v2.0](backup/screen_v2_fmtv_home.png) | ![Centro de Control y Clima v2.0](backup/screen_v2_fmtv_drawer.png) |

### Versión 1.0 (`v1.0.0` — Material Design 3 Clásico)
| Pantalla de Inicio Material Design 3 (`v1.0.0`) | Menú Contextual M3 (Manteniendo pulsado `OK`) |
| :---: | :---: |
| ![Pantalla de Inicio M3](backup/screen_m3_home.png) | ![Menú Contextual M3](backup/screen_m3_menu.png) |

---

## ✨ Novedades de la Versión 2.0 (`Free My TV` + `Material Design 3`)

### 1. 🎬 Cartelera de Tendencias ("Para esta mañana / tarde / noche")
- **3 Pestañas Interactivas (`Explorar`, `Películas`, `Series`):** Inspiradas en `free-my-tv`, con rotación horaria automática y combinación del **Top Películas en España** + **Catálogo Destacado de Streaming** vinculado directamente a tus apps instaladas (**Movistar Plus+, Max, Netflix, SkyShowtime, DAZN, RTVE Play, Prime Video**).
- **1 Tarjeta Principal Panorámica + 2 Tarjetas Secundarias:** Renderizadas en `RGB_565` con caché en disco y memoria, insignia tonal de plataforma y apertura directa al pulsar `OK` (o modo *Estante Clásico v1.0* desactivable con un clic desde el menú contextual).

### 2. 🌤️ Clima en Tiempo Real y Ciclo Solar para Adra, Almería (`Open-Meteo`)
- **Sin claves API externas:** Consulta automática para **Adra, Almería (`36.7496, -3.0206`)** con temperatura actual, estado del cielo en español, máxima/mínima diaria, hora exacta de **amanecer y atardecer** y previsión de las próximas 6 horas.
- **Tema Automático de Ciclo Solar (`preset:solar`):** El fondo Material You cambia automáticamente entre una atmósfera luminosa diurna, tonos cálidos dorados durante el atardecer en Adra y azul noche profundo tras la puesta de sol.

### 3. 🎛️ Centro de Control y Clima (`🌤️ Clima y Centro TV`)
- **Reloj en palabras en español** (*"Las diez y cuarto de la noche"*) al estilo `free-my-tv`.
- **Tarjeta Meteorológica Detallada (Adra, Almería):** Temperatura actual, amanecer/atardecer y previsión por horas.
- **Diagnóstico Xiaomi TV en Vivo:** Memoria RAM libre (`MB` y `%`), almacenamiento interno disponible, verificación del escudo **AdGuard DNS** y asignación actual del botón físico **Mi** del mando.
- **Accesos Directos Rápidos:** Botones para **🚀 Liberar RAM**, **📺 Entradas HDMI** y **📦 Todas las apps**.

---

## 🎨 Características Base Material Design 3 (`v1.0` + `v2.0`)

- **7 Temas Material You integrados (`RGB_565` de 1 sola capa a 60 FPS):**
  1. *Ciclo Solar Automático (Día / Atardecer / Noche en Adra)*
  2. *Material You: Lavanda e Índigo (Predeterminado)*
  3. *Material You: Aurora Esmeralda*
  4. *Material You: Océano Abisal*
  5. *Material You: Atardecer Cálido*
  6. *Material You: Bosque Nocturno*
  7. *Material You: Negro Puro (OLED / Máximo Rendimiento)*
- **Soporte para fotos personalizadas:** Carga automática desde `/sdcard/Pictures`, `/sdcard/Download`, `/sdcard/DCIM` o `Wallpapers`.
- **Atenuación de fondo configurable (*Dimmer*):** Ajustable entre `0%`, `20%`, `40%` y `65%`.
- **🚀 Optimizar TV y liberar memoria RAM** y **🛑 Reiniciar / Cerrar `[Aplicación]`** con un clic desde el mando.
- **🎯 Mapeo del botón físico `Mi` (`keyCode 192`):** Abre directamente **Movistar Plus+** (o cualquier app que elijas desde el menú contextual).
- **⏱️ Temporizador de apagado (*Sleep Timer*):** De 15 a 120 minutos con cuenta atrás en cabecera.
- **🌙 Salvapantallas Reloj Material 3 (`ClockDream`):** Protector de pantalla oficial con protección anti-quemado.

---

## 📺 Televisores Xiaomi Configurados y Soportados

| Televisor | Modelo / Codename | Dirección IP | Android TV / RAM | Copia de Seguridad Inicial |
| :--- | :--- | :--- | :--- | :--- |
| **Xiaomi TV #1** | `MiTV-MSSP2` (`volver`) | `192.168.68.75:5555` | Android TV 9 · 1.5 GB RAM | `backup/` |
| **Xiaomi TV #2** | `MiTV-MSSP3` (`machuca`) | `192.168.68.57:5555` | Android TV 9 · 2.0 GB RAM | `backup/machuca_192.168.68.57/` |

---

## 🚀 Instalación y Actualización Rápida

1. Activa la **Depuración USB** en tu televisor Xiaomi (*Ajustes → Preferencias del dispositivo → Información → Compilación [pulsar 7 veces] → Opciones de desarrollador → Depuración USB*).
2. Ejecuta el script de compilación e instalación indicando la IP del televisor que quieras actualizar:
   ```powershell
   # Para el Xiaomi TV #2 (MiTV-MSSP3):
   .\build-and-install.ps1 -TvIp "192.168.68.57:5555"

   # Para el Xiaomi TV #1 (MiTV-MSSP2):
   .\build-and-install.ps1 -TvIp "192.168.68.75:5555"
   ```
3. Si en algún momento deseas restaurar el estado original de fábrica de cualquiera de los dos televisores:
   ```powershell
   .\restore.ps1 -TvIp "192.168.68.57:5555"
   ```

---

## 🏷️ Versiones en GitHub

- **`v2.0.0` (Actual):** Fusión de `free-my-tv` + Material Design 3 (Cartelera de Tendencias, Clima en directo en Adra, Ciclo Solar, Centro de Control y soporte dual `MiTV-MSSP2` / `MiTV-MSSP3`).
- **`v1.0.0`:** Primera edición Material Design 3 minimalista verificada en `MiTV-MSSP2`.

---

## 📖 Documentación Técnica y Manuales

- [**Manual de Usuario y Controles del Mando (`docs/USER_GUIDE.md`)**](docs/USER_GUIDE.md)
- [**Arquitectura Técnica y Motor Material Design 3 + Free My TV (`docs/ARCHITECTURE.md`)**](docs/ARCHITECTURE.md)
- [**Guía de Optimización Xiaomi TV, AdGuard DNS y Seguridad (`docs/TV_OPTIMIZATION_GUIDE.md`)**](docs/TV_OPTIMIZATION_GUIDE.md)
