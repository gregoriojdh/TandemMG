package com.gregorio.tandemmg

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.ActivityAdminPedidosBinding
import com.gregorio.tandemmg.databinding.ItemAdminPedidoBinding
import com.gregorio.tandemmg.model.Pedido
import java.text.SimpleDateFormat
import java.util.Locale

/** HU-13: el administrador ve TODOS los pedidos y cambia su estado. */
class AdminPedidosActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminPedidosBinding
    private lateinit var adapter: AdminPedidoAdapter
    private val repositorio = PedidoRepository()
    private val db = FirebaseFirestore.getInstance()
    private var todos: List<Pedido> = emptyList()
    private var cuentas: Map<String, String> = emptyMap()   // uid → nombre de la cuenta
    private var filtro = "Pendientes"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminPedidosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }

        adapter = AdminPedidoAdapter(
            nombreCuenta = { uid -> cuentas[uid] },
            onAvanzar = { avanzar(it) },
            onCancelar = { confirmarCancelacion(it) },
            onWhatsApp = { escribirAlCliente(it) },
            onAbrir = { abrirDetalle(it) }
        )
        binding.rvPedidos.layoutManager = LinearLayoutManager(this)
        binding.rvPedidos.adapter = adapter

        crearFiltros()
        cargar()
    }

    private fun crearFiltros() {
        listOf("Pendientes", "Entregados", "Cancelados", "Todos").forEach { nombre ->
            val chip = Chip(this).apply {
                id = View.generateViewId()
                text = nombre
                isCheckable = true
                isCheckedIconVisible = false
                chipBackgroundColor = ContextCompat.getColorStateList(context, R.color.chip_fondo)
                setTextColor(ContextCompat.getColorStateList(context, R.color.chip_texto))
                chipStrokeWidth = 0f
                setOnClickListener { filtro = nombre; aplicarFiltro() }
            }
            binding.chipsFiltro.addView(chip)
            if (nombre == filtro) binding.chipsFiltro.check(chip.id)
        }
    }

    /** 1) Nombres de las cuentas  2) Pedidos */
    private fun cargar() {
        binding.progreso.isVisible = true
        db.collection("usuarios").get()
            .addOnSuccessListener { resultado ->
                cuentas = resultado.documents.associate { doc ->
                    doc.id to doc.getString("nombre").orEmpty()
                }
                cargarPedidos()
            }
            .addOnFailureListener { cargarPedidos() }   // si falla, igual mostramos los pedidos
    }

    private fun cargarPedidos() {
        repositorio.obtenerTodos(
            onListo = { lista ->
                binding.progreso.isVisible = false
                todos = lista
                aplicarFiltro()
            },
            onError = {
                binding.progreso.isVisible = false
                Toast.makeText(this, "No pudimos cargar los pedidos", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun aplicarFiltro() {
        val lista = when (filtro) {
            "Pendientes" -> todos.filter { !it.terminado }
            "Entregados" -> todos.filter { it.entregado }
            "Cancelados" -> todos.filter { it.cancelado }
            else -> todos
        }
        adapter.submitList(lista)
        binding.tvVacio.isVisible = lista.isEmpty()
        val pendientes = todos.count { !it.terminado }
        binding.tvResumen.text = "$pendientes por atender · ${todos.size} en total"
    }

    /** Recibido → En preparación → Entregado */
    private fun avanzar(p: Pedido) {
        val siguiente = when (p.paso) {
            1 -> Pedido.PREPARACION
            2 -> Pedido.ENTREGADO
            else -> return
        }
        cambiarEstado(p, siguiente)
    }

    private fun confirmarCancelacion(p: Pedido) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Cancelar pedido #${p.numeroCorto}")
            .setMessage("El cliente verá su pedido como cancelado. ¿Continuar?")
            .setNegativeButton("No", null)
            .setPositiveButton("Sí, cancelar") { _, _ -> cambiarEstado(p, Pedido.CANCELADO) }
            .show()
    }

    private fun cambiarEstado(p: Pedido, nuevo: String) {
        repositorio.cambiarEstado(p.id, nuevo,
            onListo = {
                Toast.makeText(this, "Pedido #${p.numeroCorto}: $nuevo", Toast.LENGTH_SHORT).show()
                cargarPedidos()   // recargamos para ver el cambio
            },
            onError = { Toast.makeText(this, "No se pudo actualizar. Revisa tu conexión.", Toast.LENGTH_LONG).show() }
        )
    }

    private fun escribirAlCliente(p: Pedido) {
        val tel = p.telefono.filter { it.isDigit() }.takeLast(10)
        if (tel.length != 10) {
            Toast.makeText(this, "Este pedido no tiene un teléfono válido", Toast.LENGTH_SHORT).show()
            return
        }
        val nombre = p.nombre.substringBefore(" ")
        val mensaje = "Hola $nombre, te escribimos de Tandem M&G sobre tu pedido #${p.numeroCorto}. " +
                "Estado actual: ${p.estado}."
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/52$tel?text=" + Uri.encode(mensaje))))
    }

    private fun abrirDetalle(p: Pedido) {
        val intent = Intent(this, DetallePedidoActivity::class.java)
        intent.putExtra(DetallePedidoActivity.EXTRA_ID, p.id)
        startActivity(intent)
    }

    // ---------- Adapter ----------

    private class AdminPedidoAdapter(
        private val nombreCuenta: (String) -> String?,
        private val onAvanzar: (Pedido) -> Unit,
        private val onCancelar: (Pedido) -> Unit,
        private val onWhatsApp: (Pedido) -> Unit,
        private val onAbrir: (Pedido) -> Unit
    ) : ListAdapter<Pedido, AdminPedidoAdapter.VH>(DIFF) {

        class VH(val b: ItemAdminPedidoBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemAdminPedidoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val p = getItem(position)
            val b = holder.b
            val ctx = b.root.context
            val mx = Locale("es", "MX")

            val fecha = p.fecha?.let { SimpleDateFormat("d MMM yyyy", mx).format(it) } ?: "hoy"
            b.tvNumero.text = "#${p.numeroCorto} · $fecha"
            b.tvTotal.text = String.format(mx, "$%,.0f", p.total)

            // Quién recibe (nombre del Checkout) y, si es distinto, quién lo pidió (la cuenta)
            val nombrePedido = p.nombre.ifBlank { "Cliente" }
            val cuenta = nombreCuenta(p.clienteId)?.takeIf { it.isNotBlank() }
            val mismoNombre = cuenta != null &&
                    nombrePedido.substringBefore(" ").equals(cuenta.substringBefore(" "), ignoreCase = true)
            b.tvCliente.text = if (cuenta != null && !mismoNombre)
                "$nombrePedido · cuenta de ${cuenta.substringBefore(" ")}"
            else nombrePedido

            // Todos los productos en una línea: "Taza ×2 · Blanco, Cuadro ×1"
            b.tvProductos.text = p.productos.joinToString(", ") { m ->
                val cant = (m["cantidad"] as? Number)?.toInt() ?: 1
                val color = (m["color"] as? String)?.let { " · $it" } ?: ""
                "${m["nombre"]} ×$cant$color"
            }
            val dir = if (p.direccion.isNotBlank()) " · ${p.direccion}" else ""
            b.tvEntrega.text = "${p.entregaTexto} · para ${p.fechaDeseada}$dir"

            // Etiqueta de estado con su color
            val (fondo, texto) = when (p.paso) {
                0 -> R.color.tandem_rojo_claro to R.color.tandem_rojo
                3 -> R.color.tandem_verde_claro to R.color.tandem_verde
                2 -> R.color.tandem_lila_claro to R.color.tandem_lila_texto
                else -> null to null
            }
            b.tvEstado.text = p.estado
            b.tvEstado.background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(if (fondo != null) ContextCompat.getColor(ctx, fondo) else Color.parseColor("#FFF3D6"))
            }
            b.tvEstado.setTextColor(if (texto != null) ContextCompat.getColor(ctx, texto) else Color.parseColor("#8A5A00"))

            // Foto del primer producto
            if (p.imagenPrincipal.isNotBlank()) {
                val radio = (12 * ctx.resources.displayMetrics.density).toInt()
                Glide.with(b.ivFoto).load(p.imagenPrincipal)
                    .transform(CenterCrop(), RoundedCorners(radio)).into(b.ivFoto)
            } else {
                Glide.with(b.ivFoto).clear(b.ivFoto)
                b.ivFoto.setImageResource(R.drawable.ic_regalo)
            }

            // Botón de siguiente paso (solo si el pedido sigue en curso)
            b.btnAvanzar.isVisible = !p.terminado
            b.btnCancelar.isVisible = !p.terminado
            if (p.paso == 1) {
                b.btnAvanzar.text = "Pasar a preparación"
                b.btnAvanzar.setBackgroundResource(R.drawable.bg_boton_lila)
            } else if (p.paso == 2) {
                b.btnAvanzar.text = "Marcar entregado"
                b.btnAvanzar.setBackgroundResource(R.drawable.bg_boton_verde)
            }

            b.btnAvanzar.setOnClickListener { onAvanzar(p) }
            b.btnCancelar.setOnClickListener { onCancelar(p) }
            b.btnWhatsApp.setOnClickListener { onWhatsApp(p) }
            b.root.setOnClickListener { onAbrir(p) }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<Pedido>() {
                override fun areItemsTheSame(a: Pedido, b: Pedido) = a.id == b.id
                override fun areContentsTheSame(a: Pedido, b: Pedido) = a == b
            }
        }
    }
}