CubaPay SDK — assets requeridos

La aplicación anfitriona debe incluir esta carpeta en:
app/src/main/assets/cubapay/

Archivos:
- config.json: versión, applicationId, entorno, política de firma y timeout.
- licenses.json: UUID de Apklis habilitados y product_id internos.
- public_key.pub: clave pública PEM del grupo de licencias Apklis.

Los tres archivos son obligatorios para CubaPay.initialize(applicationContext).
El app_id de config.json y licenses.json debe coincidir exactamente con el applicationId.
En producción, require_response_signature debe ser true.
Los cambios requieren recompilar y distribuir la aplicación.
Consulte docs/INTEGRACION_DESARROLLADORES.md para ejemplos y validaciones.

No coloque claves privadas, tokens ni contraseñas en assets.
