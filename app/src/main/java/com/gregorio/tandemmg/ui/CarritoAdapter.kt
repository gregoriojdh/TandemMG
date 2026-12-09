package com.gregorio.tandemmg.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.databinding.ItemCarritoBinding
import com.gregorio.tandemmg.model.ItemCarrito
import java.util.Locale

class CarritoAdapter(
    private val onMas: (ItemCarrito) -> Unit,
    private val onMenos: (ItemCarrito) -> Unit,
    private val onEliminar: (ItemCarrito) -> Unit
) : ListAdapter<ItemCarrito, CarritoAdapter.VH>(DIFF) {

    class VH(val binding: ItemCarritoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemCarritoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val b = holder.binding
        val ctx = b.root.context

        b.tvNombre.text = item.nombre
        b.tvDetalle.text = describir(item)
        // El precio ya trae la promoción si aplica
        b.tvPrecio.text = String.format(Locale("es", "MX"), "$%,.0f", CarritoRepository.subtotalDe(item))
        b.tvPrecio.setTextColor(ContextCompat.getColor(ctx,
            if (CarritoRepository.promoAplicada(item)) R.color.tandem_verde else R.color.tandem_ciruela))
        b.tvCantidad.text = item.cantidad.toString()

        Glide.with(b.ivProducto)
            .load(item.imagenUrl)
            .placeholder(R.drawable.ic_imagen)
            .centerCrop()
            .into(b.ivProducto)

        b.btnMas.setOnClickListener { onMas(item) }
        b.btnMenos.setOnClickListener { onMenos(item) }
        b.btnEliminar.setOnClickListener { onEliminar(item) }
    }

    /** Texto gris: Texto: “Te amo” · Color Negro · Con tu foto · Promoción */
    private fun describir(item: ItemCarrito): String {
        val partes = mutableListOf<String>()
        if (item.texto.isNotBlank()) partes.add("Texto: “${item.texto}”")
        item.color?.let { partes.add("Color $it") }
        if (item.fotoUri != null) partes.add("Con tu foto")
        CarritoRepository.textoPromo(item)?.let { promo ->
            partes.add(if (CarritoRepository.promoAplicada(item)) "✓ Promoción: $promo" else "Promoción: $promo")
        }
        return if (partes.isEmpty()) "Sin personalización" else partes.joinToString(" · ")
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ItemCarrito>() {
            override fun areItemsTheSame(a: ItemCarrito, b: ItemCarrito) = a.clave == b.clave
            override fun areContentsTheSame(a: ItemCarrito, b: ItemCarrito) = a == b
        }
    }
}