package com.gregorio.tandemmg

import android.content.Intent
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.model.ItemCarrito

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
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
import com.gregorio.tandemmg.model.ColorOpcion
import com.gregorio.tandemmg.model.Producto
import java.util.Locale

class DetalleProductoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetalleProductoBinding
    private val repository = ProductoRepository()

    private var producto: Producto? = null
    private var opcionesColor: List<ColorOpcion> = emptyList()   // vienen de Firestore
    private var colorSeleccionado = 0
    private var cantidad = 1
    private var fotoCliente: Uri? = null
    private var esFavorito = false

    // Selector de fotos de Android: no necesita pedir permisos de galería
    private val selectorFoto =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (e: SecurityException) {
                    // Algunos teléfonos no lo permiten; la foto sigue funcionando mientras la app esté abierta
                }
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

        binding.seccionColor.isVisible = false   // se muestra solo si el producto tiene colores
        configurarBotones()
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
        binding.tvDescripcion.text = p.descripcion

        // fitCenter: la foto se ve completa, sin recortes
        Glide.with(this).load(p.imagenUrl).fitCenter().into(binding.ivFoto)

        // Colores: solo si el producto los tiene en Firestore
        opcionesColor = p.colores
        colorSeleccionado = 0
        binding.seccionColor.isVisible = opcionesColor.isNotEmpty()
        if (opcionesColor.isNotEmpty()) dibujarColores()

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
            val color = opcionesColor.getOrNull(colorSeleccionado)?.nombre
            val texto = binding.etTexto.text.toString().trim()
            val foto = fotoCliente?.toString()

            CarritoRepository.agregar(
                ItemCarrito(
                    clave = "${p.id}|$color|$texto|$foto",
                    productoId = p.id,
                    nombre = p.nombre,
                    imagenUrl = p.imagenUrl,
                    precioUnitario = precioUnitario(),
                    cantidad = cantidad,
                    color = color,
                    texto = texto,
                    fotoUri = foto
                )
            )
            aviso("${p.nombre} agregado al carrito")
            finish()   // regresa al catálogo; el número del carrito ya subió
        }
    }

    /** Crea los círculos de color a partir de lo que dice Firestore */
    private fun dibujarColores() {
        val d = resources.displayMetrics.density
        val contenedor = binding.contenedorColores
        contenedor.removeAllViews()

        opcionesColor.forEachIndexed { index, opcion ->
            val anillo = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt()).apply {
                    marginEnd = (8 * d).toInt()
                }
                contentDescription = "Color ${opcion.nombre}"
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (index == colorSeleccionado) {
                        setStroke((2 * d).toInt(), ContextCompat.getColor(context, R.color.tandem_ciruela))
                    }
                }
                setOnClickListener {
                    colorSeleccionado = index
                    dibujarColores()     // mueve el anillo de selección
                    actualizarTotal()    // el precio puede cambiar (ej. taza negra)
                }
            }
            val circulo = View(this).apply {
                layoutParams = FrameLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt()).apply {
                    gravity = Gravity.CENTER
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(colorSeguro(opcion.hex))
                    setStroke((1 * d).toInt(), ContextCompat.getColor(context, R.color.tandem_borde))
                }
            }
            anillo.addView(circulo)
            contenedor.addView(anillo)
        }
    }

    /** Precio de una pieza: precio base + lo que aumenta el color elegido */
    private fun precioUnitario(): Double {
        val base = producto?.precio ?: 0.0
        val extra = opcionesColor.getOrNull(colorSeleccionado)?.extra ?: 0.0
        return base + extra
    }

    private fun actualizarTotal() {
        binding.tvCantidad.text = cantidad.toString()
        binding.tvPrecio.text = formatearPrecio(precioUnitario())
        binding.tvTotal.text = formatearPrecio(precioUnitario() * cantidad)

        opcionesColor.getOrNull(colorSeleccionado)?.let { opcion ->
            binding.tvColor.text = if (opcion.extra > 0) {
                "Color: ${opcion.nombre} (+${formatearPrecio(opcion.extra)})"
            } else {
                "Color: ${opcion.nombre}"
            }
        }
    }

    /** Si el hex de Firestore viene mal escrito, usa blanco en lugar de cerrar la app */
    private fun colorSeguro(hex: String): Int =
        try { Color.parseColor(hex) } catch (e: IllegalArgumentException) { Color.WHITE }

    private fun formatearPrecio(valor: Double): String =
        String.format(Locale("es", "MX"), "$%,.0f", valor)

    private fun aviso(texto: String) =
        Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_ID = "producto_id"
    }
}