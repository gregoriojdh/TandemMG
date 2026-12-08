package com.gregorio.tandemmg.data

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/**
 * Favoritos del cliente. Igual que el carrito: un "object" (Singleton)
 * compartido por todas las pantallas. Por ahora vive en memoria
 * (se borra al cerrar la app); después lo pasamos a Firestore.
 */
object FavoritosRepository {

    private val _ids = MutableLiveData<Set<String>>(emptySet())
    val ids: LiveData<Set<String>> = _ids

    fun esFavorito(id: String): Boolean = _ids.value.orEmpty().contains(id)

    /** Si ya era favorito lo quita; si no, lo agrega. Devuelve cómo quedó. */
    fun alternar(id: String): Boolean {
        val actual = _ids.value.orEmpty()
        val ahora = !actual.contains(id)
        _ids.value = if (ahora) actual + id else actual - id
        return ahora
    }
}