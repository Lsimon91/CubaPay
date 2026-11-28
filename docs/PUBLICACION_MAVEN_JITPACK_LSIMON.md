# Publicación de CubaPay SDK en JitPack

Repositorio esperado: https://github.com/Lsimon/CubaPay
Tag de la primera versión: v1.0.0

## Coordenadas Maven

`com.github.Lsimon.CubaPay:cubapay-sdk:v1.0.0`

## Publicar desde Termux

En la raíz del proyecto:

```bash
git init
git branch -M main
git add .
git commit -m "CubaPay SDK initial release"
git remote add origin https://github.com/Lsimon/CubaPay.git
git push -u origin main
git tag -a v1.0.0 -m "CubaPay SDK 1.0.0"
git push origin v1.0.0
```

Luego crea un GitHub Release con el tag `v1.0.0` y construye esa versión en https://jitpack.io.

## Consumir desde otra aplicación

En `settings.gradle.kts`, dentro de `dependencyResolutionManagement.repositories`:

```kotlin
maven { url = uri("https://jitpack.io") }
```

En el `build.gradle.kts` del módulo app:

```kotlin
implementation("com.github.Lsimon.CubaPay:cubapay-sdk:v1.0.0")
```

No publicar secretos, tokens, contraseñas, claves privadas ni datos de pago en Git.
