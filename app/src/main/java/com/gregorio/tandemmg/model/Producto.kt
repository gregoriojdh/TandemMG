package com.gregorio.tandemmg.model

import com.google.firebase.firestore.DocumentId

/**
 * Representa un producto del catálogo.
 * Cada propiedad se llama igual que su campo en Firestore,
 * así Firebase llena el objeto automáticamente con toObject().
 */
data class Producto(
    @DocumentId
    val id: String = "",          // el ID automático del documento
    val nombre: String = "",
    val categoria: String = "",
    val precio: Double = 0.0,     // "double" en Firestore
    val imagenUrl: String = "",
    val descripcion: String = "",
    val orden: Long = 0           // "int64" en Firestore
)