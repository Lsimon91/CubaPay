# Compilación y pruebas de dispositivo

## Build
- Android Gradle Plugin: 8.7.3
- Gradle wrapper: 8.9
- Kotlin: 2.0.21
- JDK: 17
- Compile SDK: 35
- Min SDK: 23

En terminal:

```bash
./gradlew :app:assembleDebug
./gradlew :cubapay-sdk:assembleRelease
```

Windows:

```bat
gradlew.bat :app:assembleDebug
```

## Pruebas manuales

1. Instalar Apklis y autenticar una cuenta.
2. Abrir CubaPay. El diagnóstico debe reconocer el proveedor.
3. Verificar que muestra solo username y dispositivo enmascarado, nunca token/código.
4. Comprobar Transfermóvil instalado/no instalado.
5. Introducir UUID válido. Un UUID mal formado debe rechazarse localmente sin HTTP.
6. Introducir UUID inexistente: se debe ver el HTTP/error de Apklis, no éxito.
7. UUID de prueba válido: verificar que Apklis responde QR; QR debe representar payload recibido, no un QR inventado.
8. Abrir Transfermóvil y completar una operación de prueba controlada.
9. Confirmación pub/sub: callback debe pasar Pending → Paid.
10. Cerrar QR: callback Cancelled; no debe entregarse producto.
11. Desconectar internet: error de red.
12. Clave PEM incorrecta con firma presente y strict=true: SignatureInvalid.
13. Clave correcta y strict=true: la respuesta firmada debe verificarse.
14. Verificar licencia del paquete con `verifyCurrentLicense`.
15. Confirmar en Logcat que no se imprimen token, QR payload, header Authorization, cuenta ni códigos de Apklis.

## Limitación de prueba
No se ha ejecutado una compilación en este entorno porque no hay Android SDK instalado y la descarga de Gradle no estuvo disponible. Este archivo es el checklist para la prueba de dispositivo, no un reporte de pruebas pasadas.
