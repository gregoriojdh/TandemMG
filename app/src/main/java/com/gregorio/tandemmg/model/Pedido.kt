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
    companion object {
        // Los 4 estados posibles (así se escriben en Firestore)
        const val RECIBIDO = "Recibido"
        const val PREPARACION = "En preparación"
        const val ENTREGADO = "Entregado"
        const val CANCELADO = "Cancelado"
    }

    /** Los primeros 4 caracteres del id, para mostrar "#A7F3" */
    @get:Exclude val numeroCorto: String
        get() = id.take(4).uppercase()

    @get:Exclude val cancelado: Boolean
        get() = estado.contains("cancel", ignoreCase = true)

    /** En qué paso va: 0 = Cancelado, 1 = Recibido, 2 = En preparación, 3 = Entregado */
    @get:Exclude val paso: Int
        get() = when {
            cancelado -> 0
            estado.contains("entreg", ignoreCase = true) -> 3
            estado.contains("prepar", ignoreCase = true) -> 2
            else -> 1
        }

    @get:Exclude val entregado: Boolean
        get() = paso == 3

    /** Terminado = ya no avanza (entregado o cancelado) */
    @get:Exclude val terminado: Boolean
        get() = entregado || cancelado

    /** Foto del primer producto (los pedidos viejos no la tienen: queda vacía) */
    @get:Exclude val imagenPrincipal: String
        get() = productos.firstOrNull()?.get("imagenUrl") as? String ?: ""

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