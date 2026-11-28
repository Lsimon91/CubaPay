package cu.cubapay.sdk

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

class CubaPayQrActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var openButton: Button
    private lateinit var payload: String
    private var completed = false

    companion object {
        const val EXTRA_UUID = "cp_uuid"
        const val EXTRA_TRANSACTION = "cp_tx"
        const val EXTRA_AMOUNT = "cp_amount"
        const val EXTRA_CURRENCY = "cp_currency"
        const val EXTRA_PAYLOAD = "cp_payload"
        private var current: CubaPayQrActivity? = null
        internal fun notifyFinished(result: CubaPayPaymentStatus) { current?.renderResult(result) }
        internal fun notifyWebSocketError(message: String) { current?.showWebSocketWarning(message) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        payload = intent.getStringExtra(EXTRA_PAYLOAD).orEmpty()
        if (payload.isBlank()) { finish(); return }
        val uuid = intent.getStringExtra(EXTRA_UUID).orEmpty()
        val transaction = intent.getStringExtra(EXTRA_TRANSACTION).orEmpty()
        val amount = intent.getStringExtra(EXTRA_AMOUNT).orEmpty()
        val currency = intent.getStringExtra(EXTRA_CURRENCY).orEmpty()
        buildUi(uuid, transaction, amount, currency)
    }

    private fun buildUi(uuid: String, transaction: String, amount: String, currency: String) {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(244, 247, 246)) }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(22), dp(26), dp(22), dp(24)) }
        scroll.addView(root)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        root.addView(label("CubaPay", 26, Color.rgb(22, 63, 54), true))
        root.addView(label("Pago mediante Transfermóvil", 16, Color.rgb(72, 94, 88), false).apply { setPadding(0, dp(6), 0, dp(16)) })
        val qrImage = ImageView(this).apply { setImageBitmap(createQr(payload)); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER }
        root.addView(qrImage, LinearLayout.LayoutParams(dp(280), dp(280)))
        root.addView(label("$amount $currency", 24, Color.rgb(22, 63, 54), true).apply { setPadding(0, dp(12), 0, dp(4)) })
        root.addView(label("Operación: $transaction", 12, Color.GRAY, false))
        root.addView(label("UUID: $uuid", 12, Color.GRAY, false).apply { setPadding(0, dp(5), 0, dp(12)) })
        statusText = label("Esperando confirmación del pago…", 15, Color.rgb(75, 91, 86), true).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(16)) }
        root.addView(statusText)
        openButton = button("Abrir Transfermóvil") { openTransfermovil() }
        root.addView(openButton, LinearLayout.LayoutParams(-1, dp(52)))
        root.addView(button("Copiar datos del QR", false) { copyPayload() }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(9) })
        root.addView(button("Cancelar", false) { CubaPay.onQrActivityClosed(); finish() }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(9) })
        root.addView(label("No cierres la pantalla hasta que CubaPay reciba la confirmación. Si pagas, espera el estado confirmado.", 12, Color.GRAY, false).apply { gravity = Gravity.CENTER; setPadding(0, dp(16), 0, 0) })
        setContentView(scroll)
    }

    internal fun showWebSocketWarning(message: String) {
        if (!completed) statusText.text = "No se pudo mantener la confirmación en línea. El pago no se marcará como confirmado hasta recibir el evento. $message"
    }

    private fun renderResult(result: CubaPayPaymentStatus) {
        when (result) {
            is CubaPayPaymentStatus.Paid -> {
                completed = true
                statusText.text = "Pago confirmado por Apklis. ¡Gracias!"
                statusText.setTextColor(Color.rgb(27, 125, 72))
                openButton.isEnabled = false
                openButton.text = "Pago confirmado"
                Handler(Looper.getMainLooper()).postDelayed({ if (!isFinishing) finish() }, 1800)
            }
            is CubaPayPaymentStatus.Failed -> { statusText.text = "No se pudo confirmar: ${result.message}"; statusText.setTextColor(Color.rgb(174, 54, 54)) }
            is CubaPayPaymentStatus.Cancelled -> { statusText.text = "Compra cancelada" }
            is CubaPayPaymentStatus.Pending -> Unit
        }
    }

    private fun openTransfermovil() {
        try {
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, payload); setPackage("cu.etecsa.cubacel.tr.tm") }
            startActivity(send)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Transfermóvil no está instalado. Usa el QR desde otra aplicación.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir Transfermóvil: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun copyPayload() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("CubaPay QR", payload))
        Toast.makeText(this, "Datos copiados", Toast.LENGTH_SHORT).show()
    }

    private fun createQr(content: String): Bitmap {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 720, 720)
        val bmp = Bitmap.createBitmap(720, 720, Bitmap.Config.ARGB_8888)
        for (x in 0 until 720) for (y in 0 until 720) bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        return bmp
    }

    private fun button(text: String, primary: Boolean = true, action: () -> Unit) = Button(this).apply {
        this.text = text; isAllCaps = false; textSize = 15f; setOnClickListener { action() }
        if (primary) { setTextColor(Color.WHITE); backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(25, 105, 84)) }
    }
    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply { this.text = text; textSize = size.toFloat(); setTextColor(color); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() { if (current === this) current = null; super.onDestroy() }
    override fun onBackPressed() { if (!completed) CubaPay.onQrActivityClosed(); super.onBackPressed() }
}
