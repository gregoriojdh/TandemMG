package com.gregorio.tandemmg.model

import com.google.firebase.firestore.DocumentId

/**
 * Representa un producto del catálogo.
 * Cada propiedad se llama igual que su campo en Firestore,
 * así Firebase llena el objeto automáticamente con toObject().
 */
data class Producto(
    @DocumentId
    val id: String = "",
    val nombre: String = "",
    val categoria: String = "",
    val precio: Double = 0.0,
    val imagenUrl: String = "",
    val descripcion: String = "",
    val orden: Long = 0,
    val colores: List<ColorOpcion> = emptyList()   // vacía = el producto no tiene colores
)

/** Una opción de color de un producto (ej. Taza negra con $20 extra) */
data class ColorOpcion(
    val nombre: String = "",
    val hex: String = "#FFFFFF",
    val extra: Double = 0.0
)