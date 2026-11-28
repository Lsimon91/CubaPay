# Inicio rápido — CubaPay SDK

Esta guía permite probar la integración mínima en una aplicación Android existente.

## 1. Antes de comenzar

Necesitas:

1. Proyecto Android con Kotlin.
2. `minSdk 23` o superior.
3. Acceso al módulo `cubapay-sdk` de esta entrega.
4. Una aplicación publicada/registrada en Apklis y un UUID de licencia perteneciente a esa aplicación.
5. La clave pública `.pub` correspondiente al grupo de licencias.
6. Un dispositivo compatible con Apklis; Transfermóvil para el flujo de apertura directa.

No uses UUID, clave pública ni package name de ejemplo en producción.

## 2. Añadir el módulo

Copia `cubapay-sdk/` al proyecto y en `settings.gradle.kts`:

```kotlin
include(":cubapay-sdk")
```

En `app/build.gradle.kts`:

```kotlin
dependencies {
    implementation(project(":cubapay-sdk"))
}
```

Sincroniza Gradle. Los repositorios `google()` y `mavenCentral()` deben estar disponibles.

## 3. Añadir los assets

Crea `app/src/main/assets/cubapay/` y coloca:

- `config.json`
- `licenses.json`
- `public_key.pub`

Los archivos deben corresponder exactamente al `applicationId` de la app anfitriona. Consulta [Integración para desarrolladores](INTEGRACION_DESARROLLADORES.md) para sus formatos.

## 4. Inicializar

En tu clase `Application`:

```kotlin
class MiAplicacion : Application() {
    override fun onCreate() {
        super.onCreate()
        CubaPay.initialize(applicationContext)
    }
}
```

Registra la clase en `AndroidManifest.xml`:

```xml
<application
    android:name=".MiAplicacion"
    ... >
</application>
```

Si ya tienes una clase `Application`, añade la llamada a su `onCreate()` existente; no declares una segunda clase.

## 5. Comprobar Apklis y el UUID

```kotlin
val estado = CubaPay.checkApklisIdentity(this)
if (estado != ApklisIdentityStatus.ACCOUNT_AVAILABLE) {
    // Informar al usuario y guiarlo para abrir/iniciar sesión en Apklis.
}

val uuid = "UUID-REAL-DE-APKLIS"
if (!CubaPay.isLicenseEnabled(uuid)) {
    // El UUID falta o está deshabilitado en licenses.json.
}
```

## 6. Iniciar una compra

```kotlin
CubaPay.purchase(this, uuid) { result ->
    when (result) {
        is CubaPayPaymentStatus.Pending -> {
            // Mostrar "esperando pago". No entregar el producto.
        }
        is CubaPayPaymentStatus.Paid -> {
            // Apklis confirmó la licencia. Activar la función adquirida.
        }
        is CubaPayPaymentStatus.Cancelled -> {
            // La operación fue cancelada.
        }
        is CubaPayPaymentStatus.Failed -> {
            // Mostrar un mensaje seguro y permitir reintentar cuando proceda.
        }
    }
}
```

El callback se entrega en el hilo principal y puede invocarse más de una vez: normalmente primero `Pending` y después un estado terminal.

## 7. Compilar

Desde la raíz:

```bash
./gradlew :app:assembleDebug
./gradlew :cubapay-sdk:assembleRelease
```

En Windows usa `gradlew.bat`. El AAR se genera en `cubapay-sdk/build/outputs/aar/`.

## 8. Prueba real

Realiza una compra controlada con un UUID válido, cuenta Apklis autenticada, red activa y Transfermóvil instalado. Verifica el QR, la confirmación y el callback `Paid`. Una compilación correcta no demuestra por sí sola que el proveedor acepte la operación ni que el pago se haya liquidado.

**Siguiente lectura:** [Integración para desarrolladores](INTEGRACION_DESARROLLADORES.md).
