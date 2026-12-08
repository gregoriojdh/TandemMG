package com.gregorio.tandemmg.data

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.map
import com.gregorio.tandemmg.model.ItemCarrito

/**
 * El carrito de la app. Es un "object" (Singleton):
 * existe una sola instancia, compartida por todas las pantallas.
 * Con LiveData, cualquier pantalla que lo observe se actualiza sola.
 */
object CarritoRepository {

    private const val MAXIMO = 20

    private val _items = MutableLiveData<List<ItemCarrito>>(emptyList())
    val items: LiveData<List<ItemCarrito>> = _items

    /** Total de piezas, para el número del botón central */
    val totalPiezas: LiveData<Int> = _items.map { lista -> lista.sumOf { it.cantidad } }

    /**
     * Dos artículos son "el mismo" si coinciden producto, color, texto y foto.
     * No usamos la clave porque el catálogo y el detalle la arman distinto.
     */
    private fun esElMismo(a: ItemCarrito, b: ItemCarrito): Boolean =
        a.productoId == b.productoId &&
                a.color.orEmpty() == b.color.orEmpty() &&
                a.texto.trim() == b.texto.trim() &&
                a.fotoUri.orEmpty() == b.fotoUri.orEmpty()

    fun agregar(nuevo: ItemCarrito) {
        val lista = _items.value.orEmpty().toMutableList()
        val i = lista.indexOfFirst { esElMismo(it, nuevo) }
        if (i >= 0) {
            val suma = (lista[i].cantidad + nuevo.cantidad).coerceAtMost(MAXIMO)
            lista[i] = lista[i].copy(cantidad = suma)
        } else {
            lista.add(nuevo)
        }
        _items.value = lista
    }

    fun cambiarCantidad(clave: String, nuevaCantidad: Int) {
        if (nuevaCantidad < 1 || nuevaCantidad > MAXIMO) return
        _items.value = _items.value.orEmpty().map {
            if (it.clave == clave) it.copy(cantidad = nuevaCantidad) else it
        }
    }

    fun eliminar(clave: String) {
        _items.value = _items.value.orEmpty().filterNot { it.clave == clave }
    }

    fun total(): Double = _items.value.orEmpty().sumOf { it.subtotal }

    fun vaciar() {
        _items.value = emptyList()
    }
}