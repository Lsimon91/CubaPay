package ejemplo.integracion

import android.content.Context
import cu.cubapay.sdk.CubaPay
import cu.cubapay.sdk.CubaPayVerificationResult

fun comprobarLicencia(context: Context, packageName: String) {
    CubaPay.verifyCurrentLicense(context, packageName) { result ->
        when (result) {
            is CubaPayVerificationResult.Success -> {
                val license = result.verification
                if (license.isVerified && license.isLicensed) {
                    // Activar el acceso correspondiente.
                } else {
                    // Sin licencia vigente.
                }
            }
            is CubaPayVerificationResult.Failed -> {
                // Mostrar un error controlado y no activar funciones.
            }
        }
    }
}
