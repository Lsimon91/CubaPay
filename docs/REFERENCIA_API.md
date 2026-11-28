# Referencia de API pública

Paquete: `cu.cubapay.sdk`

## `CubaPay`

Objeto de entrada principal del SDK.

### `initialize(context: Context)`

Carga `assets/cubapay/config.json`, `licenses.json` y `public_key.pub` desde el contexto de la app anfitriona. Debe ejecutarse antes de comprar o verificar licencias.

Puede lanzar una excepción de configuración si los assets no existen o no superan las validaciones. Conviene inicializar desde `Application.onCreate()` y controlar los fallos.

### `isInitialized(): Boolean`

Indica si `initialize()` terminó correctamente.

### `isLicenseEnabled(uuid: String): Boolean`

Devuelve `true` si el UUID está configurado y habilitado en `licenses.json`.

### `getProductId(uuid: String): String?`

Devuelve el `product_id` configurado para un UUID habilitado; `null` si no está disponible.

### `checkApklisIdentity(context: Context): ApklisIdentityStatus`

Valores:
- `PROVIDER_UNAVAILABLE`: proveedor no disponible.
- `ACCOUNT_NOT_AUTHENTICATED`: no se encontró sesión válida.
- `ACCOUNT_AVAILABLE`: datos de identidad disponibles.

### `getIdentityInfo(context: Context): CubaPayIdentityInfo?`

Devuelve metadatos seguros:
- `username: String`
- `deviceIdMasked: String`

No devuelve token ni código de autenticación.

### `purchase(activity: Activity, uuid: String, callback: CubaPayPurchaseCallback)`

Inicia una compra para un UUID configurado. Solo se permite una compra simultánea.

El callback puede recibir:
- `CubaPayPaymentStatus.Pending`
- `CubaPayPaymentStatus.Paid`
- `CubaPayPaymentStatus.Cancelled`
- `CubaPayPaymentStatus.Failed`

El callback se entrega en el hilo principal. No concedas el producto en `Pending`.

### `cancelCurrentPurchase()`

Cancela localmente la operación activa y detiene el seguimiento. No revierte un pago ya completado.

### `verifyCurrentLicense(context: Context, packageName: String, callback: CubaPayVerificationCallback)`

Consulta al proveedor la licencia asociada al package name indicado.

Resultados:
- `CubaPayVerificationResult.Success`, que contiene `CubaPayLicenseVerification`.
- `CubaPayVerificationResult.Failed`, que contiene código/mensaje de error.

En `Success`, revisa `verification.isLicensed` y `verification.isVerified`. `Success` no significa necesariamente que exista una licencia activa.

## Tipos y propiedades

### `CubaPayPaymentStatus`

- `Paid(transactionId, uuid, license?, expiresAt?)`
- `Pending(transactionId, uuid, amount, currency, qrPayload)`
- `Cancelled(uuid)`
- `Failed(uuid?, code, message, httpCode?)`

`license`, `expiresAt`, `uuid` y `httpCode` pueden ser opcionales según el tipo.

### `CubaPayError`

- `NOT_INITIALIZED`
- `INVALID_UUID`
- `UUID_NOT_CONFIGURED`
- `APKLIS_PROVIDER_UNAVAILABLE`
- `APKLIS_LOGIN_REQUIRED`
- `NETWORK`
- `API_REJECTED`
- `INVALID_API_RESPONSE`
- `SIGNATURE_INVALID`
- `WEBSOCKET`
- `TRANSFERMOVIL_NOT_INSTALLED`
- `CANCELLED`
- `TIMEOUT`
- `INTERNAL`

### `CubaPayIdentityInfo`

- `username: String`
- `deviceIdMasked: String`

### `CubaPayConfiguration`

Modelo de configuración de la API:
- `appId: String`
- `environment: CubaPayEnvironment` (por defecto `TEST`)
- `apklisResponsePublicKeyPem: String?`
- `requireResponseSignature: Boolean` (por defecto `true`)
- `requestTimeoutMs: Long` (por defecto `30000`, rango 5000–120000)

La configuración usada por la inicialización normal procede de los assets. En `PRODUCTION` se exige verificación de firma y clave pública no vacía.

### `CubaPayLicenseVerification`

- `packageName: String`
- `isLicensed: Boolean`
- `license: String?`
- `expiresAt: String?`
- `isVerified: Boolean`

### Callbacks

```kotlin
fun interface CubaPayPurchaseCallback {
    fun onResult(result: CubaPayPaymentStatus)
}

fun interface CubaPayVerificationCallback {
    fun onResult(result: CubaPayVerificationResult)
}
```

## Ejemplo completo

```kotlin
private fun comprar(uuid: String) {
    if (!CubaPay.isInitialized()) {
        mostrarError("El sistema de pago no está inicializado.")
        return
    }
    if (!CubaPay.isLicenseEnabled(uuid)) {
        mostrarError("Producto no disponible.")
        return
    }

    CubaPay.purchase(this, uuid) { estado ->
        when (estado) {
            is CubaPayPaymentStatus.Pending ->
                mostrarPendiente(estado.amount, estado.currency)
            is CubaPayPaymentStatus.Paid ->
                activarLicencia(estado.uuid, estado.expiresAt)
            is CubaPayPaymentStatus.Cancelled ->
                mostrarCancelado()
            is CubaPayPaymentStatus.Failed ->
                mostrarError(estado.message)
        }
    }
}
```

## Compatibilidad

La API descrita corresponde al código fuente de esta entrega. No se garantiza compatibilidad binaria con futuras versiones sin revisar sus notas de versión.
