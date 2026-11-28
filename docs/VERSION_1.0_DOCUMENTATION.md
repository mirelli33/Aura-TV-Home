# 📘 Documentación Completa — Versión 1.0 (`v1.0.0` · Material Design 3 Clásico)

Este documento preserva íntegramente la especificación, capturas y guía de la **Versión 1.0.0 (`v1.0.0`)** de **Aura TV Home** (originalmente *Gathin TV Home*), diseñada originalmente para el primer televisor **Xiaomi TV (`MiTV-MSSP2` / `volver`)** con estética minimalista **Material Design 3 (Material You)** centrada exclusivamente en el estante de aplicaciones (*Dock*) y el título gigante superior (*Hero Shelf*).

> [!TIP]
> **¿Cómo activar este diseño exacto de la Versión 1.0 en la Versión 2.x?**
> En cualquier momento puedes pasar del diseño `v2.x` (con Cartelera de Tendencias) al diseño clásico `v1.0` manteniendo pulsado el botón **`OK`** del mando durante 2 segundos y seleccionando:
> **`Cartelera de Tendencias: Activa (Pulsar para ocultar)`**.

---

## 🖼️ Capturas Verificadas de la Versión 1.0 (`MiTV-MSSP2`)

| Pantalla de Inicio Material Design 3 (`v1.0.0`) | Menú Contextual M3 (`v1.0.0`) |
| :---: | :---: |
| ![Pantalla de Inicio M3 v1.0](../backup/screen_m3_home.png) | ![Menú Contextual M3 v1.0](../backup/screen_m3_menu.png) |

*(Imágenes almacenadas en [`backup/screen_m3_home.png`](../backup/screen_m3_home.png) y [`backup/screen_m3_menu.png`](../backup/screen_m3_menu.png))*.

---

## ✨ Características de la Versión 1.0 (`v1.0.0`)

1. **Estante Minimalista Material Design 3 (`DockDecoration` + `Hero Shelf`):**
   - Muestra las aplicaciones principales en una bandeja tonal flotante en la parte inferior con el nombre de la aplicación enfocada en tipografía gigante (`64sp`), última vez que se abrió (*"Abierto hace X min"*) e indicadores de posición en píldora M3.
2. **Motor de 6 Temas Material You (`RGB_565` de 1 sola capa):**
   - *Material You: Lavanda e Índigo (Predeterminado)*
   - *Material You: Aurora Esmeralda*
   - *Material You: Océano Abisal*
   - *Material You: Atardecer Cálido*
   - *Material You: Bosque Nocturno*
   - *Material You: Negro Puro (OLED / Máximo Rendimiento)*
3. **Rendimiento Extremo para 1.5 GB de RAM (`MiTV-MSSP2` / `volver`):**
   - Eliminación de las 5 capas translúcidas de *overdraw* y del desenfoque por CPU en cada fotograma.
   - Caché estático de iconos y banners en `AppAdapter.java`.
   - Compilación AOT (`cmd package compile -m speed -f com.gathin.tvhome`).
4. **Herramientas del Mando a Distancia (Manteniendo pulsado `OK`):**
   - Mover aplicación con la cruceta (`↑ ↓ ← →`).
   - Elegir número de columnas en el estante (`4` a `7`) y filas debajo (`0` a `3`).
   - Optimizar TV y liberar memoria RAM con un clic.
   - Reiniciar / Forzar cierre de cualquier aplicación colgada.
   - Asignar el botón físico **Mi (PatchWall, `keyCode 192`)** a **Movistar Plus+** o a cualquier otra app.
   - Temporizador de apagado (`15`, `30`, `60`, `90`, `120` min).

---

## 💾 Respaldo del Estado Original del Televisor #1 (`MiTV-MSSP2` / `volver`)

Todos los archivos de auditoría y respaldo inicial tomados antes de modificar el primer televisor se encuentran en la carpeta [`backup/`](../backup/):
- [`backup/getprop.txt`](../backup/getprop.txt) — Propiedades completas de hardware y firmware (`MiTV-MSSP2`, `volver`, `m5621`).
- [`backup/packages_enabled.txt`](../backup/packages_enabled.txt) — Lista de paquetes habilitados de fábrica.
- [`backup/packages_disabled.txt`](../backup/packages_disabled.txt) — Lista de paquetes deshabilitados.
- [`backup/packages_thirdparty.txt`](../backup/packages_thirdparty.txt) — Aplicaciones de usuario instaladas.
- [`backup/settings_global.txt`](../backup/settings_global.txt), [`backup/settings_secure.txt`](../backup/settings_secure.txt), [`backup/settings_system.txt`](../backup/settings_system.txt) — Configuración original del sistema Android TV 9.
