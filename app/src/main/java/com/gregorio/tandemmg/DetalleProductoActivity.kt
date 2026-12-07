package com.gregorio.tandemmg

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.gregorio.tandemmg.data.ProductoRepository
import com.gregorio.tandemmg.databinding.ActivityDetalleProductoBinding
import com.gregorio.tandemmg.model.Producto
import java.util.Locale

class DetalleProductoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetalleProductoBinding
    private val repository = ProductoRepository()

    private var producto: Producto? = null
    private var cantidad = 1
    private var colorSeleccionado = 0
    private var fotoCliente: Uri? = null
    private var esFavorito = false

    private val colores = listOf(
        "Blanca" to "#FFFFFF",
        "Rosa" to "#F4A3C6",
        "Lila" to "#C9B5E6",
        "Negra" to "#2A2140"
    )

    // Selector de fotos de Android: no necesita pedir permisos de galería
    private val selectorFoto =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                fotoCliente = uri
                binding.ivFotoCliente.isVisible = true
                Glide.with(this).load(uri).centerCrop().into(binding.ivFotoCliente)
                binding.tvSubirFoto.text = "Cambiar foto"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetalleProductoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val id = intent.getStringExtra(EXTRA_ID)
        if (id == null) {
            finish()
            return
        }

        configurarBotones()
        dibujarColores()
        cargarProducto(id)
    }

    private fun cargarProducto(id: String) {
        binding.progreso.isVisible = true
        repository.obtenerProducto(
            id,
            onResultado = { p ->
                binding.progreso.isVisible = false
                if (p == null) {
                    aviso("No se encontró el producto")
                    finish()
                } else {
                    producto = p
                    mostrarProducto(p)
                }
            },
            onError = { e ->
                binding.progreso.isVisible = false
                aviso("Error al cargar: ${e.message}")
                finish()
            }
        )
    }

    private fun mostrarProducto(p: Producto) {
        binding.tvCategoria.text = p.categoria
        binding.tvNombre.text = p.nombre
        binding.tvPrecio.text = formatearPrecio(p.precio)
        binding.tvDescripcion.text = p.descripcion
        Glide.with(this).load(p.imagenUrl).centerCrop().into(binding.ivFoto)
        actualizarTotal()
    }

    private fun configurarBotones() {
        binding.btnAtras.setOnClickListener { finish() }

        binding.btnFavorito.setOnClickListener {
            esFavorito = !esFavorito
            binding.btnFavorito.setImageResource(
                if (esFavorito) R.drawable.ic_favorito_lleno else R.drawable.ic_favorito
            )
        }

        binding.btnSubirFoto.setOnClickListener {
            selectorFoto.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        binding.btnMenos.setOnClickListener {
            if (cantidad > 1) {
                cantidad--
                actualizarTotal()
            }
        }
        binding.btnMas.setOnClickListener {
            if (cantidad < 20) {
                cantidad++
                actualizarTotal()
            }
        }

        binding.btnAgregarCarrito.setOnClickListener {
            val p = producto ?: return@setOnClickListener
            // En el siguiente paso esto se guarda en el carrito real
            aviso("${p.nombre} x$cantidad · ${colores[colorSeleccionado].first} agregado al carrito")
        }
    }

    /** Crea los 4 círculos de color desde el código, sin XML repetido */
    private fun dibujarColores() {
        val d = resources.displayMetrics.density
        val contenedor = binding.contenedorColores
        contenedor.removeAllViews()

        colores.forEachIndexed { index, (nombre, hex) ->
            val anillo = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt()).apply {
                    marginEnd = (8 * d).toInt()
                }
                contentDescription = "Color $nombre"
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (index == colorSeleccionado) {
                        setStroke((2 * d).toInt(), ContextCompat.getColor(context, R.color.tandem_ciruela))
                    }
                }
                setOnClickListener {
                    colorSeleccionado = index
                    binding.tvColor.text = "Color: $nombre"
                    dibujarColores()   // redibuja para mover el anillo de selección
                }
            }
            val circulo = View(this).apply {
                layoutParams = FrameLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt()).apply {
                    gravity = android.view.Gravity.CENTER
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(hex))
                    setStroke((1 * d).toInt(), ContextCompat.getColor(context, R.color.tandem_borde))
                }
            }
            anillo.addView(circulo)
            contenedor.addView(anillo)
        }
    }

    private fun actualizarTotal() {
        binding.tvCantidad.text = cantidad.toString()
        val precio = producto?.precio ?: 0.0
        binding.tvTotal.text = formatearPrecio(precio * cantidad)
    }

    private fun formatearPrecio(valor: Double): String =
        String.format(Locale("es", "MX"), "$%,.0f", valor)

    private fun aviso(texto: String) =
        Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_ID = "producto_id"
    }
}