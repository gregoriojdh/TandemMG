package com.gregorio.tandemmg.data

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.map
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.model.ItemCarrito
import java.util.Locale

/**
 * El carrito de la app. Es un "object" (Singleton):
 * existe una sola instancia, compartida por todas las pantallas.
 * Con LiveData, cualquier pantalla que lo observe se actualiza sola.
 *
 * Promociones por cantidad: si un producto tiene "a partir de N piezas, $X c/u",
 * se cuentan TODAS sus piezas del carrito (aunque estén en filas distintas).
 */
object CarritoRepository {

    private const val MAXIMO = 20

    private val _items = MutableLiveData<List<ItemCarrito>>(emptyList())
    val items: LiveData<List<ItemCarrito>> = _items

    /** Total de piezas, para el número del botón central */
    val totalPiezas: LiveData<Int> = _items.map { lista -> lista.sumOf { it.cantidad } }

    // ---------- Promociones ----------

    private data class Promo(val cantidad: Int, val precio: Double, val precioBase: Double)

    /** productoId → su promoción (null = ya revisado y no tiene) */
    private val promos = mutableMapOf<String, Promo?>()

    /** La primera vez que entra un producto, revisamos en Firestore si tiene promoción. */
    private fun consultarPromo(productoId: String) {
        if (promos.containsKey(productoId)) return
        promos[productoId] = null
        FirebaseFirestore.getInstance().collection("productos").document(productoId).get()
            .addOnSuccessListener { doc ->
                val cantidad = doc.getLong("promoCantidad")?.toInt() ?: 0
                val precio = doc.getDouble("promoPrecio") ?: 0.0
                val base = doc.getDouble("precio") ?: 0.0
                if (cantidad > 1 && precio > 0) {
                    promos[productoId] = Promo(cantidad, precio, base)
                    _items.value = _items.value   // avisamos a las pantallas para que recalculen
                }
            }
            .addOnFailureListener { promos.remove(productoId) }   // se reintenta la próxima vez
    }

    /** Cuántas piezas hay de ese producto en TODO el carrito */
    private fun piezasDe(productoId: String): Int =
        _items.value.orEmpty().filter { it.productoId == productoId }.sumOf { it.cantidad }

    fun promoAplicada(item: ItemCarrito): Boolean {
        val promo = promos[item.productoId] ?: return false
        return piezasDe(item.productoId) >= promo.cantidad
    }

    /** "2 o más a $30 c/u" (o null si el producto no tiene promoción) */
    fun textoPromo(item: ItemCarrito): String? = promos[item.productoId]?.let {
        "${it.cantidad} o más a ${String.format(Locale("es", "MX"), "$%,.0f", it.precio)} c/u"
    }

    /** Precio por pieza real: el de promoción (más el extra del color) si aplica */
    fun precioEfectivo(item: ItemCarrito): Double {
        val promo = promos[item.productoId]
        if (promo == null || !promoAplicada(item)) return item.precioUnitario
        val extraColor = (item.precioUnitario - promo.precioBase).coerceAtLeast(0.0)
        return promo.precio + extraColor
    }

    fun subtotalDe(item: ItemCarrito): Double = precioEfectivo(item) * item.cantidad

    /** Lo que se ahorra el cliente gracias a las promociones */
    fun ahorro(): Double = _items.value.orEmpty().sumOf { it.subtotal } - total()

    /** Copia del carrito con el precio final ya aplicado (para guardar el pedido) */
    fun itemsConPrecioFinal(): List<ItemCarrito> =
        _items.value.orEmpty().map { it.copy(precioUnitario = precioEfectivo(it)) }

    // ---------- Operaciones del carrito ----------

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
        consultarPromo(nuevo.productoId)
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

    /** Total a pagar, ya con promociones */
    fun total(): Double = _items.value.orEmpty().sumOf { subtotalDe(it) }

    fun vaciar() {
        _items.value = emptyList()
    }
}