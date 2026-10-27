# 📗 Documentación Completa — Versión 2.0 y 2.1 (`Free My TV` + `Material Design 3`)

Este documento detalla todas las novedades visuales, funcionales y técnicas introducidas en las versiones **`v2.0.0`** y **`v2.1.0`** de **Gathin TV Home**, que fusionan el diseño del proyecto **`free-my-tv`** con el motor **Material Design 3 (Material You)** y añaden soporte dual para tus dos televisores Xiaomi (**`MiTV-MSSP2`** y **`MiTV-MSSP3`**).

---

## 🖼️ Capturas Verificadas de la Versión 2.x (`MiTV-MSSP3` · 1080p)

| Pantalla Principal `v2.x` (Cartelera + Clima Adra + Dock M3) | Centro de Control y Clima (`Free My TV Hub`) |
| :---: | :---: |
| ![Pantalla Principal v2.x](../backup/screen_v2_fmtv_home.png) | ![Centro de Control y Clima v2.x](../backup/screen_v2_fmtv_drawer.png) |

---

## ✨ Novedades Principales de la Versión 2.0 / 2.1

### 1. 🎬 Cartelera de Tendencias `Free My TV` (`Explorar` · `Películas` · `Series` · `En directo`)
- **Ubicación:** Integrada entre la cabecera superior y el estante inferior (*Dock*), aprovechando el espacio central de la pantalla con 3 tarjetas cinematográficas:
  - **Tarjeta 0 (Izquierda, proporción `2.1x`):** Destacado principal panorámico.
  - **Tarjetas 1 y 2 (Derecha, proporción `1.0x` cada una):** Recomendaciones secundarias.
- **Fuentes de Datos Combinadas (`FreeMyTvRepository.java`):**
  - **Top Películas en España en vivo:** Consulta asíncrona al feed oficial `itunes.apple.com/es/rss/topmovies` con carátulas de alta definición (`800x450`).
  - **Catálogo de Series, Cine y Directos en España:** Vinculado dinámicamente a las plataformas instaladas en cada televisor (**Movistar Plus+, Max, Netflix, SkyShowtime, DAZN, RTVE Play, TDTChannels, Pluto TV, Atresplayer, Stremio**).
- **Adaptación Inteligente Multitelevisor (`v2.1.0`):**
  - Si un televisor tiene instaladas unas plataformas distintas al otro (por ejemplo, `MiTV-MSSP3` tiene **Max** y **Atresplayer**, mientras que `MiTV-MSSP2` tiene **TDTChannels** y **Mitele**), el launcher reasigna automáticamente la insignia superior izquierda de cada tarjeta y la aplicación que se abre al pulsar `OK`.

### 2. 🌤️ Motor Meteorológico y Ciclo Solar en Adra, Almería
- **Coordenadas preconfiguradas:** **Adra, Almería, España (`lat=36.7496`, `lon=-3.0206`)** mediante la API abierta de `Open-Meteo` (sin necesidad de registro ni claves API).
- **Indicadores en Tiempo Real:**
  - **Línea de estado en cabecera:** `☁️ Adra, Almería 21°C · Nublado (Máx 23° / Mín 16°) · RAM 927 MB libres (51%) · AdGuard DNS activo`.
  - **Píldora interactiva en la barra de pestañas:** `☁️ Adra 21°C · Centro TV`.
- **Tema `Ciclo Solar Automático` (`preset:solar`):**
  - Calcula la posición del sol respecto a la hora real de amanecer (`sunrise`) y atardecer (`sunset`) en Adra:
    - **Día:** Azul cielo sereno y acentos claros.
    - **Atardecer (±45 min de la puesta de sol):** Tonos cálidos terracota y ámbar.
    - **Noche:** Índigo abisal oscuro para máximo confort visual nocturno.

### 3. 🎛️ Centro de Control y Clima (`dialog_fmtv_drawer.xml`)
Al pulsar sobre el botón **`☁️ Adra °C · Centro TV`** (o desde el menú manteniendo pulsado `OK` → **`Panel Clima (Adra) y Estado del TV`**) se abre el panel central con:
1. **Reloj en palabras en español (`MaterialThemeHelper.getSpanishSpokenTime()`):** Muestra la hora expresada de forma natural (*"Las nueve y media de la noche"*, *"Las diez menos cuarto de la noche"*).
2. **Tarjeta de Clima en Directo (Izquierda):** Temperatura gigante, condición meteorológica, máxima y mínima, hora de amanecer y atardecer en Adra y previsión hora a hora para las próximas 6 horas.
3. **Tarjeta de Diagnóstico Xiaomi TV (Derecha):** Memoria RAM libre en MB y porcentaje, almacenamiento disponible en GB, verificación en vivo del escudo **AdGuard DNS** y modelo del televisor.
4. **Barra de Botones de Acción Rápida:** `🚀 Liberar RAM` (limpia la memoria y actualiza el contador en vivo sin cerrar el panel), `📺 Entradas HDMI`, `📦 Todas las apps` y `Cerrar`.

### 4. 🌙 Salvapantallas `ClockDream` v2.1 con Clima y Reloj Hablado
- El protector de pantalla oficial incluye ahora el reloj digital gigante en píldora M3, la fecha, el **reloj hablado en español** y la línea meteorológica de **Adra, Almería**.

---

## 💾 Respaldo del Estado Original del Televisor #2 (`MiTV-MSSP3` / `machuca`)

Todos los archivos de respaldo inicial tomados del segundo televisor (`192.168.68.57`) antes de optimizarlo están guardados en [`backup/machuca_192.168.68.57/`](../backup/machuca_192.168.68.57/):
- [`getprop.txt`](../backup/machuca_192.168.68.57/getprop.txt)
- [`packages_enabled.txt`](../backup/machuca_192.168.68.57/packages_enabled.txt)
- [`packages_disabled.txt`](../backup/machuca_192.168.68.57/packages_disabled.txt)
- [`packages_thirdparty.txt`](../backup/machuca_192.168.68.57/packages_thirdparty.txt)
- [`settings_global.txt`](../backup/machuca_192.168.68.57/settings_global.txt), [`settings_secure.txt`](../backup/machuca_192.168.68.57/settings_secure.txt), [`settings_system.txt`](../backup/machuca_192.168.68.57/settings_system.txt)
