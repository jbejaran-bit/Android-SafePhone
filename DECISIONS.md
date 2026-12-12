# Decisiones de arquitectura y producto

## Gestión

Se eligió un DPC propio, Android 12 o superior y Lock Task administrado. No se usa fijación de pantalla voluntaria ni servicios de accesibilidad para vigilar al usuario. El sistema conserva el bloqueo de pantalla y el menú de encendido. Los permisos se aplican por paquete, por lo que contenido incrustado, canales y navegadores internos son riesgos de producto.

Google restringe [Android Management API](https://developers.google.com/android/management/permissible-usage) a categorías de proveedores determinadas. No se ha acreditado elegibilidad. El DPC local utiliza [DevicePolicyManager](https://developer.android.com/reference/android/app/admin/DevicePolicyManager) sin ese servicio. Esto no implica aprobación de Android Enterprise, del fabricante ni de Play. Antes de vender, confirmar la viabilidad contractual de la gestión completa de equipos familiares y el aprovisionamiento por QR con Google y los OEM. No comercializar móviles modificados bajo una autorización empresarial supuesta.

## Comunicación

Se evaluaron Firebase Authentication, Cloud Messaging y Firestore. Simplifican identidad, avisos y disponibilidad. Firestore ofrece cuota gratuita y factura lecturas, escrituras y otros recursos según [su tarifa](https://firebase.google.com/docs/firestore/pricing). Ninguno sustituye la firma local. Para validar una familia sin cuentas en la nube se eligieron QR y un buzón opcional, con un máximo de 512 canales en memoria. El modo local evita operar un backend de órdenes. Hay costes posibles de alojamiento de APK, soporte, firma, CI, TLS y operación. Antes de escalar, comparar coste por familia y disponibilidad con un servicio gestionado en una región adecuada.

## Publicación y privacidad

Familia se orienta a adultos. Revisar la [declaración de audiencia](https://support.google.com/googleplay/android-developer/answer/9867159), requisitos Families para el producto infantil cuando corresponda, consentimiento informado para cambios de dispositivo, permisos de cámara, ficha de seguridad de datos, política de privacidad, requisitos de API vigentes y revisión de Google Play. No se han enviado aplicaciones a Play. El API objetivo 35 de laboratorio puede requerir actualización.

Definir responsable y encargados, finalidades, base jurídica por tratamiento, avisos comprensibles para el menor, derechos, retención y respuesta a incidentes. Hacer evaluación de impacto antes del piloto familiar, valorar riesgo de control coercitivo y documentar protección desde el diseño. Revisar [RGPD, arts. 5, 6, 8, 12, 25, 32 y 35](https://eur-lex.europa.eu/eli/reg/2016/679/oj) y [LOPDGDD art. 7](https://www.boe.es/eli/es/lo/2018/12/05/3). En España el umbral general de 14 años se refiere al tratamiento basado en consentimiento del menor, con excepciones. Validar también edad mínima y condiciones de terceros como WhatsApp. Evaluación inicial, sin dictamen de cumplimiento.

## Condición de viabilidad para el alta por QR

Corrección tras la [segunda revisión](docs/review-2026-12-12/REVIEW.md). [Android Enterprise](https://support.google.com/work/android/answer/16694822?hl=en) exige que el DPC esté verificado y aprobado para su instalación durante el aprovisionamiento empresarial. No hay constancia de aprobación, denegación ni bloqueo observado de SafePhone. El enlace de apelación se reserva para un bloqueo considerado erróneo. Consultar primero la elegibilidad del uso familiar y el canal de revisión inicial. No confundir la verificación de identidad del desarrollador con la admisión del DPC.
