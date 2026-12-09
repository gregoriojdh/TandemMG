package com.gregorio.tandemmg

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.gregorio.tandemmg.databinding.ActivityAdminProductoFormBinding
import com.gregorio.tandemmg.model.ColorOpcion
import com.gregorio.tandemmg.model.Producto
import java.io.ByteArrayOutputStream
import kotlin.concurrent.thread
import kotlin.math.max

/**
 * HU-11/12: agregar o editar un producto con foto, sin entrar a Firebase.
 * Sin EXTRA_ID → producto nuevo. Con EXTRA_ID → editar ese producto.
 */
class AdminProductoFormActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "producto_id"
        private const val LADO_MAXIMO = 800          // px del lado más largo
        private const val PESO_MAXIMO = 350_000      // bytes de la foto ya comprimida
    }

    private lateinit var binding: ActivityAdminProductoFormBinding
    private val db = FirebaseFirestore.getInstance()

    private var productoId: String? = null   // null = nuevo
    private var imagenActual = ""            // la que ya tenía (URL o Base64)
    private var imagenNueva: String? = null  // la que se eligió ahora (Base64)
    private var siguienteOrden = 1L

    // Selector de fotos de Android (no necesita permisos)
    private val selectorFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) procesarFoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminProductoFormBinding.inflate(layoutInflater)
        setContentView(binding.root)

        productoId = intent.getStringExtra(EXTRA_ID)
        val editando = productoId != null
        binding.tvTitulo.text = if (editando) "Editar producto" else "Nuevo producto"
        binding.btnEliminar.isVisible = editando

        binding.btnAtras.setOnClickListener { finish() }
        binding.cardFoto.setOnClickListener { elegirFoto() }
        binding.tvCambiarFoto.setOnClickListener { elegirFoto() }
        binding.btnGuardar.setOnClickListener { guardar() }
        binding.btnEliminar.setOnClickListener { confirmarEliminar() }

        cargarCategoriasYOrden()
        if (editando) cargarProducto(productoId!!)
    }

    private fun elegirFoto() {
        selectorFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    /** Categorías existentes para el menú, y el siguiente número de orden. */
    private fun cargarCategoriasYOrden() {
        db.collection("productos").get().addOnSuccessListener { resultado ->
            val productos = resultado.documents.mapNotNull {
                try { it.toObject(Producto::class.java) } catch (e: Exception) { null }
            }
            val categorias = productos.map { it.categoria }.filter { it.isNotBlank() }.distinct().sorted()
            binding.etCategoria.setAdapter(
                ArrayAdapter(this, android.R.layout.simple_list_item_1, categorias)
            )
            siguienteOrden = (productos.maxOfOrNull { it.orden } ?: 0L) + 1
            if (productoId == null) binding.etOrden.setText(siguienteOrden.toString())
        }
    }

    /** Llena el formulario con los datos del producto a editar. */
    private fun cargarProducto(id: String) {
        mostrarCargando(true)
        db.collection("productos").document(id).get()
            .addOnSuccessListener { doc ->
                mostrarCargando(false)
                val p = try { doc.toObject(Producto::class.java) } catch (e: Exception) { null }
                if (p == null) {
                    Toast.makeText(this, "No encontramos este producto", Toast.LENGTH_SHORT).show()
                    finish(); return@addOnSuccessListener
                }
                binding.etNombre.setText(p.nombre)
                binding.etCategoria.setText(p.categoria, false)
                binding.etPrecio.setText(if (p.precio % 1.0 == 0.0) p.precio.toLong().toString() else p.precio.toString())
                binding.etDescripcion.setText(p.descripcion)
                binding.etOrden.setText(p.orden.toString())
                binding.swActivo.isChecked = p.activo
                // Colores en texto: "Blanco:0, Negro:20"
                binding.etColores.setText(p.colores.joinToString(", ") {
                    if (p.promoCantidad > 0) {
                        binding.etPromoCantidad.setText(p.promoCantidad.toString())
                        binding.etPromoPrecio.setText(
                            if (p.promoPrecio % 1.0 == 0.0) p.promoPrecio.toLong().toString() else p.promoPrecio.toString())
                    }
                    "${it.nombre}:${if (it.extra % 1.0 == 0.0) it.extra.toLong() else it.extra}"
                })
                imagenActual = p.imagenUrl
                mostrarFoto(p.imagenUrl)
            }
            .addOnFailureListener {
                mostrarCargando(false)
                Toast.makeText(this, "No pudimos cargar el producto", Toast.LENGTH_LONG).show()
            }
    }

    private fun mostrarFoto(fuente: Any) {
        binding.avisoFoto.isVisible = false
        binding.tvCambiarFoto.isVisible = true
        Glide.with(binding.ivFoto).load(fuente).into(binding.ivFoto)
    }

    /**
     * Reduce la foto a 800 px, la endereza si salió girada, la comprime en JPEG
     * y la convierte en texto Base64 para guardarla en Firestore.
     * Se hace en un hilo aparte para que la pantalla no se congele.
     */
    private fun procesarFoto(uri: Uri) {
        mostrarCargando(true)
        thread {
            val resultado = try { comprimir(uri) } catch (e: Exception) { null }
            runOnUiThread {
                mostrarCargando(false)
                if (resultado == null) {
                    Toast.makeText(this, "No se pudo usar esa foto. Prueba con otra.", Toast.LENGTH_LONG).show()
                } else {
                    imagenNueva = resultado.first
                    mostrarFoto(resultado.second)
                }
            }
        }
    }

    /** Devuelve (texto Base64 listo para guardar, bitmap para la vista previa) */
    private fun comprimir(uri: Uri): Pair<String, Bitmap>? {
        // 1) Medir sin cargar toda la foto en memoria
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medidas) }
        var muestreo = 1
        while (max(medidas.outWidth, medidas.outHeight) / muestreo > LADO_MAXIMO * 2) muestreo *= 2

        // 2) Cargarla ya reducida
        var bmp = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestreo })
        } ?: return null

        // 3) Enderezarla si la cámara la guardó girada
        val giro = try {
            contentResolver.openInputStream(uri)?.use { entrada ->
                when (ExifInterface(entrada).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (e: Exception) { 0f }
        if (giro != 0f) {
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(giro) }, true)
        }

        // 4) Escalar al tamaño final
        val lado = max(bmp.width, bmp.height)
        if (lado > LADO_MAXIMO) {
            val escala = LADO_MAXIMO.toFloat() / lado
            bmp = Bitmap.createScaledBitmap(bmp, (bmp.width * escala).toInt(), (bmp.height * escala).toInt(), true)
        }

        // 5) Comprimir bajando la calidad hasta que pese menos de 350 KB
        var calidad = 85
        var bytes: ByteArray
        do {
            val salida = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
            bytes = salida.toByteArray()
            calidad -= 10
        } while (bytes.size > PESO_MAXIMO && calidad >= 35)

        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$base64" to bmp
    }

    /** "Blanco:0, Negro:20" → lista de ColorOpcion */
    private fun leerColores(texto: String): List<Map<String, Any>> =
        texto.split(",").mapNotNull { parte ->
            val pedazos = parte.split(":")
            val nombre = pedazos[0].trim().replaceFirstChar { it.uppercase() }
            if (nombre.isBlank()) return@mapNotNull null
            val extra = pedazos.getOrNull(1)?.trim()?.toDoubleOrNull() ?: 0.0
            mapOf("nombre" to nombre, "hex" to hexDeColor(nombre), "extra" to extra)
        }

    private fun hexDeColor(nombre: String): String = when (nombre.lowercase().trim()) {
        "blanco", "blanca" -> "#FFFFFF"
        "negro", "negra" -> "#1E1E1E"
        "rosa" -> "#F4A3C6"
        "rojo", "roja" -> "#C0392B"
        "azul" -> "#2E6FD8"
        "verde" -> "#2E8B60"
        "amarillo", "amarilla" -> "#F2C94C"
        "morado", "morada", "lila" -> "#6B4E8E"
        "gris" -> "#9E9E9E"
        "dorado", "dorada" -> "#C9A84C"
        "plateado", "plateada" -> "#C0C0C0"
        else -> "#CCCCCC"
    }

    private fun guardar() {
        val nombre = binding.etNombre.text.toString().trim()
        val categoria = binding.etCategoria.text.toString().trim()
        val precio = binding.etPrecio.text.toString().trim().toDoubleOrNull()
        val imagen = imagenNueva ?: imagenActual

        // Validaciones (mensaje en el mismo campo, como en Registro)
        binding.tilNombre.error = if (nombre.isEmpty()) "Escribe el nombre" else null
        binding.tilCategoria.error = if (categoria.isEmpty()) "Elige o escribe una categoría" else null
        binding.tilPrecio.error = if (precio == null || precio <= 0) "Precio inválido" else null
        if (nombre.isEmpty() || categoria.isEmpty() || precio == null || precio <= 0) return
        if (imagen.isBlank()) {
            Toast.makeText(this, "Agrega una foto del producto", Toast.LENGTH_SHORT).show()
            return
        }

        val datos = hashMapOf(
            "nombre" to nombre,
            "categoria" to categoria.replaceFirstChar { it.uppercase() },
            "precio" to precio,                                    // número, no texto
            "descripcion" to binding.etDescripcion.text.toString().trim(),
            "orden" to (binding.etOrden.text.toString().toLongOrNull() ?: siguienteOrden),
            "activo" to binding.swActivo.isChecked,
            "imagenUrl" to imagen,
            "colores" to leerColores(binding.etColores.text.toString()),
            "promoCantidad" to (binding.etPromoCantidad.text.toString().toLongOrNull() ?: 0L),
            "promoPrecio" to (binding.etPromoPrecio.text.toString().toDoubleOrNull() ?: 0.0)
        )

        mostrarCargando(true)
        val referencia = productoId?.let { db.collection("productos").document(it) }
            ?: db.collection("productos").document()   // id automático para el nuevo
        referencia.set(datos, SetOptions.merge())
            .addOnSuccessListener {
                mostrarCargando(false)
                Toast.makeText(this, if (productoId == null) "Producto agregado" else "Cambios guardados", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener {
                mostrarCargando(false)
                Toast.makeText(this, "No se pudo guardar. Revisa tu conexión.", Toast.LENGTH_LONG).show()
            }
    }

    private fun confirmarEliminar() {
        val id = productoId ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("Eliminar producto")
            .setMessage("Se borrará para siempre. Si solo quieres que no se vea, apaga \"Visible en el catálogo\".")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ ->
                mostrarCargando(true)
                db.collection("productos").document(id).delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Producto eliminado", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .addOnFailureListener {
                        mostrarCargando(false)
                        Toast.makeText(this, "No se pudo eliminar", Toast.LENGTH_LONG).show()
                    }
            }
            .show()
    }

    private fun mostrarCargando(si: Boolean) {
        binding.capaCargando.isVisible = si
    }
}