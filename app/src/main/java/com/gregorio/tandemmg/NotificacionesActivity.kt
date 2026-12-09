package com.gregorio.tandemmg

import android.content.res.ColorStateList
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.gregorio.tandemmg.data.AvisosRepository
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.ActivityNotificacionesBinding
import com.gregorio.tandemmg.databinding.ItemAvisoBinding
import com.gregorio.tandemmg.model.Pedido
import java.text.SimpleDateFormat
import java.util.Locale

/** Avisos dentro de la app: salen del estado de los pedidos del cliente. */
class NotificacionesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotificacionesBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificacionesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }
        binding.rvAvisos.layoutManager = LinearLayoutManager(this)

        val usuario = FirebaseAuth.getInstance().currentUser
        if (usuario == null) {
            mostrarVacio("Inicia sesión para recibir avisos",
                "Así te contamos cómo va cada uno de tus regalos.")
            return
        }

        PedidoRepository().obtenerPedidosDe(usuario.uid,
            onListo = { pedidos ->
                binding.progreso.isVisible = false
                if (pedidos.isEmpty()) {
                    mostrarVacio("Sin avisos por ahora",
                        "Cuando hagas un pedido, aquí te avisamos cómo va.")
                    return@obtenerPedidosDe
                }
                // 1) Calculamos cuáles son nuevos ANTES de marcarlos como vistos
                val nuevos = pedidos.filter { AvisosRepository.esNuevo(this, it) }.map { it.id }.toSet()
                binding.tvResumen.text =
                    if (nuevos.isEmpty()) "Estás al día" else "${nuevos.size} aviso${if (nuevos.size > 1) "s" else ""} nuevo${if (nuevos.size > 1) "s" else ""}"
                binding.rvAvisos.adapter = AvisoAdapter(pedidos, nuevos) { abrirPedido(it) }
                // 2) Ahora sí: todo queda visto y el puntito de la campana se apaga
                AvisosRepository.marcarVistos(this, pedidos)
            },
            onError = {
                binding.progreso.isVisible = false
                Toast.makeText(this, "No pudimos cargar tus avisos. Revisa tu conexión.", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun mostrarVacio(titulo: String, mensaje: String) {
        binding.progreso.isVisible = false
        binding.rvAvisos.isVisible = false
        binding.estadoVacio.isVisible = true
        binding.tvVacioTitulo.text = titulo
        binding.tvVacioMensaje.text = mensaje
    }

    private fun abrirPedido(pedido: Pedido) {
        val intent = Intent(this, DetallePedidoActivity::class.java)
        intent.putExtra(DetallePedidoActivity.EXTRA_ID, pedido.id)
        startActivity(intent)
    }

    // ---------- Adapter (pequeño, por eso vive aquí mismo) ----------

    private class AvisoAdapter(
        private val pedidos: List<Pedido>,
        private val nuevos: Set<String>,
        private val onClick: (Pedido) -> Unit
    ) : RecyclerView.Adapter<AvisoAdapter.VH>() {

        class VH(val b: ItemAvisoBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemAvisoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun getItemCount() = pedidos.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val p = pedidos[position]
            val b = holder.b
            val ctx = b.root.context
            val esNuevo = p.id in nuevos

            // Texto, ícono y color según el paso del pedido
            // Texto, ícono y color según el estado del pedido
            val (icono, fondo, color) = when (p.paso) {
                0 -> {
                    b.tvTitulo.text = "Tu pedido #${p.numeroCorto} fue cancelado"
                    b.tvMensaje.text = "Escríbenos por WhatsApp si tienes dudas"
                    Triple(R.drawable.ic_cerrar, R.drawable.bg_circulo_rojo, R.color.tandem_rojo)
                }
                3 -> {
                    b.tvTitulo.text = "Tu pedido #${p.numeroCorto} fue entregado"
                    b.tvMensaje.text = "¡Esperamos que le encante!"
                    Triple(R.drawable.ic_check, R.drawable.bg_circulo_verde, R.color.tandem_verde)
                }
                2 -> {
                    b.tvTitulo.text = "Tu pedido #${p.numeroCorto} está en preparación"
                    b.tvMensaje.text = "Estamos haciendo tu regalo"
                    Triple(R.drawable.ic_pedidos, R.drawable.bg_circulo_lila, R.color.tandem_lila_texto)
                }
                else -> {
                    b.tvTitulo.text = "Recibimos tu pedido #${p.numeroCorto}"
                    b.tvMensaje.text = "Te confirmaremos por WhatsApp"
                    Triple(R.drawable.ic_regalo, R.drawable.bg_circulo_rosa, R.color.tandem_frambuesa)
                }
            }
            b.ivIcono.setImageResource(icono)
            b.ivIcono.setBackgroundResource(fondo)
            // imageTintList (y no setColorFilter) para reemplazar el app:tint del XML
            b.ivIcono.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, color))

            b.tvFecha.text = p.fecha?.let { SimpleDateFormat("d MMM yyyy", Locale("es", "MX")).format(it) } ?: "Hace un momento"
            b.tvNuevo.isVisible = esNuevo
            b.tvTitulo.typeface = ResourcesCompat.getFont(ctx,
                if (esNuevo) R.font.jakarta_extrabold else R.font.jakarta_semibold)

            b.root.setOnClickListener { onClick(p) }
        }
    }
}