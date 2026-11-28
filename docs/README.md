# CubaPay SDK — documentación oficial

**SDK Android para pagos de licencias Apklis mediante Transfermóvil**  
Versión del artefacto: `1.0.0` · Kotlin · Android API 23+

CubaPay incorpora a una aplicación Android un flujo de compra por UUID: consulta la sesión de Apklis, solicita la operación, presenta el QR para Transfermóvil y comunica el resultado mediante callbacks.

> **Alcance importante:** esta entrega es un SDK Android cliente. No incluye una plataforma financiera CubaPay con cuentas de desarrolladores, billeteras, saldo, liquidaciones, retiros, panel web ni backend propio. El proveedor de pago y licencias de esta versión es Apklis. No se debe presentar el callback del móvil como un comprobante financiero independiente.

## Documentación

| Documento | Contenido |
|---|---|
| [Inicio rápido](INICIO_RAPIDO.md) | Requisitos, instalación e integración mínima |
| [Integración para desarrolladores](INTEGRACION_DESARROLLADORES.md) | Configuración, assets, código y ciclo de compra |
| [Manual del usuario final](MANUAL_USUARIO_FINAL.md) | Cómo pagar, qué esperar y cómo resolver problemas |
| [Referencia de API](REFERENCIA_API.md) | Métodos, callbacks, estados y errores |
| [Arquitectura y flujo](ARQUITECTURA.md) | Componentes, comunicación y límites |
| [Seguridad y privacidad](SEGURIDAD_PRIVACIDAD.md) | Datos tratados, controles y responsabilidades |
| [Compilación, pruebas y publicación](COMPILACION_PUBLICACION.md) | Gradle, AAR, pruebas y distribución |
| [Preguntas frecuentes](FAQ.md) | Respuestas y diagnóstico |

## Vista de la experiencia

La hoja de pago del SDK incluye marca CubaPay, importe y moneda recibidos de Apklis, QR, identificador de operación, estado de espera, acción para abrir Transfermóvil, copia del contenido QR y estados de resultado. La interfaz admite el modo claro y oscuro del dispositivo.

## Requisitos resumidos

- Android `minSdk 23` (Android 6.0).
- Kotlin y Java 17 para compilar el proyecto fuente.
- Android Gradle Plugin `8.7.3`, Gradle Wrapper `8.9`, Kotlin `2.0.21`.
- Aplicación anfitriona registrada en Apklis y UUID de licencia real.
- Apklis instalado y una sesión iniciada para realizar compras.
- Conectividad HTTPS y WSS.
- Transfermóvil para abrir el flujo desde el botón; alternativamente, el usuario puede escanear el QR desde otro dispositivo.

## Distribución de esta entrega

El repositorio incluye `:cubapay-sdk` como módulo Android Library y `:app` como aplicación de demostración/prueba. El módulo SDK se puede integrar como proyecto Gradle o empaquetar como AAR. La publicación JitPack descrita en los archivos de configuración debe verificarse con el repositorio y etiqueta reales antes de anunciarla como artefacto público.

## Principio de integración

Inicializa CubaPay una vez, configura los tres archivos en `app/src/main/assets/cubapay/`, valida que el UUID esté habilitado y maneja explícitamente `Pending`, `Paid`, `Cancelled` y `Failed`. **Nunca desbloquees el producto al recibir `Pending`.**

## Recursos gráficos

La identidad visual se entrega en dos formatos de imagen: **SVG** (archivos independientes editables y escalables) y **PNG** (imágenes rasterizadas con transparencia). Los SVG maestros están en `cubapay-sdk/src/main/assets/cubapay/icons/svg/`; sus exportaciones PNG están en `cubapay-sdk/src/main/assets/cubapay/icons/png/`. La interfaz Android carga exclusivamente los PNG incluidos en `cubapay-sdk/src/main/res/drawable-nodpi/`. No se utilizan Android VectorDrawable ni XML de dibujo para los iconos.
