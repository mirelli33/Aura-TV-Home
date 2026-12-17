# 🤝 Guía de Contribución — Aura TV Home & TV Aura

¡Gracias por ayudar a construir una experiencia de Smart TV rápida, privada y 100 % libre de publicidad! Existen cuatro formas principales de contribuir a **Aura TV Home**.

---

## 1. 📺 Añadir Perfiles de Limpieza (*Debloat*) para Nuevos Modelos de TV

Cada fabricante preinstala paquetes distintos. Si has optimizado un televisor que aún no figura en [`examples/`](examples/) o en [`MultiBrandDebloater.java`](launcher/app/src/main/java/com/gathin/tvhome/MultiBrandDebloater.java):

1. Crea `examples/<marca>-<modelo>/debloat.txt` agrupando los paquetes por bloques comentados.
2. Incluye en la cabecera el modelo exacto, versión de Android TV / Google TV y compilación de firmware (`python tools/tv.py --probe`).
3. **Regla de oro:** Lista únicamente paquetes probados durante varios días usando **`pm disable-user --user 0`** (jamás `pm uninstall`). Documenta cualquier dependencia importante (HDMI-CEC, Google Cast, perfiles secundarios de Google TV o actualizaciones OTA del fabricante).
4. Comprueba siempre que `tools/restore.sh` o `.\restore.ps1` devuelven el televisor a su estado original sin errores.

---

## 2. 🚀 Mejorar `Aura TV Home` (`launcher/app`) y `TV Aura` (`launcher/phone`)

El launcher está escrito deliberadamente en **Java 17 puro** para rendir a 60 FPS en televisores con `1 GB – 2 GB` de RAM y GPUs ARM Mali:

- **Presupuesto estricto de APK (`< 8 MB`):** No añadas dependencias pesadas (sin Kotlin stdlib, Compose, OkHttp, Retrofit ni Glide). Utiliza las APIs nativas del SDK de Android.
- **Respeto por GPUs de gama de entrada:**
  - Evita `RenderEffect` blur en tiempo real o `LAYER_TYPE_SOFTWARE` sobre listas desplazables.
  - En vistas animadas (`ScreensaverCanvasView`, `AudioVisualizerView`, `BauhausShapesView`), reutiliza objetos `Paint`/`Path`/`RectF` sin asignar memoria por fotograma (*zero-alloc rendering*) y prefiere `Bitmap.Config.RGB_565` para fondos y pósters.
- **Navegación D-Pad determinista (*10-foot UI*):** Toda pantalla, teclado PIN o diálogo nuevo debe manejarse al 100 % con las 4 flechas del mando, `OK` y `Atrás`, con foco de alto contraste.
- **Paridad y Seguridad TV ↔ TV Aura (`:8765`):** Todo endpoint que modifique estado en `PhoneCompanionServer` debe estar cubierto por `isMutatingRequest(...)` (exigiendo `X-Aura-Token`) y respetar el filtro `isAllowedCorsOrigin(...)`.

### Compilación y Tests Unitarios

Antes de abrir un Pull Request, verifica que todas las suites **JUnit 4** pasan y que ambos APKs compilan en modo `release`:

```bash
cd launcher
./gradlew --no-daemon testReleaseUnitTest assembleRelease
```

---

## 3. 🎨 Añadir Nuevos Temas Visuales (`themes/`)

1. Crea `themes/<nombre-del-tema>/config.json` con su vista previa y fondo `1920×1080` optimizado (idealmente `< 180 KB` en WebP o JPEG Q80 si se empaqueta offline en `launcher/app/src/main/assets/themes/`).
2. Registra el tema y su paleta Material You en `ThemeGallery.java` e incluye la atribución/licencia en `CREDITS.md`.

---

## 4. 🛡️ Higiene y Privacidad en Pull Requests

Nunca incluyas en commits, scripts o capturas:
- Direcciones MAC físicas ni historiales de IPs privadas (usa `devices.local.json`, que está ignorado en `.gitignore`).
- Tokens de emparejamiento (`X-Aura-Token`), claves `.jks` privadas ni credenciales Wi-Fi.
- Utiliza `/api/diagnostics` para generar informes sanitizados al reportar un bug.
