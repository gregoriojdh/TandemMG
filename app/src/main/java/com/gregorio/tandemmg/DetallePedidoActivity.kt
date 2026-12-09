package com.gregorio.tandemmg

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.ActivityDetallePedidoBinding
import com.gregorio.tandemmg.model.Pedido
import java.text.SimpleDateFormat
import java.util.Locale

/** Detalle de un pedido: línea de tiempo, desglose y WhatsApp con el número de pedido. */
class DetallePedidoActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "pedido_id"
        private const val WHATSAPP = "529612046972"
    }

    private lateinit var binding: ActivityDetallePedidoBinding
    private val mx = Locale("es", "MX")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetallePedidoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }

        val id = intent.getStringExtra(EXTRA_ID)
        if (id.isNullOrBlank()) { finish(); return }

        // Releemos el pedido de Firestore: así siempre se ve el estado más reciente
        PedidoRepository().obtenerPedido(id,
            onListo = { pedido ->
                if (pedido == null) {
                    Toast.makeText(this, "No encontramos este pedido", Toast.LENGTH_SHORT).show()
                    finish()
                } else mostrar(pedido)
            },
            onError = {
                Toast.makeText(this, "No pudimos cargar el pedido. Revisa tu conexión.", Toast.LENGTH_LONG).show()
                finish()
            }
        )
    }

    private fun mostrar(pedido: Pedido) {
        binding.progreso.isVisible = false
        binding.contenido.visibility = View.VISIBLE

        binding.tvTitulo.text = "Pedido #${pedido.numeroCorto}"
        binding.tvFechaPedido.text = pedido.fecha
            ?.let { "Hecho el " + SimpleDateFormat("d MMM yyyy", mx).format(it) }
            ?: "Hecho hace un momento"

        // --- Línea de tiempo ---
        // Si se canceló, se ve como "Recibido" y el último paso cambia a "Cancelado" en rojo
        val pasoVisual = if (pedido.cancelado) 1 else pedido.paso
        pintarPaso(binding.ivPaso1, binding.tvPasoTitulo1, 1, pasoVisual)
        pintarPaso(binding.ivPaso2, binding.tvPasoTitulo2, 2, pasoVisual)
        pintarPaso(binding.ivPaso3, binding.tvPasoTitulo3, 3, pasoVisual)
        pintarLinea(binding.lineaPaso1, pasoVisual >= 2)
        pintarLinea(binding.lineaPaso2, pasoVisual >= 3)

        if (pedido.cancelado) {
            binding.tvPasoTitulo3.text = "Cancelado"
            binding.tvPasoTitulo3.setTextColor(ContextCompat.getColor(this, R.color.tandem_rojo))
            binding.tvPasoTitulo3.typeface = ResourcesCompat.getFont(this, R.font.jakarta_bold)
            binding.tvPasoSub3.text = "Este pedido fue cancelado. Escríbenos si tienes dudas."
            binding.ivPaso3.setBackgroundResource(R.drawable.bg_paso_cancelado)
            binding.ivPaso3.setImageResource(R.drawable.ic_cerrar)
            binding.ivPaso3.setColorFilter(ContextCompat.getColor(this, android.R.color.white))
        } else {
            binding.tvPasoTitulo3.text = "Entregado"
            binding.tvPasoSub3.text =
                if (pedido.entregado) "¡Listo! Esperamos que le encante"
                else "Fecha deseada: ${pedido.fechaDeseada}"
        }

        // --- Desglose: una fila por producto ---
        binding.contenedorProductos.removeAllViews()
        pedido.productos.forEach { p ->
            val cantidad = (p["cantidad"] as? Number)?.toInt() ?: 1
            val unitario = (p["precioUnitario"] as? Number)?.toDouble() ?: 0.0
            val color = p["color"] as? String
            val nombre = "${p["nombre"] ?: "Producto"} ×$cantidad" + (color?.let { " · $it" } ?: "")
            agregarFila(nombre, pesos(unitario * cantidad))
        }

        binding.tvEntrega.text = pedido.entregaTexto
        binding.tvDireccion.isVisible = pedido.direccion.isNotBlank()
        binding.tvDireccion.text = pedido.direccion
        binding.tvTotal.text = pesos(pedido.total)

        binding.btnWhatsApp.setOnClickListener { preguntarPorWhatsApp(pedido) }
    }

    /** Punto lleno con palomita si ya pasó; anillo gris si no. El paso actual va en frambuesa. */
    private fun pintarPaso(icono: ImageView, titulo: TextView, numero: Int, pasoActual: Int) {
        val hecho = pasoActual >= numero
        icono.setBackgroundResource(if (hecho) R.drawable.bg_paso_hecho else R.drawable.bg_paso_pendiente)
        icono.setImageResource(if (hecho) R.drawable.ic_check else 0)
        icono.setColorFilter(ContextCompat.getColor(this, android.R.color.white))

        titulo.setTextColor(ContextCompat.getColor(this, when {
            numero == pasoActual -> R.color.tandem_frambuesa
            hecho -> R.color.tandem_ciruela
            else -> R.color.tandem_texto_suave
        }))
        titulo.typeface = ResourcesCompat.getFont(this,
            if (hecho) R.font.jakarta_bold else R.font.jakarta_regular)
    }

    private fun pintarLinea(linea: View, hecha: Boolean) {
        linea.setBackgroundColor(ContextCompat.getColor(this,
            if (hecha) R.color.tandem_frambuesa else R.color.tandem_borde))
    }

    /** Crea por código una fila "Producto ........ $precio" */
    private fun agregarFila(izquierda: String, derecha: String) {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val tvIzq = TextView(this).apply {
            text = izquierda
            textSize = 14f
            setTextColor(ContextCompat.getColor(context, R.color.tandem_ciruela))
            typeface = ResourcesCompat.getFont(context, R.font.jakarta_regular)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvDer = TextView(this).apply {
            text = derecha
            textSize = 14f
            setTextColor(ContextCompat.getColor(context, R.color.tandem_ciruela))
            typeface = ResourcesCompat.getFont(context, R.font.jakarta_semibold)
        }
        fila.addView(tvIzq)
        fila.addView(tvDer)
        binding.contenedorProductos.addView(fila)
    }

    private fun preguntarPorWhatsApp(pedido: Pedido) {
        val mensaje = "Hola Tandem M&G, quiero preguntar por mi pedido #${pedido.numeroCorto} " +
                "(${pedido.productoPrincipal}). Estado en la app: ${pedido.estado}."
        val url = "https://wa.me/$WHATSAPP?text=" + Uri.encode(mensaje)
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    private fun pesos(valor: Double) = String.format(mx, "$%,.0f", valor)
    private fun dp(valor: Int) = (valor * resources.displayMetrics.density).toInt()
}