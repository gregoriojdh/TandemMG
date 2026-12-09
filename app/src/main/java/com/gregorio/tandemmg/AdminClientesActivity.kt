package com.gregorio.tandemmg

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.ActivityAdminClientesBinding
import com.gregorio.tandemmg.databinding.ItemAdminClienteBinding
import com.gregorio.tandemmg.model.Pedido
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Clientes registrados con sus datos, sus números y accesos para contactarlos. */
class AdminClientesActivity : AppCompatActivity() {

    /** Lo que se muestra de cada cliente (sus números se calculan con sus pedidos) */
    data class ClienteResumen(
        val uid: String,
        val nombre: String,
        val correo: String,
        val telefono: String,
        val creado: Date?,
        val pedidos: Int,
        val compras: Double,
        val enCurso: Int
    )

    private lateinit var binding: ActivityAdminClientesBinding
    private lateinit var adapter: ClienteAdapter
    private val db = FirebaseFirestore.getInstance()
    private var todos: List<ClienteResumen> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminClientesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }
        binding.etBuscar.doAfterTextChanged { filtrar() }

        adapter = ClienteAdapter(
            onWhatsApp = { whatsapp(it) },
            onLlamar = { llamar(it) },
            onCorreo = { correo(it) }
        )
        binding.rvClientes.layoutManager = LinearLayoutManager(this)
        binding.rvClientes.adapter = adapter

        cargar()
    }

    /** 1) Leemos los pedidos  2) Leemos los usuarios  3) Juntamos ambos por uid */
    private fun cargar() {
        PedidoRepository().obtenerTodos(
            onListo = { pedidos ->
                db.collection("usuarios").get()
                    .addOnSuccessListener { resultado ->
                        binding.progreso.isVisible = false
                        val porCliente = pedidos.groupBy { it.clienteId }
                        todos = resultado.documents
                            .filter { it.getString("rol") != "admin" }
                            .map { doc -> resumir(doc, porCliente[doc.id].orEmpty()) }
                            // Primero quienes más han comprado; luego por nombre
                            .sortedWith(compareByDescending<ClienteResumen> { it.compras }.thenBy { it.nombre })
                        val conPedidos = todos.count { it.pedidos > 0 }
                        binding.tvResumen.text = "${todos.size} registrados · $conPedidos con pedidos"
                        filtrar()
                    }
                    .addOnFailureListener { error() }
            },
            onError = { error() }
        )
    }

    private fun resumir(doc: DocumentSnapshot, pedidos: List<Pedido>): ClienteResumen {
        // "creado" puede venir como fecha de Firestore; si no, lo dejamos vacío
        val creado = try { doc.getTimestamp("creado")?.toDate() } catch (e: Exception) { null }
        return ClienteResumen(
            uid = doc.id,
            nombre = doc.getString("nombre").orEmpty().ifBlank { "Sin nombre" },
            correo = doc.getString("correo").orEmpty(),
            telefono = doc.getString("telefono").orEmpty(),
            creado = creado,
            pedidos = pedidos.size,
            compras = pedidos.filter { !it.cancelado }.sumOf { it.total },
            enCurso = pedidos.count { !it.terminado }
        )
    }

    private fun filtrar() {
        val buscado = normalizar(binding.etBuscar.text.toString().trim())
        val lista = if (buscado.isEmpty()) todos else todos.filter {
            normalizar("${it.nombre} ${it.correo} ${it.telefono}").contains(buscado)
        }
        adapter.submitList(lista)
        binding.tvVacio.isVisible = lista.isEmpty() && !binding.progreso.isVisible
    }

    private fun normalizar(s: String) =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    private fun error() {
        binding.progreso.isVisible = false
        Toast.makeText(this, "No pudimos cargar los clientes", Toast.LENGTH_LONG).show()
    }

    // ---------- Acciones ----------

    private fun telefonoValido(c: ClienteResumen): String? {
        val tel = c.telefono.filter { it.isDigit() }.takeLast(10)
        if (tel.length != 10) {
            Toast.makeText(this, "Este cliente no tiene teléfono registrado", Toast.LENGTH_SHORT).show()
            return null
        }
        return tel
    }

    private fun whatsapp(c: ClienteResumen) {
        val tel = telefonoValido(c) ?: return
        val mensaje = Uri.encode("Hola ${c.nombre.substringBefore(" ")}, te escribimos de Tandem M&G.")
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/52$tel?text=$mensaje")))
    }

    /** ACTION_DIAL abre el marcador con el número escrito: no llama solo y no necesita permisos */
    private fun llamar(c: ClienteResumen) {
        val tel = telefonoValido(c) ?: return
        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel")))
    }

    private fun correo(c: ClienteResumen) {
        if (c.correo.isBlank()) {
            Toast.makeText(this, "Este cliente no tiene correo registrado", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${c.correo}")).apply {
            putExtra(Intent.EXTRA_SUBJECT, "Tandem M&G")
        }
        try { startActivity(intent) } catch (e: Exception) {
            Toast.makeText(this, "No hay una app de correo instalada", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- Adapter ----------

    private class ClienteAdapter(
        private val onWhatsApp: (ClienteResumen) -> Unit,
        private val onLlamar: (ClienteResumen) -> Unit,
        private val onCorreo: (ClienteResumen) -> Unit
    ) : ListAdapter<ClienteResumen, ClienteAdapter.VH>(DIFF) {

        class VH(val b: ItemAdminClienteBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemAdminClienteBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val c = getItem(position)
            val b = holder.b
            val mx = Locale("es", "MX")

            b.tvInicial.text = c.nombre.first().uppercase()
            b.tvNombre.text = c.nombre
            b.tvDesde.text = c.creado?.let { "Cliente desde " + SimpleDateFormat("d MMM yyyy", mx).format(it) }
                ?: "Cliente registrado"
            b.tvCorreo.text = c.correo.ifBlank { "Sin correo" }
            b.tvTelefono.text = formatearTelefono(c.telefono)
            b.tvNumPedidos.text = c.pedidos.toString()
            b.tvCompras.text = String.format(mx, "$%,.0f", c.compras)
            b.tvEnCurso.text = c.enCurso.toString()

            b.btnWhatsApp.setOnClickListener { onWhatsApp(c) }
            b.btnLlamar.setOnClickListener { onLlamar(c) }
            b.btnCorreo.setOnClickListener { onCorreo(c) }
        }

        /** "9612694870" → "961 269 4870" */
        private fun formatearTelefono(t: String): String {
            val d = t.filter { it.isDigit() }
            return if (d.length == 10) "${d.substring(0, 3)} ${d.substring(3, 6)} ${d.substring(6)}"
            else t.ifBlank { "Sin teléfono" }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<ClienteResumen>() {
                override fun areItemsTheSame(a: ClienteResumen, b: ClienteResumen) = a.uid == b.uid
                override fun areContentsTheSame(a: ClienteResumen, b: ClienteResumen) = a == b
            }
        }
    }
}