# Compilación, pruebas y publicación

## 1. Entorno

Proyecto configurado con:

- Android Gradle Plugin `8.7.3`
- Gradle `8.9`
- Kotlin `2.0.21`
- JDK `17`
- Compile SDK `35`
- Min SDK `23`

Android SDK Platform 35 y herramientas de compilación deben estar instalados en el entorno local.

## 2. Sincronizar y compilar

```bash
./gradlew --version
./gradlew clean
./gradlew :cubapay-sdk:assembleRelease
./gradlew :app:assembleDebug
```

Para Windows:

```bat
gradlew.bat clean
gradlew.bat :cubapay-sdk:assembleRelease
gradlew.bat :app:assembleDebug
```

La app de prueba y el SDK son módulos separados. La tarea `:app:assembleDebug` compila la aplicación de demostración y también el módulo SDK del que depende.

## 3. Ubicación del AAR

Después de `:cubapay-sdk:assembleRelease`:

```text
cubapay-sdk/build/outputs/aar/cubapay-sdk-release.aar
```

El AAR no debe publicarse sin confirmar dependencias transitivas, POM, firma del artefacto, versión y compatibilidad. Si se entrega por AAR local, la app consumidora debe resolver las bibliotecas externas declaradas por el SDK.

## 4. Pruebas automatizadas

Ejecuta:

```bash
./gradlew :cubapay-sdk:test
./gradlew :cubapay-sdk:lint
```

La disponibilidad de tareas y resultados depende de la instalación Android/Gradle del entorno. Revisa el resultado real; no interpretes una advertencia como una prueba superada.

## 5. Lista de pruebas manuales

### Configuración
- [ ] Asset ausente: inicialización falla con mensaje.
- [ ] JSON inválido: inicialización falla.
- [ ] `app_id` diferente del package name: inicialización falla.
- [ ] UUID inválido/duplicado: inicialización falla.
- [ ] UUID deshabilitado: compra rechazada localmente.
- [ ] Clave pública incorrecta: inicialización/verificación falla según corresponda.
- [ ] Producción exige firma estricta.

### Identidad
- [ ] Apklis no instalado/proveedor inaccesible.
- [ ] Apklis instalado sin sesión.
- [ ] Apklis con sesión válida.
- [ ] Metadatos no muestran token ni código.

### Pago
- [ ] UUID correcto.
- [ ] Respuesta directa con licencia, si el proveedor la ofrece.
- [ ] Respuesta QR y contenido legible.
- [ ] Transfermóvil instalado y apertura de intent.
- [ ] Transfermóvil ausente: mensaje y alternativa QR.
- [ ] Copia del payload QR.
- [ ] Callback `Pending` no activa el producto.
- [ ] Confirmación válida activa el producto.
- [ ] Cancelación cierra seguimiento.
- [ ] Pérdida y recuperación de WebSocket.
- [ ] Regreso desde Transfermóvil y consulta de respaldo.
- [ ] Timeout sin confirmación.
- [ ] Doble pulsación y compra concurrente.
- [ ] Rotación/cambio de Activity durante la operación.

### Presentación
- [ ] Tema claro.
- [ ] Tema oscuro.
- [ ] Pantallas pequeñas y grandes.
- [ ] Escalado de fuente.
- [ ] Barras de navegación y área segura.
- [ ] Accesibilidad de botones e iconografía.

## 6. Prueba en dispositivo

La compilación no valida los servicios remotos. Para probar el pago real se requiere cuenta Apklis, UUID válido, clave pública del grupo, conexión HTTPS/WSS y un entorno de Transfermóvil operativo.

No utilices una cuenta de producción para pruebas repetitivas sin revisar primero las condiciones del proveedor.

## 7. Publicación

Antes de distribuir:
1. Confirma package name y assets de la app consumidora.
2. Revisa clave pública y política estricta de firma.
3. Compila variante release.
4. Revisa manifiesto fusionado y permisos.
5. Ejecuta pruebas de dispositivo.
6. Comprueba que no hay logs sensibles.
7. Versiona SDK, changelog y documentación juntos.
8. Publica artefacto y fuentes con checksum y notas de versión.

## 8. JitPack / Maven

El módulo contiene configuración `maven-publish` con coordenadas previstas `com.github.Lsimon91.CubaPay:cubapay-sdk:1.0.0`. No des por publicada o disponible esa coordenada sin comprobar el repositorio Git remoto, la etiqueta, el build de JitPack y las dependencias transitivas. La disponibilidad del artefacto no se puede deducir únicamente del `build.gradle.kts`.

## 9. Estado de validación de este paquete

La documentación y los recursos de iconografía se han preparado a partir del código fuente incluido. Debe ejecutarse una compilación Android real y las pruebas de proveedor en un entorno con Android SDK, JDK y acceso a Apklis/Transfermóvil antes de certificar una publicación.
