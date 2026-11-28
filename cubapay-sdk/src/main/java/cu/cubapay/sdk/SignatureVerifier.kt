package cu.cubapay.sdk

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import android.util.Base64

internal object ApklisSignatureVerifier {
    fun isValidPublicKey(publicKeyPem: String): Boolean = try {
        val clean = publicKeyPem.replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "").replace("\\s".toRegex(), "")
        val keyBytes = Base64.decode(clean, Base64.DEFAULT)
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
        key.algorithm.equals("RSA", ignoreCase = true)
    } catch (_: Exception) { false }

    fun verify(payload: String, signatureBase64: String?, publicKeyPem: String?): Boolean {
        if (signatureBase64.isNullOrBlank() || publicKeyPem.isNullOrBlank()) return false
        return try {
            val clean = publicKeyPem.replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "").replace("\\s".toRegex(), "")
            val keyBytes = Base64.decode(clean, Base64.DEFAULT)
            val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(key)
            verifier.update(payload.toByteArray(Charsets.UTF_8))
            verifier.verify(Base64.decode(signatureBase64, Base64.DEFAULT))
        } catch (_: Exception) { false }
    }
}
