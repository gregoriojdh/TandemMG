package com.gregorio.tandemmg.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.databinding.ItemResultadoBinding
import com.gregorio.tandemmg.model.Producto
import java.util.Locale

/** Fila de resultado de búsqueda: miniatura, categoría, nombre, precio y botón +. */
class ResultadoAdapter(
    private val onClick: (Producto) -> Unit,
    private val onAgregar: (Producto) -> Unit
) : ListAdapter<Producto, ResultadoAdapter.ResultadoViewHolder>(DIFF) {

    class ResultadoViewHolder(val binding: ItemResultadoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ResultadoViewHolder(
        ItemResultadoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ResultadoViewHolder, position: Int) {
        val producto = getItem(position)
        val b = holder.binding

        b.tvCategoria.text = producto.categoria
        b.tvNombre.text = producto.nombre
        b.tvPrecio.text = String.format(Locale("es", "MX"), "$%,.0f", producto.precio)

        Glide.with(b.ivProducto)
            .load(producto.imagenUrl)
            .placeholder(R.drawable.ic_imagen)
            .error(R.drawable.ic_imagen)
            .centerCrop()
            .into(b.ivProducto)

        b.root.setOnClickListener { onClick(producto) }
        b.btnAgregar.setOnClickListener { onAgregar(producto) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Producto>() {
            override fun areItemsTheSame(a: Producto, b: Producto) = a.id == b.id
            override fun areContentsTheSame(a: Producto, b: Producto) = a == b
        }
    }
}