package com.gregorio.tandemmg

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.ActivityAdminBinding
import com.gregorio.tandemmg.model.Pedido
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Panel de administrador (HU-11 a HU-13): resumen del negocio y accesos. */
class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminBinding
    private val db = FirebaseFirestore.getInstance()
    private val mx = Locale("es", "MX")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }

        val usuario = FirebaseAuth.getInstance().currentUser
        if (usuario == null) { finish(); return }
        val nombre = usuario.displayName?.substringBefore(" ")?.takeIf { it.isNotBlank() } ?: "admin"
        binding.tvHola.text = "Hola, $nombre"

        // Doble seguridad: además de las reglas de Firestore, la pantalla revisa el rol
        db.collection("usuarios").document(usuario.uid).get()
            .addOnSuccessListener { doc ->
                if (doc.getString("rol") != "admin") {
                    Toast.makeText(this, "Esta sección es solo para administradores", Toast.LENGTH_LONG).show()
                    finish()
                }
            }

        binding.tilePedidos.setOnClickListener {
            startActivity(Intent(this, AdminPedidosActivity::class.java))
        }
        binding.tileProductos.setOnClickListener {
            startActivity(Intent(this, AdminProductosActivity::class.java))
        }
        binding.tileNuevo.setOnClickListener {
            startActivity(Intent(this, AdminProductoFormActivity::class.java))
        }
        binding.tileClientes.setOnClickListener { mostrarClientes() }
    }

    // Al regresar de cambiar un pedido, los números se actualizan
    override fun onResume() {
        super.onResume()
        cargarResumen()
    }

    private fun cargarResumen() {
        PedidoRepository().obtenerTodos(
            onListo = { pedidos -> mostrarResumen(pedidos) },
            onError = { Toast.makeText(this, "No pudimos cargar los pedidos", Toast.LENGTH_LONG).show() }
        )
    }

    private fun mostrarResumen(pedidos: List<Pedido>) {
        // 1) Por atender: los que siguen en curso
        binding.tvPorAtender.text = pedidos.count { !it.terminado }.toString()

        // 2) Entregas hoy: en curso y con fecha deseada = hoy (se guarda como dd/MM/yyyy)
        val hoy = SimpleDateFormat("dd/MM/yyyy", mx).format(Date())
        binding.tvEntregasHoy.text = pedidos.count { !it.terminado && it.fechaDeseada.trim() == hoy }.toString()

        // 3) Ventas del mes: suma de pedidos NO cancelados hechos este mes
        val ahora = Calendar.getInstance()
        val ventas = pedidos.filter { p ->
            val f = p.fecha ?: return@filter false
            val c = Calendar.getInstance().apply { time = f }
            !p.cancelado && c.get(Calendar.MONTH) == ahora.get(Calendar.MONTH) &&
                    c.get(Calendar.YEAR) == ahora.get(Calendar.YEAR)
        }.sumOf { it.total }
        binding.tvVentasMes.text = String.format(mx, "$%,.0f", ventas)

        // 4) Últimos 5 pedidos
        val contenedor = binding.contenedorUltimos
        contenedor.removeAllViews()
        if (pedidos.isEmpty()) {
            contenedor.addView(texto("Todavía no hay pedidos", R.color.tandem_texto_suave, false).apply {
                setPadding(dp(14), dp(14), dp(14), dp(14))
            })
            return
        }
        pedidos.take(5).forEachIndexed { i, p ->
            if (i > 0) contenedor.addView(View(this).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                setBackgroundColor(ContextCompat.getColor(context, R.color.tandem_borde))
            })
            contenedor.addView(filaPedido(p))
        }
    }

    /** Fila: ● #3FRO · Gregorio ........ $440 */
    private fun filaPedido(p: Pedido): LinearLayout {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val punto = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { marginEnd = dp(10) }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(colorDeEstado(p))
            }
        }
        val nombre = p.nombre.substringBefore(" ").ifBlank { "Cliente" }
        val izq = texto("#${p.numeroCorto} · $nombre · ${p.estado}", R.color.tandem_ciruela, false).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val der = texto(String.format(mx, "$%,.0f", p.total), R.color.tandem_ciruela, true)
        fila.addView(punto); fila.addView(izq); fila.addView(der)
        fila.setOnClickListener { startActivity(Intent(this, AdminPedidosActivity::class.java)) }
        return fila
    }

    private fun colorDeEstado(p: Pedido): Int = when (p.paso) {
        0 -> ContextCompat.getColor(this, R.color.tandem_rojo)
        3 -> ContextCompat.getColor(this, R.color.tandem_verde)
        2 -> ContextCompat.getColor(this, R.color.tandem_lila_texto)
        else -> Color.parseColor("#EF9F27")   // ámbar: recibido, por atender
    }

    private fun texto(t: String, color: Int, negrita: Boolean) = TextView(this).apply {
        text = t
        textSize = 13f
        setTextColor(ContextCompat.getColor(context, color))
        typeface = ResourcesCompat.getFont(context,
            if (negrita) R.font.jakarta_bold else R.font.jakarta_regular)
    }

    /** Lista de clientes registrados; al tocar uno se abre su WhatsApp. */
    private fun mostrarClientes() {
        db.collection("usuarios").get()
            .addOnSuccessListener { resultado ->
                val clientes = resultado.documents
                    .filter { it.getString("rol") != "admin" }
                    .map { (it.getString("nombre") ?: "Sin nombre") to (it.getString("telefono") ?: "") }
                if (clientes.isEmpty()) {
                    Toast.makeText(this, "Aún no hay clientes registrados", Toast.LENGTH_SHORT).show()
                    return@addOnSuccessListener
                }
                val opciones = clientes.map { (n, t) -> if (t.isBlank()) n else "$n · $t" }.toTypedArray()
                MaterialAlertDialogBuilder(this)
                    .setTitle("Clientes (${clientes.size})")
                    .setItems(opciones) { _, i ->
                        val tel = clientes[i].second.filter { it.isDigit() }
                        if (tel.length == 10) {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/52$tel")))
                        } else {
                            Toast.makeText(this, "Este cliente no tiene teléfono registrado", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .setPositiveButton("Cerrar", null)
                    .show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "No pudimos cargar los clientes", Toast.LENGTH_SHORT).show()
            }
    }

    private fun proximamente(que: String) =
        Toast.makeText(this, "$que: en el siguiente paso", Toast.LENGTH_SHORT).show()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}