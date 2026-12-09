package com.gregorio.tandemmg

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.data.FavoritosRepository
import com.gregorio.tandemmg.databinding.ActivityFavoritosBinding
import com.gregorio.tandemmg.model.ItemCarrito
import com.gregorio.tandemmg.model.Producto
import com.gregorio.tandemmg.ui.ProductoAdapter

/** Productos marcados con el corazón. Usa la misma tarjeta del catálogo. */
class FavoritosActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFavoritosBinding
    private lateinit var adapter: ProductoAdapter
    private var todos: List<Producto> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFavoritosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }
        binding.btnVerCatalogo.setOnClickListener { finish() }

        adapter = ProductoAdapter(
            onClick = { producto -> abrirDetalle(producto) },
            onAgregar = { producto -> agregarRapido(producto) }
        )
        binding.rvFavoritos.layoutManager = GridLayoutManager(this, 2)
        binding.rvFavoritos.adapter = adapter

        // Cada vez que cambian los favoritos (aquí o en otra pantalla), se redibuja la lista
        FavoritosRepository.ids.observe(this) { mostrar() }

        cargarProductos()
    }

    private fun cargarProductos() {
        FirebaseFirestore.getInstance().collection("productos").get()
            .addOnSuccessListener { resultado ->
                binding.progreso.isVisible = false
                todos = resultado.documents.mapNotNull { doc ->
                    try { doc.toObject(Producto::class.java) } catch (e: Exception) { null }
                }.filter { it.activo }.sortedBy { it.orden }
                mostrar()
            }
            .addOnFailureListener {
                binding.progreso.isVisible = false
                Toast.makeText(this, "No pudimos cargar tus favoritos. Revisa tu conexión.", Toast.LENGTH_LONG).show()
            }
    }

    /** Filtra los productos que están en favoritos y decide si mostrar lista o vacío. */
    private fun mostrar() {
        if (todos.isEmpty() && binding.progreso.isVisible) return   // todavía cargando
        val ids = FavoritosRepository.ids.value.orEmpty()
        val favoritos = todos.filter { it.id in ids }

        binding.rvFavoritos.isVisible = favoritos.isNotEmpty()
        binding.estadoVacio.isVisible = favoritos.isEmpty()
        binding.tvResumen.text =
            "${favoritos.size} producto${if (favoritos.size != 1) "s" else ""}"
        // toList(): lista nueva para que el ListAdapter detecte el cambio
        adapter.submitList(favoritos.toList())
    }

    private fun abrirDetalle(producto: Producto) {
        val intent = Intent(this, DetalleProductoActivity::class.java)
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
        Toast.makeText(this, "${producto.nombre} agregado al carrito", Toast.LENGTH_SHORT).show()
    }
}