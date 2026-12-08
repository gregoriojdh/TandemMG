package com.gregorio.tandemmg.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.databinding.ItemPedidoBinding
import com.gregorio.tandemmg.model.Pedido
import java.util.Locale

class PedidoAdapter(
    private val onClick: (Pedido) -> Unit
) : ListAdapter<Pedido, PedidoAdapter.PedidoViewHolder>(DIFF) {

    class PedidoViewHolder(val binding: ItemPedidoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = PedidoViewHolder(
        ItemPedidoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: PedidoViewHolder, position: Int) {
        val pedido = getItem(position)
        val b = holder.binding
        val ctx = b.root.context

        b.tvProducto.text = pedido.productoPrincipal
        b.tvTotal.text = String.format(Locale("es", "MX"), "$%,.0f", pedido.total)

        val extra = if (pedido.productosExtra > 0)
            "y ${pedido.productosExtra} producto${if (pedido.productosExtra > 1) "s" else ""} más · "
        else "${pedido.entregaTexto} · "
        b.tvDetalle.text = if (pedido.entregado) "Entregado · #${pedido.numeroCorto}"
        else "$extra#${pedido.numeroCorto}"
        b.tvDetalle.setTextColor(ContextCompat.getColor(ctx,
            if (pedido.entregado) R.color.tandem_verde else R.color.tandem_texto_suave))

        // Pedido entregado: tarjeta compacta (sin barra) y total en gris
        b.barraPasos.isVisible = !pedido.entregado
        b.etiquetasPasos.isVisible = !pedido.entregado
        b.tvTotal.setTextColor(ContextCompat.getColor(ctx,
            if (pedido.entregado) R.color.tandem_texto_suave else R.color.tandem_frambuesa))
        b.ivIcono.setBackgroundResource(if (pedido.entregado) R.drawable.bg_circulo_verde else R.drawable.bg_cuadro_rosa)
        b.ivIcono.setColorFilter(ContextCompat.getColor(ctx,
            if (pedido.entregado) R.color.tandem_verde else R.color.tandem_frambuesa))

        if (!pedido.entregado) pintarPasos(b, pedido.paso)

        b.root.setOnClickListener { onClick(pedido) }
    }

    /** Pinta los puntos, líneas y textos según el paso actual (1, 2 o 3). */
    private fun pintarPasos(b: ItemPedidoBinding, paso: Int) {
        val ctx = b.root.context
        val activo = ContextCompat.getColor(ctx, R.color.tandem_frambuesa)
        val inactivo = ContextCompat.getColor(ctx, R.color.tandem_borde)
        val suave = ContextCompat.getColor(ctx, R.color.tandem_texto_suave)

        fun punto(iv: ImageView, hecho: Boolean) {
            iv.setBackgroundResource(if (hecho) R.drawable.bg_paso_hecho else R.drawable.bg_paso_pendiente)
            iv.setImageResource(if (hecho) R.drawable.ic_check else 0)
            iv.setColorFilter(ContextCompat.getColor(ctx, android.R.color.white))
        }
        fun etiqueta(tv: TextView, numero: Int) {
            val esActual = numero == paso
            tv.setTextColor(if (esActual) activo else suave)
            tv.typeface = androidx.core.content.res.ResourcesCompat.getFont(
                ctx, if (esActual) R.font.jakarta_bold else R.font.jakarta_regular)
        }

        punto(b.punto1, paso >= 1)
        punto(b.punto2, paso >= 2)
        punto(b.punto3, paso >= 3)
        b.linea1.setBackgroundColor(if (paso >= 2) activo else inactivo)
        b.linea2.setBackgroundColor(if (paso >= 3) activo else inactivo)
        etiqueta(b.tvPaso1, 1)
        etiqueta(b.tvPaso2, 2)
        etiqueta(b.tvPaso3, 3)
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Pedido>() {
            override fun areItemsTheSame(a: Pedido, b: Pedido) = a.id == b.id
            override fun areContentsTheSame(a: Pedido, b: Pedido) = a == b
        }
    }
}