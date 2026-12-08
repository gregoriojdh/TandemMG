package com.gregorio.tandemmg.model

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

/**
 * Un pedido tal como se guarda en la colección "pedidos" de Firestore.
 * Los nombres de los campos son IGUALES a los que escribe PedidoRepository.guardarPedido().
 */
data class Pedido(
    @DocumentId val id: String = "",
    val clienteId: String = "",
    val nombre: String = "",
    val telefono: String = "",
    val entrega: String = "",
    val direccion: String = "",
    val fechaDeseada: String = "",
    val productos: List<Map<String, Any?>> = emptyList(),
    val total: Double = 0.0,
    val estado: String = "Recibido",
    @ServerTimestamp val fecha: Date? = null
) {
    /** Los primeros 4 caracteres del id, para mostrar "#A7F3" */
    @get:Exclude val numeroCorto: String
        get() = id.take(4).uppercase()

    /** En qué paso va: 1 = Recibido, 2 = En preparación, 3 = Entregado */
    @get:Exclude val paso: Int
        get() = when {
            estado.contains("entreg", ignoreCase = true) -> 3
            estado.contains("prepar", ignoreCase = true) -> 2
            else -> 1
        }

    @get:Exclude val entregado: Boolean
        get() = paso == 3

    /** "Taza personalizada ×2" (el primer producto) */
    @get:Exclude val productoPrincipal: String
        get() {
            val p = productos.firstOrNull() ?: return "Pedido"
            val cantidad = (p["cantidad"] as? Number)?.toInt() ?: 1
            return "${p["nombre"] ?: "Producto"} ×$cantidad"
        }

    /** Cuántos productos distintos hay además del primero */
    @get:Exclude val productosExtra: Int
        get() = (productos.size - 1).coerceAtLeast(0)

    @get:Exclude val entregaTexto: String
        get() = if (entrega.contains("domicilio", ignoreCase = true)) "A domicilio" else "Punto de entrega"
}