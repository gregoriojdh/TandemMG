package com.gregorio.tandemmg

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.load.resource.bitmap.RoundedCorners
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.databinding.ActivityAdminProductosBinding
import com.gregorio.tandemmg.databinding.ItemAdminProductoBinding
import com.gregorio.tandemmg.model.Producto
import java.util.Locale

/** HU-11/12: el administrador ve todos los productos (también los ocultos) y entra a editarlos. */
class AdminProductosActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminProductosBinding
    private lateinit var adapter: AdminProductoAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminProductosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }
        binding.btnNuevo.setOnClickListener { abrirFormulario(null) }

        adapter = AdminProductoAdapter { abrirFormulario(it.id) }
        binding.rvProductos.layoutManager = LinearLayoutManager(this)
        binding.rvProductos.adapter = adapter
    }

    // Al volver del formulario, la lista se recarga con los cambios
    override fun onResume() {
        super.onResume()
        cargar()
    }

    private fun cargar() {
        binding.progreso.isVisible = true
        FirebaseFirestore.getInstance().collection("productos").get()
            .addOnSuccessListener { resultado ->
                binding.progreso.isVisible = false
                val lista = resultado.documents.mapNotNull { doc ->
                    try { doc.toObject(Producto::class.java) } catch (e: Exception) { null }
                }.sortedBy { it.orden }
                adapter.submitList(lista)
                val ocultos = lista.count { !it.activo }
                binding.tvResumen.text = "${lista.size} productos" +
                        if (ocultos > 0) " · $ocultos oculto${if (ocultos > 1) "s" else ""}" else ""
            }
            .addOnFailureListener {
                binding.progreso.isVisible = false
                Toast.makeText(this, "No pudimos cargar los productos", Toast.LENGTH_LONG).show()
            }
    }

    /** id = null → producto nuevo; id = "..." → editar ese producto */
    /** id = null → producto nuevo; id = "..." → editar ese producto */
    private fun abrirFormulario(id: String?) {
        val intent = Intent(this, AdminProductoFormActivity::class.java)
        if (id != null) intent.putExtra(AdminProductoFormActivity.EXTRA_ID, id)
        startActivity(intent)
    }

    // ---------- Adapter ----------

    private class AdminProductoAdapter(
        private val onClick: (Producto) -> Unit
    ) : ListAdapter<Producto, AdminProductoAdapter.VH>(DIFF) {

        class VH(val b: ItemAdminProductoBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(ItemAdminProductoBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val p = getItem(position)
            val b = holder.b
            val radio = (12 * b.root.resources.displayMetrics.density).toInt()

            b.tvNombre.text = p.nombre
            b.tvDetalle.text = "${p.categoria} · " +
                    String.format(Locale("es", "MX"), "$%,.0f", p.precio)
            b.tvOculto.isVisible = !p.activo
            b.root.alpha = if (p.activo) 1f else 0.6f   // los ocultos se ven más tenues

            Glide.with(b.ivFoto)
                .load(p.imagenUrl)
                .transform(CenterCrop(), RoundedCorners(radio))
                .placeholder(R.drawable.ic_imagen)
                .error(R.drawable.ic_imagen)
                .into(b.ivFoto)

            b.root.setOnClickListener { onClick(p) }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<Producto>() {
                override fun areItemsTheSame(a: Producto, b: Producto) = a.id == b.id
                override fun areContentsTheSame(a: Producto, b: Producto) = a == b
            }
        }
    }
}