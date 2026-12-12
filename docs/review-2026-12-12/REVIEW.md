# SafePhone · segunda revisión de viabilidad

Los archivos DECISIONS.md y PROGRESS.md de esta carpeta son los originales del análisis externo. SHA256SUMS.txt permite comprobarlos. Sus afirmaciones sobre la falta de acceso describen aquella sesión. El [estado del proyecto](../../PROGRESS.md) y las [pruebas](../../TEST_RESULTS.md) se mantienen en la raíz.

## Decisión

Mantener el prototipo en laboratorio. Suspender nuevas funciones y la inversión en distribución hasta confirmar que un DPC de control parental para familias puede acceder a la vía de aprovisionamiento prevista. No hay constancia de una decisión individual de Google sobre SafePhone. Tampoco se ha observado un rechazo físico.

## Cuatro comprobaciones distintas

1. **Alta del DPC.** [Android Enterprise](https://support.google.com/work/android/answer/16694822?hl=en) exige aprobación para la instalación del controlador durante el aprovisionamiento empresarial. Afecta al flujo elegido, que necesita descargar el DPC. Generar el QR, servir un APK por HTTPS y comprobar su hash no acreditan admisión. La apelación publicada es para un bloqueo considerado erróneo. No equivale a una solicitud de admisión inicial.
2. **Alternativas.** Google [cerró el registro de nuevos DPC por Google Play EMM API](https://developers.google.com/android/work/play/emm-api/register). Esa limitación se refiere a dicha API. [Android Management API](https://developers.google.com/android/management/permissible-usage) limita sus categorías de proveedores y no hay constancia de que SafePhone cumpla esas condiciones. Ninguna de las dos API se usa en este prototipo.
3. **Publicación.** [La declaración child_monitoring](https://support.google.com/googleplay/android-developer/answer/12955211?hl=en) corresponde a la funcionalidad de monitorización cuando se aplica esa política. No certifica la app adulta ni da permiso para instalar el DPC. [La verificación de desarrolladores](https://developer.android.com/blog/posts/android-developer-verification-2027) tiene despliegue mundial gradual desde enero de 2027 y es un proceso independiente.
4. **WhatsApp.** [Meta describe límites de mensajes y llamadas para cuentas gestionadas](https://about.fb.com/br/news/2026/03/apresentamos-as-contas-gerenciadas-por-pais-no-whatsapp/). Verificar elegibilidad y disponibilidad en España con WhatsApp antes de prometer una edad concreta. La autenticación de la firma del paquete no verifica el tipo de cuenta ni controla sus pantallas.

## Qué probar por cable

El script scripts/smoke.sh asigna Device Owner y espera expresamente el mensaje de falta de vinculación. Policy.bind necesita dos claves públicas distintas y un identificador de canal en EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE. La orden dpm set-device-owner del script no los proporciona. Policy.enforce exige estado vinculado y activo. OwnerTest comprueba ese rechazo y luego ensaya políticas aisladas directamente contra Android.

Por tanto, el cable permite comprobar instalación, apertura y administración sin vincular. No permite demostrar el desbloqueo del padre con esta versión. Reservar la prueba completa para un flujo de vinculación admitido. Verificar los dos adultos, pérdida de red, reinicio, accesibilidad y emergencias en laboratorio autorizado, sin llamar a servicios reales. No restablecer un teléfono personal.

## Consulta de elegibilidad preparada y sin enviar

Dirigir al soporte de Android Enterprise como consulta previa. Solo usar una apelación si existe un bloqueo real que se considera erróneo. No compartir claves privadas, datos del menor ni el QR. El APK de laboratorio utiliza un certificado de depuración y no identifica una futura versión comercial.

> Subject — Eligibility of a family-owned Android device for custom DPC provisioning
>
> We are evaluating SafePhone, a prototype for parents managing a family-owned Android phone. The proposed setup uses a parent-initiated QR code during initial setup to install a custom DPC (es.safephone.child) in fully managed mode. We use local DevicePolicyManager APIs. Our lab tests use ADB, and we have not yet confirmed QR enrollment on physical hardware.
>
> The launcher is intended to limit access to calls, SMS, WhatsApp, camera, gallery and calculator while preserving emergency access. The prototype requests camera access to scan QR codes and does not request permission to read SMS or photo libraries. An optional HTTPS relay exchanges authorization challenges and signed responses.
>
> Is this consumer use case eligible for the Android Enterprise DPC allowlist? If so, which initial review channel and signing or package requirements apply before testing QR enrollment on certified devices? If it is ineligible, is there a supported consumer enrollment path for this level of management?

## Identificación del paquete original de laboratorio

En SafePhone-Lab-0.1.zip se verificaron los dos SHA-256 publicados y las dos firmas. El certificado Android Debug común tiene huella SHA-256 efdeabee23358838c7976f931b4ed35ce90978ada8999bed9a111144c57316c6. Distinguir esta huella de los hashes individuales de los APK y de la firma de las órdenes familiares.
