package cu.cubapay.sdk

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

/** Public entry point. This release implements Apklis UUID + Transfermóvil payments. */
object CubaPay {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var configuration: CubaPayConfiguration? = null
    @Volatile private var active: ActivePurchase? = null

    fun initialize(context: Context, configuration: CubaPayConfiguration) {
        this.configuration = configuration
    }

    fun isInitialized(): Boolean = configuration != null

    fun checkApklisIdentity(context: Context): ApklisIdentityStatus {
        if (!ApklisIdentityReader.providerAvailable(context.applicationContext)) return ApklisIdentityStatus.PROVIDER_UNAVAILABLE
        return if (ApklisIdentityReader.read(context.applicationContext) == null) ApklisIdentityStatus.ACCOUNT_NOT_AUTHENTICATED else ApklisIdentityStatus.ACCOUNT_AVAILABLE
    }

    /** Returns only safe identity metadata. Tokens and provider codes are never exposed. */
    fun getIdentityInfo(context: Context): CubaPayIdentityInfo? {
        val identity = ApklisIdentityReader.read(context.applicationContext) ?: return null
        val device = identity.deviceId.orEmpty()
        val masked = if (device.length <= 4) "••••" else "••••" + device.takeLast(4)
        return CubaPayIdentityInfo(identity.username.orEmpty(), masked)
    }

    /** Verify the current Apklis license for the caller package. The API request uses the Apklis session. */
    fun verifyCurrentLicense(context: Context, packageName: String, callback: CubaPayVerificationCallback) {
        val config = configuration
        if (config == null) { deliverVerification(callback, CubaPayVerificationResult.Failed(CubaPayError.NOT_INITIALIZED, "Inicializa CubaPay antes de verificar.")); return }
        if (packageName.isBlank()) { deliverVerification(callback, CubaPayVerificationResult.Failed(CubaPayError.INVALID_UUID, "El packageName está vacío.")); return }
        scope.launch {
            val account = ApklisIdentityReader.read(context.applicationContext)
            if (account == null) { deliverVerification(callback, CubaPayVerificationResult.Failed(CubaPayError.APKLIS_LOGIN_REQUIRED, "No hay sesión Apklis válida.")); return@launch }
            when (val result = ApklisApi(config.requestTimeoutMs).verifyCurrentLicense(packageName, account.deviceId.orEmpty(), account.accessToken.orEmpty(), Locale.getDefault().language)) {
                is ApklisVerificationApiResult.Failure -> deliverVerification(callback, CubaPayVerificationResult.Failed(if (result.network) CubaPayError.NETWORK else CubaPayError.API_REJECTED, result.message, result.code))
                is ApklisVerificationApiResult.Success -> {
                    if (!verifySignature(config, result.data.signaturePayload(), result.signature)) {
                        deliverVerification(callback, CubaPayVerificationResult.Failed(CubaPayError.SIGNATURE_INVALID, "La firma de la verificación no es válida."))
                    } else {
                        deliverVerification(callback, CubaPayVerificationResult.Success(CubaPayLicenseVerification(packageName, !result.data.license.isNullOrBlank(), result.data.license, result.data.expireIn, true)))
                    }
                }
            }
        }
    }

    private fun deliverVerification(callback: CubaPayVerificationCallback, result: CubaPayVerificationResult) {
        main.post { try { callback.onResult(result) } catch (_: Exception) { } }
    }

    /** Start one UUID purchase at a time. A Pending callback is delivered when the QR is shown. */
    fun purchase(activity: Activity, uuid: String, callback: CubaPayPurchaseCallback) {
        val config = configuration
        if (config == null) { deliver(callback, CubaPayPaymentStatus.Failed(uuid, CubaPayError.NOT_INITIALIZED, "Inicializa CubaPay antes de comprar.")); return }
        if (!UUID_PATTERN.matches(uuid.trim())) { deliver(callback, CubaPayPaymentStatus.Failed(uuid, CubaPayError.INVALID_UUID, "El UUID no tiene formato válido.")); return }
        synchronized(this) {
            if (active != null) { deliver(callback, CubaPayPaymentStatus.Failed(uuid, CubaPayError.INTERNAL, "Ya existe una compra en curso en esta aplicación.")); return }
            active = ActivePurchase(uuid.trim(), callback)
        }
        val purchase = active ?: return
        purchase.timeoutRunnable = Runnable { finish(purchase, CubaPayPaymentStatus.Failed(purchase.uuid, CubaPayError.TIMEOUT, "La operación expiró esperando confirmación.")) }
        main.postDelayed(purchase.timeoutRunnable!!, 10 * 60 * 1000L)
        scope.launch {
            try {
                val account = ApklisIdentityReader.read(activity.applicationContext)
                if (account == null) {
                    finish(purchase, CubaPayPaymentStatus.Failed(purchase.uuid, CubaPayError.APKLIS_LOGIN_REQUIRED, "No se encontró una sesión Apklis válida. Instala/abre Apklis e inicia sesión."))
                    return@launch
                }
                val api = ApklisApi(config.requestTimeoutMs)
                val response = api.purchase(purchase.uuid, account, Locale.getDefault().language)
                when (response) {
                    is ApklisPaymentApiResult.Failure -> {
                        val error = if (response.network) CubaPayError.NETWORK else CubaPayError.API_REJECTED
                        finish(purchase, CubaPayPaymentStatus.Failed(purchase.uuid, error, response.message, response.code))
                    }
                    is ApklisPaymentApiResult.DirectLicense -> {
                        val canonical = response.data.signaturePayload()
                        if (!verifySignature(config, canonical, response.signature)) {
                            finish(purchase, CubaPayPaymentStatus.Failed(purchase.uuid, CubaPayError.SIGNATURE_INVALID, "La firma de respuesta Apklis no pudo verificarse."))
                        } else {
                            finish(purchase, CubaPayPaymentStatus.Paid("direct-${UUID.randomUUID()}", purchase.uuid, response.data.license, response.data.expireIn))
                        }
                    }
                    is ApklisPaymentApiResult.Qr -> {
                        val qrPayload = response.data.transfermovilPayload()
                        if (!verifySignature(config, qrPayload, response.signature)) {
                            finish(purchase, CubaPayPaymentStatus.Failed(purchase.uuid, CubaPayError.SIGNATURE_INVALID, "La firma del QR Apklis no pudo verificarse."))
                            return@launch
                        }
                        purchase.transactionId = response.data.transactionId
                        purchase.qrPayload = qrPayload
                        purchase.qrData = response.data
                        purchase.account = account
                        val ws = ApklisNatsWebSocket(account.code.orEmpty(), account.deviceId.orEmpty(),
                            onPayment = { licenseName ->
                                val current = active
                                if (current === purchase) finish(purchase, CubaPayPaymentStatus.Paid(response.data.transactionId, purchase.uuid, licenseName))
                            },
                            failureListener = { error -> purchase.lastWebSocketError = error; main.post { CubaPayQrActivity.notifyWebSocketError(error) } }
                        )
                        purchase.websocket = ws
                        ws.connect()
                        deliver(callback, CubaPayPaymentStatus.Pending(response.data.transactionId, purchase.uuid, response.data.amount, response.data.currency, qrPayload))
                        main.post {
                            if (active === purchase) {
                                try {
                                    activity.startActivity(Intent(activity, CubaPayQrActivity::class.java).apply {
                                        putExtra(CubaPayQrActivity.EXTRA_UUID, purchase.uuid)
                                        putExtra(CubaPayQrActivity.EXTRA_TRANSACTION, response.data.transactionId)
                                        putExtra(CubaPayQrActivity.EXTRA_AMOUNT, response.data.amount)
                                        putExtra(CubaPayQrActivity.EXTRA_CURRENCY, response.data.currency)
                                        putExtra(CubaPayQrActivity.EXTRA_PAYLOAD, qrPayload)
                                    })
                                } catch (e: Exception) {
                                    finish(purchase, CubaPayPaymentStatus.Failed(purchase.uuid, CubaPayError.INTERNAL, "No se pudo abrir la pantalla QR: ${e.localizedMessage ?: "error"}"))
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                finish(purchase, CubaPayPaymentStatus.Failed(purchase.uuid, CubaPayError.INTERNAL, e.localizedMessage ?: "Error inesperado"))
            }
        }
    }

    fun cancelCurrentPurchase() {
        val purchase = active ?: return
        finish(purchase, CubaPayPaymentStatus.Cancelled(purchase.uuid))
    }

    internal fun onQrActivityClosed() { cancelCurrentPurchase() }
    internal fun onQrActivityPayment(status: CubaPayPaymentStatus.Paid) {
        val purchase = active ?: return
        finish(purchase, status)
    }
    internal fun activeTransactionId(): String? = active?.transactionId

    private fun verifySignature(config: CubaPayConfiguration, payload: String, signature: String?): Boolean {
        if (signature.isNullOrBlank()) return !config.requireResponseSignature
        if (config.apklisResponsePublicKeyPem.isNullOrBlank()) return !config.requireResponseSignature
        return ApklisSignatureVerifier.verify(payload, signature, config.apklisResponsePublicKeyPem)
    }

    private fun finish(purchase: ActivePurchase, result: CubaPayPaymentStatus) {
        synchronized(this) {
            if (active !== purchase || purchase.finished) return
            purchase.finished = true
            active = null
        }
        purchase.timeoutRunnable?.let { main.removeCallbacks(it) }
        purchase.websocket?.close()
        deliver(purchase.callback, result)
        main.post { CubaPayQrActivity.notifyFinished(result) }
    }

    private fun deliver(callback: CubaPayPurchaseCallback, result: CubaPayPaymentStatus) {
        main.post { try { callback.onResult(result) } catch (_: Exception) { } }
    }

    private class ActivePurchase(val uuid: String, val callback: CubaPayPurchaseCallback) {
        var transactionId: String? = null
        var qrPayload: String? = null
        var qrData: ApklisQrResponse? = null
        var account: ApklisAccount? = null
        var websocket: ApklisNatsWebSocket? = null
        var lastWebSocketError: String? = null
        var finished = false
        var timeoutRunnable: Runnable? = null
    }

    private val UUID_PATTERN = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
}
