package ejemplo.integracion

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import cu.cubapay.sdk.CubaPay
import cu.cubapay.sdk.CubaPayConfiguration
import cu.cubapay.sdk.CubaPayEnvironment
import cu.cubapay.sdk.CubaPayPaymentStatus

/** Copy/adapt this sample into a host app after configuring assets/cubapay/. */
class CompraUuidActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CubaPay.initialize(applicationContext)
    }

    fun comprarProducto(uuidProducto: String) {
        CubaPay.purchase(this, uuidProducto) { estado ->
            when (estado) {
                is CubaPayPaymentStatus.Pending -> Toast.makeText(this, "Pago pendiente: ${estado.amount} ${estado.currency}", Toast.LENGTH_LONG).show()
                is CubaPayPaymentStatus.Paid -> {
                    // This callback is the provider flow result. For server-authoritative inventory,
                    // validate/fulfil on your own backend as well.
                    entregarProductoLocalmente(estado.uuid)
                }
                is CubaPayPaymentStatus.Cancelled -> Toast.makeText(this, "Compra cancelada", Toast.LENGTH_SHORT).show()
                is CubaPayPaymentStatus.Failed -> Toast.makeText(this, "${estado.code}: ${estado.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun entregarProductoLocalmente(uuid: String) {
        // Implement product entitlement in the host app.
    }
}
