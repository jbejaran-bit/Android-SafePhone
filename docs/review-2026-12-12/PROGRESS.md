# SafePhone: progreso

Fecha: 12 de diciembre de 2026

## Estado real en esta sesión

| Elemento | Estado |
|---|---|
| Investigación de viabilidad | Hecha, solo documental (ver DECISIONS.md) |
| Código, commits, repositorio | No creados aquí |
| Compilación de APK | No posible: este entorno no accede a los repositorios de Android |
| Pruebas en emulador | Ninguna |
| Pruebas en móviles físicos | Ninguna |

Existe un informe de una sesión anterior (APK, 19/19 pruebas, emulador Android 15). **No he visto su código ni verificado esos resultados.**

## Bloqueos que necesitan una persona

1. Dar acceso al código del prototipo, por ejemplo abriéndolo en Claude Code.
2. Consultar a Google por la aprobación del DPC (requiere la identidad del desarrollador).
3. Un Pixel vacío para pruebas.

## Próximos pasos

1. Verificar el prototipo: compilar y repetir las pruebas.
2. En el Pixel de pruebas, instalar por ADB y comprobar primero las emergencias y la salida de recuperación.
3. Enviar la consulta a Google.
4. Con la respuesta, decidir entre seguir, cambiar de enfoque o parar.

## Borrador de consulta a Google

Enviar desde el enlace de apelación de https://support.google.com/work/android/answer/16694822. Adjuntar APK, nombre de paquete y huella SHA-256 del certificado de firma. Puede que no haya respuesta.

> We are developing SafePhone, a parental control product that uses a custom Device Policy Controller to restrict a child's phone to calls, SMS, camera, gallery, calculator and WhatsApp. A parent sets it up with informed consent on a factory-reset device. It does not read messages or photos, is not used for device financing, and does not covertly monitor anyone. We request review for approval on the Android Enterprise DPC allowlist. If consumer parental control is not an eligible use case, please tell us which supported path applies.

Antes de enviarlo, comprobar que cada afirmación coincide con lo que el APK hace de verdad.
