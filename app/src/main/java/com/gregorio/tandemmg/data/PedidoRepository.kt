package com.gregorio.tandemmg.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.model.ItemCarrito
import com.gregorio.tandemmg.model.Pedido

/**
 * Guarda y lee los pedidos de la colección "pedidos" de Firestore.
 * El panel de administrador usa obtenerTodos() y cambiarEstado() (HU-13).
 */
class PedidoRepository {

    private val db = FirebaseFirestore.getInstance()

    fun guardarPedido(
        clienteId: String,
        nombre: String,
        correo: String,
        telefono: String,
        entrega: String,
        direccion: String,
        fechaDeseada: String,
        items: List<ItemCarrito>,
        total: Double,
        onListo: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        val productos = items.map {
            mapOf(
                "productoId" to it.productoId,
                "nombre" to it.nombre,
                "imagenUrl" to it.imagenUrl,          // NUEVO: para mostrar la foto en Pedidos
                "cantidad" to it.cantidad,
                "precioUnitario" to it.precioUnitario,
                "color" to it.color,
                "texto" to it.texto,
                "conFoto" to (it.fotoUri != null)
            )
        }
        val pedido = hashMapOf(
            "clienteId" to clienteId,
            "nombre" to nombre,
            "correo" to correo,
            "telefono" to telefono,
            "entrega" to entrega,
            "direccion" to direccion,
            "fechaDeseada" to fechaDeseada,
            "productos" to productos,
            "total" to total,
            "estado" to Pedido.RECIBIDO,
            "fecha" to FieldValue.serverTimestamp()   // la hora la pone el servidor
        )
        db.collection("pedidos")
            .add(pedido)
            .addOnSuccessListener { ref -> onListo(ref.id) }
            .addOnFailureListener { e -> onError(e) }
    }

    /**
     * Pedidos de un cliente (HU-09). Ordenamos en la app y no con orderBy(),
     * porque whereEqualTo + orderBy obligaría a crear un índice en Firestore.
     */
    fun obtenerPedidosDe(
        clienteId: String,
        onListo: (List<Pedido>) -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("pedidos")
            .whereEqualTo("clienteId", clienteId)
            .get()
            .addOnSuccessListener { resultado -> onListo(convertir(resultado.documents)) }
            .addOnFailureListener { e -> onError(e) }
    }

    /** TODOS los pedidos (solo el administrador; las reglas de seguridad lo exigen). */
    fun obtenerTodos(
        onListo: (List<Pedido>) -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("pedidos")
            .get()
            .addOnSuccessListener { resultado -> onListo(convertir(resultado.documents)) }
            .addOnFailureListener { e -> onError(e) }
    }

    /** Un solo pedido por su id (pantalla de detalle). */
    fun obtenerPedido(
        id: String,
        onListo: (Pedido?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("pedidos").document(id)
            .get()
            .addOnSuccessListener { doc ->
                val pedido = try { doc.toObject(Pedido::class.java) } catch (e: Exception) { null }
                onListo(pedido)
            }
            .addOnFailureListener { e -> onError(e) }
    }

    /** El administrador cambia el estado: Recibido → En preparación → Entregado (o Cancelado). */
    fun cambiarEstado(
        id: String,
        nuevoEstado: String,
        onListo: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        db.collection("pedidos").document(id)
            .update(
                mapOf(
                    "estado" to nuevoEstado,
                    "actualizado" to FieldValue.serverTimestamp()
                )
            )
            .addOnSuccessListener { onListo() }
            .addOnFailureListener { e -> onError(e) }
    }

    /** Convierte documentos en Pedidos, salta los dañados y ordena del más nuevo al más viejo. */
    private fun convertir(docs: List<com.google.firebase.firestore.DocumentSnapshot>): List<Pedido> =
        docs.mapNotNull { doc ->
            try { doc.toObject(Pedido::class.java) } catch (e: Exception) { null }
        }.sortedByDescending { it.fecha?.time ?: Long.MAX_VALUE }
}