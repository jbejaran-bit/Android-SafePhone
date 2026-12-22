# SafePhone · Android parental controls prototype

**Lab evaluation only.** Emergency access, accessibility and recovery still require physical-device testing. Use an emulator or a dedicated test device.

The child app provides a restricted launcher. A separate parent app signs requests with a key in Android Keystore. The child app checks authorization before applying a change. The two apps can exchange requests by QR code without a hosted service.

[Recorded test results](TEST_RESULTS.md) · [Security design](SECURITY.md) · [Emergency dialer fallback](https://github.com/jbejaran-bit/Android-SafePhone/commit/c1f18eef5172151bcd4469ecae88810cf9dcd2b1) · [Hardware pilot branch](https://github.com/jbejaran-bit/Android-SafePhone/tree/feature/advanced-hardware-pilot)

The hardware pilot is an experimental branch. It has a separate history and may lack fixes on main.

## Emergency access design

Emergency access must never depend on one app. SafePhone collects every enabled **system** package that resolves `ACTION_DIAL tel:112`, ranked default dialer first, then known dialers, then any other system handler. All of those packages are allowlisted in Lock Task, and SafePhone refuses to lock if none resolve. The emergency button opens the best candidate with `ACTION_DIAL`, so the user always sees the dialer and confirms any call — SafePhone never places a call itself. If no candidate resolves, it falls back to a generic unpinned `ACTION_DIAL` instead of failing. Verify the emergency UI **without placing a test emergency call**. See PR #2 (merge `c1f18eef`) and [test results](TEST_RESULTS.md).

## Emulator smoke test (disposable emulator only)

`scripts/smoke.sh` changes the Device Owner of the attached emulator — never run it on a personal phone.

1. Boot a disposable API 35 emulator (`google_apis`, x86_64) and confirm `adb get-serialno` reports an `emulator-*` device.
2. Build the debug and instrumented APKs (see Reproducción below).
3. Run `bash scripts/smoke.sh`.
4. Expected: both apps open, Device Owner is set on the empty emulator, `OwnerTest`, `EmergencyTest` and `Cycle` each report `OK (1 test)`, the dialer opens and returns while Android is LOCKED, the device is LOCKED again after reboot, and signed recovery clears restrictions. No real call is placed.

CI runs the same script on a KVM-accelerated API 35 emulator (see TEST_RESULTS.md).

## Known limits

Lab prototype: no physical-device/OEM validation yet, no automatic key revocation (a lost parent phone stays authorized until reprovisioning), and the relay is an optional in-memory mailbox with no hosted service. Details: [SECURITY.md](SECURITY.md), [COMPATIBILITY.md](COMPATIBILITY.md), [TEST_RESULTS.md](TEST_RESULTS.md).

## Guía de laboratorio

Prototipo de laboratorio. Los APK de depuración son instalables para evaluación. **No activar en un teléfono de uso real ni borrar datos para probarlo.** Aún no se ha validado la continuidad de las llamadas, la accesibilidad ni la recuperación en hardware.

| Módulo | Función |
| --- | --- |
| child | Inicio en Compose, DPC, comprobaciones previas, restricciones y autorización |
| parent | Clave en Android Keystore, autenticación en cada firma, QR de alta y respuesta |
| shared | Protocolo de firmas, lector, pantalla y transporte HTTPS |
| relay | Buzón opcional en memoria sin base de datos |

## Reproducción

Linux con JDK 17, Gradle 8.11.1, Android SDK 35, Build Tools 35.0.0, Python 3 y OpenSSL. Exportar ANDROID_HOME y configurar PATH. Android Studio también puede importar settings.gradle.

```bash
python3 -m unittest discover -s relay -v
bash scripts/integration.sh :child:assembleDebugAndroidTest
bash scripts/verify-apks.sh
```

La última línea de verificación devuelve el SHA-256 Base64 URL del APK infantil. Los archivos están en child/build/outputs/apk/debug y parent/build/outputs/apk/debug. En Actions, abrir el artefacto SafePhone-lab. El certificado de depuración puede cambiar entre máquinas. No mezclar APK y hash de ejecuciones distintas.

## Inspección sin administrar el dispositivo

Instalar ambos APK en un emulador desechable y abrir las dos apps. La aplicación infantil indicará los requisitos ausentes. Instalar un APK por sí solo no otorga Device Owner. El script de CI scripts/smoke.sh cambia el propietario de un emulador vacío. No ejecutarlo en un móvil personal.

## Alta controlada del laboratorio

**Condición previa.** Android Enterprise exige la aprobación del controlador para instalarlo durante el aprovisionamiento empresarial. SafePhone no tiene aprobación confirmada. Este flujo describe el diseño pendiente de validación. ADB solo prueba el estado sin vincular. Ver [revisión de viabilidad](docs/review-2026-12-12/REVIEW.md).

1. Reservar un terminal de pruebas sin datos y dos móviles de adulto con credencial segura. Comprobar previamente copia restaurable, cuentas Google y OEM, autenticadores, eSIM y acceso de recuperación. No entregar el terminal al menor durante la configuración.
2. En ambos móviles adultos instalar Familia. En el de reserva elegir «Mostrar mi clave pública». Con el principal leerla mediante «Escanear clave de recuperación». Guardar el segundo dispositivo separado y protegido.
3. El integrador debe servir el APK infantil exacto en una URL HTTPS directa, sin redirecciones ni credenciales en la URL. Comprobar de forma independiente su hash. Introducir URL y hash en Familia. Dejar servidor vacío para operación local. No hay servidor de descargas incluido.
4. Generar el QR una sola vez. En la bienvenida de un equipo nuevo compatible, tocar seis veces el fondo, conectar a Wi-Fi y escanearlo. Aceptar la gestión solo si se reconoce el administrador. No reutilizar ni compartir el QR. Si el fabricante no ofrece este flujo, detener el alta.
5. Con el adulto presente, instalar y configurar WhatsApp oficial mediante un canal legítimo, las apps de sistema y el bloqueo de pantalla. Abrir SafePhone y comparar el identificador de familia. Permitir cámara para lectura local de QR. Verificar llamadas normales, interfaz de emergencia **sin cursar llamadas de prueba a emergencias**, accesibilidad y retorno a Inicio. Si falla algo, detener la prueba.
6. Solicitar activación. En Familia leer la solicitud, comprobar la acción y el identificador, autenticar y mostrar la firma. En el teléfono de pruebas leer la firma en menos de dos minutos. Para salir, solicitar desbloqueo y repetir. El segundo adulto puede firmar presencialmente con su móvil registrado. La salida libera las políticas de SafePhone y mantiene Device Owner. No borra datos ni elimina el PIN del sistema.
7. Si se pierde un móvil adulto, usar el de reserva para liberar el teléfono y detener el piloto. La clave perdida continúa autorizada hasta reprovisionar. No hay revocación automática. Si se pierden ambos, recurrir al proceso oficial del fabricante con prueba de propiedad.

## Modo remoto opcional

En un entorno de ensayo aislado, ejecutar python3 relay/server.py. Escucha en 127.0.0.1:8090. Situar detrás de un proxy HTTPS con certificado confiable, límites de solicitudes y sin registro de cabeceras ni cuerpos. Registrar ese origen HTTPS al crear el QR. El menor solicita la operación, el adulto consulta y firma desde Familia y el menor pulsa «Comprobar respuesta remota». La aplicación solo conserva el último canal remoto. No hay órdenes silenciosas, conexión persistente ni servicio alojado. El QR presencial funciona sin este servidor.

Consultar [resultados](TEST_RESULTS.md), [seguridad](SECURITY.md), [compatibilidad](COMPATIBILITY.md), [decisiones](DECISIONS.md), [avance](PROGRESS.md) y [siguiente fase](ROADMAP.md).
