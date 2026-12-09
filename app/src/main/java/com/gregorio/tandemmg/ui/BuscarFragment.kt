package com.gregorio.tandemmg.ui

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.DetalleProductoActivity
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.databinding.FragmentBuscarBinding
import com.gregorio.tandemmg.model.ItemCarrito
import com.gregorio.tandemmg.model.Producto
import java.text.Normalizer

/** Buscar: texto libre, ocasiones, categorías y búsquedas recientes. */
class BuscarFragment : Fragment(R.layout.fragment_buscar) {

    companion object {
        /** Qué categorías se sugieren para cada ocasión */
        private val OCASIONES = mapOf(
            "Cumpleaños" to listOf("Tazas", "Cajas sorpresa", "Cuadros", "Mini-Fotos"),
            "Aniversario" to listOf("Cuadros", "Mini-Fotos", "Cajas sorpresa", "Llaveros"),
            "Eventos" to listOf("Invitaciones", "Mini-Fotos", "Llaveros"),
            "Detalle sorpresa" to listOf("Cajas sorpresa", "Llaveros", "Tazas", "Mini-Fotos")
        )
        private const val MAX_RECIENTES = 6
    }

    private var _binding: FragmentBuscarBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ResultadoAdapter
    private var todos: List<Producto> = emptyList()
    private var ocasionActiva: String? = null
    private var ignorarCambio = false   // para cuando escribimos en el buscador por código

    // SharedPreferences: guarda las búsquedas recientes en el teléfono
    private val prefs by lazy {
        requireContext().getSharedPreferences("busquedas", Context.MODE_PRIVATE)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentBuscarBinding.bind(view)

        adapter = ResultadoAdapter(
            onClick = { producto -> abrirDetalle(producto) },
            onAgregar = { producto -> agregarRapido(producto) }
        )
        binding.rvResultados.layoutManager = LinearLayoutManager(requireContext())
        binding.rvResultados.adapter = adapter

        // Búsqueda en vivo: cada letra vuelve a filtrar
        binding.etBuscar.doAfterTextChanged {
            if (ignorarCambio) return@doAfterTextChanged
            ocasionActiva = null
            actualizar()
        }
        // Al presionar la lupa del teclado: guardar en recientes
        binding.etBuscar.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_SEARCH) {
                guardarReciente(binding.etBuscar.text.toString())
                ocultarTeclado()
                true
            } else false
        }
        binding.btnLimpiar.setOnClickListener { binding.etBuscar.setText("") }
        binding.tvBorrarRecientes.setOnClickListener {
            prefs.edit().remove("recientes").apply()
            mostrarRecientes()
        }

        binding.cardCumple.setOnClickListener { elegirOcasion("Cumpleaños") }
        binding.cardAniversario.setOnClickListener { elegirOcasion("Aniversario") }
        binding.cardEventos.setOnClickListener { elegirOcasion("Eventos") }
        binding.cardSorpresa.setOnClickListener { elegirOcasion("Detalle sorpresa") }

        binding.btnCotizar.setOnClickListener { cotizarPorWhatsApp() }

        mostrarRecientes()
        cargarProductos()
    }

    private fun cargarProductos() {
        binding.progreso.isVisible = true
        FirebaseFirestore.getInstance().collection("productos").get()
            .addOnSuccessListener { resultado ->
                if (_binding == null) return@addOnSuccessListener
                binding.progreso.isVisible = false
                // mapNotNull + try: si un documento está mal, se salta y no truena la app
                todos = resultado.documents.mapNotNull { doc ->
                    try { doc.toObject(Producto::class.java) } catch (e: Exception) { null }
                }.filter { it.activo }.sortedBy { it.orden }
                mostrarCategorias()
                actualizar()
            }
            .addOnFailureListener {
                if (_binding == null) return@addOnFailureListener
                binding.progreso.isVisible = false
                Toast.makeText(requireContext(), "No pudimos cargar los productos. Revisa tu conexión.", Toast.LENGTH_LONG).show()
            }
    }

    /** Decide qué panel mostrar y filtra los productos. */
    private fun actualizar() {
        val texto = binding.etBuscar.text.toString().trim()
        binding.btnLimpiar.isVisible = texto.isNotEmpty()

        // Sin texto ni ocasión: panel inicial
        if (ocasionActiva == null && texto.isEmpty()) {
            binding.panelInicio.isVisible = true
            binding.panelResultados.isVisible = false
            binding.panelSinResultados.isVisible = false
            return
        }
        binding.panelInicio.isVisible = false

        val ocasion = ocasionActiva
        val resultados = if (ocasion != null) {
            val categorias = OCASIONES[ocasion].orEmpty()
            todos.filter { it.categoria in categorias }
        } else {
            val buscado = normalizar(texto)
            todos.filter { normalizar("${it.nombre} ${it.categoria} ${it.descripcion}").contains(buscado) }
        }

        if (resultados.isEmpty() && todos.isNotEmpty()) {
            binding.panelResultados.isVisible = false
            binding.panelSinResultados.isVisible = true
            binding.tvSinResultados.text = "No encontramos \"$texto\""
        } else {
            binding.panelSinResultados.isVisible = false
            binding.panelResultados.isVisible = true
            val n = resultados.size
            binding.tvConteo.text =
                if (ocasion != null) "$n ideas para ${ocasion.lowercase()}"
                else "$n resultado${if (n != 1) "s" else ""}"
            adapter.submitList(resultados)
        }
    }

    private fun elegirOcasion(nombre: String) {
        ocasionActiva = nombre
        ignorarCambio = true
        binding.etBuscar.setText(nombre)
        binding.etBuscar.setSelection(nombre.length)
        ignorarCambio = false
        guardarReciente(nombre)
        ocultarTeclado()
        actualizar()
    }

    /** Quita acentos y mayúsculas: "Invitación" → "invitacion" */
    private fun normalizar(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    // ---------- Recientes ----------

    private fun leerRecientes(): List<String> =
        prefs.getString("recientes", "").orEmpty().split("|").filter { it.isNotBlank() }

    private fun guardarReciente(texto: String) {
        val t = texto.trim()
        if (t.isEmpty()) return
        val nueva = (listOf(t) + leerRecientes().filterNot { it.equals(t, ignoreCase = true) })
            .take(MAX_RECIENTES)
        prefs.edit().putString("recientes", nueva.joinToString("|")).apply()
        mostrarRecientes()
    }

    private fun mostrarRecientes() {
        val recientes = leerRecientes()
        binding.grupoRecientes.isVisible = recientes.isNotEmpty()
        binding.chipsRecientes.removeAllViews()
        recientes.forEach { texto ->
            agregarChip(binding.chipsRecientes, texto) {
                if (OCASIONES.containsKey(texto)) elegirOcasion(texto)
                else binding.etBuscar.setText(texto)
            }
        }
    }

    // ---------- Categorías ----------

    private fun mostrarCategorias() {
        binding.chipsCategorias.removeAllViews()
        todos.map { it.categoria }.filter { it.isNotBlank() }.distinct().forEach { categoria ->
            agregarChip(binding.chipsCategorias, categoria) {
                binding.etBuscar.setText(categoria)
                guardarReciente(categoria)
            }
        }
    }

    private fun agregarChip(grupo: ChipGroup, texto: String, alTocar: () -> Unit) {
        val ctx = requireContext()
        val chip = Chip(ctx).apply {
            text = texto
            chipBackgroundColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.tandem_lila_claro))
            setTextColor(ContextCompat.getColor(ctx, R.color.tandem_lila_texto))
            chipStrokeWidth = 0f
            setOnClickListener { alTocar() }
        }
        grupo.addView(chip)
    }

    // ---------- Acciones ----------

    private fun abrirDetalle(producto: Producto) {
        if (ocasionActiva == null) guardarReciente(binding.etBuscar.text.toString())
        val intent = Intent(requireContext(), DetalleProductoActivity::class.java)
        intent.putExtra(DetalleProductoActivity.EXTRA_ID, producto.id)
        startActivity(intent)
    }

    /** Igual que en Inicio: 1 pieza, primer color, sin texto ni foto */
    private fun agregarRapido(producto: Producto) {
        val color = producto.colores.firstOrNull()
        CarritoRepository.agregar(
            ItemCarrito(
                clave = "${producto.id}|${color?.nombre.orEmpty()}||",
                productoId = producto.id,
                nombre = producto.nombre,
                imagenUrl = producto.imagenUrl,
                precioUnitario = producto.precio + (color?.extra ?: 0.0),
                cantidad = 1,
                color = color?.nombre,
                texto = "",
                fotoUri = null
            )
        )
        Toast.makeText(requireContext(), "${producto.nombre} agregado al carrito", Toast.LENGTH_SHORT).show()
    }

    private fun cotizarPorWhatsApp() {
        val buscado = binding.etBuscar.text.toString().trim()
        val mensaje = Uri.encode("Hola Tandem M&G, busqué \"$buscado\" en la app y no lo encontré. ¿Lo pueden hacer?")
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/529612046972?text=$mensaje")))
    }

    private fun ocultarTeclado() {
        val imm = requireContext().getSystemService(InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(binding.etBuscar.windowToken, 0)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}