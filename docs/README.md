# Documentación oficial de CubaPay

**SDK Android para integrar pagos de licencias Apklis mediante Transfermóvil.**

- Proyecto: CubaPay
- Titular: Leodan Simón Escobar
- Artefacto: `cubapay-sdk`
- Versión documentada: `1.0.0`
- Lenguaje: Kotlin
- Android mínimo: API 23
- Licencia: Apache 2.0

## 1. Presentación

CubaPay proporciona una biblioteca Android que permite integrar en otras aplicaciones el flujo de compra de licencias de Apklis mediante Transfermóvil.

El SDK gestiona la configuración local, consulta de identidad, solicitud de operaciones, presentación del código QR, seguimiento de confirmaciones y comunicación de resultados a la aplicación integradora.

## 2. Documentación disponible

| Documento | Contenido |
|---|---|
| [Inicio rápido](INICIO_RAPIDO.md) | Requisitos, instalación y primera compra |
| [Integración para desarrolladores](INTEGRACION_DESARROLLADORES.md) | Configuración, recursos y ejemplos de código |
| [Manual del usuario](MANUAL_USUARIO_FINAL.md) | Procedimiento de pago y solución de problemas |
| [Referencia de API](REFERENCIA_API.md) | Métodos, parámetros, estados y errores |
| [Arquitectura](ARQUITECTURA.md) | Componentes y funcionamiento interno |
| [Seguridad y privacidad](SEGURIDAD_PRIVACIDAD.md) | Datos tratados, controles y responsabilidades |
| [Compilación y publicación](COMPILACION_PUBLICACION.md) | Entorno, compilación, pruebas y distribución |
| [Preguntas frecuentes](FAQ.md) | Dudas habituales y diagnóstico |
| [Iconografía](ICONOGRAFIA.md) | Recursos gráficos e identidad visual |
| [Licencia en español](legal/LICENCIA_APACHE_2.0_ES.md) | Explicación informativa de Apache 2.0 |

## 3. Requisitos técnicos

- Android API 23 o superior.
- JDK 17.
- Kotlin 2.0.21.
- Android Gradle Plugin 8.7.3.
- Gradle 8.9.
- Android SDK Platform 35.

## 4. Módulos

- `:cubapay-sdk`: biblioteca Android con la API pública y el flujo de pago.
- `:app`: aplicación de demostración y pruebas.

## 5. Alcance de esta versión

Esta entrega implementa el flujo cliente de Apklis y Transfermóvil para UUID de licencias.

No incluye un backend financiero propio, billeteras, saldos, retiros, liquidaciones ni un panel de administración de desarrolladores.

La aplicación integradora debe respetar los estados de pago y no conceder productos mientras la operación permanezca pendiente.

## 6. Consideraciones importantes

- Se necesita una aplicación registrada en Apklis.
- Los UUID y la clave pública deben corresponder al grupo de licencias correcto.
- La aplicación debe disponer de una sesión válida de Apklis para realizar compras.
- La disponibilidad de Transfermóvil y los servicios externos depende de sus respectivos proveedores.
- Los contratos de integración pueden cambiar sin depender de CubaPay.

## 7. Compilación

Desde la raíz del proyecto:

```bash
./gradlew :cubapay-sdk:assembleRelease
./gradlew :app:assembleDebug
```

## 8. Licencia

CubaPay se distribuye bajo Apache License 2.0.

Consulta el archivo `LICENSE` en la raíz del repositorio.
