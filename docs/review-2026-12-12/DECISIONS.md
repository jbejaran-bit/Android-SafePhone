# SafePhone: viabilidad y decisiones (fase 1)

Fecha: 12 de diciembre de 2026. Base: investigación documental. **Nada de esto se ha probado en un teléfono.**

## Veredicto

Técnicamente prometedor como prototipo. **No demostrado como producto comercial para familias.** El riesgo principal es la distribución, no el código.

## Hallazgos

| # | Hallazgo | Consecuencia | Fuente |
|---|---|---|---|
| 1 | Play Protect bloquea en el aprovisionamiento los DPC no aprobados por Android Enterprise | La instalación por QR de un DPC propio puede fallar en móviles reales | [1] [2] |
| 2 | La lista excluye financiación de dispositivos, vigilancia ajena a la gestión empresarial e instalación sin consentimiento. Está redactada pensando en empresas | No consta que un control parental se admita ni que se rechace | [1] |
| 3 | Android Management API se limita a proveedores EMM comerciales y de Device Trust | Un producto para familias probablemente no encaje | [3] |
| 4 | Google Play admite apps de control parental con `isMonitoringTool=child_monitoring` cuando aplica la política de monitorización | La app del padre tiene vía clara. Esto no aprueba el DPC del hijo | [4] |
| 5 | La verificación de desarrolladores se amplía a todo el mundo en 2027 | Hay que registrar identidad, paquete y clave de firma | [5] |
| 6 | La política FRP de un Device Owner no actúa si el borrado se hace desde Ajustes | Hay que bloquear ese borrado. FRP no impide borrar, solo condiciona la reactivación | [6] |
| 7 | WhatsApp ofrece cuentas gestionadas por padres, limitadas a mensajes y llamadas (en España, menores de 14 según la prensa consultada) | Recomendarlas. El bloqueo de Android no controla funciones internas de WhatsApp | [7] [8] |

## Decisiones

1. **Mantener Device Owner solo para laboratorio**, instalado por ADB en un móvil vacío. No es un método para clientes.
2. **No invertir en interfaz comercial ni en Samsung/Xiaomi** hasta resolver la aprobación del DPC.
3. **No depender de Android Management API** salvo respuesta favorable de Google.
4. **Backend:** sin decidir de nuevo. El informe anterior describe un servidor HTTPS y desbloqueo por firma, que no he revisado.
5. **Emergencias:** requisito que bloquea cualquier entrega. Deben probarse bloqueado, sin SIM, sin red y tras reiniciar.

## Alternativas si Google no aprueba el DPC

| Opción | Ventaja | Coste |
|---|---|---|
| Control parental sin Device Owner | Instalable por un padre | Bloqueo más débil y eludible. Requiere estudiar qué permisos admite Play |
| Venta a colegios o empresas vía un EMM aprobado | Vía de gestión establecida | Cambia el cliente y añade coste |
| Móviles preconfigurados | Control de la instalación | Logística y soporte. El DPC puede seguir necesitando aprobación. La política de Android Management API prohíbe modificar móviles para revenderlos |

## Pendiente de probar (hipótesis)

- Si WhatsApp abre enlaces en un navegador interno.
- Cómo actualizar WhatsApp con Google Play bloqueado.
- Accesos desde notificaciones, ajustes rápidos y compartir.
- Modo seguro, depuración USB y recovery en cada fabricante.

## Sin evaluar todavía

RGPD y protección de datos de menores (necesita revisión legal), costes operativos y comparación con productos existentes como Family Link.

## Fuentes

1. https://support.google.com/work/android/answer/16694822
2. https://github.com/googlesamples/android-testdpc/issues/283 (informe de usuarios)
3. https://developers.google.com/android/management/permissible-usage
4. https://support.google.com/googleplay/android-developer/answer/12955211
5. https://developer.android.com/developer-verification
6. https://developer.android.com/reference/android/app/admin/FactoryResetProtectionPolicy
7. https://techcrunch.com/2026/03/11/whatsapp-is-launching-parent-linked-accounts-for-pre-teens/
8. https://en.actualidadgadget.com/whatsapp-activa-las-cuentas-para-menores-bajo-control-parental-en-espana-y-el-resto-de-europa/
