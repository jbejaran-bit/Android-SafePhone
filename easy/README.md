# SafePhone Fácil · beta de laboratorio

Una app en español para Android 10 o superior. Instalar el APK de esta versión sin borrar el móvil, conectar un cable ni crear cuentas. No instalar los APK de Device Owner de la rama anterior.

1. Abrir SafePhone y crear un PIN familiar de seis cifras. Confirmarlo.
2. Pulsar «Elegir SafePhone» y seleccionarla como pantalla de inicio.
3. Leer el aviso. Si se acepta, abrir Accesibilidad, buscar SafePhone en los servicios instalados y habilitarlo. Volver a SafePhone y pulsar «Activar modo infantil». Si Android restringe el permiso no hay filtro. Consultar la [ayuda de Android](https://support.google.com/android/answer/12623953?hl=es).

El botón de emergencias abre el marcador con 112 para España. No pulsa llamar. No probar con una llamada real. Comprobar antes la interfaz del sistema, el marcador y el acceso a la salida en un teléfono secundario.

## Salir

Pulsar «Acceso familiar», introducir el PIN y pulsar «Desactivar». Seleccionar la pantalla de inicio habitual. Si se olvida el PIN o la app deja de responder, desactivar SafePhone en Ajustes de Android → Accesibilidad → Aplicaciones instaladas. En Aplicaciones → Aplicaciones predeterminadas → Inicio elegir el launcher habitual. Se puede desinstalar desde Ajustes.

## Límites

El servicio usa el nombre de paquete de las ventanas y regresa a Inicio ante otras aplicaciones visibles en el launcher. No puede impedir que se abran brevemente. Las seis aplicaciones dependen de lo instalado y de la compatibilidad con el fabricante. El marcador y SMS dependen de los roles del sistema. WhatsApp se comprueba por certificado. No se restringen contenidos dentro de las apps, notificaciones, paneles de sistema, ventanas no identificadas ni navegación interna.

El PIN protege la salida desde la app. Cambiar de inicio, deshabilitar Accesibilidad, forzar la detención, borrar datos, desinstalar o arrancar en modo seguro pueden desactivar la protección. No sustituye una gestión integral. Sin permiso de Internet ni acceso a mensajes, contactos, micrófono, cámara o fotos. Sin base de datos remota ni historial de actividad. La configuración y el verificador del PIN se guardan en el dispositivo.

## Desarrollo

JDK 17, Gradle 8.11.1 y Android SDK 35. Desde la raíz ejecutar `gradle -p easy testDebugUnitTest assembleDebug assembleDebugAndroidTest lintDebug`. El script easy/smoke.sh está restringido a un emulador desechable y automatiza permisos del AVD para probar la aplicación. No reproduce la concesión manual ni una instalación externa en un móvil certificado.
