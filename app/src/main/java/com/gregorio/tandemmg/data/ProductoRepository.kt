package com.gregorio.tandemmg.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.model.Producto

/**
 * Única clase que habla con Firestore para leer productos.
 * Si mañana cambiamos de base de datos, solo se modifica este archivo.
 */
class ProductoRepository {

    private val db = FirebaseFirestore.getInstance()

    fun obtenerProductos(
        onResultado: (List<Producto>) -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("productos")
            .orderBy("orden")
            .get()
            .addOnSuccessListener { snapshot ->
                // Convertimos documento por documento.
                // Si uno tiene datos mal capturados, lo saltamos en vez de cerrar la app.
                val productos = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(Producto::class.java)
                    } catch (e: Exception) {
                        Log.e(TAG, "Producto con datos inválidos (${doc.id}): ${e.message}")
                        null
                    }
                }.filter { it.activo }   // los productos ocultos por el admin no se muestran
                onResultado(productos)
            }
            .addOnFailureListener { e -> onError(e) }
    }

    /** Lee un solo producto por su ID (para la pantalla de detalle) */
    fun obtenerProducto(
        id: String,
        onResultado: (Producto?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("productos").document(id)
            .get()
            .addOnSuccessListener { doc ->
                val producto = try {
                    doc.toObject(Producto::class.java)
                } catch (e: Exception) {
                    Log.e(TAG, "Producto con datos inválidos ($id): ${e.message}")
                    null
                }
                onResultado(producto)
            }
            .addOnFailureListener { e -> onError(e) }
    }

    companion object {
        private const val TAG = "ProductoRepository"
    }
}