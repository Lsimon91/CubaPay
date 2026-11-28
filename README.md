# CubaPay 1.0.0 — Android + SDK (UUID / Apklis / Transfermóvil)

**Android package:** `cu.cubapay`  
**SDK namespace:** `cu.cubapay.sdk`  
**Language:** Kotlin  
**Minimum Android:** 6.0 / API 23  
**Target/compile:** API 35  
**Build:** Android Gradle Plugin 8.7.3 / Gradle 8.9 / Kotlin 2.0.21 / Java 17

This version implements the UUID payment flow based on the supplied `ApklisLicenseValidator` reference: local Apklis identity provider, request to Apklis' Transfermóvil payment endpoint, QR screen, intent to Transfermóvil, NATS-over-WebSocket payment event and callback; plus current-license verification.

## Modules
- `app`: CubaPay integration/test app. Enter a UUID and initiate the Apklis payment flow. Shows provider/Transfermóvil availability and payment state.
- `cubapay-sdk`: reusable Android library module. Public API under `cu.cubapay.sdk`.
- `docs`: integration, security, troubleshooting, architecture, and reference mapping.
- `examples`: sample integration code.

## Payment warning
This implementation calls `https://api.apklis.cu` directly. The endpoint is not a sandbox endpoint in this code. A valid UUID can initiate a real payment. Only test with a UUID/product you control and understand the price. The demo app is labelled as a test harness but does **not** fake the provider or guarantee a sandbox.

## Open/build
1. Extract the ZIP.
2. Open the `CubaPay` root directory in Android Studio or CodeAssist.
3. Sync Gradle. Internet access is required to download Gradle and Maven dependencies on first build.
4. Build `app` / `assembleDebug`.
5. Install the app on a device that has Apklis and (for the external-app path) Transfermóvil installed.
6. Sign in to Apklis, enter a valid UUID, and initiate payment.

## Included SDK API
- `CubaPay.initialize(context, configuration)`
- `CubaPay.checkApklisIdentity(context)`
- `CubaPay.getIdentityInfo(context)` (safe display metadata only)
- `CubaPay.purchase(activity, uuid, callback)`
- `CubaPay.verifyCurrentLicense(context, packageName, callback)`
- QR screen, Transfermóvil `ACTION_SEND`, payment status callbacks and cancellation/timeout

## Build status
Source has been statically inspected and XML files are checked for well-formedness in this delivery environment. The environment used to produce the archive does not have an Android SDK and could not download Gradle; therefore an APK build/device test is **not certified here**. Perform the first Gradle sync/build on CodeAssist and send any compiler output for correction. Apklis payment integration itself must be verified on a device/account with a valid provider session and a UUID.

## Current scope / intentionally not claimed
This is the working Android payment SDK/test application for the initial UUID-based Apklis flow. It does not yet include the CubaPay platform backend, developer dashboard, real wallet ledger, settlement/withdrawal service, developer registration APIs, marketplace product catalogue, or consumable/subscription product types. These require a server and a verified Apklis webhook/settlement contract; they are not simulated in the app.

## Documentation index
- `docs/INTEGRACION_SDK.md` — full integration walkthrough and API examples.
- `docs/SEGURIDAD.md` — security model and production requirements.
- `docs/ARQUITECTURA.md` — data flow and endpoints.
- `docs/REFERENCIA_APKLIS.md` — mapping to the reference ZIP.
- `docs/COMPILACION_Y_PRUEBAS.md` — build commands and device test checklist.
- `docs/FAQ.md` — common troubleshooting.
