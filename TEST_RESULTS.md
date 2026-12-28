# Resultados · actualizado 22 de diciembre de 2026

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

## Repetición independiente del 12 de diciembre de 2026

Revisión de entrada 72c677b. Solo se incorporaron documentos y sus hashes. No se modificaron fuentes ni tests. La caché inicial de Gradle no contenía el plugin Android, por lo que falló el primer intento sin red. Se resolvieron las dependencias con el proxy del entorno y se ejecutó clean antes de compilar.

- Compilación local de ambos APK y del APK de instrumentación con 127 tareas ejecutadas, sin reutilizar resultados de tareas anteriores. Lint devolvió cero errores y cinco avisos.
- Los XML de JUnit de cada módulo registraron 12 pruebas de autorización y 2 de transporte, cero omitidas y cero errores. Se repitieron también por separado mediante JUnitCore con HTTPS local. Python pasó los 5 casos del servidor. Total de casos diferentes en host, 19.
- Se comprobó el ZIP original. Todos los nombres y los hashes SHA-256 de las entradas descomprimidas coinciden con la nueva compilación, 146 de 146 en Infantil y 145 de 145 en Familia. Las firmas v2 son válidas. Las claves debug son distintas, por lo que los APK completos tienen hashes diferentes. No mezclar versiones ni usar la nueva compilación como actualización de la original.
- Nueva huella SHA-256 del certificado de laboratorio f744516090f497dee5e5ea3994dc11dd6187882b0f2c27bfc99790d000e60b80. APK infantil ce5c9509c0f37a51e6df370e9c565104709035b00fe24b594769c12f913ebe4f. APK familiar 4584ab52602829ecc8844d42332791f4fb3ea4490f9bb404b87210aae284827d.
- [Ejecución 8 en GitHub Actions](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/49030725581). Pasó la prueba de Android 15 en emulador. Se repitieron la apertura de las dos apps, la asignación del rol por ADB, la comprobación de estado sin vincular y el test instrumentado de políticas aisladas. Sin validación de alta QR, llamadas, bloqueo efectivo, reinicio o recuperación en hardware.

## 22 de diciembre de 2026 — marcador de emergencia (PR #2)

- [Actions #70](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/51107309911) FALLÓ en el smoke del emulador antes de EmergencyTest/Cycle (espera fija de 3 s antes de volcar la UI). Corrección `9417cb6`: reintentos de comprobación de pantalla.
- [Actions #71](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/51112450087) PASÓ en emulador API 35 con KVM: build/lint, OwnerTest OK, EmergencyTest OK, Cycle OK — marcador abierto y retorno con Android LOCKED, LOCKED tras reinicio, recuperación firmada verificada. PR #2 fusionado en `c1f18eef`.
- Sin probar: hardware físico/marcadores OEM, llamada de emergencia real (nunca se cursa por diseño), alta por QR.
