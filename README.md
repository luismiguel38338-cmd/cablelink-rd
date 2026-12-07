# CABLELINK RD — LM Produce

**Tu puente directo entre teléfonos.** Transfiere archivos, juegos, aplicaciones y comparte pantalla en vivo por cable USB directo entre dos teléfonos Android, sin internet y sin WiFi.

---

## Características principales

1. **Pasar archivos por cable USB**: fotos, videos, música, documentos y carpetas completas a la velocidad del cable, con verificación SHA-256 archivo por archivo y guardado directo en la carpeta `CableLink` (visible en Galería y Archivos).
2. **Pasar juegos y apps instaladas**: lista las aplicaciones y juegos del dispositivo con su icono y tamaño real, extrae el APK base (y sus partes divididas si es un App Bundle) y lo envía al teléfono receptor.
3. **Compartir pantalla en vivo por USB**: captura real mediante `MediaProjection`, codificación `H.264` (`MediaCodec`) y decodificación en tiempo real en el teléfono receptor con calidad seleccionable (`HD 1080p` / `Fluida 720p`) y modo pantalla completa.

---

## Las 10 pantallas de la aplicación

1. **Bienvenida**: logotipo de CABLELINK RD, lema *«Tu puente directo entre teléfonos»* y barra de carga rápida (~1,1 s) que nunca bloquea.
2. **Inicio**: ilustración animada de ambos teléfonos conectados, indicador en vivo del estado físico real del cable (`Sin cable` / `Cable conectado` / `Permiso pendiente`), botón **EMPEZAR** y barra inferior (`Inicio · Enviar · Pantalla · Historial`).
3. **Elige tu rol**: selección clara entre **ESTE TELÉFONO ENVÍA** y **ESTE TELÉFONO RECIBE**, con detección automática de conflicto de roles cuando ambos teléfonos eligen lo mismo y botón rápido de intercambio.
4. **Conectado**: confirmación del enlace con el modelo y rol real de ambos dispositivos y accesos directos a **Enviar archivos**, **Juegos y Apps** y **Compartir pantalla**.
5. **Enviar archivos**: cinco categorías (**Fotos**, **Videos**, **Música**, **Documentos**, **Carpetas**), selección múltiple mediante selectores modernos del sistema, cálculo de tamaño total y botón **PASAR AHORA**.
6. **Juegos y Apps**: rejilla fluida con iconos reales, filtro de juegos, búsqueda por nombre, aviso transparente cuando una app usa **APK divididos**, total en GB y botón **PASAR AHORA**.
7. **Transfiriendo**: anillo de progreso en tiempo real, porcentaje, velocidad en MB/s, tiempo restante estimado, progreso individual por archivo, **PAUSAR** / **REANUDAR** / **Cancelar**, pausa automática ante desconexión del cable sin perder lo enviado, y resumen final **«Todo llegó bien»** con verificación SHA-256.
8. **Compartir pantalla**: visor en vivo (`SurfaceView` + `MediaCodec H.264`), indicador **EN VIVO**, contador de tiempo, botón **Detener**, selector de **Calidad** y **Pantalla completa**.
9. **Historial**: registro local persistente (Room) de archivos, juegos y sesiones de pantalla compartida con fecha, tamaño, dirección y estado (`Completado` / `Cancelado`), además de botón **LIMPIAR HISTORIAL**.
10. **Ajustes**: carpeta de destino configurable (`CableLink`), calidad de pantalla por defecto, interruptor para mantener la pantalla encendida al transferir, avisos por sonido y vibración al terminar, y sección **Acerca de CableLink RD**.

---

## Cómo conectar los dos teléfonos (cables recomendados)

Para lograr comunicación de datos directa entre dos Android necesitas un cable que transporte **líneas de datos** (D+/D- o USB 3.x), no un cable exclusivamente de carga:

- **Opción recomendada**: cable **USB-C a USB-C** certificado para datos (USB 2.0 o USB 3.x).
- **Opción alternativa**: adaptador **USB OTG** conectado al teléfono que actuará como Host + cable USB-A a USB-C / Micro-USB de datos hacia el segundo teléfono.

### Pasos de enlace
1. Abre **CABLELINK RD** en ambos teléfonos.
2. Conecta el cable USB entre los dos equipos.
3. Acepta el diálogo del sistema para permitir el acceso al dispositivo o accesorio USB (protocolo **Android Open Accessory — AOA**).
4. Si el cable solo carga y no aparece permiso de datos, cambia a un cable con datos o invierte los extremos del cable USB-C para intercambiar el rol físico Host/Periférico.

---

## Permisos solicitados y cumplimiento Google Play

CABLELINK RD aplica el principio de privilegio mínimo exigido por Google Play:

- **Sin permisos amplios de almacenamiento (`READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE`)**:
  - Fotos y videos se seleccionan con el **Android Photo Picker** oficial sin pedir acceso a toda tu galería.
  - Música, documentos y carpetas usan el selector **Storage Access Framework (`OpenMultipleDocuments` / `OpenDocumentTree`)**.
  - Los archivos recibidos se guardan en `Pictures/CableLink`, `Movies/CableLink`, `Music/CableLink` y `Download/CableLink` mediante `MediaStore` (`RELATIVE_PATH`), sin permisos de escritura amplia.
- **`<queries>` de lanzador en lugar de `QUERY_ALL_PACKAGES`**: consulta únicamente aplicaciones con icono lanzable para listar juegos y apps instaladas.
- **`FOREGROUND_SERVICE` (`dataSync` y `mediaProjection`)**: mantiene vivas las transferencias largas y la captura de pantalla aunque la pantalla se apague, con botones de **Pausar / Reanudar / Cancelar / Detener** directamente en la notificación.
- **`POST_NOTIFICATIONS` (Android 13+)**: permite mostrar la notificación de progreso en primer plano.
- **`MediaProjection` (consentimiento del sistema)**: solicitado explícitamente por Android cada vez que el usuario inicia **Compartir pantalla**.
- **`VIBRATE`**: usado únicamente si el usuario activa la vibración al completar una transferencia en Ajustes.

---

## Limitaciones reales por modelo y honestidad técnica

1. **Negociación USB Host / AOA según fabricante**: algunos modelos económicos o capas de fabricante restringen el modo USB Host/OTG o bloquean el cambio automático a **Android Open Accessory (AOA)** si el teléfono remoto está fijado en modo «Solo carga». Cuando ocurre, la app muestra el diagnóstico real en pantalla.
2. **Aplicaciones con APK divididos (Split APKs / App Bundles)**: muchas apps actuales de Google Play se instalan divididas en `base.apk` + `split_config.*.apk`. CABLELINK RD detecta y advierte qué apps son divididas y transfiere todas sus partes, pero el instalador estándar de paquetes de Android solo instala de forma directa archivos `.apk` monolíticos desde un único toque; las apps divididas pueden requerir instalarse desde Google Play o un gestor compatible con sesiones multi-APK.
3. **Instalación de APKs bajo políticas de Google Play**: para cumplir las políticas de distribución de Google Play sin declarar el permiso restringido `REQUEST_INSTALL_PACKAGES`, los APKs recibidos se almacenan en `Download/CableLink/Apps` y se abren con el selector/instalador oficial del sistema operativo según las políticas de seguridad de cada versión de Android.
4. **Codificación H.264 en vivo**: requiere que ambos teléfonos soporten `video/avc` en `MediaCodec`. Si un equipo no reporta soporte compatible, la app informa el motivo real en pantalla.

---

## Compilación y pruebas

- `minSdk = 26` · `targetSdk = 35` · JDK 17 (Temurin)
- Repositorios: `google()` y `mavenCentral()` únicamente (sin Firebase).
- Compilar APK Debug: `./gradlew assembleDebug`
- Ejecutar pruebas unitarias: `./gradlew testDebugUnitTest`
