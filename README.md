# CubaPay

**SDK Android de código abierto para integrar el pago de licencias de Apklis mediante Transfermóvil.**

CubaPay es un proyecto desarrollado en Kotlin que proporciona a otras aplicaciones Android una interfaz de pago con identidad visual propia, generación y presentación de códigos QR, comunicación con los servicios de Apklis y seguimiento del resultado de las operaciones.

**Autor y titular del proyecto:** Leodan Simón Escobar.

## Características principales

- Integración con el proveedor de licencias de Apklis.
- Consulta de identidad de sesión mediante el proveedor de Apklis.
- Gestión de UUID de licencias.
- Solicitud de operaciones de pago.
- Presentación de códigos QR para Transfermóvil.
- Apertura de Transfermóvil cuando está disponible.
- Copia del contenido del QR.
- Seguimiento de confirmaciones mediante WebSocket/NATS.
- Verificación criptográfica de respuestas mediante RSA y SHA-256 cuando está configurada.
- Comunicación de resultados mediante callbacks.
- Interfaz adaptable a los temas claro y oscuro de Android.
- Recursos gráficos propios de CubaPay.

## Estructura del proyecto

| Módulo | Descripción |
|---|---|
| `app` | Aplicación Android de demostración y pruebas |
| `cubapay-sdk` | Biblioteca Android para integrar CubaPay |
| `docs` | Documentación técnica, guías y manuales |
| `examples` | Ejemplos de integración |
| `gradle` | Configuración del sistema de compilación |

## Requisitos técnicos

- Android mínimo: API 23.
- Java: JDK 17.
- Kotlin: 2.0.21.
- Android Gradle Plugin: 8.7.3.
- Gradle: 8.9.
- Android SDK Platform: 35.

## Comenzar a utilizar CubaPay

Consulta la documentación en este orden:

1. [Índice de documentación](docs/README.md).
2. [Guía de inicio rápido](docs/INICIO_RAPIDO.md).
3. [Integración para desarrolladores](docs/INTEGRACION_DESARROLLADORES.md).
4. [Referencia de la API](docs/REFERENCIA_API.md).
5. [Arquitectura y funcionamiento](docs/ARQUITECTURA.md).

## Compilación

Para compilar la biblioteca SDK:

```bash
./gradlew :cubapay-sdk:assembleRelease
```

Para compilar la aplicación de demostración:

```bash
./gradlew :app:assembleDebug
```

El archivo AAR del SDK se genera en:

```text
cubapay-sdk/build/outputs/aar/cubapay-sdk-release.aar
```

Consulta [Compilación, pruebas y publicación](docs/COMPILACION_PUBLICACION.md).

## Alcance y limitaciones

La versión actual de CubaPay implementa una integración Android del flujo de compra de licencias de Apklis mediante Transfermóvil.

**Este proyecto no incluye actualmente:**

- Una billetera digital propia.
- Cuentas financieras de usuarios o desarrolladores.
- Administración de saldos.
- Retiros o liquidaciones.
- Infraestructura propia de procesamiento financiero.
- Un servidor backend CubaPay.
- Un panel web de administración de desarrolladores.

La confirmación recibida por el SDK en el dispositivo no debe utilizarse por sí sola como comprobante financiero para acreditar saldos. Para operaciones financieras que requieran garantías adicionales es necesario disponer de un backend propio y mecanismos de confirmación autenticados.

## Seguridad

La seguridad es una parte fundamental del proyecto.

Antes de integrar el SDK en una aplicación de producción, consulta:

- [Seguridad y privacidad](docs/SEGURIDAD_PRIVACIDAD.md).
- [Política de seguridad](SECURITY.md).

Nunca incluyas claves privadas, contraseñas, tokens ni credenciales sensibles dentro del APK.

## Documentación adicional

- [Manual del usuario final](docs/MANUAL_USUARIO_FINAL.md).
- [Preguntas frecuentes](docs/FAQ.md).
- [Catálogo de iconografía](docs/ICONOGRAFIA.md).
- [Licencia Apache 2.0 y explicación en español](docs/legal/LICENCIA_APACHE_2.0_ES.md).
- [Historial de cambios](CHANGELOG.md).
- [Cómo contribuir](CONTRIBUTING.md).

## Contribuciones

CubaPay es un proyecto de código abierto. Las contribuciones, mejoras, correcciones y propuestas son bienvenidas.

Lee [CONTRIBUTING.md](CONTRIBUTING.md) antes de enviar cambios.

## Licencia

Este proyecto se distribuye bajo los términos de la **Apache License 2.0**.

Consulta el archivo [LICENSE](LICENSE).

Los nombres, marcas, servicios y componentes de terceros pertenecen a sus respectivos titulares. La licencia del código de CubaPay no concede derechos sobre las marcas Apklis ni Transfermóvil.

---

**CubaPay**

Desarrollado por Leodan Simón Escobar.

Repositorio oficial: https://github.com/Lsimon91/CubaPay
