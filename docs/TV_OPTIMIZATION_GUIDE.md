# ⚡ Guía de Optimización Android TV / Xiaomi TV, Privacidad, NetCheck DNS y Seguridad (`v3.1.0`)

Este documento recoge todas las optimizaciones a nivel de sistema, endurecimiento de privacidad, control parental `Aura Lock` y asistente visual `MultiBrandDebloater` validados en hardware Android TV / Google TV (incluyendo los perfiles de referencia Xiaomi TV):

- **Xiaomi TV #1 (Referencia 720p):** `MiTV-MSSP2` (`volver`, SoC `m5621`, 720p, Android TV 9, 1.5 GB RAM)
- **Xiaomi TV #2 (Referencia 1080p):** `MiTV-MSSP3` (`machuca`, SoC `m7322`, 1080p, Android TV 9, 2.0 GB RAM)
- **Perfiles Multi-Marca integrados (`MultiBrandDebloater.java`):** Xiaomi, Google TV / Chromecast, TCL, Sony BRAVIA, Philips e Hisense.

---

## 0. Cómo Mantener Actualizaciones OTA en 1 Clic con el Repositorio en Modo Privado (`v3.1.1+`)

Si decides poner tu repositorio `Aura-TV-Home` en **Privado** en GitHub:

1. Asegúrate de tener instalada la versión **`v3.1.1` o superior** en tus televisores.
2. En GitHub abre **Settings (de tu perfil) → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token**:
   - **Repository access:** *Only select repositories* → elige `Aura-TV-Home`.
   - **Repository permissions:** despliega y activa únicamente **`Contents: Read-only`** (deja todo lo demás sin acceso).
3. Abre **TV Aura** en tu móvil (o `http://<IP_DE_TU_TV>:8765` → pestaña **Estado & NetCheck**), pega el token `github_pat_...` y pulsa **`🔑 Guardar`**.
4. Cambia el repositorio a privado en GitHub (**Settings del repo → Change repository visibility → Make private**). El botón **`🔄 Actualizar TV`** del mando descargará automáticamente cada nueva Release privada que publiques.

---

## 1. Bloqueador de Anuncios, NetCheck DNS y Rollback Seguro (`AdGuard DNS`)

Se configura el **DNS Privado (DNS-over-TLS)** nativo de Android 9 hacia **AdGuard DNS** en ambos televisores:

- **Hostname DNS Privado (`private_dns_specifier`):** `dns.adguard-dns.com`
- **Modo DNS Privado (`private_dns_mode`):** `hostname`
- **Rollback seguro si una app o red dice *"Sin internet"*:** usar siempre `opportunistic` (nunca `off`), también automatizado en el botón 1-clic del Centro TV y en `.\build-and-install.ps1 -DisablePrivateDns`.

### Verificación Activa (`NetCheck` integrado en `v2.6.0`):
- Desde el televisor: **Centro TV → 🔍 Inspector TV → `🛡️ Probar Bloqueo DNS (NetCheck)`**.
- Desde **TV Aura** (app móvil o `http://<IP-TV>:8765`): pestaña **Estado & NetCheck**.
- El test comprueba primero servidores de control (**Cloudflare** / **Wikipedia**) para evitar falsos positivos sin conexión y después verifica en vivo el bloqueo de `alphonso.tv`, `data.mistat.xiaomi.com`, `tracking.miui.com`, `googleads.g.doubleclick.net` y `samsungads.com`.

---

## 2. Debloat Idempotente Automatizado y Protección Post-OTA (`-DebloatXiaomi`)

En `v2.6.0`, `build-and-install.ps1` incluye el parámetro `-DebloatXiaomi` que guarda automáticamente un respaldo `backup/pre_debloat_<device>_<fecha>/packages_enabled.txt` y desactiva de forma 100% reversible (`pm disable-user --user 0`):
- `com.google.android.tvlauncher`, `com.google.android.tvrecommendations`, `com.android.settings.intelligence`
- `com.mitv.tvhome.atv`, `com.mitv.tvhome.mitvplus`, `mitv.service`, `com.xiaomi.statistic`, `com.xiaomi.mitv.updateservice`
- Vectores de ACR/anuncios si existen en el firmware: `com.alphonso.pulse`, `tv.alphonso.service`, `com.glance.tv`, `com.sensara.tv`

```powershell
# Actualizar launcher + aplicar debloat seguro con respaldo + comprobar puerto ADB:
.\build-and-install.ps1 -DebloatXiaomi -CheckAdbSecurity
```

> ⚠️ **Importante:** Nunca pulses *"Desinstalar actualizaciones"* en una app deshabilitada del sistema (puede reactivarla). **TV Aura** y el **Inspector TV** ejecutan una auditoría real vía `PackageManager` en tiempo real y te avisan si una actualización OTA reactiva algún paquete.

---

## 3. Endurecimiento de Privacidad y Seguridad Post-Instalación

1. **Cerrar ADB por red (`:5555`) tras actualizar:**
   - ADB sobre TCP `:5555` viaja en texto plano y en firmwares con `ro.adb.secure=0` permite acceso sin clave RSA en la LAN.
   - El **Inspector TV** y **TV Aura** muestran un semáforo de seguridad ADB; al terminar de actualizar, desactiva **Depuración USB** en *Ajustes → Opciones de desarrollador* y verifica con `.\build-and-install.ps1 -CheckAdbSecurity`.
   - Para administración remota segura fuera de casa, usa **Tailscale** ([`addons/tailscale`](../addons/tailscale/README.md)) en lugar de abrir puertos en el router.
2. **Eliminar el Advertising ID (no solo resetearlo):**
   - En Android TV 9 (`MiTV-MSSP2` / `MiTV-MSSP3`): **Ajustes → Preferencias del dispositivo → Información → Información legal → Anuncios → Eliminar ID de publicidad** (accesible también desde el botón `🔒 Ajustes Privacidad` del Inspector TV).
3. **Nivel Avanzado de Router (Opcional):**
   - **Listas recomendadas (Pi-hole / AdGuard Home):** HaGeZi `native.xiaomi`, `native.google` y `doh-vpn-proxy-bypass`.
   - **Redirección DNS hardcoded:** Redirigir puerto UDP/TCP `53` hacia tu DNS local y bloquear DoT saliente (`:853`) salvo hacia tu resolver, sin bloquear NTP (reloj) ni dominios de actualizaciones del sistema.

---

## 4. Copias de Seguridad y Restauración (`restore.ps1`)

`restore.ps1` detecta ahora automáticamente `ro.product.device` (`volver` vs. `machuca`) y elige el último respaldo `pre_debloat_<device>_*` o el backup original de fábrica:
```powershell
.\restore.ps1 -TvIp "192.168.68.71:5555"   # MiTV-MSSP2 (volver)
.\restore.ps1 -TvIp "192.168.68.56:5555"   # MiTV-MSSP3 (machuca)
```

---

## 5. Botón Físico "Mi / PatchWall" (`keyCode 192` · 1x / 2x / 3x)

- `MainActivity` captura directamente `keyCode == 192` con soporte nativo para **1 pulsación (`1x`), doble pulsación (`2x`) y triple pulsación (`3x`)** sin requerir `AccessibilityService` (`HomeKeyService`), manteniendo latencia cero en el cursor y volumen del mando.

---

## 6. Galería Multi-Salvapantallas (`ClockActivity` + `ClockDream`)

Configurado automáticamente por `build-and-install.ps1` (`com.gathin.tvhome/.ClockDream`) y ampliado en `ClockActivity` con **6 modos** navegables con `◀` / `▶` (*Reloj M3, Lluvia Matrix, Synthwave 80s, Estanque Koi, Noticias en Vivo y Marco de Fotos*).
