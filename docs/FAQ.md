# Preguntas frecuentes

## ¿CubaPay procesa directamente el dinero?

No. En esta versión, el SDK integra el flujo de licencias de Apklis y Transfermóvil. No contiene una wallet ni una infraestructura propia de liquidación.

## ¿Qué necesita la app para integrarse?

El módulo `cubapay-sdk`, los tres assets obligatorios, un `applicationId` coincidente con `app_id`, UUID reales y la clave pública correspondiente.

## ¿Puedo iniciar una compra sin iniciar sesión en Apklis?

No. El SDK necesita la identidad de una sesión Apklis disponible en el proveedor del dispositivo.

## ¿Qué significa `Pending`?

Que el QR/operación está pendiente de pago o confirmación. No habilites la compra en ese estado.

## ¿El QR significa que ya pagué?

No. El QR contiene los datos para efectuar el pago. Debes completar el flujo en Transfermóvil y esperar confirmación.

## ¿Qué pasa si cierro CubaPay?

El SDK cancela el seguimiento local al cerrarse la pantalla de pago. Eso no revierte un pago que ya se haya completado. Comprueba el estado con el proveedor antes de repetirlo.

## ¿Qué significa `TIMEOUT`?

Que el SDK dejó de esperar después de su ventana máxima de 10 minutos. No prueba que el proveedor haya rechazado o devuelto el pago.

## ¿Por qué `isLicenseEnabled()` devuelve false?

El UUID no existe, está deshabilitado o el SDK no se inicializó correctamente. Comprueba `licenses.json` y recompila la app anfitriona.

## ¿Puedo cambiar los UUID remotamente?

No con esta versión. La configuración se lee de assets incluidos en el APK. Un cambio requiere nueva compilación y distribución.

## ¿La clave pública es secreta?

No. Es una clave pública, pero debe ser la del grupo de licencias correcto. Nunca incluyas la clave privada.

## ¿Puedo usar el SDK como backend de mi negocio?

No. Es una biblioteca Android cliente. No proporciona backend, wallet, saldos, retiros, conciliación ni panel de desarrolladores.

## ¿Puedo confiar en el callback `Paid` para acreditar saldo a un desarrollador?

No para un ledger financiero. Un callback de cliente puede ser manipulado. Para acreditar saldos necesitas confirmación server-to-server autenticada y un backend propio.

## ¿Por qué no se abre Transfermóvil?

Comprueba que el paquete oficial está instalado y actualizado. Si no se puede abrir, usa el QR desde otro dispositivo si el entorno lo permite.

## ¿Qué debo enviar a soporte?

Versión de la app, modelo/Android, fecha aproximada, mensaje de error y código técnico. No compartas token, contraseña, PIN ni contenido QR.
