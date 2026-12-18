# SafePhone Fácil · 0.4-lab

Una app en español para Android 10 o superior. Instalar el APK de esta versión sin borrar el móvil, conectar un cable ni crear cuentas. No instalar los APK de Device Owner de la rama anterior.

1. Guardar la clave única de 12 cifras fuera del móvil, sin que la vea el menor. Pulsar «Ya la he guardado» y crear un PIN familiar de seis cifras. Confirmarlo.
2. Pulsar «Elegir SafePhone» y seleccionarla como pantalla de inicio.
3. Si se desea, pulsar «Añadir administrador opcional» y confirmar en Android. Activa un paso adicional de retirada y no solicita políticas de borrado, cámara ni contraseña. Leer el aviso. Si se acepta, abrir Accesibilidad, buscar SafePhone en los servicios instalados y habilitarlo. Volver a SafePhone y pulsar «Activar modo infantil». Si Android restringe el permiso no hay filtro. Consultar la [ayuda de Android](https://support.google.com/android/answer/12623953?hl=es).

El botón de emergencias abre el marcador con 112 para España. No pulsa llamar. No probar con una llamada real. Comprobar antes la interfaz del sistema, el marcador y el acceso a la salida en un teléfono secundario.

## Instalación de prueba en un teléfono

Usar un teléfono secundario compatible con Android 10 o superior, sin datos personales y con una forma de restaurar su launcher habitual. El APK de laboratorio es de depuración: no es una versión de producción ni está validado para distribución. Activar temporalmente la depuración USB y, desde la carpeta que contiene el APK, instalar con `adb install -r SafePhone-Facil-0.4-lab.apk`. Confirmar que Android muestra la versión 0.4-lab. La actualización conserva los ajustes solo si la firma es compatible; si Android rechaza la actualización, no fuerces la desinstalación en un teléfono que contenga una configuración que quieras conservar, ya que se borrarán los ajustes locales.

Al configurar la app, guardar la clave de recuperación fuera del teléfono y crear un PIN adulto. Seleccionar SafePhone como Inicio y habilitar su servicio en Ajustes → Accesibilidad → Aplicaciones instaladas. El administrador del dispositivo es opcional; no hace falta habilitarlo para esta prueba. Activar el filtro solo después de comprobar el launcher y el método de salida.

### Lista de comprobación de seguridad

- Confirmar que SafePhone está activo como Inicio y que Accesibilidad muestra el servicio habilitado.
- Abrir una app permitida, incluida la app de teléfono, y verificar que se conserva su acceso. Probar una llamada normal solo entre teléfonos de prueba; no llamar a números de emergencia.
- Abrir una app no permitida y confirmar que SafePhone vuelve a Inicio. Repetir tras dos reinicios y después del primer desbloqueo.
- Revisar una notificación en el panel y probar su acción. Si abre una app no permitida, comprobar que el filtro devuelve a SafePhone; las notificaciones y sus acciones no se consideran contenido permitido por el filtro.
- Pulsar «Emergencias» y confirmar que Android abre el marcador con 112. No pulsar Llamar ni iniciar una llamada de prueba a emergencias. Verificar por separado que sigue disponible la función de emergencia nativa de la pantalla de bloqueo.
- En el teléfono de prueba, verificar la salida con PIN y con la clave de recuperación; después comprobar que Inicio, Accesibilidad y el administrador opcional se pueden retirar desde Android. Restaurar el launcher habitual al terminar.
- Comprobar que Ajustes del sistema siguen permitiendo desactivar Accesibilidad o cambiar el launcher. SafePhone no sustituye los controles del propietario del dispositivo ni garantiza protección antes del primer desbloqueo.

## Salir

Pulsar «Acceso familiar», introducir el PIN y pulsar «Desactivar». Seleccionar la pantalla de inicio habitual. Si se olvida el PIN, pulsar «Acceso familiar» → «He olvidado el PIN», introducir las 12 cifras sin espacios, pulsar «Recuperar» y elegir el inicio habitual. Se eliminan los verificadores del PIN y la clave, se desactiva el filtro y se solicita retirar el administrador y el servicio. Verificarlo en Ajustes. La clave antigua ya no sirve. Si faltan ambas credenciales o la app deja de responder, desactivar SafePhone en Ajustes de Android → Accesibilidad → Aplicaciones instaladas. En Aplicaciones → Aplicaciones predeterminadas → Inicio elegir el launcher habitual. Si se activó, retirar SafePhone en Seguridad → Aplicaciones de administración del dispositivo antes de desinstalar. Los menús varían por fabricante.

## Límites

El servicio usa el nombre de paquete de las ventanas y regresa a Inicio ante otras aplicaciones visibles en el launcher. No puede impedir que se abran brevemente. Las seis aplicaciones dependen de lo instalado y de la compatibilidad con el fabricante. El marcador y SMS dependen de los roles del sistema. WhatsApp se comprueba por certificado. No se restringen contenidos dentro de las apps, notificaciones, paneles de sistema, ventanas no identificadas ni navegación interna.

El PIN protege la salida y los enlaces a ajustes dentro de SafePhone una vez activo. Tras cinco fallos hay una espera de un minuto basada en el reloj del dispositivo. No hay un PIN universal. El APK de depuración no es apropiado para producción. Android mantiene el control de los permisos y reconecta el servicio si se conservan las condiciones necesarias. No se garantiza el filtro antes del primer desbloqueo. Cambiar de inicio, deshabilitar Accesibilidad, forzar la detención, borrar datos, desinstalar o arrancar en modo seguro pueden desactivar la protección. No sustituye una gestión integral. Sin permiso de Internet ni acceso a mensajes, contactos, micrófono, cámara o fotos. Sin base de datos remota ni historial de actividad. La configuración y el verificador del PIN se guardan en el dispositivo.

## Desarrollo

JDK 17, Gradle 8.11.1 y Android SDK 35. Desde la raíz ejecutar `gradle -p easy testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`. El script easy/smoke.sh está restringido a un emulador desechable y automatiza permisos del AVD para probar la aplicación. No reproduce la concesión manual ni una instalación externa en un móvil certificado.
