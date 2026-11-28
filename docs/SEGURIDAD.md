# Seguridad CubaPay — controles y límites

## Implementado en SDK 1.0.0
- Identidad consultada desde el ContentProvider de Apklis con proyección mínima de cuatro columnas.
- Cursor cerrado con `finally/use`.
- Token y código de cuenta solo en memoria para la petición; nunca se muestran en UI ni se escriben en logs.
- TLS HTTPS y WSS; tráfico HTTP en claro bloqueado en manifiesto.
- HTTP timeouts y sin reintentos automáticos de POST para evitar duplicar operaciones.
- Respuestas HTTP con lectura controlada y mensajes de error limitados.
- Verificación RSA/SHA-256 de la cabecera `signature` si se configura clave pública; modo estricto exige firma y clave.
- UUID validado antes de solicitar pago.
- Una compra simultánea por proceso SDK.
- QR payload se usa para el intento actual y no se persiste en preferencias.
- Cierre de WebSocket y timeout de operación.
- No se almacenan números de cuenta, PIN, contraseña ni credenciales bancarias.

## Configuración

La app demo usa modo `TEST` con firma opcional porque no se incluyó la clave pública específica del grupo Apklis. El endpoint de la API sigue siendo `api.apklis.cu` y puede iniciar un pago real. En producción, `CubaPayConfiguration` obliga a:

- `environment = PRODUCTION`
- `requireResponseSignature = true`
- `apklisResponsePublicKeyPem` no vacío

La firma se valida con RSA `SHA256withRSA` y el payload JSON con el orden de campos que usa la referencia.

## Riesgos/limitaciones pendientes
- El token de Apklis es leído en el dispositivo y se envía al API de Apklis como Bearer, igual que la referencia. CubaPay no dispone en esta versión de un servidor de identidad que pueda verificar ese token por separado.
- El evento `payment-license` de pub/sub se consume según el flujo de referencia; el SDK no puede garantizar una confirmación financiera independiente ni correlacionar el evento con una orden interna de CubaPay. Para el ledger de ingresos y retiros hace falta una integración server-side/Webhook verificable con Apklis.
- No hay detección de root, attestation ni Play Integrity; esas señales no son universalmente disponibles en el entorno cubano y no se consideran una base de autenticación.
- No hay cuenta propia, wallet, API backend, saldo contable, retiros ni antifraude server-side en este paquete.
- El SDK no debe considerarse una autoridad para productos de alto valor en un juego con servidor propio; valida el flujo del proveedor y devuelve callbacks, pero un cliente Android puede ser modificado.

## Reglas de producción
1. Obtener y configurar la clave pública correcta para el grupo UUID.
2. Mantener firma estricta.
3. Implementar el backend CubaPay con verificación de eventos/Webhooks de Apklis antes de acreditar saldos.
4. Validar que el webhook tiene firma, autenticación y replay protection; no inventar una autenticación que Apklis no documente.
5. Ledger con doble entrada, idempotencia y ajustes compensatorios; nunca editar saldo sin transacción auditada.
6. Retiro: reautenticación y período de enfriamiento para cambios de destino.
7. Revisión de privacidad/retención y prueba de seguridad independiente.
