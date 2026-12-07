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
                }
                onResultado(productos)
            }
            .addOnFailureListener { e -> onError(e) }
    }

    companion object {
        private const val TAG = "ProductoRepository"
    }
}