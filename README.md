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

**CABLELINK RD** conecta dos teléfonos Android directamente mediante un **cable USB-C a USB-C** (o cable USB con adaptador OTG), **sin internet y sin WiFi**, para realizar tres tareas principales y un centro completo de herramientas USB:

1. **Pasar archivos por cable USB**: fotos, videos, música, documentos y carpetas completas a la velocidad del cable. Cada transferencia viaja en bloques adaptativos (automático 64–128 KB o seleccionable) con verificación **CRC32 por trama**, **SHA-256 por archivo** y **reanudación automática** desde el punto exacto si el cable se desconecta. Los archivos recibidos se guardan directamente en la carpeta `CableLink` (visible en Galería y Archivos).
2. **Pasar juegos y apps instaladas**: lista las aplicaciones y juegos instalados con su icono y tamaño real, extrae el APK base (e incluye partes divididas o avisa claramente si la app usa App Bundle / Split APKs) para abrirlo con el instalador oficial del sistema en el equipo receptor.
3. **Compartir pantalla en vivo por el mismo cable**: captura la pantalla mediante `MediaProjection` (con consentimiento del sistema), la codifica en **H.264 (`MediaCodec`)** y la muestra en vivo en el otro teléfono con calidad elegible (**HD 1080p** / **Fluida 720p** / **Ahorro 480p**) y modo pantalla completa.
4. **Centro de Herramientas USB (Pantalla 11)**: 6 utilidades reales que reutilizan el mismo canal USB sin abrir conexiones adicionales ni usar internet.

---

## Estabilidad USB, actualizaciones automáticas y novedades

- **Conexión persistente sin caídas**:
  - Gestor único de enlace a nivel de aplicación (`CableLinkApp`) respaldado por el servicio en primer plano `CableTransferService` (`dataSync`), por lo que cambiar de pantalla, girar el teléfono o apagar la pantalla no cierra el enlace USB.
  - Memoria de permisos USB para solicitar autorización una sola vez por dispositivo/accesorio sin entrar en bucles.
  - Negociación inicial de modelo/rol con hasta 5 reintentos automáticos (1 s entre intentos).
  - Latido **Keep-alive cada 2 segundos** y ventana automática de **`Reconectando…` (10 s configurables)** antes de declarar `Cable desconectado`, retomando transferencias pausadas sin empezar de cero.
  - Registro interno de eventos USB exportable desde **Ajustes → Soporte → Exportar registro de conexión**.
- **Actualizaciones automáticas dentro de la app**:
  - Comprobación automática al abrir (máx. una vez al día, con opción «Solo con WiFi») frente a Google Play In-App Updates y el repositorio oficial `cablelink-rd`.
  - Tarjeta de aviso en **Inicio** y sección dedicada en **Ajustes** con botón **Buscar actualizaciones ahora** y **ACTUALIZAR** en cumplimiento total con las políticas de Google Play.

---

## Las 11 pantallas de CABLELINK RD

> Capturas oficiales de diseño en [`docs/images/`](docs/images/) y ficha Play Store en [`fastlane/metadata/android/es-ES/`](fastlane/metadata/android/es-ES/).

| 1 · Bienvenida | 2 · Inicio | 3 · Elige tu rol |
| :---: | :---: | :---: |
| <img src="docs/images/01_bienvenida.png" alt="Pantalla 1: Bienvenida" width="260" /> | <img src="docs/images/02_inicio.png" alt="Pantalla 2: Inicio" width="260" /> | <img src="docs/images/03_elige_tu_rol.png" alt="Pantalla 3: Elige tu rol" width="260" /> |
| Logo, lema y barra de carga rápida (~1,1 s). | Estado real del cable USB, tarjeta de actualización, acceso a Herramientas y **EMPEZAR**. | Selección **ENVÍA** / **RECIBE** con detección de conflictos y ayuda. |

| 4 · Conectado | 5 · Enviar archivos | 6 · Juegos y Apps |
| :---: | :---: | :---: |
| <img src="docs/images/04_conectado.png" alt="Pantalla 4: Conectado" width="260" /> | <img src="docs/images/05_enviar_archivos.png" alt="Pantalla 5: Enviar archivos" width="260" /> | <img src="docs/images/06_juegos_y_apps.png" alt="Pantalla 6: Juegos y Apps" width="260" /> |
| Modelo y rol de ambos teléfonos + acceso a Archivos, Apps, Pantalla y Herramientas. | Fotos, Videos, Música, Documentos y Carpetas con selección múltiple. | Rejilla de apps instaladas con iconos reales, tamaño y aviso de APK dividido. |

| 7 · Transfiriendo | 8 · Compartir pantalla | 9 · Historial | 10 · Ajustes |
| :---: | :---: | :---: | :---: |
| <img src="docs/images/07_transfiriendo.png" alt="Pantalla 7: Transfiriendo" width="210" /> | <img src="docs/images/08_compartir_pantalla.png" alt="Pantalla 8: Compartir pantalla" width="210" /> | <img src="docs/images/09_historial.png" alt="Pantalla 9: Historial" width="210" /> | <img src="docs/images/10_ajustes.png" alt="Pantalla 10: Ajustes" width="210" /> |
| Anillo %, MB/s, ETA, pausar/reanudar y resumen SHA-256. | Video H.264 en vivo, calidad HD/Fluida/Ahorro y pantalla completa. | Registro Room local de envíos, juegos y pantalla + limpiar. | Conexión, Actualizaciones, Transferencias, Pantalla y Soporte (exportar registro). |

### Pantalla 11 · Herramientas USB
Acceso directo desde **Inicio**, **Conectado** o **Ajustes**:
- **Pasar contactos**: exporta la agenda real del teléfono en formato estándar **vCard (`.vcf`)** y la envía por el cable para importarla con el sistema en el receptor.
- **Portapapeles compartido**: envía texto o enlaces por el canal USB al portapapeles del otro teléfono al instante.
- **Solo lo nuevo**: consulta los archivos ya existentes en el equipo receptor y filtra los repetidos antes de transferir.
- **Prueba de velocidad del cable**: mide los **MB/s** y latencia RTT reales sobre la conexión USB activa.
- **Revisar el cable**: diagnostica si el cable tiene líneas de datos reales o es **solo de carga**, además de limpiar archivos temporales `.part`.
- **Copia de seguridad**: respalda carpetas elegidas (Fotos, Documentos, Descargas) organizadas por fecha en `Respaldos/Respaldo_YYYY-MM-DD`.

---

## Cómo conectar los dos teléfonos (qué cable sirve)

Para que dos teléfonos Android intercambien datos por USB necesitas un cable con **líneas de datos** (no un cable exclusivo de carga):

- **Opción recomendada**: cable **USB-C a USB-C** certificado para transferencia de datos (USB 2.0 o USB 3.x).
- **Opción alternativa**: adaptador **USB OTG** conectado al teléfono emisor/Host + cable USB-A a USB-C o Micro-USB de datos hacia el teléfono receptor.

### Pasos de conexión
1. Instala y abre **CABLELINK RD** en ambos teléfonos.
2. Conecta el cable USB entre los dos equipos.
3. En **Inicio**, verifica la pastilla de estado físico real (`Cable conectado` / `Permiso pendiente`) y acepta el diálogo USB del sistema una sola vez para abrir el canal **Android Open Accessory (AOA)** o **Host Bulk**.
4. Elige roles contrarios (**ESTE TELÉFONO ENVÍA** en uno y **ESTE TELÉFONO RECIBE** en el otro). Si ambos eligen lo mismo, la app detecta el choque y ofrece cambiarlo con un toque.

---

## Permisos solicitados y cumplimiento Google Play

CABLELINK RD sigue el principio de **privilegio mínimo** exigido para publicar en Google Play:

- **Sin permisos invasivos de almacenamiento (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE`)**:
  - Fotos y videos se eligen con el **Android Photo Picker** oficial sin pedir acceso permanente a toda la galería.
  - Música, documentos y carpetas completas usan **Storage Access Framework** (`OpenMultipleDocuments` / `OpenDocumentTree`).
  - Los archivos recibidos se guardan en `Pictures/CableLink`, `Movies/CableLink`, `Music/CableLink` y `Download/CableLink` vía `MediaStore` (`RELATIVE_PATH`).
- **`<queries>` de lanzador (`MAIN` + `LAUNCHER`) en lugar de `QUERY_ALL_PACKAGES`**.
- **`READ_CONTACTS`**: solicitado en tiempo de ejecución únicamente si el usuario pulsa **Pasar contactos** en **Herramientas**.
- **`FOREGROUND_SERVICE` (`dataSync` y `mediaProjection`) + `WAKE_LOCK`**: mantiene activas la conexión USB, las transferencias largas y la transmisión de pantalla incluso con la pantalla apagada.
- **`POST_NOTIFICATIONS` (Android 13+)**, **`INTERNET` / `ACCESS_NETWORK_STATE`** (comprobación opcional de actualizaciones) y **`VIBRATE`**.
- **Sin descarga externa ni ejecución dinámica de APKs (sin `REQUEST_INSTALL_PACKAGES`)**: las actualizaciones dentro de la app usan Google Play In-App Updates / enlace oficial en tienda para cumplir 100 % las políticas de Google Play.

---

## Compilación y pruebas

- **Stack**: Kotlin + Jetpack Compose + Material 3 · Room + KSP · DataStore · Coil · Google Play App Update · Navigation Compose (`@Serializable`)
- **Configuración**: `minSdk = 26` · `targetSdk = 35` · JDK 17 (Temurin) · repositorios exclusivos `google()` y `mavenCentral()` · **sin Firebase**

```bash
# Compilar APK Debug
./gradlew assembleDebug

# Ejecutar pruebas unitarias y de Robolectric
./gradlew testDebugUnitTest
```
