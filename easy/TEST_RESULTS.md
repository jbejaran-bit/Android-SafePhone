# SafePhone Fácil 0.3.1-lab · 13 de diciembre de 2026

[GitHub Actions 49123015354](https://github.com/jbejaran-bit/Android-SafePhone/actions/runs/49123015354) · commit 1ac19fead5a749a132e80d42c7ce12adb4d5dec9 · artefacto 16679314197. SHA-256 del APK de depuración `13511eb8ebbee19624abd0f0fc04c010b57ac624f69f0d084a869e3f587260a5`.

Compilación, pruebas unitarias, lint y una prueba instrumentada completadas. Emulador Android 15. El laboratorio asigna Inicio, administrador y Accesibilidad con herramientas del emulador. No valida el proceso de concesión manual. Ningún móvil físico probado.

| Prueba | Observación |
|---|---|
| PIN y recuperación | Alta por interfaz. Se rechazó el PIN erróneo por código. La recuperación por interfaz eliminó los verificadores, desconectó el servicio y retiró el administrador. La otra app volvió a ser accesible. |
| Emergencias | El botón abrió el paquete del marcador. El código solicita tel:112. No se comprobó el número mostrado, una llamada, SOS ni la pantalla bloqueada. |
| Reinicio | Tras la prueba de recuperación se creó una configuración independiente. El Reloj volvió a Inicio antes y después de dos reinicios, con pantalla desbloqueada y 10 s de espera. Sin evidencia para el intervalo de arranque. |
| Ajustes directos | Con el filtro activo, Android abrió Accesibilidad, Inicio y ficha de SafePhone por intent del laboratorio sin PIN familiar. No se probó la desinstalación efectiva. |
| Notificación | El toque ejecutó qa.CLICK en la otra app. A los 5 s estaba SafePhone en primer plano. No se filtran respuestas ni acciones rápidas. |
| Panel rápido y recientes | El panel de sistema apareció. Se invocó Recientes y se volvió a Inicio. El filtro seguía actuando al lanzar Reloj después. Sin prueba de todas las acciones ni de selección de tarjeta. |
| Pantalla dividida | Solicitud enviada. Solo se registraron contenedores multi-window invisibles. No concluyente. |
| Enlace HTTPS | Intent dirigido a la app de prueba. Se observó Inicio después, sin confirmación independiente de recepción. WhatsApp y sus vistas internas no probados. |

Historial de fallos en Actions. 49103247852 dejó Reloj delante antes del reinicio. 49120714976 lo dejó delante tras reiniciar. Se quitó la espera de agrupación de eventos de 75 ms. 49121601775 y 49122331191 agotaron los tiempos de la interfaz de recuperación o creación del PIN. Se comprobaron los campos y botones antes de actuar y se amplió la espera de pruebas. Una ejecución correcta no descarta intermitencias.
