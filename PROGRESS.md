# Estado · 12 de diciembre de 2026

**Prototipo instalable en laboratorio. Bloqueada la entrega a familias.** El sistema se ha compilado con código de la revisión 5111ebb. No se ha configurado ni restablecido ningún teléfono físico. No se ha publicado ningún APK ni contratado alojamiento.

## Implementado

- Dos aplicaciones Kotlin y Compose, launcher de seis accesos, entrada al marcador público y pantalla de diagnóstico.
- DPC, lista de paquetes, comprobación de certificados de WhatsApp, HOME persistente, solicitud de Lock Task, políticas, lectura de su estado y receptor de reinicio.
- Alta mediante QR de dispositivo administrado, dos claves adultas, autenticación de cada firma y salida autorizada sin borrar datos.
- Intercambio presencial y remoto a petición usando HTTPS. Buzón de ensayo sin infraestructura pública.
- CI, controles de firma y permisos, matriz de aceptación y guía. Se eligió el DPC local por la elegibilidad restringida de la API de gestión alojada por Google.

## Evidencia

En host se obtuvo compilación correcta, 19 casos distintos aprobados, firma v2 verificable en ambos APK y Lint sin errores. Emulador Android 15 con instalación, apertura y Device Owner sin vinculación verificados. La [ejecución 7](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/49026568016) pasó además una prueba instrumentada de registro y lectura de políticas. Véanse [detalles y límites](TEST_RESULTS.md).

## Riesgos y siguiente hito

La obtención del rol por QR, la firma desde Keystore en móviles reales, la llamada de emergencia durante Lock Task y la recuperación posterior a un reinicio siguen sin certificar. El alta requiere un APK servido por HTTPS y su hash. Deben eliminarse esos pasos manuales antes del uso por familias. La recuperación de reserva no revoca la clave extraviada. El servidor de laboratorio no es una infraestructura de producción. Los contenidos integrados en apps autorizadas siguen siendo un riesgo funcional.

Siguiente hito: prueba controlada con Pixel dedicado y dos móviles de adulto, autorización de alojamiento de ensayo, validación de accesibilidad y de retorno al sistema. La publicación depende además de revisión de distribución, privacidad, firma estable y auditoría independiente.

## Segunda revisión de viabilidad

Se han archivado los [informes externos originales y la revisión](docs/review-2026-12-12/REVIEW.md) sin sustituir el historial. Confirmadas la compilación limpia y las 19 pruebas de host. Sin cambios funcionales. El siguiente paso prioritario es consultar la elegibilidad para el alta por QR. La consulta en inglés está preparada y no se ha enviado. El cable solo permite ensayar el estado sin vincular de esta versión. Por sí solo no permite activar y recuperar el modo restringido. No se ha restablecido ningún equipo.
La [ejecución 8](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/49030725581) reprodujo también la prueba en emulador Android 15.
