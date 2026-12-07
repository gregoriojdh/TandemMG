package com.gregorio.tandemmg.data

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
            .orderBy("orden")                       // respeta el campo "orden"
            .get()
            .addOnSuccessListener { snapshot ->
                // Convierte cada documento en un objeto Producto
                onResultado(snapshot.toObjects(Producto::class.java))
            }
            .addOnFailureListener { e -> onError(e) }
    }
}