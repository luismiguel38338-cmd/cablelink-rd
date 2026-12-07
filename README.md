<p align="center">
  <img src="docs/images/logo.png" alt="Logo oficial de CABLELINK RD" width="140" />
</p>

<h1 align="center">CABLELINK RD</h1>

<p align="center">
  <strong>Tu puente directo entre teléfonos</strong><br/>
  Desarrollado por <strong>LM Produce</strong> · <code>com.lmproduce.cablelink</code>
</p>

<p align="center">
  <img src="docs/images/feature_banner.png" alt="Banner de CABLELINK RD" width="100%" />
</p>

---

## ¿Qué hace CABLELINK RD?

**CABLELINK RD** conecta dos teléfonos Android directamente mediante un **cable USB-C a USB-C** (o cable USB con adaptador OTG), **sin internet y sin WiFi**, para realizar tres tareas principales:

1. **Pasar archivos por cable USB**: fotos, videos, música, documentos y carpetas completas a la velocidad del cable. Cada transferencia viaja en bloques de 64 KB con verificación **CRC32 por trama**, **SHA-256 por archivo** y **reanudación automática** desde el punto exacto si el cable se desconecta. Los archivos recibidos se guardan directamente en la carpeta `CableLink` (visible en Galería y Archivos).
2. **Pasar juegos y apps instaladas**: lista las aplicaciones y juegos instalados con su icono y tamaño real, extrae el APK base (e incluye partes divididas o avisa claramente si la app usa App Bundle / Split APKs) para abrirlo con el instalador oficial del sistema en el equipo receptor.
3. **Compartir pantalla en vivo por el mismo cable**: captura la pantalla mediante `MediaProjection` (con consentimiento del sistema), la codifica en **H.264 (`MediaCodec`)** y la muestra en vivo en el otro teléfono con calidad elegible (**HD 1080p** / **Fluida 720p**) y modo pantalla completa.

---

## Capturas e interfaz (las 10 pantallas)

> Imágenes de diseño oficial de la aplicación incluidas en [`docs/images/`](docs/images/) y listas para ficha de Google Play en [`fastlane/metadata/android/es-ES/`](fastlane/metadata/android/es-ES/).

| 1 · Bienvenida | 2 · Inicio | 3 · Elige tu rol |
| :---: | :---: | :---: |
| <img src="docs/images/01_bienvenida.png" alt="Pantalla 1: Bienvenida" width="260" /> | <img src="docs/images/02_inicio.png" alt="Pantalla 2: Inicio" width="260" /> | <img src="docs/images/03_elige_tu_rol.png" alt="Pantalla 3: Elige tu rol" width="260" /> |
| Logo, lema y barra de carga rápida (~1,1 s). | Estado real del cable USB, botón **EMPEZAR** y barra inferior. | Selección **ENVÍA** / **RECIBE** con detección de conflictos. |

| 4 · Conectado | 5 · Enviar archivos | 6 · Juegos y Apps |
| :---: | :---: | :---: |
| <img src="docs/images/04_conectado.png" alt="Pantalla 4: Conectado" width="260" /> | <img src="docs/images/05_enviar_archivos.png" alt="Pantalla 5: Enviar archivos" width="260" /> | <img src="docs/images/06_juegos_y_apps.png" alt="Pantalla 6: Juegos y Apps" width="260" /> |
| Modelo y rol de ambos teléfonos + 3 acciones principales. | Fotos, Videos, Música, Documentos y Carpetas con selección múltiple. | Rejilla de apps instaladas con iconos reales, tamaño y aviso de APK dividido. |

| 7 · Transfiriendo | 8 · Compartir pantalla | 9 · Historial | 10 · Ajustes |
| :---: | :---: | :---: | :---: |
| <img src="docs/images/07_transfiriendo.png" alt="Pantalla 7: Transfiriendo" width="210" /> | <img src="docs/images/08_compartir_pantalla.png" alt="Pantalla 8: Compartir pantalla" width="210" /> | <img src="docs/images/09_historial.png" alt="Pantalla 9: Historial" width="210" /> | <img src="docs/images/10_ajustes.png" alt="Pantalla 10: Ajustes" width="210" /> |
| Anillo %, MB/s, ETA, pausar/reanudar y resumen SHA-256. | Video H.264 en vivo, calidad HD/fluida y pantalla completa. | Registro Room local de envíos, juegos y pantalla + limpiar. | Carpeta destino, calidad, pantalla activa, sonido y vibración. |

---

## Cómo conectar los dos teléfonos (qué cable sirve)

Para que dos teléfonos Android intercambien datos por USB necesitas un cable con **líneas de datos** (no un cable exclusivo de carga):

- **Opción recomendada**: cable **USB-C a USB-C** certificado para transferencia de datos (USB 2.0 o USB 3.x).
- **Opción alternativa**: adaptador **USB OTG** conectado al teléfono emisor/Host + cable USB-A a USB-C o Micro-USB de datos hacia el teléfono receptor.

### Pasos de conexión
1. Instala y abre **CABLELINK RD** en ambos teléfonos.
2. Conecta el cable USB entre los dos equipos.
3. En **Inicio**, verifica la pastilla de estado físico real (`Cable conectado` / `Permiso pendiente`) y acepta el diálogo USB del sistema para abrir el canal **Android Open Accessory (AOA)** o **Host Bulk**.
4. Elige roles contrarios (**ESTE TELÉFONO ENVÍA** en uno y **ESTE TELÉFONO RECIBE** en el otro). Si ambos eligen lo mismo, la app detecta el choque y ofrece cambiarlo con un toque.

---

## Permisos solicitados y cumplimiento Google Play

CABLELINK RD sigue el principio de **privilegio mínimo** exigido para publicar en Google Play:

- **Sin permisos invasivos de almacenamiento (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE`)**:
  - Fotos y videos se eligen con el **Android Photo Picker** oficial sin pedir acceso permanente a toda la galería.
  - Música, documentos y carpetas completas usan **Storage Access Framework** (`OpenMultipleDocuments` / `OpenDocumentTree`).
  - Los archivos recibidos se guardan en `Pictures/CableLink`, `Movies/CableLink`, `Music/CableLink` y `Download/CableLink` vía `MediaStore` (`RELATIVE_PATH`), sin requerir permisos de escritura amplia.
- **`<queries>` de lanzador (`MAIN` + `LAUNCHER`) en lugar de `QUERY_ALL_PACKAGES`**: permite listar juegos y apps instaladas cumpliendo las políticas de Google Play.
- **`FOREGROUND_SERVICE` (`dataSync` y `mediaProjection`)**: mantiene activas las transferencias largas y la transmisión de pantalla incluso con la pantalla apagada, ofreciendo botones de **Pausar / Reanudar / Cancelar / Detener** desde la notificación.
- **`POST_NOTIFICATIONS` (Android 13+)**: requerido para mostrar la barra de progreso y controles en la notificación.
- **`MediaProjection`**: consentimiento del sistema solicitado en vivo cada vez que el usuario decide compartir pantalla.
- **`VIBRATE`**: usado únicamente cuando está activada la vibración al finalizar en **Ajustes**.

---

## Limitaciones reales por modelo y honestidad técnica

1. **Soporte USB Host / AOA según fabricante**: algunos modelos de gama de entrada o capas OEM restringen el rol USB Host/OTG o mantienen el puerto bloqueado en «Solo carga» hasta cambiar el modo USB del sistema o invertir el cable USB-C. La app muestra el diagnóstico real detectado en `UsbManager` / `USB_STATE`.
2. **Apps con APK divididos (Split APKs / App Bundles)**: muchas aplicaciones modernas de Play Store se distribuyen divididas (`base.apk` + `split_config.*.apk`). CABLELINK RD marca con etiqueta **«APK dividido»** esas apps, transfiere sus partes y advierte con transparencia que el instalador estándar de Android puede requerir la descarga desde Google Play o un instalador multi-APK compatible.
3. **Instalación directa bajo políticas de Play Store**: para no declarar el permiso restringido `REQUEST_INSTALL_PACKAGES` sin autorización especial de Play Console, los APKs recibidos se guardan en `Download/CableLink/Apps` para abrirse con el gestor/instalador oficial del sistema.
4. **Video H.264 en vivo**: depende del soporte `video/avc` de `MediaCodec` en ambos dispositivos; si un teléfono no dispone de codificador o decodificador compatible, se muestra el aviso real en pantalla.

---

## Estructura del proyecto, compilación y CI

- **Stack**: Kotlin + Jetpack Compose + Material 3 · Room + KSP · DataStore · Coil · Navigation Compose (`@Serializable`)
- **Configuración**: `minSdk = 26` · `targetSdk = 35` · JDK 17 (Temurin) · repositorios exclusivos `google()` y `mavenCentral()` · **sin Firebase**
- **Recursos de repositorio y Play Store**:
  - Logo y capturas: [`docs/images/`](docs/images/)
  - Metadatos Fastlane / Play Console: [`fastlane/metadata/android/es-ES/`](fastlane/metadata/android/es-ES/)
  - Workflow GitHub Actions: [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml)

```bash
# Compilar APK Debug
./gradlew assembleDebug

# Ejecutar pruebas unitarias y de Robolectric
./gradlew testDebugUnitTest
```
