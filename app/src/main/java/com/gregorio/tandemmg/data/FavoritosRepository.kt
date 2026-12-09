package com.gregorio.tandemmg.data

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Favoritos del cliente, guardados en Firestore dentro de usuarios/{uid} → "favoritos".
 * - Con sesión: se guardan en su cuenta (no se pierden al cerrar la app).
 * - Invitado: se guardan solo en memoria y al iniciar sesión se pasan a su cuenta.
 * - Al cerrar sesión: se limpian.
 * Sigue siendo un "object" con LiveData: todas las pantallas se actualizan solas.
 */
object FavoritosRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val _ids = MutableLiveData<Set<String>>(emptySet())
    val ids: LiveData<Set<String>> = _ids

    /** De quién son los favoritos que tenemos cargados ahora (null = invitado) */
    private var uidCargado: String? = null

    fun esFavorito(id: String): Boolean = _ids.value.orEmpty().contains(id)

    /**
     * Revisa si cambió la sesión y, si sí, carga los favoritos de la cuenta.
     * Se llama al volver a la app (MainActivity.onResume) y al cerrar sesión.
     */
    fun sincronizar() {
        val uid = auth.currentUser?.uid
        if (uid == uidCargado) return            // misma sesión: nada que hacer

        val deInvitado = if (uidCargado == null) _ids.value.orEmpty() else emptySet()
        uidCargado = uid

        if (uid == null) {                       // cerró sesión: limpiamos
            _ids.value = emptySet()
            return
        }

        db.collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                if (uidCargado != uid) return@addOnSuccessListener   // cambió otra vez la sesión
                @Suppress("UNCHECKED_CAST")
                val guardados = (doc.get("favoritos") as? List<String>).orEmpty().toSet()
                _ids.value = guardados + deInvitado

                // Los corazones que marcó como invitado se pasan a su cuenta
                if (deInvitado.isNotEmpty()) {
                    db.collection("usuarios").document(uid)
                        .update("favoritos", FieldValue.arrayUnion(*deInvitado.toTypedArray()))
                }
            }
    }

    /** Si ya era favorito lo quita; si no, lo agrega. Devuelve cómo quedó. */
    fun alternar(id: String): Boolean {
        val actual = _ids.value.orEmpty()
        val ahora = !actual.contains(id)
        _ids.value = if (ahora) actual + id else actual - id   // la pantalla cambia al instante

        // Con sesión: también se guarda en Firestore
        val uid = auth.currentUser?.uid ?: return ahora
        val cambio = if (ahora) FieldValue.arrayUnion(id) else FieldValue.arrayRemove(id)
        db.collection("usuarios").document(uid).update("favoritos", cambio)
        return ahora
    }
}