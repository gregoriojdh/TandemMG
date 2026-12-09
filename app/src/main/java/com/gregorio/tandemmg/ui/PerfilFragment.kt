package com.gregorio.tandemmg.ui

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
 */
class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private var _binding: FragmentPerfilBinding? = null
    private val binding get() = _binding!!

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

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

        // El panel se oculta hasta confirmar el rol en Firestore
        binding.filaAdmin.isVisible = false
        binding.divAdmin.isVisible = false

        if (usuario == null) {
            binding.tvNombre.text = "Hola, invitado"
            binding.tvCorreo.text = "Crea tu cuenta para pedir y seguir tus regalos"
            return
        }

        // Nombre provisional mientras llega el de Firestore
        val nombre = usuario.displayName?.takeIf { it.isNotBlank() }
            ?: usuario.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }
            ?: "Cliente"
        ponerNombre(nombre)
        binding.tvCorreo.text = usuario.email.orEmpty()

        cargarDatosExtra(usuario.uid, usuario.email.orEmpty())
    }

    private fun ponerNombre(nombre: String) {
        binding.tvNombre.text = nombre
        binding.tvInicial.text = nombre.first().uppercase()
    }

    /** Lee nombre, teléfono y rol de usuarios/{uid}, y cuenta sus pedidos. */
    private fun cargarDatosExtra(uid: String, correo: String) {
        db.collection("usuarios").document(uid).get()
            .addOnSuccessListener { doc ->
                if (_binding == null) return@addOnSuccessListener   // ya salió de la pantalla

                // Nombre real guardado en Firestore
                val nombreFirestore = doc.getString("nombre").orEmpty()
                if (nombreFirestore.isNotBlank()) {
                    ponerNombre(nombreFirestore)
                    sincronizarNombre(nombreFirestore)
                }

                val telefono = doc.getString("telefono").orEmpty()
                if (telefono.isNotBlank()) binding.tvCorreo.text = "$correo · $telefono"

                val rol = doc.getString("rol")
                binding.tvRol.text = when (rol) {
                    "admin", "administrador" -> "Administrador"
                    "socio" -> "Socio"
                    else -> "Cliente"
                }
                // La fila del panel solo aparece para el administrador
                val esAdmin = rol == "admin" || rol == "administrador"
                binding.filaAdmin.isVisible = esAdmin
                binding.divAdmin.isVisible = esAdmin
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