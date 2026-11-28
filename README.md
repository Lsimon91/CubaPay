# CubaPay

SDK Android para integrar pagos de licencias Apklis mediante Transfermóvil. La interfaz de pago utiliza identidad visual CubaPay y se adapta a los temas claro y oscuro del dispositivo.

## Comienza aquí

Lee [`docs/README.md`](docs/README.md), después [`docs/INICIO_RAPIDO.md`](docs/INICIO_RAPIDO.md).

## Módulos

- `:cubapay-sdk`: biblioteca Android que contiene la API pública, integración Apklis, validación de firmas, pantalla QR y callbacks.
- `:app`: aplicación de demostración/prueba incluida en el proyecto.

## Requisitos

- Android API 23+
- JDK 17
- Android Gradle Plugin 8.7.3
- Gradle 8.9
- Kotlin 2.0.21
- Android SDK Platform 35

## Compilar

```bash
./gradlew :cubapay-sdk:assembleRelease
./gradlew :app:assembleDebug
```

## Alcance

Esta entrega integra el flujo cliente de Apklis/Transfermóvil para UUID de licencias. No incluye backend CubaPay, wallet, saldos, retiros, liquidaciones ni panel de desarrolladores. Consulta [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md) y [`docs/SEGURIDAD_PRIVACIDAD.md`](docs/SEGURIDAD_PRIVACIDAD.md) antes de integrar.

## Licencia y uso

Consulta los términos y permisos aplicables al SDK, a Apklis y a Transfermóvil antes de distribuir una aplicación comercial. Esta documentación no concede derechos sobre marcas ni servicios de terceros.
