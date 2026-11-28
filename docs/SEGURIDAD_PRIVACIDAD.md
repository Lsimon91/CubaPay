# Seguridad y privacidad

## 1. Controles presentes en el SDK

Según la implementación incluida:

- Lectura de identidad a través del proveedor oficial de Apklis y proyección de columnas requerida.
- Cierre del cursor después de la lectura.
- Token y código de cuenta utilizados en memoria para la comunicación con Apklis; no se exponen en la API pública.
- Metadatos de identidad limitados a nombre de usuario y dispositivo enmascarado.
- Comunicación HTTPS y WSS; el manifiesto del SDK deshabilita tráfico HTTP en claro.
- Timeouts de red configurables dentro del rango permitido.
- Sin reintento automático del POST de compra.
- Validación local de UUID y lista de licencias habilitadas.
- Verificación RSA/SHA-256 de respuestas cuando la política de firma lo exige.
- Una compra simultánea por proceso.
- Cierre de WebSocket y timeout de operación.
- QR mantenido para la operación activa; no se usa como almacén persistente de credenciales.

Estos controles describen el código de esta entrega; no constituyen una certificación de seguridad externa.

## 2. Responsabilidades del integrador

- Descargar la clave pública del grupo correcto y proteger su cadena de suministro.
- Mantener `require_response_signature=true` en producción.
- No incluir claves privadas, tokens ni secretos en assets, código o logs.
- No registrar el payload QR ni los headers de autorización.
- No conceder el producto al estado `Pending`.
- No asumir que un timeout equivale a rechazo o devolución.
- Mantener dependencias actualizadas y revisar avisos de seguridad.
- Proteger las funciones de valor alto en backend propio.
- Definir política de privacidad, retención y soporte de acuerdo con la legislación aplicable.

## 3. Datos que intervienen

| Dato | Uso | Exposición por API pública |
|---|---|---|
| Nombre de usuario Apklis | Metadato de identidad | Sí, como `username` |
| Identificador de dispositivo | Solicitud/verificación del proveedor | Solo enmascarado |
| Token de sesión Apklis | Autenticación hacia Apklis | No |
| Código de cuenta | Canal de confirmación | No |
| UUID de licencia | Selección de licencia y compra | Sí |
| Importe/moneda | Mostrar operación | Sí, en `Pending` |
| Payload QR | Presentar/transferir pago | Sí, en `Pending`; tratar como dato sensible de operación |
| Licencia/fecha de expiración | Resultado/verificación | Puede exponerse en `Paid`/verificación |

No recolectes ni almacenes estos datos más allá de lo necesario para prestar la función.

## 4. Limitaciones y riesgos conocidos

- El token de Apklis se utiliza en el dispositivo para realizar las solicitudes al proveedor.
- El cliente Android puede ser modificado o instrumentado; no es una raíz de confianza para un sistema financiero.
- El evento de mensajería y la consulta de licencia son parte del flujo cliente. El SDK no ofrece un libro contable propio ni una confirmación server-to-server para acreditar saldo.
- No se incluye Play Integrity, detección de root ni attestation.
- La configuración en assets puede extraerse del APK; no guardes secretos allí.
- La clave pública es pública, pero debe corresponder al grupo de licencias correcto.

## 5. Requisitos antes de un uso comercial de mayor riesgo

1. Backend propio con autenticación de aplicaciones/desarrolladores.
2. Confirmación server-to-server basada en un mecanismo oficial y documentado por Apklis.
3. Verificación de firma, autenticidad, idempotencia, protección contra replay y correlación de órdenes.
4. Libro contable auditable, conciliación y políticas de reverso.
5. Control de acceso, gestión de secretos, monitoreo y respuesta a incidentes.
6. Revisión de privacidad, retención y obligaciones regulatorias.
7. Pruebas de seguridad independientes.

No implementes un webhook supuesto ni acredites dinero con base exclusiva en un evento recibido por el teléfono.
