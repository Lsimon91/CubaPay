# Diagnóstico frecuente

### «Proveedor Apklis no disponible»
Comprueba Apklis instalado/actualizado, el permiso que declara el proveedor y la compatibilidad del dispositivo. La aplicación de referencia consulta la misma autoridad/URI.

### «Sin sesión Apklis»
Abre Apklis, inicia sesión y regresa a CubaPay. No copies el token a mano.

### HTTP 401/403
Sesión/token vencido, acceso no permitido al proveedor o API rechazó la cuenta. Reautentica en Apklis; no compartas token ni log completo.

### HTTP 404/400
UUID no existe, no corresponde al usuario/app, producto no disponible o API cambió. Verifica el UUID en Apklis.

### QR no abre Transfermóvil
Comprueba el paquete `cu.etecsa.cubacel.tr.tm`. Si no está instalado, escanea QR desde otro móvil y sigue las instrucciones de pago.

### Pago realizado, pero CubaPay no confirma
La confirmación usa el canal WebSocket pub/sub observado en la referencia. No desbloquees el producto solo por la captura/aviso bancario. Mantén el estado pendiente y verifica el estado con el método oficial disponible; el SDK no incorpora un endpoint de conciliación de transacción individual en esta versión.

### «Signature invalid»
Confirma que el PEM es la clave pública correcta para el grupo UUID. Debe ser un PEM `BEGIN PUBLIC KEY` y corresponder a la firma que Apklis envía en header `signature`. No uses la clave privada en el APK.
