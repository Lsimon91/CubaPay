# Integración de CubaPay SDK — guía completa

## 0. Requisitos previos
- Android Studio/CodeAssist con Kotlin.
- Android 6.0 (API 23) o superior.
- Apklis instalado y usuario autenticado.
- UUID de producto/licencia válido en Apklis.
- Transfermóvil para la opción de abrir la aplicación. Si no está instalado, el usuario puede escanear el QR desde otro dispositivo.
- Conectividad HTTPS/WSS.

> La integración llama a la API real de Apklis. No es un sandbox local.

## 1. Obtener CubaPay SDK
En esta entrega el SDK se distribuye como módulo fuente `cubapay-sdk`, no como Maven remoto todavía.

### Opción A: proyecto multimódulo
Copia la carpeta `cubapay-sdk` dentro de tu proyecto. En `settings.gradle.kts`:

```kotlin
include(":cubapay-sdk")
```

En el `build.gradle.kts` del módulo app:

```kotlin
dependencies {
    implementation(project(":cubapay-sdk"))
}
```

### Opción B: AAR
En la raíz de CubaPay, ejecuta `assembleRelease` del módulo `cubapay-sdk`. El AAR se genera bajo:

`cubapay-sdk/build/outputs/aar/cubapay-sdk-release.aar`

Cópialo a `app/libs/` del proyecto integrador y usa:

```kotlin
dependencies {
    implementation(files("libs/cubapay-sdk-release.aar"))
}
```

Las dependencias externas (OkHttp, Gson, Coroutines, ZXing) deben estar disponibles en los repositorios Maven declarados.

## 2. Permisos y manifiesto
El manifiesto del SDK añade INTERNET, ACCESS_NETWORK_STATE, consulta de paquetes de Apklis/Transfermóvil y declara la Activity QR. El manifiesto del host debe fusionar esos elementos.

Para consultar el proveedor de identidad, Apklis debe permitir que el paquete integrador acceda a `content://cu.uci.android.apklis.ApklisLicenseProvider/account_data`. Si el proveedor rechaza la consulta, el SDK informa que no hay identidad disponible. No intentes leer ni extraer tokens por otro método.

## 3. Inicializar
Hazlo una vez en `Application.onCreate()` o antes de la primera compra:

```kotlin
CubaPay.initialize(
    context = applicationContext,
    configuration = CubaPayConfiguration(
        appId = "ID_ASIGNADO_A_TU_APP",
        environment = CubaPayEnvironment.TEST,
        apklisResponsePublicKeyPem = null,
        requireResponseSignature = false
    )
)
```

`appId` es el identificador de integración CubaPay. En esta primera versión no es una credencial secreta y todavía no se valida contra un backend CubaPay.

### Configuración de firma

- **Pruebas:** si no tienes la clave pública Apklis, puedes establecer `requireResponseSignature=false`. En ese modo se acepta una respuesta sin firma y se omite la verificación de una firma si no se proporciona clave. Esto reduce la autenticidad criptográfica de la respuesta; úsalo solo para pruebas controladas.
- **Producción:** usa `environment=CubaPayEnvironment.PRODUCTION`, `requireResponseSignature=true` y la clave pública PEM que corresponde a tu grupo/productos. La configuración de producción rechaza inicializarse si falta la clave.
- Si se proporciona clave y el servidor devuelve firma, CubaPay la valida con RSA/SHA-256. Una firma inválida siempre falla.

No incluyas claves privadas en APK. La clave que recibe el SDK es una **clave pública**.

## 4. Comprobar identidad Apklis

```kotlin
when (CubaPay.checkApklisIdentity(context)) {
    ApklisIdentityStatus.PROVIDER_UNAVAILABLE -> mostrar("Apklis/proveedor no disponible")
    ApklisIdentityStatus.ACCOUNT_NOT_AUTHENTICATED -> mostrar("Inicia sesión en Apklis")
    ApklisIdentityStatus.ACCOUNT_AVAILABLE -> mostrar("Cuenta Apklis disponible")
}
```

Metadatos no sensibles:

```kotlin
val info = CubaPay.getIdentityInfo(context)
info?.let { mostrar("${it.username} · dispositivo ${it.deviceIdMasked}") }
```

El SDK no expone el access token, `code` ni el identificador completo del dispositivo al desarrollador.

## 5. Compra mediante UUID

```kotlin
CubaPay.purchase(activity, "UUID-DE-APKLIS") { result ->
    when (result) {
        is CubaPayPaymentStatus.Pending -> {
            // Se mostró QR / operación pendiente.
            // No entregar producto todavía.
            mostrar("Pendiente: ${result.amount} ${result.currency}")
        }
        is CubaPayPaymentStatus.Paid -> {
            // El flujo de Apklis notificó pago completado.
            // Entrega el contenido de la app.
            entregarProducto()
        }
        is CubaPayPaymentStatus.Cancelled -> mostrar("Compra cancelada")
        is CubaPayPaymentStatus.Failed -> mostrar("${result.code}: ${result.message}")
    }
}
```

El callback puede llamarse más de una vez: primero `Pending`, y después `Paid`, `Cancelled` o `Failed`. No consideres `Pending` como compra exitosa.

## 6. Comportamiento de pago

1. El SDK lee los campos necesarios del proveedor de Apklis en memoria.
2. POST al endpoint de pago UUID de Apklis con Bearer token y `device`.
3. Si Apklis devuelve una licencia directa, se verifica la firma según configuración y se devuelve `Paid`.
4. Si devuelve datos QR, el SDK valida la firma según configuración, abre su Activity QR y conecta al WebSocket `wss://pubsub.mprc.cu`.
5. La pantalla permite mostrar QR, copiar su payload y abrir Transfermóvil usando `ACTION_SEND` dirigido al paquete `cu.etecsa.cubacel.tr.tm`.
6. El SDK escucha el evento NATS `payment-license` en el canal de dispositivo utilizado por la referencia.
7. Cuando recibe ese evento, devuelve `Paid`.
8. Si el usuario cancela, el SDK devuelve `Cancelled`; la espera se limita a 10 minutos.

## 7. Verificar licencia actual

```kotlin
CubaPay.verifyCurrentLicense(
    context = applicationContext,
    packageName = BuildConfig.APPLICATION_ID
) { result ->
    when (result) {
        is CubaPayVerificationResult.Success -> {
            if (result.verification.isLicensed) {
                activarServicio()
                val vencimiento = result.verification.expiresAt
            } else {
                desactivarServicio()
            }
        }
        is CubaPayVerificationResult.Failed -> mostrarError(result.message)
    }
}
```

La API de verificación utiliza el endpoint de Apklis y el `device` de la sesión. La firma se aplica según la configuración. `isVerified` solo es `true` cuando la verificación pasó la política de firma configurada.

## 8. Cancelar

```kotlin
CubaPay.cancelCurrentPurchase()
```

Cancela la operación pendiente localmente y cierra la conexión de seguimiento. No debe interpretarse como una devolución de dinero si el usuario ya pagó.

## 9. Errores posibles

| Código | Significado | Acción |
|---|---|---|
| `NOT_INITIALIZED` | SDK no configurado | Inicializar antes de usar |
| `INVALID_UUID` | UUID no tiene formato | Revisar UUID copiado |
| `APKLIS_PROVIDER_UNAVAILABLE` | Provider no responde | Instalar/actualizar Apklis, revisar compatibilidad |
| `APKLIS_LOGIN_REQUIRED` | Datos de cuenta incompletos | Abrir Apklis e iniciar sesión |
| `NETWORK` | Conectividad/API | Revisar internet y reintentar |
| `API_REJECTED` | Apklis devolvió HTTP de error | Revisar UUID, cuenta, disponibilidad y mensaje |
| `INVALID_API_RESPONSE` | Respuesta inesperada | Guardar solo diagnóstico no sensible |
| `SIGNATURE_INVALID` | Firma ausente requerida o inválida | Configurar la clave pública correcta |
| `WEBSOCKET` | Seguimiento de pago no pudo conectar | Revisar red; no entregar producto |
| `CANCELLED` | Usuario cerró/canceló | No entregar |
| `TIMEOUT` | 10 min sin evento | Consultar estado de compra por el mecanismo oficial antes de entregar |
| `INTERNAL` | Error de integración/Activity | Revisar stack trace sin tokens |

## 10. Recomendaciones de integración
- No entregar productos en `Pending`.
- No confiar en variables locales `paid=true`.
- No usar un UUID enviado por usuario final sin validar en tu catálogo.
- No guardar tokens Apklis.
- No escribir respuestas completas, headers, QR payload ni credenciales en Logcat.
- Mantén el callback de compra asociado al estado de tu pantalla; si la Activity se destruye, conserva el estado del proceso de compra en tu arquitectura.
- En aplicaciones con backend, el desbloqueo de bienes valiosos debe validarse desde backend propio. Esta versión SDK aún no entrega webhook/server-verification para un libro de contabilidad de desarrolladores.
