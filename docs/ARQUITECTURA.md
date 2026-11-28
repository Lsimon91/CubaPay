# Arquitectura y flujo técnico

## 1. Componentes

```text
Aplicación Android integradora
  ├─ assets/cubapay/
  │    ├─ config.json
  │    ├─ licenses.json
  │    └─ public_key.pub
  └─ CubaPay SDK
       ├─ CubaPay             API pública / coordinación
       ├─ CubaPayAssets       carga y validación de configuración
       ├─ ApklisIdentity      lectura de identidad de Apklis
       ├─ ApklisApi           solicitudes HTTPS
       ├─ SignatureVerifier   verificación RSA
       ├─ CubaPayQrActivity   hoja de pago y QR
       ├─ ApklisNatsWebSocket seguimiento de confirmación
       └─ CubaPayNotificationService notificaciones de estado
```

## 2. Flujo de compra

1. La app integradora llama a `CubaPay.purchase(activity, uuid, callback)`.
2. El SDK comprueba inicialización, formato UUID, habilitación local y exclusividad de compra.
3. Lee del proveedor de Apklis la identidad necesaria para autenticar la operación.
4. Envía la solicitud de pago al endpoint de Apklis.
5. Si la respuesta contiene una licencia directa, valida la firma y emite `Paid`.
6. Si la respuesta contiene datos QR, crea el payload Transfermóvil y valida su firma.
7. Muestra `CubaPayQrActivity`, conecta al WebSocket/NATS y emite `Pending`.
8. El usuario realiza el pago fuera de la hoja CubaPay, normalmente en Transfermóvil.
9. El SDK recibe el evento `payment-license` o, al regresar a la pantalla, intenta recuperar conexión y verificar la licencia actual.
10. El SDK cierra el seguimiento y emite el resultado terminal.

## 3. Contratos de proveedor observados en el código

Los endpoints y formatos implementados en esta versión son específicos de la integración actual con Apklis:

- Proveedor de identidad: `content://cu.uci.android.apklis.ApklisLicenseProvider/account_data`
- API de pago: `https://api.apklis.cu/license/v1/license/{uuid}/pay-with-transfermovil/`
- API de verificación: `https://api.apklis.cu/license/v1/license/verify/`
- Canal WebSocket: `wss://pubsub.mprc.cu`
- Paquete Transfermóvil: `cu.etecsa.cubacel.tr.tm`
- Evento de pago consumido: `payment-license`

El SDK construye el payload QR con `id_transaccion`, `importe`, `moneda`, `numero_proveedor` y `version`. Los contratos pueden cambiar si el proveedor modifica su servicio; confirma siempre la documentación vigente de Apklis antes de una publicación.

## 4. Firma de respuestas

La clave pública PEM se carga desde `assets/cubapay/public_key.pub`. La verificación implementada usa RSA/SHA-256 sobre el payload canónico correspondiente a la respuesta. En producción `require_response_signature` debe estar activado.

La validación de formato de la clave no acredita su procedencia. Debe descargarse desde el grupo de licencias correcto.

## 5. Confirmación y recuperación

El SDK sigue el evento por WebSocket/NATS. Como el canal de mensajería puede perder temporalmente conectividad y no debe asumirse que almacena eventos, la implementación intenta reconectar y consulta la licencia actual al regresar la Activity a primer plano. Compara el resultado con una línea base capturada antes del pago para detectar un cambio de licencia.

Este mecanismo es una recuperación cliente. No equivale a una confirmación financiera independiente ni sustituye una integración server-to-server.

## 6. Límites arquitectónicos

Esta entrega no contiene servidor CubaPay. En particular, no hay:

- registro/autenticación de desarrolladores;
- catálogo remoto ni gestión web de productos;
- wallet o saldo;
- libro contable de doble entrada;
- comisiones, liquidaciones ni retiros;
- conciliación financiera propia;
- webhook autenticado de pagos hacia un backend CubaPay;
- mecanismo antifraude server-side.

La aplicación integradora recibe el resultado del SDK en el dispositivo. Para productos de valor elevado, no uses un callback de cliente como única prueba de autorización. Diseña un backend con confirmación de proveedor autenticada, idempotencia, protección contra repetición y auditoría.
