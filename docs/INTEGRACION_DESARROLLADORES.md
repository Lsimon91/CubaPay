# Integración para desarrolladores

## 1. Qué hace el SDK

El módulo `cubapay-sdk` implementa la integración Android del flujo Apklis UUID + Transfermóvil:

- Lee la identidad de la sesión Apklis mediante el `ContentProvider` de Apklis.
- Valida localmente el UUID contra `licenses.json`.
- Solicita a Apklis iniciar el pago.
- Verifica la firma de la respuesta con la clave pública configurada.
- Presenta una hoja de pago con QR.
- Ofrece abrir Transfermóvil mediante `ACTION_SEND` y copiar el contenido del QR.
- Escucha el evento de confirmación a través de WebSocket/NATS.
- Consulta la licencia al volver a primer plano como mecanismo de respaldo si se perdió el evento.
- Emite estados al callback de la aplicación.

No procesa tarjetas, no almacena dinero, no mantiene un wallet y no acredita saldos de desarrolladores.

## 2. Requisitos técnicos

| Elemento | Requisito del proyecto |
|---|---|
| Android mínimo | API 23 |
| Compile SDK | 35 |
| Java | 17 |
| Kotlin | 2.0.21 |
| Android Gradle Plugin | 8.7.3 |
| Gradle Wrapper | 8.9 |
| HTTP | OkHttp 4.12.0 |
| JSON | Gson 2.11.0 |
| Corrutinas | kotlinx-coroutines-android 1.9.0 |
| QR | ZXing core 3.5.3 |
| AndroidX | core-ktx 1.15.0 |

El módulo define `namespace = "cu.cubapay.sdk"` y `minSdk = 23`.

## 3. Integración como módulo Gradle (recomendada para esta entrega)

Copia `cubapay-sdk/` dentro de la raíz de tu proyecto.

En `settings.gradle.kts`:

```kotlin
include(":cubapay-sdk")
```

En el `build.gradle.kts` del módulo de aplicación:

```kotlin
dependencies {
    implementation(project(":cubapay-sdk"))
}
```

El proyecto debe resolver los repositorios Google y Maven Central. No dupliques manualmente las dependencias que ya declara el módulo salvo que tu estrategia de dependencias lo requiera.

## 4. Integración como AAR

Compila el módulo:

```bash
./gradlew :cubapay-sdk:assembleRelease
```

Copia `cubapay-sdk/build/outputs/aar/cubapay-sdk-release.aar` a `app/libs/`.

```kotlin
dependencies {
    implementation(files("libs/cubapay-sdk-release.aar"))
}
```

El AAR no debe tratarse como un paquete autosuficiente de todas sus dependencias. Asegura que OkHttp, Gson, Coroutines, ZXing y AndroidX se resuelvan en la aplicación integradora. Para distribución a terceros, es preferible publicar el artefacto en un repositorio Maven con POM/dependencias transitivas verificadas.

## 5. Configuración de assets obligatoria

La aplicación anfitriona debe contener:

```text
app/src/main/assets/cubapay/
├── config.json
├── licenses.json
└── public_key.pub
```

El SDK los carga desde el APK anfitrión durante `CubaPay.initialize(context)`. No hay descarga ni actualización remota de estos archivos. Cada modificación requiere recompilar y distribuir la aplicación.

### 5.1 `config.json`

```json
{
  "version": 1,
  "app_id": "cu.empresa.miapp",
  "environment": "production",
  "require_response_signature": true,
  "request_timeout_ms": 30000
}
```

Campos:

- `version`: debe ser `1`.
- `app_id`: debe coincidir exactamente con el `applicationId`/package name instalado.
- `environment`: `production` o `test` (también reconoce las variantes en español descritas en el cargador).
- `require_response_signature`: en producción debe ser `true`.
- `request_timeout_ms`: entre `5000` y `120000` milisegundos.

### 5.2 `licenses.json`

```json
{
  "version": 1,
  "app_id": "cu.empresa.miapp",
  "licenses": [
    {
      "uuid": "UUID-REAL-DE-APKLIS",
      "product_id": "premium",
      "enabled": true
    }
  ]
}
```

Cada elemento contiene:

- `uuid`: UUID de licencia real emitido/administrado por Apklis.
- `product_id`: identificador que tu app usa para mapear la licencia a una función o producto.
- `enabled`: `true` para permitir nuevas compras; `false` para bloquear el UUID.

El SDK valida el formato UUID, que no haya duplicados, que `product_id` no esté vacío y que el `app_id` coincida. Solo los UUID habilitados quedan disponibles mediante `isLicenseEnabled()` y `getProductId()`.

**No uses estos assets como secretos.** El contenido de assets puede extraerse del APK. El UUID no sustituye la validación del proveedor y la clave pública no es una clave privada.

### 5.3 `public_key.pub`

Copia el archivo `.pub` descargado desde la consola de Apklis para el grupo correcto de licencias. Debe estar en formato PEM X.509:

```text
-----BEGIN PUBLIC KEY-----
BASE64_DE_LA_CLAVE_PUBLICA
-----END PUBLIC KEY-----
```

El SDK comprueba que el PEM se pueda parsear como clave RSA compatible. Que una clave sea sintácticamente válida no demuestra que pertenezca al grupo de licencias de tu app: verifica su procedencia. Nunca incluyas una clave privada en el APK.

## 6. Inicialización y ciclo de vida

Inicializa una sola vez, preferiblemente en `Application.onCreate()`:

```kotlin
CubaPay.initialize(applicationContext)
```

La inicialización puede lanzar una excepción descriptiva si faltan archivos, hay JSON inválido, versión desconocida, `app_id` distinto, UUID duplicado/mal formado, timeout fuera de rango o clave PEM inválida. Maneja el fallo de inicialización en tu proceso de arranque y no permitas iniciar compras hasta corregirlo.

No llames `initialize()` en cada recomposición de UI ni en cada pulsación de compra.

## 7. Comprobar identidad Apklis

```kotlin
when (CubaPay.checkApklisIdentity(context)) {
    ApklisIdentityStatus.PROVIDER_UNAVAILABLE -> {
        // Apklis o su proveedor no está disponible.
    }
    ApklisIdentityStatus.ACCOUNT_NOT_AUTHENTICATED -> {
        // No se pudo leer una sesión autenticada.
    }
    ApklisIdentityStatus.ACCOUNT_AVAILABLE -> {
        // El proveedor devolvió los datos requeridos.
    }
}
```

Metadatos seguros disponibles:

```kotlin
val info = CubaPay.getIdentityInfo(context)
info?.let {
    val usuario = it.username
    val dispositivoEnmascarado = it.deviceIdMasked
}
```

No se exponen al desarrollador el token de acceso ni el código de cuenta. El identificador del dispositivo se devuelve enmascarado.

## 8. Iniciar compra

```kotlin
val uuid = "UUID-REAL-DE-APKLIS"

CubaPay.purchase(activity, uuid) { result ->
    when (result) {
        is CubaPayPaymentStatus.Pending -> {
            // QR presentado / operación pendiente.
            // No conceder aún el producto.
            mostrarPendiente(result.amount, result.currency)
        }
        is CubaPayPaymentStatus.Paid -> {
            // Confirmación recibida por el flujo implementado.
            activarProducto(result.uuid, result.license, result.expiresAt)
        }
        is CubaPayPaymentStatus.Cancelled -> {
            informarCancelacion()
        }
        is CubaPayPaymentStatus.Failed -> {
            registrarDiagnostico(result.code, result.httpCode)
            mostrarErrorAmigable(result.message)
        }
    }
}
```

Detalles:

- Solo se permite una compra simultánea por proceso de SDK.
- El callback se despacha al hilo principal.
- Puede recibirse `Pending` y posteriormente un resultado terminal.
- En una respuesta de licencia directa, el SDK puede pasar directamente a `Paid`.
- La operación tiene un límite de espera de 10 minutos.
- `cancelCurrentPurchase()` cancela el seguimiento local; no equivale a reembolso.
- No supongas que `Paid` contiene siempre `license` o `expiresAt` no nulos.

## 9. Verificar licencia actual

```kotlin
CubaPay.verifyCurrentLicense(
    context = applicationContext,
    packageName = applicationContext.packageName
) { result ->
    when (result) {
        is CubaPayVerificationResult.Success -> {
            val licencia = result.verification.isLicensed
            val verificada = result.verification.isVerified
            val vencimiento = result.verification.expiresAt

            if (licencia && verificada) {
                habilitarFuncionesPremium()
            } else {
                mantenerFuncionesBloqueadas()
            }
        }
        is CubaPayVerificationResult.Failed -> {
            mostrarErrorDeVerificacion(result.message)
        }
    }
}
```

`Success` significa que la consulta se procesó y la política de firma fue superada. Comprueba `isLicensed` para saber si el proveedor devolvió una licencia. No confundas `Success` con licencia activa.

## 10. Cancelar compra

```kotlin
CubaPay.cancelCurrentPurchase()
```

La cancelación cierra el seguimiento local, desconecta el WebSocket y emite `Cancelled`. Si el usuario ya pagó, cancelar la pantalla no revierte el pago. Si hay duda sobre el resultado financiero, consulta el estado mediante los canales oficiales del proveedor.

## 11. Manifiesto y permisos

El manifiesto del SDK declara:

- `INTERNET`
- `ACCESS_NETWORK_STATE`
- `POST_NOTIFICATIONS`
- `FOREGROUND_SERVICE`
- `FOREGROUND_SERVICE_DATA_SYNC`
- `cu.uci.android.apklis.READ_ACCOUNT_DATA`
- consultas de paquete/proveedor para Apklis y Transfermóvil
- `CubaPayQrActivity` y `CubaPayNotificationService`

El Manifest Merger combina estas declaraciones con las de la app anfitriona. Revisa el manifiesto fusionado de tu variante final. Android 13 o superior puede requerir autorización del usuario para mostrar notificaciones; no bloquees la experiencia principal únicamente porque el permiso de notificaciones fue denegado.

El proveedor de identidad consultado es `content://cu.uci.android.apklis.ApklisLicenseProvider/account_data`. Si el proveedor no está disponible o no devuelve los campos requeridos, el SDK no puede iniciar la compra autenticada.

## 12. Buenas prácticas de aplicación

- Mantén el UUID asociado a un producto conocido de tu catálogo interno.
- No recibas UUID arbitrarios desde una URL o entrada no validada.
- No desbloquees contenido al recibir `Pending`.
- No almacenes tokens de Apklis ni el contenido del QR en logs o analytics.
- Evita registrar el objeto completo de respuesta, headers o credenciales.
- Conserva el estado de la compra ante cambios de configuración de tu Activity.
- Presenta errores comprensibles y ofrece reintentar solo cuando la operación anterior esté resuelta.
- Para bienes de alto valor, implementa un backend propio con confirmación server-to-server autenticada. Esta entrega no proporciona ese backend.

## 13. Solución de problemas

| Síntoma | Revisión |
|---|---|
| Falla `initialize()` | Ruta/nombre de assets, JSON, `app_id`, UUID, clave PEM y timeout |
| `UUID_NOT_CONFIGURED` | UUID exacto y `enabled: true` en `licenses.json`; recompilar |
| `APKLIS_PROVIDER_UNAVAILABLE` | Apklis instalado/actualizado y proveedor accesible |
| `APKLIS_LOGIN_REQUIRED` | Abrir Apklis e iniciar sesión |
| `NETWORK` | Internet, DNS, TLS, fecha/hora del dispositivo |
| `API_REJECTED` | HTTP y mensaje seguro del proveedor; UUID y cuenta |
| `SIGNATURE_INVALID` | Clave pública del grupo correcto y firma de respuesta |
| QR visible pero no confirma | Conectividad WSS, Transfermóvil y estado real en Apklis |
| `TIMEOUT` | No asumir fallo financiero; consultar el estado por vía oficial |
| No abre Transfermóvil | Instalar/actualizar Transfermóvil; usar el QR desde otro dispositivo |

## 14. Qué no está implementado

No forman parte de esta versión: backend CubaPay, panel de desarrolladores, registro de comercios, wallet, libro contable, saldo, comisiones, retiros, reembolsos, catálogo remoto, suscripciones, webhooks propios, conciliación financiera ni API de liquidaciones. No prometas estas funciones a integradores hasta implementarlas y verificarlas.
