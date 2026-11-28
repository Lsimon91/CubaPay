package cu.cubapay.sdk

import android.content.Context
import android.database.Cursor
import android.net.Uri

/** Reads the Apklis account provider. Sensitive values are never logged or persisted by CubaPay. */
internal object ApklisIdentityReader {
    private const val AUTHORITY = "cu.uci.android.apklis.ApklisLicenseProvider"
    private val CONTENT_URI = Uri.parse("content://$AUTHORITY/account_data")
    private const val C_USERNAME = "username"
    private const val C_DEVICE = "device_id"
    private const val C_TOKEN = "access_token"
    private const val C_CODE = "code"

    fun read(context: Context): ApklisAccount? {
        var cursor: Cursor? = null
        return try {
            cursor = context.contentResolver.query(CONTENT_URI, arrayOf(C_USERNAME, C_DEVICE, C_TOKEN, C_CODE), null, null, null)
            if (cursor?.moveToFirst() != true) return null
            val account = ApklisAccount(cursor.stringOrNull(C_USERNAME), cursor.stringOrNull(C_DEVICE), cursor.stringOrNull(C_TOKEN), cursor.stringOrNull(C_CODE))
            if (account.username.isNullOrBlank() || account.deviceId.isNullOrBlank() || account.accessToken.isNullOrBlank() || account.code.isNullOrBlank()) null else account
        } catch (_: SecurityException) { null } catch (_: Exception) { null } finally { cursor?.close() }
    }

    fun providerAvailable(context: Context): Boolean = try {
        context.contentResolver.query(CONTENT_URI, arrayOf(C_USERNAME), null, null, null)?.use { true } ?: false
    } catch (_: Exception) { false }

    private fun Cursor.stringOrNull(column: String): String? {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getString(index) else null
    }
}

internal data class ApklisAccount(val username: String?, val deviceId: String?, val accessToken: String?, val code: String?)
enum class ApklisIdentityStatus { PROVIDER_UNAVAILABLE, ACCOUNT_NOT_AUTHENTICATED, ACCOUNT_AVAILABLE }
