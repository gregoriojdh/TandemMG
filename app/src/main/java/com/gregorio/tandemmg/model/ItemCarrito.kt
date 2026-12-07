package com.gregorio.tandemmg.model

/**
 * Un producto dentro del carrito, con la personalización que eligió el cliente.
 * La "clave" junta producto + color + texto + foto: si el cliente agrega
 * exactamente lo mismo dos veces, se suma la cantidad en vez de duplicarlo.
 */
data class ItemCarrito(
    val clave: String,
    val productoId: String,
    val nombre: String,
    val imagenUrl: String,
    val precioUnitario: Double,   // precio base + extra del color
    val cantidad: Int,
    val color: String?,           // null si el producto no tiene colores
    val texto: String,
    val fotoUri: String?          // foto que subió el cliente (opcional)
) {
    val subtotal: Double
        get() = precioUnitario * cantidad
}