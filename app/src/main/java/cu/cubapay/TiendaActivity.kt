package cu.cubapay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import cu.cubapay.sdk.ApklisIdentityStatus
import cu.cubapay.sdk.CubaPay
import cu.cubapay.sdk.CubaPayPaymentStatus
import cu.cubapay.sdk.CubaPayVerificationResult
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

private data class Producto(val uuid: String, val productId: String, val nombre: String)
private data class Activacion(val licencia: String, val vence: String, val transaccion: String, val fecha: Long)

/** Guarda en el dispositivo qué productos están activados. Solo para la app de prueba. */
private class Activaciones(context: Context) {
    private val prefs = context.getSharedPreferences("cubapay_demo_activaciones", Context.MODE_PRIVATE)

    fun get(productId: String): Activacion? {
        val raw = prefs.getString("p_$productId", null) ?: return null
        return try {
            val o = JSONObject(raw)
            Activacion(o.optString("licencia"), o.optString("vence"), o.optString("tx"), o.optLong("fecha"))
        } catch (_: Exception) { null }
    }

    fun save(productId: String, a: Activacion) {
        val json = JSONObject().put("licencia", a.licencia).put("vence", a.vence).put("tx", a.transaccion).put("fecha", a.fecha)
        prefs.edit().putString("p_$productId", json.toString()).apply()
    }

    fun clearAll() { prefs.edit().clear().apply() }
}

/**
 * App de prueba del SDK: lista los productos de assets/cubapay/licenses.json, permite comprarlos con
 * CubaPay.purchase() y, al recibir el pago confirmado, activa el producto (desbloquea su contenido).
 *
 * NOTA: la activación local es para pruebas. En producción verifica la licencia con
 * CubaPay.verifyCurrentLicense() al iniciar y, idealmente, también en tu servidor.
 */
class TiendaActivity : Activity() {
    private val bg = Color.rgb(244, 247, 245)
    private val ink = Color.rgb(23, 48, 42)
    private val muted = Color.rgb(103, 120, 114)
    private val green = Color.rgb(25, 105, 84)
    private val okColor = Color.rgb(26, 120, 75)
    private val warnColor = Color.rgb(175, 110, 40)
    private val errColor = Color.rgb(178, 52, 52)
    private val white = Color.WHITE

    private lateinit var content: LinearLayout
    private lateinit var activaciones: Activaciones
    private var productos: List<Producto> = emptyList()
    private var busy = false
    private var errorConfig: String? = null
    private var identidad: ApklisIdentityStatus = ApklisIdentityStatus.PROVIDER_UNAVAILABLE
    private var mensaje: String = "Sin operaciones todavía."
    private var mensajeColor: Int = muted

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activaciones = Activaciones(applicationContext)
        productos = cargarProductos()
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(30)) }
        scroll.addView(content)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        setContentView(scroll)
        pedirPermisoNotificaciones()
        iniciarSdk()
        render()
    }

    override fun onResume() {
        super.onResume()
        identidad = CubaPay.checkApklisIdentity(this)
        render()
    }

    private fun pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7302)
        }
    }

    private fun iniciarSdk() {
        try {
            CubaPay.initialize(applicationContext)
            errorConfig = null
        } catch (e: Exception) {
            errorConfig = e.message ?: "No se pudieron leer los assets de CubaPay."
        }
    }

    /** Lee los productos habilitados de assets/cubapay/licenses.json (campo opcional "name" solo para esta app). */
    private fun cargarProductos(): List<Producto> = try {
        val json = assets.open("cubapay/licenses.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val arr = JSONObject(json).optJSONArray("licenses") ?: JSONArray()
        val lista = ArrayList<Producto>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (!o.optBoolean("enabled", false)) continue
            val productId = o.optString("product_id").trim()
            lista.add(Producto(o.optString("uuid").trim(), productId, o.optString("name").ifBlank { productId }))
        }
        lista
    } catch (_: Exception) { emptyList() }

    // ---------------------------------------------------------------- compra y activación

    private fun comprar(p: Producto) {
        if (busy) return
        if (!CubaPay.isInitialized()) iniciarSdk()
        if (!CubaPay.isInitialized()) { render(); return }
        busy = true
        mensaje = "Solicitando operación a Apklis…"
        mensajeColor = muted
        render()
        CubaPay.purchase(this, p.uuid) { estado ->
            when (estado) {
                is CubaPayPaymentStatus.Pending -> {
                    mensaje = "Pago pendiente: ${estado.amount} ${estado.currency}. Completa el pago en Transfermóvil."
                    mensajeColor = warnColor
                }
                is CubaPayPaymentStatus.Paid -> {
                    busy = false
                    activar(p, estado)
                }
                is CubaPayPaymentStatus.Cancelled -> {
                    busy = false
                    mensaje = "Compra cancelada."
                    mensajeColor = muted
                }
                is CubaPayPaymentStatus.Failed -> {
                    busy = false
                    mensaje = "Operación no confirmada\n${estado.code}: ${estado.message}"
                    mensajeColor = errColor
                }
            }
            render()
        }
    }

    /** Pago confirmado -> el producto queda activado. */
    private fun activar(p: Producto, pago: CubaPayPaymentStatus.Paid) {
        val productId = CubaPay.getProductId(pago.uuid) ?: p.productId
        activaciones.save(productId, Activacion(pago.license ?: "—", pago.expiresAt ?: "—", pago.transactionId, System.currentTimeMillis()))
        mensaje = "Pago confirmado. '${p.nombre}' quedó activado."
        mensajeColor = okColor
    }

    private fun verificarLicencia() {
        if (!CubaPay.isInitialized()) iniciarSdk()
        if (!CubaPay.isInitialized()) { render(); return }
        mensaje = "Consultando la licencia de este paquete en Apklis…"
        mensajeColor = muted
        render()
        CubaPay.verifyCurrentLicense(this, applicationContext.packageName) { r ->
            when (r) {
                is CubaPayVerificationResult.Success -> {
                    val v = r.verification
                    val activa = v.isVerified && v.isLicensed
                    var restaurado = ""
                    // Con un único producto configurado, una licencia vigente permite restaurar la activación (p. ej. tras reinstalar).
                    val unico = productos.singleOrNull()
                    if (activa && unico != null && activaciones.get(unico.productId) == null) {
                        activaciones.save(unico.productId, Activacion(v.license ?: "—", v.expiresAt ?: "—", "restaurado", System.currentTimeMillis()))
                        restaurado = "\nProducto '${unico.nombre}' restaurado."
                    }
                    mensaje = "Verificación completada\nLicencia activa: ${v.isLicensed}\nLicencia: ${v.license ?: "—"}\nVencimiento: ${v.expiresAt ?: "—"}\nRespuesta verificada: ${v.isVerified}$restaurado"
                    mensajeColor = if (activa) okColor else muted
                }
                is CubaPayVerificationResult.Failed -> {
                    mensaje = "Verificación fallida\n${r.code}: ${r.message}"
                    mensajeColor = errColor
                }
            }
            render()
        }
    }

    private fun restablecer() {
        activaciones.clearAll()
        mensaje = "Activaciones locales borradas. La licencia en Apklis no cambia."
        mensajeColor = muted
        render()
    }

    // ---------------------------------------------------------------- interfaz

    private fun render() {
        content.removeAllViews()
        content.addView(cabecera())
        content.addView(space(16))

        content.addView(seccion("Requisitos", "Estado del dispositivo"))
        val req = card()
        req.addView(fila("Identidad Apklis · " + when (identidad) {
            ApklisIdentityStatus.PROVIDER_UNAVAILABLE -> "Proveedor no disponible"
            ApklisIdentityStatus.ACCOUNT_NOT_AUTHENTICATED -> "Sin sesión autenticada"
            ApklisIdentityStatus.ACCOUNT_AVAILABLE -> "Cuenta disponible"
        }, identidad == ApklisIdentityStatus.ACCOUNT_AVAILABLE))
        req.addView(divider())
        val tm = instalado("cu.etecsa.cubacel.tr.tm")
        req.addView(fila(if (tm) "Transfermóvil · Instalado" else "Transfermóvil · No detectado", tm))
        errorConfig?.let {
            req.addView(divider())
            req.addView(label("CONFIGURACIÓN INVÁLIDA\n$it", 13, errColor, true).apply { setPadding(0, dp(8), 0, dp(4)) })
        }
        content.addView(req)
        content.addView(space(16))

        content.addView(seccion("Productos", "Compra un producto para activarlo"))
        if (productos.isEmpty()) {
            val vacio = card()
            vacio.addView(label("No hay productos habilitados.", 15, ink, true))
            vacio.addView(label("Agrega el UUID real de Apklis en assets/cubapay/licenses.json (enabled: true) y vuelve a compilar.", 13, muted, false).apply { setPadding(0, dp(6), 0, 0) })
            content.addView(vacio)
        } else {
            productos.forEach { content.addView(tarjetaProducto(it)); content.addView(space(12)) }
        }

        content.addView(space(4))
        content.addView(seccion("Resultado", "Último estado recibido del SDK"))
        content.addView(label(mensaje, 14, mensajeColor, false).apply { setPadding(dp(16), dp(16), dp(16), dp(16)); background = rounded(white, 14) })
        content.addView(space(14))
        content.addView(boton("Verificar licencia en Apklis", Color.rgb(230, 237, 233), ink) { verificarLicencia() }, LinearLayout.LayoutParams(-1, dp(48)))
        content.addView(space(8))
        content.addView(boton("Restablecer activaciones (solo pruebas)", Color.rgb(230, 237, 233), ink) { restablecer() }, LinearLayout.LayoutParams(-1, dp(48)))
        content.addView(space(8))
        content.addView(label("Diagnóstico del SDK", 13, green, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { startActivity(Intent(this@TiendaActivity, MainActivity::class.java)) }
        }, LinearLayout.LayoutParams(-1, -2))
    }

    private fun tarjetaProducto(p: Producto): View {
        val a = activaciones.get(p.productId)
        val c = card()
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(label(p.nombre, 17, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(etiqueta(if (a != null) "ACTIVADO" else "BLOQUEADO", if (a != null) okColor else Color.rgb(140, 150, 146)))
        c.addView(top)
        c.addView(label("Producto: ${p.productId}", 12, muted, false).apply { setPadding(0, dp(6), 0, 0) })
        c.addView(label("UUID: ${p.uuid.take(8)}…", 12, muted, false))
        c.addView(space(12))
        if (a != null) {
            val caja = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(232, 245, 238), 12); setPadding(dp(14), dp(12), dp(14), dp(12)) }
            caja.addView(label("Contenido premium desbloqueado", 15, okColor, true))
            caja.addView(label("Licencia: ${a.licencia}\nVence: ${a.vence}\nOperación: ${a.transaccion}\nActivado: ${DateFormat.getDateTimeInstance().format(Date(a.fecha))}", 12, muted, false).apply { setPadding(0, dp(6), 0, 0) })
            c.addView(caja)
            c.addView(boton("Usar función premium", green, white) { Toast.makeText(this, "Función premium de '${p.nombre}' en uso", Toast.LENGTH_SHORT).show() },
                LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(10) })
        } else {
            c.addView(label("Contenido bloqueado. Compra el producto para activarlo.", 13, muted, false))
            val b = boton(if (busy) "Compra en curso…" else "Comprar y activar", green, white) { comprar(p) }
            b.isEnabled = !busy
            b.alpha = if (busy) 0.5f else 1f
            c.addView(b, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(12) })
        }
        return c
    }

    private fun cabecera(): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(Color.rgb(22, 63, 54), 22); setPadding(dp(20), dp(22), dp(20), dp(22)) }
        box.addView(label("CubaPay", 28, white, true))
        box.addView(label("Tienda de prueba", 16, Color.rgb(210, 231, 222), false).apply { setPadding(0, dp(4), 0, 0) })
        box.addView(label("Compra un producto con Apklis / Transfermóvil y comprueba que se activa. Las solicitudes van a api.apklis.cu y pueden iniciar pagos reales.", 12, Color.rgb(227, 239, 233), false).apply { setPadding(0, dp(12), 0, 0) })
        return box
    }

    private fun instalado(pkg: String): Boolean = try { packageManager.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }

    private fun seccion(titulo: String, sub: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(label(titulo, 18, ink, true))
        addView(label(sub, 13, muted, false).apply { setPadding(0, dp(4), 0, dp(10)) })
    }
    private fun card() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(white, 18); setPadding(dp(16), dp(16), dp(16), dp(16)) }
    private fun fila(texto: String, ok: Boolean) = label(texto, 14, if (ok) okColor else warnColor, true).apply { setPadding(0, dp(8), 0, dp(8)) }
    private fun etiqueta(texto: String, color: Int) = label(texto, 11, white, true).apply { background = rounded(color, 10); setPadding(dp(10), dp(4), dp(10), dp(4)) }
    private fun boton(texto: String, fondo: Int, colorTexto: Int, accion: () -> Unit) = Button(this).apply {
        this.text = texto; isAllCaps = false; textSize = 14f; setTextColor(colorTexto); background = rounded(fondo, 12); setOnClickListener { accion() }
    }
    private fun label(texto: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        this.text = texto; textSize = size.toFloat(); setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun divider() = View(this).apply { setBackgroundColor(Color.rgb(235, 239, 237)); layoutParams = LinearLayout.LayoutParams(-1, dp(1)) }
    private fun space(h: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
