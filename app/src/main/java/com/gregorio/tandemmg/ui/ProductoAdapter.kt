package com.gregorio.tandemmg.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.data.FavoritosRepository
import com.gregorio.tandemmg.databinding.ItemProductoBinding
import com.gregorio.tandemmg.model.Producto
import java.util.Locale

/**
 * Llena cada tarjeta (item_producto.xml) con un Producto.
 * Una sola plantilla sirve para TODOS los productos de Firestore.
 */
class ProductoAdapter(
    private val onClick: (Producto) -> Unit,
    private val onAgregar: (Producto) -> Unit,
    private val onFavorito: (Producto, Boolean) -> Unit = { _, _ -> }
) : ListAdapter<Producto, ProductoAdapter.ProductoViewHolder>(DIFF) {

    class ProductoViewHolder(val binding: ItemProductoBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductoViewHolder {
        val binding = ItemProductoBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ProductoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductoViewHolder, position: Int) {
        val producto = getItem(position)
        val b = holder.binding
        val context = b.root.context

        b.tvCategoria.text = producto.categoria
        b.tvNombre.text = producto.nombre
        b.tvPrecio.text = formatearPrecio(producto.precio)

        // Color de fondo según la categoría (se ve mientras carga la foto)
        b.cardFoto.setCardBackgroundColor(
            ContextCompat.getColor(context, colorDeCategoria(producto.categoria))
        )

        // Glide descarga la foto desde Firebase Hosting
        Glide.with(b.ivProducto)
            .load(producto.imagenUrl)
            .placeholder(R.drawable.ic_imagen)
            .error(R.drawable.ic_imagen)
            .centerCrop()
            .into(b.ivProducto)

        // Corazón: lleno si es favorito, vacío si no
        pintarCorazon(b, FavoritosRepository.esFavorito(producto.id))
        b.btnFavorito.setOnClickListener {
            val ahora = FavoritosRepository.alternar(producto.id)
            pintarCorazon(b, ahora)
            onFavorito(producto, ahora)
        }

        b.root.setOnClickListener { onClick(producto) }
        b.btnAgregar.setOnClickListener { onAgregar(producto) }
    }

    private fun pintarCorazon(b: ItemProductoBinding, favorito: Boolean) {
        b.btnFavorito.setImageResource(
            if (favorito) R.drawable.ic_favorito_lleno else R.drawable.ic_favorito
        )
        b.btnFavorito.contentDescription =
            if (favorito) "Quitar de favoritos" else "Agregar a favoritos"
    }

    private fun formatearPrecio(precio: Double): String =
        String.format(Locale("es", "MX"), "$%,.0f", precio)

    private fun colorDeCategoria(categoria: String): Int = when (categoria) {
        "Cuadros", "Invitaciones" -> R.color.tandem_lila_claro
        "Llaveros" -> R.color.tandem_azul_claro
        else -> R.color.tandem_rosa_claro
    }

    companion object {
        // DiffUtil compara listas y solo redibuja las tarjetas que cambiaron
        private val DIFF = object : DiffUtil.ItemCallback<Producto>() {
            override fun areItemsTheSame(a: Producto, b: Producto) = a.id == b.id
            override fun areContentsTheSame(a: Producto, b: Producto) = a == b
        }
    }
}