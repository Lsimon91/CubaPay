package cu.cubapay.sdk

import com.google.gson.Gson
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

internal sealed class ApklisPaymentApiResult {
    data class Qr(val data: ApklisQrResponse, val signature: String?) : ApklisPaymentApiResult()
    data class DirectLicense(val data: ApklisLicenseResponse, val signature: String?) : ApklisPaymentApiResult()
    data class Failure(val code: Int?, val message: String, val network: Boolean = false) : ApklisPaymentApiResult()
}

internal class ApklisApi(timeoutMs: Long) {
    internal val client = OkHttpClient.Builder()
        .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .build()
    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun purchase(uuid: String, account: ApklisAccount, language: String): ApklisPaymentApiResult {
        val body = gson.toJson(ApklisPaymentRequest(device = account.deviceId.orEmpty())).toRequestBody(jsonMedia)
        val request = Request.Builder()
            .url("https://api.apklis.cu/license/v1/license/$uuid/pay-with-transfermovil/")
            .post(body)
            .header("Authorization", "Bearer ${account.accessToken}")
            .header("Accept-Language", language)
            .header("Accept", "application/json")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) return ApklisPaymentApiResult.Failure(response.code, safeApiError(text, response.message))
                if (text.isBlank()) return ApklisPaymentApiResult.Failure(response.code, "Apklis devolvió una respuesta vacía")
                val signature = response.header("signature")
                val json = JsonParser.parseString(text)
                if (json.isJsonObject && (json.asJsonObject.has("license") || json.asJsonObject.has("expire_in"))) {
                    val data = gson.fromJson(text, ApklisLicenseResponse::class.java)
                    ApklisPaymentApiResult.DirectLicense(data, signature)
                } else {
                    val qr = gson.fromJson(text, ApklisQrResponse::class.java)
                    if (qr.transactionId.isBlank() || qr.amount.isBlank() || qr.providerNumber.isBlank()) {
                        ApklisPaymentApiResult.Failure(response.code, "La respuesta QR no contiene los campos requeridos")
                    } else ApklisPaymentApiResult.Qr(qr, signature)
                }
            }
        } catch (e: IOException) {
            ApklisPaymentApiResult.Failure(null, "No se pudo conectar con Apklis: ${e.localizedMessage ?: "error de red"}", true)
        } catch (e: Exception) {
            ApklisPaymentApiResult.Failure(null, "Respuesta de Apklis no válida: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    internal fun safeApiError(body: String, fallback: String): String {
        if (body.isBlank()) return "Apklis rechazó la operación ($fallback)"
        return try {
            val obj = JsonParser.parseString(body).asJsonObject
            val detail = obj.get("detail")?.takeIf { !it.isJsonNull }?.asString
            val message = obj.get("message")?.takeIf { !it.isJsonNull }?.asString
            (detail ?: message ?: fallback).take(500)
        } catch (_: Exception) { body.take(500) }
    }
}

internal sealed class ApklisVerificationApiResult {
    data class Success(val data: ApklisLicenseResponse, val signature: String?) : ApklisVerificationApiResult()
    data class Failure(val code: Int?, val message: String, val network: Boolean = false) : ApklisVerificationApiResult()
}

internal fun ApklisApi.verifyCurrentLicense(packageName: String, deviceId: String, accessToken: String, language: String): ApklisVerificationApiResult {
    val body = Gson().toJson(mapOf("package_name" to packageName, "device" to deviceId)).toRequestBody("application/json; charset=utf-8".toMediaType())
    val request = Request.Builder()
        .url("https://api.apklis.cu/license/v1/license/verify/")
        .post(body)
        .header("Authorization", "Bearer $accessToken")
        .header("Accept-Language", language)
        .header("Accept", "application/json")
        .build()
    return try {
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) ApklisVerificationApiResult.Failure(response.code, safeApiError(text, response.message))
            else if (text.isBlank()) ApklisVerificationApiResult.Failure(response.code, "Apklis devolvió una respuesta vacía")
            else ApklisVerificationApiResult.Success(Gson().fromJson(text, ApklisLicenseResponse::class.java), response.header("signature"))
        }
    } catch (e: IOException) {
        ApklisVerificationApiResult.Failure(null, "No se pudo conectar con Apklis: ${e.localizedMessage ?: "error de red"}", true)
    } catch (e: Exception) {
        ApklisVerificationApiResult.Failure(null, "Respuesta de verificación inválida: ${e.localizedMessage ?: e.javaClass.simpleName}")
    }
}
