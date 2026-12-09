package com.gregorio.tandemmg.ui

import android.content.res.ColorStateList
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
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

        // ---- Foto del producto (o ícono si es un pedido viejo sin foto) ----
        mostrarImagen(b.ivIcono, pedido)

        // ---- Texto de abajo y colores según el estado ----
        val extra = if (pedido.productosExtra > 0)
            "y ${pedido.productosExtra} producto${if (pedido.productosExtra > 1) "s" else ""} más · "
        else "${pedido.entregaTexto} · "

        val (textoDetalle, colorDetalle) = when {
            pedido.cancelado -> "Cancelado · #${pedido.numeroCorto}" to R.color.tandem_rojo
            pedido.entregado -> "Entregado · #${pedido.numeroCorto}" to R.color.tandem_verde
            else -> "$extra#${pedido.numeroCorto}" to R.color.tandem_texto_suave
        }
        b.tvDetalle.text = textoDetalle
        b.tvDetalle.setTextColor(ContextCompat.getColor(ctx, colorDetalle))

        // Total: gris si ya terminó; tachado si se canceló
        b.tvTotal.setTextColor(ContextCompat.getColor(ctx,
            if (pedido.terminado) R.color.tandem_texto_suave else R.color.tandem_frambuesa))
        b.tvTotal.paintFlags = if (pedido.cancelado)
            b.tvTotal.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        else
            b.tvTotal.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()

        // Barra de pasos solo mientras el pedido está en curso
        b.barraPasos.isVisible = !pedido.terminado
        b.etiquetasPasos.isVisible = !pedido.terminado
        if (!pedido.terminado) pintarPasos(b, pedido.paso)

        b.root.setOnClickListener { onClick(pedido) }
    }

    /** Foto con esquinas redondeadas; si no hay, ícono de regalo. */
    /** Foto con esquinas redondeadas; si no hay, ícono de regalo. */
    private fun mostrarImagen(iv: ImageView, pedido: Pedido) {
        val ctx = iv.context
        if (pedido.imagenPrincipal.isNotBlank()) {
            // Quitamos el tinte del XML (app:tint), si no, la foto sale de un solo color
            iv.imageTintList = null
            iv.setPadding(0, 0, 0, 0)
            val radio = (14 * ctx.resources.displayMetrics.density).toInt()
            Glide.with(iv)
                .load(pedido.imagenPrincipal)
                .transform(CenterCrop(), RoundedCorners(radio))
                .placeholder(R.drawable.ic_regalo)
                .into(iv)
        } else {
            Glide.with(iv).clear(iv)   // importante: la fila pudo traer la foto de otro pedido
            val p = (13 * ctx.resources.displayMetrics.density).toInt()
            iv.setPadding(p, p, p, p)
            iv.setImageResource(R.drawable.ic_regalo)
            // El ícono sí lleva tinte: rojo si se canceló, frambuesa si no
            iv.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx,
                if (pedido.cancelado) R.color.tandem_rojo else R.color.tandem_frambuesa))
        }
        iv.setBackgroundResource(if (pedido.cancelado) R.drawable.bg_cuadro_rojo else R.drawable.bg_cuadro_rosa)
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
            tv.typeface = ResourcesCompat.getFont(ctx,
                if (esActual) R.font.jakarta_bold else R.font.jakarta_regular)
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