# Manual del usuario final

## 1. ¿Qué es CubaPay?

CubaPay es la pantalla de pago integrada en una aplicación Android. En esta versión, el cobro de licencias se realiza mediante Apklis y Transfermóvil. CubaPay presenta la información de la operación y acompaña al usuario durante el pago.

La disponibilidad de los medios de pago, la cuenta y la confirmación dependen de Apklis, Transfermóvil, la conectividad y las condiciones del servicio del proveedor.

## 2. Antes de pagar

Comprueba que:

- Tienes Apklis instalado y has iniciado sesión.
- La aplicación desde la que compras está actualizada.
- Tienes conexión a Internet.
- Puedes utilizar Transfermóvil o tienes otro dispositivo con el que escanear el QR.
- La compra y el importe mostrados corresponden a lo que deseas adquirir.

Si Apklis solicita iniciar sesión, hazlo en la aplicación oficial. No compartas contraseñas, PIN ni códigos de autenticación con terceros.

## 3. Cómo realizar el pago

1. En la aplicación, selecciona el producto o licencia que deseas comprar.
2. Pulsa el botón de compra.
3. Espera mientras CubaPay conecta con Apklis y prepara la operación.
4. Revisa el importe y la moneda que aparecen en la hoja de pago.
5. Cuando aparezca el QR, pulsa **Pagar con Transfermóvil** si la aplicación está instalada.
6. Completa la operación dentro de Transfermóvil siguiendo sus indicaciones.
7. Regresa a CubaPay y espera la confirmación.
8. Cuando aparezca **Pago confirmado**, la aplicación integradora podrá activar el producto.

También puedes utilizar **Copiar datos del QR** o escanear el QR con otro dispositivo, si el método de pago y tu entorno lo permiten.

## 4. Qué significa cada estado

### Preparando tu compra

CubaPay está solicitando la operación al proveedor. Espera unos instantes y no inicies repetidamente la misma compra.

### Esperando confirmación del pago

El QR ya está disponible y la operación sigue pendiente. Completa el pago en Transfermóvil y mantén la pantalla de CubaPay abierta. El QR por sí solo no significa que el pago esté realizado.

### Pago confirmado

El SDK recibió una confirmación válida según el flujo implementado. La aplicación que ofrece el producto debe completar la activación correspondiente.

### No se pudo completar el pago

La operación terminó con un error o no pudo verificarse. Lee el mensaje y, si es necesario, contacta con el soporte de la aplicación indicando la hora aproximada y el identificador de operación. No envíes contraseñas, PIN, tokens ni capturas que expongan datos sensibles.

### Operación cancelada

Se cerró o canceló el seguimiento de la compra. La cancelación de la pantalla no es un reembolso. Si llegaste a completar un pago en Transfermóvil, verifica el movimiento por los canales oficiales antes de volver a pagar.

## 5. Si Transfermóvil no se abre

- Comprueba que Transfermóvil está instalado.
- Actualiza la aplicación desde su canal oficial.
- Vuelve a CubaPay y utiliza el QR desde otro dispositivo compatible, si está disponible.
- No copies ni compartas el contenido del QR en chats públicos.

## 6. Si el QR no confirma

1. Comprueba que el pago se completó en Transfermóvil.
2. Verifica la conexión a Internet del teléfono.
3. Regresa a la pantalla de CubaPay; al volver a primer plano, el SDK intenta restablecer el canal de confirmación y consultar el estado de la licencia.
4. No repitas el pago inmediatamente si no sabes si el primero fue procesado.
5. Si el estado sigue sin resolverse, consulta el historial/soporte oficial de Apklis o Transfermóvil y el soporte de la aplicación donde realizaste la compra.

El SDK puede finalizar la espera por tiempo de espera. Un `TIMEOUT` no demuestra por sí solo que el banco/proveedor haya rechazado o revertido el pago.

## 7. Seguridad

- Realiza el pago únicamente en las aplicaciones oficiales.
- Revisa el importe y los datos antes de confirmar.
- No compartas PIN, contraseña, códigos ni credenciales.
- No aceptes instrucciones para instalar APK desconocidos o entregar el control remoto del teléfono.
- Ante una operación dudosa, consulta directamente a los canales oficiales.

## 8. Soporte

Para recibir ayuda, facilita al soporte de la aplicación:

- Nombre y versión de la aplicación.
- Modelo de dispositivo y versión Android.
- Fecha y hora aproximada del intento.
- Mensaje de error y código técnico, si aparece.
- Identificador de operación que muestre la aplicación, si no contiene información sensible.

Nunca envíes contraseñas, PIN, token de sesión, datos bancarios completos ni el contenido íntegro del QR.
