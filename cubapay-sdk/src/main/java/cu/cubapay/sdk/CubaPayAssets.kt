package cu.cubapay.sdk

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/**
 * Loads CubaPay's immutable integration configuration from the host APK assets.
 * Any change to these files requires rebuilding and redistributing the host APK.
 */
internal object CubaPayAssets {
    private const val CONFIG_PATH = "cubapay/config.json"
    private const val LICENSES_PATH = "cubapay/licenses.json"
    private const val PUBLIC_KEY_PATH = "cubapay/public_key.pub"
    private val gson = Gson()
    private val uuidPattern = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    data class Loaded(val configuration: CubaPayConfiguration, val enabledUuids: Set<String>, val productByUuid: Map<String, String>)

    fun load(context: Context): Loaded {
        val app = context.applicationContext
        val config = parse<CubaPayAssetConfig>(app, CONFIG_PATH)
        val licenses = parse<CubaPayAssetLicenses>(app, LICENSES_PATH)
        require(config.version == 1) { "Versión no soportada en $CONFIG_PATH" }
        require(licenses.version == 1) { "Versión no soportada en $LICENSES_PATH" }
        val packageName = app.packageName
        require(config.appId == packageName) {
            "app_id de config.json (${config.appId}) no coincide con el package name instalado ($packageName)."
        }
        require(licenses.appId == packageName) {
            "app_id de licenses.json (${licenses.appId}) no coincide con el package name instalado ($packageName)."
        }

        val pem = app.assets.open(PUBLIC_KEY_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
        require(pem.startsWith("-----BEGIN PUBLIC KEY-----") && pem.contains("-----END PUBLIC KEY-----")) {
            "$PUBLIC_KEY_PATH no tiene formato PEM PUBLIC KEY válido."
        }
        // Parse the key now so a malformed/wrong-format asset fails at initialization, not at payment time.
        require(ApklisSignatureVerifier.isValidPublicKey(pem)) {
            "$PUBLIC_KEY_PATH no contiene una clave pública RSA compatible."
        }

        val environment = when (config.environment.lowercase()) {
            "production", "produccion", "producción" -> CubaPayEnvironment.PRODUCTION
            "test", "testing", "prueba" -> CubaPayEnvironment.TEST
            else -> error("environment debe ser 'production' o 'test' en $CONFIG_PATH")
        }
        require(config.requestTimeoutMs in 5_000L..120_000L) { "request_timeout_ms debe estar entre 5000 y 120000." }
        if (environment == CubaPayEnvironment.PRODUCTION) {
            require(config.requireSignature) { "En producción require_response_signature debe ser true." }
        }

        val productByUuid = linkedMapOf<String, String>()
        licenses.licenses.forEachIndexed { index, item ->
            require(uuidPattern.matches(item.uuid.trim())) { "UUID inválido en licenses.json, elemento ${index + 1}." }
            require(item.productId.isNotBlank()) { "product_id vacío en licenses.json, elemento ${index + 1}." }
            val normalized = item.uuid.trim().lowercase()
            require(!productByUuid.containsKey(normalized)) { "UUID duplicado en licenses.json: ${item.uuid}" }
            if (item.enabled) productByUuid[normalized] = item.productId.trim()
        }

        val sdkConfig = CubaPayConfiguration(
            appId = config.appId,
            environment = environment,
            apklisResponsePublicKeyPem = pem,
            requireResponseSignature = config.requireSignature,
            requestTimeoutMs = config.requestTimeoutMs
        )
        return Loaded(sdkConfig, productByUuid.keys, productByUuid)
    }

    private inline fun <reified T> parse(context: Context, path: String): T {
        val json = context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return gson.fromJson(json, T::class.java) ?: error("$path está vacío o no contiene JSON válido.")
    }

    private data class CubaPayAssetConfig(
        @SerializedName("version") val version: Int = 0,
        @SerializedName("app_id") val appId: String = "",
        @SerializedName("environment") val environment: String = "production",
        @SerializedName("require_response_signature") val requireSignature: Boolean = true,
        @SerializedName("request_timeout_ms") val requestTimeoutMs: Long = 30_000L
    )

    private data class CubaPayAssetLicenses(
        @SerializedName("version") val version: Int = 0,
        @SerializedName("app_id") val appId: String = "",
        @SerializedName("licenses") val licenses: List<CubaPayAssetLicense> = emptyList()
    )

    private data class CubaPayAssetLicense(
        @SerializedName("uuid") val uuid: String = "",
        @SerializedName("product_id") val productId: String = "",
        @SerializedName("enabled") val enabled: Boolean = false
    )
}
