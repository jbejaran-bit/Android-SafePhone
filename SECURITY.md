# Seguridad del prototipo

**No apto para uso familiar real.** Quien tenga acceso al dispositivo del adulto y conozca su credencial puede firmar. No registrar biometría del menor en los móviles administradores. Mantener el alta bajo supervisión, sin entregar el equipo hasta verificar la activación. No usar para vigilancia ni instalar sin autorización legítima.

## Autoridad

El DPC solo acepta el alta inicial desde componentes de aprovisionamiento protegidos por BIND_DEVICE_ADMIN y comprueba Device Owner. Conserva dos claves públicas distintas. Cada adulto tiene una clave P-256 en Android Keystore y usa BiometricPrompt por operación con biometría fuerte o credencial del sistema. Sin PIN de administrador local en el teléfono infantil. El móvil de reserva tiene el mismo poder de firma. No existe sustitución automática de claves ni revocación del móvil perdido. La pérdida de ambas claves exige recuperación oficial. Falta acreditar aislamiento físico de las claves por modelo.

Cada solicitud contiene versión, identificador aleatorio, acción y reto aleatorio de 256 bits. La respuesta ECDSA SHA-256 cubre el texto exacto. El teléfono conserva un reto activo en memoria, usa reloj monotónico, descarta a los 120 segundos y consume una sola vez. Reiniciar el proceso invalida solicitudes. El QR de alta puede reutilizarse en otro teléfono si se copia. Mantenerlo privado y eliminarlo tras el alta. El identificador mostrado se compara en ambos extremos.

El canal HTTPS utiliza el identificador de alta como capacidad. Quien vea el QR de solicitud podría leer o interferir con el buzón. No puede firmar solo con ese código. El servidor puede retrasar o sustituir solicitudes, por lo que el adulto debe reconocer el teléfono y confirmar la operación por otra vía. El protocolo no autentica criptográficamente el origen infantil ante el adulto. Para producción, añadir clave del equipo, verificación mutua, vinculación de un solo uso, revocación, protección de abuso y recuperación auditada.

## Privacidad y actualizaciones

Sin publicidad, analítica, permisos de SMS, contactos o archivos multimedia. La cámara lee QR localmente y la galería se abre en una app externa. El servidor de ensayo recibe IP, identificador, acción, reto y firma. No registra cuerpos, mantiene como máximo 512 canales en memoria y purga entradas caducadas en la siguiente petición. Revisar también registros del proxy. El resto de apps mantiene su propio tratamiento de datos.

Las compilaciones debug admiten depuración y no deben distribuirse en producción. Para publicar, custodiar clave estable fuera del repositorio, separar firma y compilación, verificar el hash y el certificado del APK, desactivar depuración, revisar dependencias y establecer distribución de actualizaciones firmadas con pruebas de migración, interrupción y recuperación. El hash del QR solo valida la descarga inicial. No hay actualizador propio. Probar actualizaciones de sistema y WhatsApp con las políticas activas. No degradar la seguridad del sistema para mantener el bloqueo.

## Riesgos antes del piloto

- Lock Task controla actividades y tareas. No filtra contenidos de WhatsApp, mensajes RCS, cuentas de la galería, enlaces internos, selectores o superficies de sistema. Validar cada ruta y combinación con accesibilidad.
- El alta incompleta, un proceso interrumpido al aplicar políticas o cambios de paquetes pueden dejar políticas parciales. Se intenta restaurar tras fallo al activar. No existe transacción atómica del sistema. Verificar recuperación después de cortes en todas las fases.
- El receptor de arranque intenta reaplicar políticas. La entrada a Lock Task requiere que Inicio esté en primer plano. No se afirma protección antes del primer desbloqueo.
- Nunca realizar llamadas reales a emergencias para probar. Usar coordinación con laboratorio de telefonía autorizado. Detener la certificación si hay interferencia con accesibilidad o llamadas.
- Comunicar fallos de forma privada al titular del repositorio, con modelo, versión, perfil, paso y resultado. No adjuntar datos del menor, enlaces privados, QR, registros de llamadas, credenciales ni fotografías.

## Validación de la rama avanzada

La rama `feature/advanced-device-owner-controls` parte del código avanzado de `main`; SafePhone Fácil 0.4 sigue aislado en su propia rama. En esta rama, el intent de emergencia conserva `tel:112` aunque Android no clasifique el número como emergencia. Esto evita abrir un marcador con un URI vacío, pero solo solicita `ACTION_DIAL`: no prueba que una SIM, operador, país o marcador enrute la llamada ni sustituye la opción de emergencia de la pantalla bloqueada.

Se añadió una prueba de emulador que intenta abrir Ajustes del sistema desde Home durante Lock Task y exige que SafePhone siga en primer plano y el bloqueo confirmado. La ejecución previa del workflow Android en `24f2e33349734ecc6ea9df9ff115956dd8803b5a` no contiene estos cambios; no cuenta como validación de esta rama. Hasta ejecutar el workflow Android sobre el commit de esta rama, la nueva prueba y el cambio de intent están **sin verificar**. Incluso con CI verde, siguen pendientes las comprobaciones en hardware real, llamadas de prueba no urgentes coordinadas, la ruta de emergencia sin llamada real y la elegibilidad de aprovisionamiento empresarial.
