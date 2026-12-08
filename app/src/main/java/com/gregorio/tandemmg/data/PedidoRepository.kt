package com.gregorio.tandemmg.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.model.ItemCarrito

/**
 * Guarda los pedidos en la colección "pedidos" de Firestore.
 * Así el administrador puede verlos y cambiar su estado después (HU-13).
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
            "estado" to "Recibido",
            "fecha" to FieldValue.serverTimestamp()   // la hora la pone el servidor
        )
        db.collection("pedidos")
            .add(pedido)
            .addOnSuccessListener { ref -> onListo(ref.id) }
            .addOnFailureListener { e -> onError(e) }
    }
}