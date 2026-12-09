package com.gregorio.tandemmg.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.AdminActivity
import com.gregorio.tandemmg.FavoritosActivity
import com.gregorio.tandemmg.LoginActivity
import com.gregorio.tandemmg.MainActivity
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.RegisterActivity
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.data.FavoritosRepository
import com.gregorio.tandemmg.databinding.FragmentPerfilBinding

/**
 * Pantalla "Mi perfil". Tiene dos estados:
 *  - Invitado: botones para iniciar sesión o crear cuenta.
 *  - Con sesión: datos del cliente, contadores y cerrar sesión.
 *    Si el rol es "admin", además aparece el acceso al panel.
 *
 * Para que no "brinque" al abrir, guarda en el teléfono (caché) el último
 * nombre, teléfono y rol, los muestra al instante y luego los confirma con Firestore.
 */
class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private var _binding: FragmentPerfilBinding? = null
    private val binding get() = _binding!!

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val cache by lazy {
        requireContext().getSharedPreferences("perfil_cache", Context.MODE_PRIVATE)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPerfilBinding.bind(view)

        // Contadores en vivo (LiveData): se actualizan solos
        CarritoRepository.totalPiezas.observe(viewLifecycleOwner) {
            binding.tvNumCarrito.text = it.toString()
        }
        FavoritosRepository.ids.observe(viewLifecycleOwner) {
            binding.tvNumFavoritos.text = it.size.toString()
        }

        binding.btnIniciarSesion.setOnClickListener {
            startActivity(Intent(requireContext(), LoginActivity::class.java))
        }
        binding.btnCrearCuenta.setOnClickListener {
            startActivity(Intent(requireContext(), RegisterActivity::class.java))
        }
        binding.filaAdmin.setOnClickListener {
            startActivity(Intent(requireContext(), AdminActivity::class.java))
        }
        binding.filaPedidos.setOnClickListener {
            (activity as? MainActivity)?.irAPedidos()
        }
        binding.filaFavoritos.setOnClickListener {
            startActivity(Intent(requireContext(), FavoritosActivity::class.java))
        }
        binding.filaContacto.setOnClickListener { abrirWhatsApp() }
        binding.filaLegal.setOnClickListener { elegirDocumentoLegal() }
        binding.btnCerrarSesion.setOnClickListener { confirmarCierre() }
    }

    // onResume: al volver del Login/Registro, la pantalla se actualiza sola
    override fun onResume() {
        super.onResume()
        mostrarEstado()
    }

    private fun mostrarEstado() {
        val usuario = auth.currentUser
        val conSesion = usuario != null

        // Lo que solo ve el cliente con sesión
        binding.tvInicial.isVisible = conSesion
        binding.tvRol.isVisible = conSesion
        binding.cardContadores.isVisible = conSesion
        binding.filaPedidos.isVisible = conSesion
        binding.divPedidos.isVisible = conSesion
        binding.btnCerrarSesion.isVisible = conSesion

        // Lo que solo ve el invitado
        binding.ivAvatarInvitado.isVisible = !conSesion
        binding.cardAcceso.isVisible = !conSesion

        if (usuario == null) {
            binding.filaAdmin.isVisible = false
            binding.divAdmin.isVisible = false
            binding.tvNombre.text = "Hola, invitado"
            binding.tvCorreo.text = "Crea tu cuenta para pedir y seguir tus regalos"
            return
        }

        val correo = usuario.email.orEmpty()

        // 1) Al instante: lo que recordamos de la última vez (o lo básico de la cuenta)
        val nombreGuardado = cache.getString("${usuario.uid}_nombre", null)
        val nombre = nombreGuardado
            ?: usuario.displayName?.takeIf { it.isNotBlank() }
            ?: correo.substringBefore("@").replaceFirstChar { it.uppercase() }.ifBlank { "Cliente" }
        aplicarDatos(
            nombre = nombre,
            correo = correo,
            telefono = cache.getString("${usuario.uid}_telefono", "").orEmpty(),
            rol = cache.getString("${usuario.uid}_rol", "cliente")
        )

        // 2) Después: confirmamos con Firestore (por si algo cambió)
        cargarDatosExtra(usuario.uid, correo)
    }

    /** Pinta nombre, correo/teléfono, etiqueta de rol y fila del panel. */
    private fun aplicarDatos(nombre: String, correo: String, telefono: String, rol: String?) {
        binding.tvNombre.text = nombre
        binding.tvInicial.text = nombre.first().uppercase()
        binding.tvCorreo.text = if (telefono.isNotBlank()) "$correo · $telefono" else correo

        binding.tvRol.text = when (rol) {
            "admin", "administrador" -> "Administrador"
            "socio" -> "Socio"
            else -> "Cliente"
        }
        val esAdmin = rol == "admin" || rol == "administrador"
        binding.filaAdmin.isVisible = esAdmin
        binding.divAdmin.isVisible = esAdmin
    }

    /** Lee nombre, teléfono y rol de usuarios/{uid}, los guarda en caché y cuenta sus pedidos. */
    private fun cargarDatosExtra(uid: String, correo: String) {
        db.collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                if (_binding == null || !doc.exists()) return@addOnSuccessListener

                val nombre = doc.getString("nombre").orEmpty()
                    .ifBlank { binding.tvNombre.text.toString() }
                val telefono = doc.getString("telefono").orEmpty()
                val rol = doc.getString("rol") ?: "cliente"

                aplicarDatos(nombre, correo, telefono, rol)

                // Guardamos para que la próxima vez salga al instante
                cache.edit()
                    .putString("${uid}_nombre", nombre)
                    .putString("${uid}_telefono", telefono)
                    .putString("${uid}_rol", rol)
                    .apply()

                sincronizarNombre(nombre)
            }

        db.collection("pedidos").whereEqualTo("clienteId", uid).get()
            .addOnSuccessListener { resultado ->
                if (_binding == null) return@addOnSuccessListener
                binding.tvNumPedidos.text = resultado.size().toString()
            }
    }

    /**
     * Si la cuenta no tiene nombre en el inicio de sesión (cuentas viejas),
     * le copiamos el de Firestore. Así el saludo de Inicio también lo muestra.
     */
    private fun sincronizarNombre(nombre: String) {
        val usuario = auth.currentUser ?: return
        if (usuario.displayName == nombre) return
        usuario.updateProfile(userProfileChangeRequest { displayName = nombre })
    }

    private fun confirmarCierre() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Cerrar sesión")
            .setMessage("¿Seguro que quieres salir de tu cuenta?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salir") { _, _ ->
                auth.signOut()
                FavoritosRepository.sincronizar()   // limpia los corazones de esta cuenta
                aviso("Sesión cerrada")
                mostrarEstado()
            }
            .show()
    }

    private fun abrirWhatsApp() {
        val mensaje = Uri.encode("Hola Tandem M&G, tengo una duda.")
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/529612046972?text=$mensaje")))
    }

    private fun elegirDocumentoLegal() {
        val opciones = arrayOf("Aviso de privacidad", "Términos y condiciones")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Documentos legales")
            .setItems(opciones) { _, i ->
                val url = if (i == 0) "https://tandemmg-1cc8a.web.app/privacidad.html"
                else "https://tandemmg-1cc8a.web.app/terminos.html"
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
            .show()
    }

    private fun aviso(texto: String) =
        Toast.makeText(requireContext(), texto, Toast.LENGTH_SHORT).show()

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}