package cu.cubapay.sdk

import android.animation.ValueAnimator
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.transition.TransitionManager
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

private sealed class SheetState {
    object Idle : SheetState()
    object Loading : SheetState()
    class Qr(val uuid: String, val tx: String, val amount: String, val currency: String, val payload: String) : SheetState()
    class Done(val result: CubaPayPaymentStatus) : SheetState()
}

/**
 * Hoja de pago estilo Google Play: sube desde abajo, muestra "preparando", QR con espera de confirmación
 * y el resultado (pago confirmado / error). La API pública del SDK no cambia.
 */
class CubaPayQrActivity : Activity() {
    private lateinit var dim: View
    private lateinit var sheet: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var topProgress: ProgressBar
    private var warningView: TextView? = null
    private var dismissing = false
    private var qrCache: Pair<String, Bitmap>? = null

    companion object {
        const val EXTRA_UUID = "cp_uuid"
        const val EXTRA_TRANSACTION = "cp_tx"
        const val EXTRA_AMOUNT = "cp_amount"
        const val EXTRA_CURRENCY = "cp_currency"
        const val EXTRA_PAYLOAD = "cp_payload"
        @Volatile private var state: SheetState = SheetState.Idle
        @Volatile private var warning: String? = null
        private var current: CubaPayQrActivity? = null

        /** Nueva compra: la hoja arranca en estado "preparando". */
        internal fun prepare() { state = SheetState.Loading; warning = null }
        internal fun showQr(uuid: String, tx: String, amount: String, currency: String, payload: String) {
            state = SheetState.Qr(uuid, tx, amount, currency, payload)
            current?.render()
        }
        internal fun notifyFinished(result: CubaPayPaymentStatus) {
            if (result is CubaPayPaymentStatus.Pending) return
            state = SheetState.Done(result)
            current?.render()
        }
        internal fun notifyWebSocketError(message: String) {
            warning = "Reconectando con Apklis… tu pago se confirmará al recuperar la conexión."
            current?.showWarning()
        }
    }

    private val night: Boolean get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val cSurface: Int get() = if (night) Color.rgb(32, 33, 36) else Color.WHITE
    private val cText: Int get() = if (night) Color.rgb(232, 234, 237) else Color.rgb(32, 33, 36)
    private val cMuted: Int get() = if (night) Color.rgb(154, 160, 166) else Color.rgb(95, 99, 104)
    private val cStroke: Int get() = if (night) Color.rgb(95, 99, 104) else Color.rgb(218, 220, 224)
    private val cPrimary: Int get() = if (night) Color.rgb(94, 203, 160) else Color.rgb(25, 105, 84)
    private val cFilled: Int get() = if (night) Color.rgb(31, 128, 100) else Color.rgb(25, 105, 84)
    private val cOk = Color.rgb(27, 125, 72)
    private val cError = Color.rgb(198, 57, 57)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        overridePendingTransition(0, 0)
        current = this
        if (state is SheetState.Idle) { finish(); return }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        buildUi()
        render()
        if (savedInstanceState == null) animateIn() else dim.alpha = 0.55f
    }

    private fun buildUi() {
        val root = FrameLayout(this)
        dim = View(this).apply { setBackgroundColor(Color.BLACK); alpha = 0f }
        dim.setOnClickListener { if (state is SheetState.Done) dismiss() }
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))

        sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            background = GradientDrawable().apply {
                setColor(cSurface)
                val r = dp(28).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
        }
        val width = minOf(resources.displayMetrics.widthPixels, dp(560))
        root.addView(sheet, FrameLayout.LayoutParams(width, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))

        val handle = View(this).apply { background = rounded(cStroke, 2) }
        sheet.addView(handle, LinearLayout.LayoutParams(dp(36), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(10) })

        topProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(cFilled)
        }
        sheet.addView(topProgress, LinearLayout.LayoutParams(-1, dp(3)).apply { topMargin = dp(10); leftMargin = dp(20); rightMargin = dp(20) })

        sheet.addView(header())

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(8), dp(20), dp(22))
        }
        sheet.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, -2))

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            sheet.setPadding(0, 0, 0, bars.bottom)
            insets
        }
        setContentView(root)
    }

    private fun header(): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(20), dp(14), dp(20), dp(8)) }
        val icon = ImageView(this).apply {
            background = rounded(Color.TRANSPARENT, 10)
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            setImageResource(R.drawable.cubapay_brand_mark)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "CubaPay"
        }
        row.addView(icon, LinearLayout.LayoutParams(dp(40), dp(40)))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        val appName = try { packageManager.getApplicationLabel(applicationInfo).toString() } catch (_: Exception) { "CubaPay" }
        texts.addView(label(appName, 16, cText, true))
        val secure = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        secure.addView(ImageView(this).apply {
            setImageResource(R.drawable.cubapay_ic_shield)
            contentDescription = "Pago protegido"
        }, LinearLayout.LayoutParams(dp(15), dp(15)).apply { rightMargin = dp(4) })
        secure.addView(label("Pago con Apklis y Transfermóvil", 13, cMuted))
        texts.addView(secure)
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        return row
    }

    private fun render() {
        if (dismissing) return
        val s = state
        if (s is SheetState.Idle) { dismiss(); return }
        if (s is SheetState.Done && s.result is CubaPayPaymentStatus.Cancelled) { dismiss(); return }
        TransitionManager.beginDelayedTransition(sheet)
        content.removeAllViews()
        warningView = null
        topProgress.visibility = if (s is SheetState.Done) View.INVISIBLE else View.VISIBLE
        when (s) {
            is SheetState.Loading -> renderLoading()
            is SheetState.Qr -> renderQr(s)
            is SheetState.Done -> renderDone(s.result)
            else -> Unit
        }
    }

    private fun renderLoading() {
        content.addView(label("Preparando tu compra…", 17, cText, true, true).apply { setPadding(0, dp(18), 0, dp(4)) })
        content.addView(label("Conectando con Apklis y solicitando la operación", 13, cMuted, false, true))
        content.addView(pill("Cancelar", 2) { cancelPurchase() }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(22) })
    }

    private fun renderQr(s: SheetState.Qr) {
        val price = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, dp(14)) }
        price.addView(label("Licencia Apklis", 15, cMuted), LinearLayout.LayoutParams(0, -2, 1f))
        price.addView(label("${s.amount} ${s.currency}", 22, cText, true))
        content.addView(price, LinearLayout.LayoutParams(-1, -2))

        val card = FrameLayout(this).apply { background = rounded(Color.WHITE, 16, cStroke); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        val qr = ImageView(this).apply {
            setImageBitmap(qrFor(s.payload))
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Código QR de pago CubaPay"
        }
        card.addView(qr, FrameLayout.LayoutParams(dp(208), dp(208)))
        content.addView(card, LinearLayout.LayoutParams(-2, -2))

        content.addView(label("Operación: ${s.tx}", 11, cMuted, false, true).apply { setPadding(0, dp(10), 0, 0) })
        content.addView(label("UUID: ${s.uuid}", 11, cMuted, false, true))

        val status = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(16), 0, dp(4)) }
        val spinner = ProgressBar(this).apply { isIndeterminate = true; indeterminateTintList = ColorStateList.valueOf(cFilled) }
        status.addView(spinner, LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(10) })
        status.addView(label("Esperando confirmación del pago…", 14, cText, true))
        content.addView(status)

        warningView = label(warning.orEmpty(), 12, cError, false, true).apply { visibility = if (warning == null) View.GONE else View.VISIBLE; setPadding(0, dp(4), 0, 0) }
        content.addView(warningView)

        content.addView(iconPill("Pagar con Transfermóvil", 0, R.drawable.cubapay_ic_transfer) { openTransfermovil(s.payload) }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(18) })
        content.addView(iconPill("Copiar datos del QR", 1, R.drawable.cubapay_ic_copy) { copyPayload(s.payload) }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) })
        content.addView(pill("Cancelar", 2) { cancelPurchase() }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(4) })
        content.addView(label("No cierres esta pantalla hasta recibir la confirmación.", 12, cMuted, false, true).apply { setPadding(0, dp(10), 0, 0) })
    }

    private fun renderDone(result: CubaPayPaymentStatus) {
        when (result) {
            is CubaPayPaymentStatus.Paid -> {
                val icon = StatusIconView(this, true, cOk)
                content.addView(icon, LinearLayout.LayoutParams(dp(72), dp(72)).apply { topMargin = dp(14); gravity = Gravity.CENTER_HORIZONTAL })
                content.addView(label("Pago confirmado", 20, cOk, true, true).apply { setPadding(0, dp(14), 0, dp(4)) })
                content.addView(label("Apklis confirmó el pago. La licencia está activa.", 14, cMuted, false, true))
                icon.scaleX = 0.6f; icon.scaleY = 0.6f
                icon.animate().scaleX(1f).scaleY(1f).setDuration(350).setInterpolator(OvershootInterpolator()).start()
                ValueAnimator.ofFloat(0f, 1f).apply { duration = 450; addUpdateListener { icon.progress = it.animatedValue as Float }; start() }
                Handler(Looper.getMainLooper()).postDelayed({ dismiss() }, 1800)
            }
            is CubaPayPaymentStatus.Failed -> {
                content.addView(StatusIconView(this, false, cError).apply { progress = 1f }, LinearLayout.LayoutParams(dp(64), dp(64)).apply { topMargin = dp(14); gravity = Gravity.CENTER_HORIZONTAL })
                content.addView(label("No se pudo completar el pago", 18, cText, true, true).apply { setPadding(0, dp(14), 0, dp(6)) })
                content.addView(label(result.message, 14, cMuted, false, true))
                content.addView(pill("Cerrar", 0) { dismiss() }, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(20) })
            }
            else -> dismiss()
        }
    }

    internal fun showWarning() {
        val w = warning ?: return
        warningView?.let { it.text = w; it.visibility = View.VISIBLE }
    }

    private fun cancelPurchase() { CubaPay.onQrActivityClosed(); dismiss() }

    private fun animateIn() {
        sheet.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                sheet.viewTreeObserver.removeOnPreDrawListener(this)
                sheet.translationY = sheet.height.toFloat()
                sheet.animate().translationY(0f).setDuration(320).setInterpolator(DecelerateInterpolator(1.6f)).start()
                dim.animate().alpha(0.55f).setDuration(320).start()
                return true
            }
        })
    }

    private fun dismiss() {
        if (dismissing) return
        dismissing = true
        if (!::sheet.isInitialized) { finish(); overridePendingTransition(0, 0); return }
        dim.animate().alpha(0f).setDuration(240).start()
        sheet.animate().translationY(sheet.height.toFloat()).setDuration(240).setInterpolator(AccelerateInterpolator())
            .withEndAction { finish(); overridePendingTransition(0, 0) }.start()
    }

    private fun openTransfermovil(payload: String) {
        try {
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, payload); setPackage("cu.etecsa.cubacel.tr.tm") }
            startActivity(send)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Transfermóvil no está instalado. Usa el QR desde otra aplicación.", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo abrir Transfermóvil: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun copyPayload(payload: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("CubaPay QR", payload))
        Toast.makeText(this, "Datos copiados", Toast.LENGTH_SHORT).show()
    }

    private fun qrFor(content: String): Bitmap {
        qrCache?.let { if (it.first == content) return it.second }
        val bmp = createQr(content)
        qrCache = content to bmp
        return bmp
    }

    private fun createQr(content: String): Bitmap {
        val size = 600
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        val px = IntArray(size * size)
        for (y in 0 until size) { val o = y * size; for (x in 0 until size) px[o + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    /** Botón de acción con iconografía propia CubaPay. */
    private fun iconPill(text: String, style: Int, iconRes: Int, action: () -> Unit): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            val bg = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(if (style == 0) cFilled else Color.TRANSPARENT)
                if (style == 1) setStroke(dp(1), cStroke)
            }
            background = RippleDrawable(ColorStateList.valueOf(if (night) 0x33FFFFFF else 0x22000000), bg, null)
            isClickable = true
            isFocusable = true
            contentDescription = text
            setOnClickListener { action() }
        }
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            if (style != 0) setColorFilter(cPrimary)
        }
        container.addView(icon, LinearLayout.LayoutParams(dp(20), dp(20)).apply { rightMargin = dp(10) })
        container.addView(TextView(this).apply {
            this.text = text
            textSize = 15f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (style == 0) Color.WHITE else cPrimary)
        })
        return container
    }

    /** style: 0 = relleno, 1 = contorno, 2 = solo texto. */
    private fun pill(text: String, style: Int, action: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        textSize = 15f
        gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(if (style == 0) Color.WHITE else cPrimary)
        val bg = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(if (style == 0) cFilled else Color.TRANSPARENT)
            if (style == 1) setStroke(dp(1), cStroke)
        }
        background = RippleDrawable(ColorStateList.valueOf(if (night) 0x33FFFFFF else 0x22000000), bg, null)
        isClickable = true
        setOnClickListener { action() }
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean = false, center: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        if (center) gravity = Gravity.CENTER
    }

    private fun rounded(color: Int, radiusDp: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onResume() { super.onResume(); if (state is SheetState.Qr) CubaPay.onQrActivityResumed() }
    override fun onDestroy() { if (current === this) current = null; super.onDestroy() }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (state !is SheetState.Done) CubaPay.onQrActivityClosed()
        dismiss()
    }
}

/** Icono circular de estado: check animado (éxito) o signo de exclamación (error). */
private class StatusIconView(context: Context, private val ok: Boolean, tint: Int) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint; style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
    var progress: Float = 0f
        set(value) { field = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val r = minOf(w, h) / 2f
        canvas.drawCircle(w / 2f, h / 2f, r, fill)
        stroke.strokeWidth = r * 0.14f
        if (ok) {
            val check = Path().apply { moveTo(w * 0.30f, h * 0.52f); lineTo(w * 0.44f, h * 0.66f); lineTo(w * 0.72f, h * 0.36f) }
            val measure = PathMeasure(check, false)
            val part = Path()
            measure.getSegment(0f, measure.length * progress, part, true)
            canvas.drawPath(part, stroke)
        } else {
            canvas.drawLine(w / 2f, h * 0.28f, w / 2f, h * 0.58f, stroke)
            canvas.drawCircle(w / 2f, h * 0.73f, r * 0.08f, dot)
        }
    }
}
