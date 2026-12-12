# Resultados · 12 de diciembre de 2026

## Compilación local de entrega

Código 5111ebb. JDK 17, Gradle 8.11.1, AGP 8.9.1, Kotlin 2.1.10, SDK 35. Android 12 mínimo. Se ejecutaron scripts/integration.sh con :child:assembleDebugAndroidTest y lintDebug, scripts/verify-apks.sh y unittest de Python.

| Prueba | Resultado | Qué demuestra |
| --- | --- | --- |
| Ensamblado | Correcto | Dos APK debug y APK de instrumentación del módulo infantil |
| Android Lint | 0 errores, 5 avisos UseKtx | Cuatro sugerencias de uso de extensiones en Child y una en Parent |
| Autorización JVM | 12/12 en cada módulo | Dos claves, intruso, expiración, reloj anterior, acción cambiada, otro dispositivo, nonce, entradas rotas, repetición, carrera y orden desconocida |
| Transporte JVM | 2/2 en cada módulo | Validación de origen y reto firmado real entre cliente JVM y servidor Python temporal mediante HTTPS, con rechazo de repetición |
| Servidor Python | 5/5 | Intercambio, canales aislados, expiración, entrada inválida y reemplazo |
| Firma APK y permisos | Correcto | apksigner verifica v2 en ambos y aapt no encuentra permisos ajenos a la lista revisada |

Son 19 casos distintos en host. Los 14 casos compartidos se ejecutan dos veces. El test TLS usa claves JVM, no Android Keystore. Ejecutar Gradle sin scripts/integration.sh omite el caso de transporte HTTPS.

Los APK locales incluidos en el ZIP llevan estos SHA-256. Los de Actions pueden diferir por la clave de firma efímera.

- Familia · 39725ff34c1f842ba4ecb1443500ff232796af30853cae95061be745de30f799
- Infantil · 2858c45eb438a12aa847ce51d37113bdfaf8568ab2d92fcc551eb87ed29f45cf

## Emulador

[Android 15, ejecución 5](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/49025855348) superó el paso de emulador para b6d3add. Instalación con adb, apertura de las dos interfaces, asignación de Device Owner por dpm y comprobación del estado sin vincular. La asignación de laboratorio no prueba el alta QR.

[Android 15, ejecución 7](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/49026568016) completada correctamente con 5111ebb. El registro confirma instalación de las dos apps, arranque, asignación de es.safephone.child/.Admin y OK (1 test) del AndroidJUnitRunner. La prueba instrumentada en emulador desechable verificó el rechazo de aplicación de políticas antes de la vinculación. Después invocó directamente DevicePolicyManager y leyó la lista de Lock Task, la exclusión de com.android.settings, el bloqueo de desinstalación y las restricciones de restablecimiento, modo seguro, instalación, desinstalación y control de apps. Restauró las políticas de la prueba al salir.

El ensayo comprueba la configuración de API. No inició una sesión completa de Lock Task ni ejecutó intentos de evasión, borrado o llamadas. No acredita la recuperación de una familia ni la eficacia por fabricante. GitHub también avisó de que ejecuta varias acciones de Node 20 bajo Node 24. Revisar versiones de acciones antes de publicar.

## Matriz de aceptación pendiente en hardware

Registrar build, parche, operador, apps, resultado observable y recuperación en cada caso. Ninguno está certificado en teléfono físico.

| Caso | Resultado exigido |
| --- | --- |
| Alta QR | Verificar hash, claves de ambos adultos, identidad y rechazo de alta incompleta |
| Desinstalación y cambios | Sin retirada, borrado de datos ni cambio de inicio mientras está activo |
| Reinicio, modo seguro y corte de alimentación | Documentar estado antes y después de desbloquear, retorno a Inicio y recuperación |
| Ajustes, teclado y notificaciones | Sin accesos no autorizados desde paneles, notificaciones, permisos, compartir ni ajustes rápidos |
| Instalación y USB | Play, tiendas OEM, APK locales y depuración bloqueados. Evaluar ordenadores previamente autorizados |
| WhatsApp, SMS y galería | Comprobar enlaces, contenido web integrado, adjuntos, selectores, cuentas y actividad dentro de la tarea |
| Comunicaciones | Llamadas entrantes y salientes, SMS, audio de WhatsApp, bloqueo de pantalla, SOS y marcador mediante laboratorio autorizado |
| Accesibilidad | TalkBack, teclados requeridos, gestos y recuperación sin pérdida de acceso |
| Restablecimiento | Verificar restricción en Ajustes y documentar por separado recuperación oficial y FRP en equipo desechable |
| Autorización | Probar las dos firmas en móviles distintos, ausencia de red, reto caducado y pérdida de móvil |
| Actualizaciones | Confirmar continuidad del administrador, claves y política antes y después de actualizar |

## Fallos corregidos

Se corrigió la conexión de Gradle al repositorio de dependencias del laboratorio. El intento inicial de usar una API del marcador ausente en el SDK público falló al compilar. Se sustituyó por ACTION_DIAL para que el usuario confirme la llamada. Lint identificó la ausencia del archivo de módulo familiar, una constante de permiso incorrectamente expresada y el permiso USE_BIOMETRIC ausente. Se corrigieron y se repitió el análisis.
