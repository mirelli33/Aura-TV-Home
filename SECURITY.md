# 🔒 Política de Seguridad — Aura TV Home & TV Aura

**Aura TV Home** actúa como pantalla de inicio principal en televisores conectados a la red local doméstica. La seguridad y privacidad de tu salón son prioritarias.

---

## 📣 Cómo Reportar una Vulnerabilidad

Por favor, **no abras un Issue público** para vulnerabilidades de seguridad. Utiliza el canal privado de GitHub:

1. Abre la pestaña [**Security**](https://github.com/mirelli33/Aura-TV-Home/security) del repositorio.
2. Haz clic en **Report a vulnerability** para enviar el reporte confidencial al mantenedor.
3. Detalla el componente afectado (`PhoneCompanionServer :8765`, `AuraLockManager`, `OtaUpdater` / `UpdateFileProvider`, `MultiBrandDebloater`, `TV Aura`, `addons/` o `tools/`), los pasos de reproducción y el impacto potencial.

---

## 🎯 Alcance de Seguridad (*In Scope*)

1. **Servidor Local `PhoneCompanionServer` (`:8765`) y Panel Web PWA:**
   - Evasión de la autenticación por defecto `X-Aura-Token` o abuso del flujo de emparejamiento físico en pantalla (`/api/pair`).
   - Evasión del filtro CORS de red privada (`isAllowedCorsOrigin`) que protege frente a peticiones Cross-Site Request Forgery (CSRF) desde sitios web externos, o XSS en `assets/companion.html`.
   - Agotamiento de memoria o escritura fuera de ruta (*path traversal*) en `/api/wallpaper` (`<= 4 MB`) o en el streaming `/api/install-apk` (`<= 80 MB`).
2. **Control Parental `Aura Lock` (`AuraLockManager.java`):**
   - Evasión de verificación del hash SHA-256 + salt del PIN o salto del bloqueo de paquetes protegidos.
3. **Actualizador OTA y `UpdateFileProvider`:**
   - Exposición de archivos fuera de la lista blanca estricta (`AuraTVHome-update.apk` y `AuraTV-sideload.apk`) o validación de cabeceras APK.
4. **Scripts y Perfiles de Debloat (`MultiBrandDebloater`, `tools/`, `examples/`):**
   - Inyección de comandos shell o listas que utilicen borrado destructivo en lugar de `pm disable-user` reversible.

---

## ⚠️ Recomendaciones de Seguridad para Usuarios

- **Cierra la Depuración ADB Wi-Fi (`:5555`)** tras la instalación inicial. **Aura TV Home** incluye un **Semáforo de Seguridad ADB** en Centro TV y en **TV Aura** que alerta si el puerto `:5555` permanece abierto, y **no necesita ADB** para actualizarse por OTA, instalar APKs por Sideload ni usar el mando móvil.
- **Mantén activo el bloqueo por Token QR (`X-Aura-Token`)** (activado por defecto desde `v3.0.0`) y aprueba en la pantalla del televisor únicamente dispositivos conocidos.
