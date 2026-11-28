# Arquitectura CubaPay 1.0

## Alcance real de la entrega

Esta entrega contiene la app Android de diagnóstico/prueba y el SDK de pagos UUID. No contiene un backend comercial propio. Las compras y confirmaciones siguen el API, QR, Transfermóvil y WebSocket de Apklis descritos en el ZIP de referencia.

## Flujo

```text
Aplicación integradora
  └─ CubaPay SDK
       ├─ consulta ApklisLicenseProvider/account_data
       ├─ POST api.apklis.cu/license/v1/license/{uuid}/pay-with-transfermovil/
       ├─ comprueba firma (según configuración)
       ├─ genera QR con payload devuelto
       ├─ abre Transfermóvil mediante ACTION_SEND
       ├─ escucha wss://pubsub.mprc.cu
       └─ callback Pending / Paid / Cancelled / Failed
```

## Contratos observados en referencia
- Content URI: `content://cu.uci.android.apklis.ApklisLicenseProvider/account_data`
- Columnas: `username`, `device_id`, `access_token`, `code`
- POST pago: `https://api.apklis.cu/license/v1/license/{uuid}/pay-with-transfermovil/`
- Body: `device`, `webhook_url` opcional
- QR: `id_transaccion`, `importe`, `moneda`, `numero_proveedor`, `version`
- WebSocket: `wss://pubsub.mprc.cu`, NATS subscribe `APKLIS_DEVICES.{code}.{deviceId}`
- Evento: JSON type `payment-license`, message name
- Verificación: `https://api.apklis.cu/license/v1/license/verify/`
- Body verificación: `package_name`, `device`

Estos datos se tomaron del proyecto de referencia aportado. No son una afirmación de que la API sea un contrato público inmutable; cambios de Apklis pueden requerir actualizar el SDK.

## Futura plataforma CubaPay

Antes de activar saldo y retiros, implementar backend autenticado con desarrolladores, aplicaciones, UUID/productos, operaciones, ledger, comisiones y solicitudes de retiro. La acreditación debe originarse en una notificación server-side verificable, no en un callback Android. No se incluye en esta entrega por falta de un contrato de webhook/settlement verificado.
