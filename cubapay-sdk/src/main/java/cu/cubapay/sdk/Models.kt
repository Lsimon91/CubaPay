package cu.cubapay.sdk

import com.google.gson.annotations.SerializedName

internal data class ApklisPaymentRequest(@SerializedName("device") val device: String, @SerializedName("webhook_url") val webhookUrl: String? = null)
internal data class ApklisQrResponse(
    @SerializedName("id_transaccion") val transactionId: String,
    @SerializedName("importe") val amount: String,
    @SerializedName("moneda") val currency: String,
    @SerializedName("numero_proveedor") val providerNumber: String,
    @SerializedName("version") val version: String
) {
    // Keep field order and formatting compatible with the reference library's signed payload.
    fun transfermovilPayload(): String = """{"id_transaccion": "$transactionId", "importe": "$amount", "moneda": "$currency", "numero_proveedor": "$providerNumber", "version": "$version"}"""
}
internal data class ApklisLicenseResponse(@SerializedName("license") val license: String?, @SerializedName("expire_in") val expireIn: String?) {
    fun signaturePayload(): String = """{"license": "$license", "expire_in": "$expireIn"}"""
}

sealed class CubaPayPaymentStatus {
    data class Paid(val transactionId: String, val uuid: String, val license: String? = null, val expiresAt: String? = null) : CubaPayPaymentStatus()
    data class Pending(val transactionId: String, val uuid: String, val amount: String, val currency: String, val qrPayload: String) : CubaPayPaymentStatus()
    data class Cancelled(val uuid: String) : CubaPayPaymentStatus()
    data class Failed(val uuid: String?, val code: CubaPayError, val message: String, val httpCode: Int? = null) : CubaPayPaymentStatus()
}
enum class CubaPayError { NOT_INITIALIZED, INVALID_UUID, UUID_NOT_CONFIGURED, APKLIS_PROVIDER_UNAVAILABLE, APKLIS_LOGIN_REQUIRED, NETWORK, API_REJECTED, INVALID_API_RESPONSE, SIGNATURE_INVALID, WEBSOCKET, TRANSFERMOVIL_NOT_INSTALLED, CANCELLED, TIMEOUT, INTERNAL }
data class CubaPayIdentityInfo(val username: String, val deviceIdMasked: String)
enum class CubaPayEnvironment { TEST, PRODUCTION }
data class CubaPayConfiguration(
    val appId: String,
    val environment: CubaPayEnvironment = CubaPayEnvironment.TEST,
    val apklisResponsePublicKeyPem: String? = null,
    val requireResponseSignature: Boolean = true,
    val requestTimeoutMs: Long = 30_000L
) {
    init {
        require(appId.isNotBlank()) { "appId must not be blank" }
        require(requestTimeoutMs in 5_000L..120_000L) { "requestTimeoutMs must be 5–120 seconds" }
        if (environment == CubaPayEnvironment.PRODUCTION) require(requireResponseSignature && !apklisResponsePublicKeyPem.isNullOrBlank()) { "Production requires a public key and strict signature verification" }
    }
}
fun interface CubaPayPurchaseCallback { fun onResult(result: CubaPayPaymentStatus) }

data class CubaPayLicenseVerification(val packageName: String, val isLicensed: Boolean, val license: String?, val expiresAt: String?, val isVerified: Boolean)
sealed class CubaPayVerificationResult {
    data class Success(val verification: CubaPayLicenseVerification) : CubaPayVerificationResult()
    data class Failed(val code: CubaPayError, val message: String, val httpCode: Int? = null) : CubaPayVerificationResult()
}
fun interface CubaPayVerificationCallback { fun onResult(result: CubaPayVerificationResult) }
