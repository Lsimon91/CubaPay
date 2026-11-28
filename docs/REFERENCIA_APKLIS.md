# Adaptación del ZIP de referencia

La referencia `ApklisLicenseValidator-master` se inspeccionó como base del flujo UUID.

| Referencia | CubaPay |
|---|---|
| `ApklisDataGetter` | `ApklisIdentityReader` |
| `ApiService.payLicenseWithTF` | `ApklisApi.purchase` |
| `PaymentRequest(device, webhook)` | `ApklisPaymentRequest(device)` |
| `QrCode` | `ApklisQrResponse` |
| `QrDialogActivity` | `CubaPayQrActivity` |
| `ACTION_SEND` paquete Transfermóvil | Botón abrir Transfermóvil en QR Activity |
| `WebSocketClient` NATS | `ApklisNatsWebSocket` |
| `payment-license` | evento que entrega `Paid` |
| `verifyCurrentLicense` | API pública `CubaPay.verifyCurrentLicense` |
| firma RSA/SHA256 | `ApklisSignatureVerifier` |

CubaPay no copia los interceptores de logging de la referencia porque imprimen headers y respuestas, lo que podría revelar el token. Los valores sensibles no se loguean.

## Campos de identidad

CubaPay requiere que estén presentes `username`, `device_id`, `access_token` y `code`, pero solo expone al integrador el nombre y un ID de dispositivo enmascarado. No persiste la identidad en disco.

## Cambios respecto a referencia
- No usa servicio foreground ni permisos overlay innecesarios; la QR Activity es visible durante el pago.
- La petición POST no se reintenta automáticamente.
- Espera de confirmación limitada a 10 minutos.
- Una compra en curso por instancia SDK.
- UI de pago propia, pero QR payload y Transfermóvil intent respetan el flujo.
- La firma no se desactiva silenciosamente: el modo demo permite explícitamente firma opcional; producción exige clave pública y firma.
