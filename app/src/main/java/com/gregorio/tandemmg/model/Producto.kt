package com.gregorio.tandemmg.model

import com.google.firebase.firestore.DocumentId

data class Producto(
    @DocumentId val id: String = "",
    val nombre: String = "",
    val categoria: String = "",
    val precio: Double = 0.0,
    val imagenUrl: String = "",
    val descripcion: String = "",
    val orden: Long = 0,
    val colores: List<ColorOpcion> = emptyList(),
    val activo: Boolean = true      // false = oculto del catálogo (sin borrarlo)
)

data class ColorOpcion(
    val nombre: String = "",
    val hex: String = "#FFFFFF",
    val extra: Double = 0.0
)