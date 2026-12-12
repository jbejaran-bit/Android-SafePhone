# Compatibilidad y alcance

Mínimo Android 12, SDK 31. Compilación y objetivo 35. Ningún modelo físico certificado. Cada combinación de modelo, región, operador, parche, versión de Android y versión de las apps requiere un registro independiente. La detección automática es una precomprobación, no una certificación.

| Prioridad | Familia | Comprobaciones específicas |
| --- | --- | --- |
| 1 | Google Pixel | DPC por QR en Setup Wizard, marcador de Google, interfaz de llamadas entrantes, Google Camera, Google Photos y sus rutas web, gestos y pantalla de bloqueo |
| 2 | Samsung Galaxy | One UI, llamadas y SMS de Samsung o Google, paneles laterales, DeX, Carpeta Segura y coexistencia con Knox. No se usa licencia Knox |
| 3 | Xiaomi, Redmi, POCO | Verificar disponibilidad del lector de alta en ROM global y EEE, cuenta Xiaomi, segundo espacio, apps duales, gestión de batería y autoinicio en HyperOS |

Se filtran paquetes conocidos del sistema y roles predeterminados de SMS y llamadas. La [lista de certificados de WhatsApp](https://www.whatsapp.com/.well-known/assetlinks.json) respalda la comprobación de firma. La falta de un paquete compatible detiene la activación. La existencia de un paquete no valida cada una de sus actividades. Restricciones adicionales del operador o del DPC anterior pueden hacer incompatible el alta.

## Borrado y recuperación

DISALLOW_FACTORY_RESET restringe el restablecimiento desde Ajustes. No garantiza impedir el borrado físico. [Protección de Google](https://support.google.com/android/answer/9459346) puede requerir verificación al volver a configurar un teléfono protegido. [FRP empresarial](https://developer.android.com/reference/android/app/admin/FactoryResetProtectionPolicy) es una política aparte y depende del soporte disponible. SafePhone no configura listas FRP ni guarda contraseñas de cuentas. Ni recupera automáticamente la gestión tras un borrado.

[Samsung Knox](https://docs.samsungknox.com/admin/knox-manage/kbas/kba-330-configure-factory-reset-protection/) distingue la protección asociada al arranque y el borrado desde ajustes. No extrapolar un flujo Knox Manage a este DPC. [Xiaomi](https://trust.mi.com/docs/miui-security-white-paper-global/2/5) documenta bloqueo de activación ligado a Find Device. Confirmar la versión disponible en cada ROM. En todos los casos, preservar recuperación oficial y credenciales antes del ensayo. No se promete que solo el padre pueda restablecer el terminal.
