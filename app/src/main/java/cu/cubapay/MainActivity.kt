package cu.cubapay

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cu.cubapay.sdk.ApklisIdentityStatus
import cu.cubapay.sdk.CubaPay
import cu.cubapay.sdk.CubaPayConfiguration
import cu.cubapay.sdk.CubaPayEnvironment
import cu.cubapay.sdk.CubaPayError
import cu.cubapay.sdk.CubaPayPaymentStatus

class MainActivity : Activity() {
    private val bg = Color.rgb(244, 247, 245)
    private val ink = Color.rgb(23, 48, 42)
    private val muted = Color.rgb(103, 120, 114)
    private val green = Color.rgb(25, 105, 84)
    private val white = Color.WHITE
    private lateinit var uuidField: EditText
    private lateinit var publicKeyField: EditText
    private lateinit var strictSwitch: TextView
    private lateinit var identityStatus: TextView
    private lateinit var tmStatus: TextView
    private lateinit var result: TextView
    private var requireSignature = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requireSignature = prefs().getBoolean("strict_signature", true)
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(30)) }
        scroll.addView(content)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        content.addView(header())
        content.addView(space(18))
        content.addView(sectionTitle("Estado del dispositivo", "Comprobaciones locales sin exponer credenciales"))
        val checks = card()
        identityStatus = rowStatus("Identidad Apklis", "Comprobando…")
        tmStatus = rowStatus("Transfermóvil", "Comprobando…")
        checks.addView(identityStatus); checks.addView(divider()); checks.addView(tmStatus)
        content.addView(checks)
        content.addView(space(14))
        content.addView(sectionTitle("Prueba de compra UUID", "Usa un UUID real de licencia/producto Apklis para probar el flujo."))
        val purchaseCard = card()
        purchaseCard.addView(label("UUID del producto", 13, muted, true))
        uuidField = EditText(this).apply {
            hint = "xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL
            singleLine = true
            textSize = 15f
            setTextColor(ink)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(247, 249, 248), 12, Color.rgb(222, 230, 226))
        }
        purchaseCard.addView(uuidField, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) })
        purchaseCard.addView(space(10))
        purchaseCard.addView(label("Clave pública Apklis (PEM)", 13, muted, true))
        publicKeyField = EditText(this).apply {
            hint = "-----BEGIN PUBLIC KEY----- (opcional en prueba)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3; maxLines = 6; textSize = 12f; setTextColor(ink)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(Color.rgb(247, 249, 248), 12, Color.rgb(222, 230, 226))
            setText(prefs().getString("public_key", ""))
        }
        purchaseCard.addView(publicKeyField, LinearLayout.LayoutParams(-1, dp(120)).apply { topMargin = dp(8) })
        strictSwitch = label("", 14, ink, true).apply { setPadding(dp(12), dp(12), dp(12), dp(12)); background = rounded(Color.rgb(239, 245, 242), 12); setOnClickListener { requireSignature = !requireSignature; updateStrictSwitch() } }
        purchaseCard.addView(space(10)); purchaseCard.addView(strictSwitch)
        purchaseCard.addView(space(8))
        purchaseCard.addView(label("En modo de prueba, puedes desactivar la exigencia de firma si no tienes la clave pública. Esto reduce la validación de autenticidad de la respuesta. No uses esta configuración en producción.", 12, muted, false))
        content.addView(purchaseCard)
        content.addView(space(12))
        val buy = button("Solicitar pago / Mostrar QR", green) { startPurchase() }
        content.addView(buy, LinearLayout.LayoutParams(-1, dp(54)))
        content.addView(space(8))
        content.addView(button("Verificar identidad Apklis", Color.rgb(230, 237, 233)) { refreshStatus() }.apply { setTextColor(ink) }, LinearLayout.LayoutParams(-1, dp(48)))
        content.addView(space(8))
        content.addView(button("Verificar licencia de CubaPay", Color.rgb(230, 237, 233)) { verifyLicense() }.apply { setTextColor(ink) }, LinearLayout.LayoutParams(-1, dp(48)))
        content.addView(space(16))
        content.addView(sectionTitle("Resultado de la operación", "El SDK actualiza esta sección con el estado recibido."))
        result = label("Sin operaciones todavía.", 14, muted, false).apply { setPadding(dp(16), dp(16), dp(16), dp(16)); background = rounded(white, 14) }
        content.addView(result)
        content.addView(space(20))
        content.addView(label("CubaPay 1.0.0 · SDK UUID Apklis", 12, muted, false).apply { gravity = Gravity.CENTER })
        setContentView(scroll)
        updateStrictSwitch()
        initializeSdk()
        refreshStatus()
    }

    private fun initializeSdk() {
        CubaPay.initialize(applicationContext, CubaPayConfiguration(
            appId = "CUBAPAY_DEMO",
            environment = CubaPayEnvironment.TEST,
            apklisResponsePublicKeyPem = publicKeyField.text.toString().trim().takeIf { it.isNotBlank() },
            requireResponseSignature = requireSignature
        ))
    }

    private fun startPurchase() {
        val uuid = uuidField.text.toString().trim()
        prefs().edit().putString("public_key", publicKeyField.text.toString()).putBoolean("strict_signature", requireSignature).apply()
        initializeSdk()
        result.text = "Solicitando operación a Apklis…"
        result.setTextColor(muted)
        CubaPay.purchase(this, uuid) { state ->
            when (state) {
                is CubaPayPaymentStatus.Pending -> {
                    result.text = "Pago pendiente\nTransacción: ${state.transactionId}\nImporte: ${state.amount} ${state.currency}\nCompleta el pago en Transfermóvil o utiliza el QR."
                    result.setTextColor(Color.rgb(180, 120, 25))
                }
                is CubaPayPaymentStatus.Paid -> {
                    result.text = "PAGO CONFIRMADO POR APKLIS\nTransacción: ${state.transactionId}\nUUID: ${state.uuid}\nLicencia: ${state.license ?: "—"}\nVencimiento: ${state.expiresAt ?: "—"}"
                    result.setTextColor(Color.rgb(26, 120, 75))
                }
                is CubaPayPaymentStatus.Cancelled -> {
                    result.text = "Compra cancelada por el usuario. UUID: ${state.uuid}"
                    result.setTextColor(muted)
                }
                is CubaPayPaymentStatus.Failed -> {
                    result.text = "OPERACIÓN NO CONFIRMADA\nCódigo: ${state.code}\n${state.message}${state.httpCode?.let { "\nHTTP: $it" } ?: ""}"
                    result.setTextColor(Color.rgb(178, 52, 52))
                }
            }
        }
    }


    private fun verifyLicense() {
        initializeSdk()
        result.text = "Consultando licencia de este paquete en Apklis…"
        result.setTextColor(muted)
        CubaPay.verifyCurrentLicense(this, BuildConfig.APPLICATION_ID) { response ->
            when (response) {
                is cu.cubapay.sdk.CubaPayVerificationResult.Success -> {
                    val v = response.verification
                    result.text = "VERIFICACIÓN COMPLETADA\nPaquete: ${v.packageName}\nLicencia activa: ${v.isLicensed}\nLicencia: ${v.license ?: "—"}\nVencimiento: ${v.expiresAt ?: "—"}\nRespuesta verificada: ${v.isVerified}"
                    result.setTextColor(if (v.isLicensed) Color.rgb(26, 120, 75) else muted)
                }
                is cu.cubapay.sdk.CubaPayVerificationResult.Failed -> {
                    result.text = "VERIFICACIÓN FALLIDA\n${response.code}: ${response.message}"
                    result.setTextColor(Color.rgb(178, 52, 52))
                }
            }
        }
    }

    private fun refreshStatus() {
        val status = CubaPay.checkApklisIdentity(this)
        identityStatus.text = when (status) {
            ApklisIdentityStatus.PROVIDER_UNAVAILABLE -> "Identidad Apklis · Proveedor no disponible"
            ApklisIdentityStatus.ACCOUNT_NOT_AUTHENTICATED -> "Identidad Apklis · Sin sesión autenticada"
            ApklisIdentityStatus.ACCOUNT_AVAILABLE -> "Identidad Apklis · Cuenta disponible"
        }
        identityStatus.setTextColor(if (status == ApklisIdentityStatus.ACCOUNT_AVAILABLE) Color.rgb(30, 125, 78) else Color.rgb(175, 110, 40))
        tmStatus.text = if (isInstalled("cu.etecsa.cubacel.tr.tm")) "Transfermóvil · Instalado" else "Transfermóvil · No detectado"
        tmStatus.setTextColor(if (isInstalled("cu.etecsa.cubacel.tr.tm")) Color.rgb(30, 125, 78) else Color.rgb(175, 110, 40))
    }

    private fun updateStrictSwitch() { strictSwitch.text = if (requireSignature) "✓ Exigir firma de respuesta Apklis" else "○ No exigir firma (solo prueba)" }
    private fun isInstalled(pkg: String): Boolean = try { packageManager.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }
    private fun prefs() = getSharedPreferences("cubapay_demo_settings", Context.MODE_PRIVATE)

    private fun header(): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(22, 63, 54), 22); setPadding(dp(20), dp(22), dp(20), dp(22)) }
        val logo = label("CP", 25, white, true).apply { gravity = Gravity.CENTER; background = rounded(Color.rgb(39, 105, 87), 15); setPadding(dp(16), dp(8), dp(16), dp(8)) }
        box.addView(logo, LinearLayout.LayoutParams(dp(64), dp(58)))
        box.addView(label("CubaPay", 28, white, true).apply { setPadding(0, dp(14), 0, dp(5)) })
        box.addView(label("Integración de pagos UUID · Apklis / Transfermóvil", 14, Color.rgb(210, 231, 222), false))
        box.addView(label("Herramienta de prueba del SDK. Las solicitudes se dirigen a api.apklis.cu y pueden iniciar pagos reales.", 12, Color.rgb(227, 239, 233), false).apply { setPadding(0, dp(14), 0, 0) })
        return box
    }
    private fun sectionTitle(title: String, subtitle: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(label(title, 18, ink, true)); addView(label(subtitle, 13, muted, false).apply { setPadding(0, dp(4), 0, dp(10)) })
    }
    private fun card() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(white, 18); setPadding(dp(16), dp(16), dp(16), dp(16)) }
    private fun rowStatus(text: String, state: String): TextView = label(state, 14, muted, true).apply { this.text = text; setPadding(0, dp(8), 0, dp(8)) }
    private fun button(text: String, color: Int, action: () -> Unit) = Button(this).apply { this.text = text; isAllCaps = false; textSize = 14f; setTextColor(if (color == green) white else ink); background = rounded(color, 12); setOnClickListener { action() } }
    private fun label(text: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply { this.text = text; textSize = size.toFloat(); setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD }
    private fun divider() = View(this).apply { setBackgroundColor(Color.rgb(235, 239, 237)); layoutParams = LinearLayout.LayoutParams(-1, dp(1)) }
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); stroke?.let { setStroke(dp(1), it) } }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
