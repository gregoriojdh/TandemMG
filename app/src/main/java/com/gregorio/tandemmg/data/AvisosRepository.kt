package com.gregorio.tandemmg.data

import android.content.Context
import com.gregorio.tandemmg.model.Pedido

/**
 * Recuerda, en el teléfono, el último estado que el cliente YA VIO de cada pedido.
 * Si en Firestore el estado cambió, ese aviso es "nuevo" y la campana muestra el puntito.
 */
object AvisosRepository {

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("avisos_vistos", Context.MODE_PRIVATE)

    /** Nuevo = el estado guardado no coincide con el estado actual del pedido */
    fun esNuevo(ctx: Context, pedido: Pedido): Boolean =
        prefs(ctx).getString(pedido.id, null) != pedido.estado

    fun hayNuevos(ctx: Context, pedidos: List<Pedido>): Boolean =
        pedidos.any { esNuevo(ctx, it) }

    /** Al abrir la pantalla de avisos: todo queda como visto */
    fun marcarVistos(ctx: Context, pedidos: List<Pedido>) {
        val editor = prefs(ctx).edit()
        pedidos.forEach { editor.putString(it.id, it.estado) }
        editor.apply()
    }
}