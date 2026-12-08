package com.gregorio.tandemmg

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.gregorio.tandemmg.databinding.ActivityRegisterBinding

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private var contrasenaVisible = false
    private var creando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnAtras.setOnClickListener { finish() }
        binding.tvIrLogin.setOnClickListener { finish() }   // regresa al Login
        binding.btnOjo.setOnClickListener { alternarContrasena() }
        binding.tvVerAviso.setOnClickListener { abrirEnlace(URL_AVISO) }
        binding.tvVerTerminos.setOnClickListener { abrirEnlace(URL_TERMINOS) }

        // Cada vez que algo cambia, revisamos si ya se puede crear la cuenta
        binding.etNombre.doAfterTextChanged { validar() }
        binding.etCorreo.doAfterTextChanged { validar() }
        binding.etTelefono.doAfterTextChanged { validar() }
        binding.etContrasena.doAfterTextChanged { validar() }
        binding.cbAcepto.setOnCheckedChangeListener { _, _ -> validar() }

        binding.btnCrear.setOnClickListener { crearCuenta() }
        validar()
    }

    /** Palomea los requisitos y activa el botón solo cuando todo está bien */
    private fun validar() {
        val c = binding.etContrasena.text.toString()
        val largo = c.length in 8..20
        val mayuscula = c.any { it.isUpperCase() }
        val numero = c.any { it.isDigit() }
        val especial = c.any { !it.isLetterOrDigit() && !it.isWhitespace() }

        pintar(binding.icLargo, binding.tvLargo, largo)
        pintar(binding.icMayuscula, binding.tvMayuscula, mayuscula)
        pintar(binding.icNumero, binding.tvNumero, numero)
        pintar(binding.icEspecial, binding.tvEspecial, especial)

        val nombreOk = binding.etNombre.text.toString().isNotBlank()
        val correoOk = Patterns.EMAIL_ADDRESS.matcher(binding.etCorreo.text.toString().trim()).matches()
        val telefono = binding.etTelefono.text.toString()
        val telefonoOk = telefono.length == 10 && telefono.all { it.isDigit() }

        binding.btnCrear.isEnabled = !creando && nombreOk && correoOk && telefonoOk &&
                largo && mayuscula && numero && especial && binding.cbAcepto.isChecked
    }

    private fun pintar(icono: ImageView, texto: TextView, cumple: Boolean) {
        icono.setImageResource(if (cumple) R.drawable.ic_check_circulo else R.drawable.ic_circulo_vacio)
        texto.setTextColor(ContextCompat.getColor(this,
            if (cumple) R.color.tandem_ciruela else R.color.tandem_texto_suave))
    }

    private fun alternarContrasena() {
        contrasenaVisible = !contrasenaVisible
        binding.etContrasena.inputType = if (contrasenaVisible) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        binding.etContrasena.setSelection(binding.etContrasena.text.length)
        binding.btnOjo.setImageResource(if (contrasenaVisible) R.drawable.ic_ojo_cerrado else R.drawable.ic_ojo)
    }

    private fun crearCuenta() {
        val nombre = binding.etNombre.text.toString().trim()
        val correo = binding.etCorreo.text.toString().trim()
        val telefono = binding.etTelefono.text.toString().trim()
        val contrasena = binding.etContrasena.text.toString()

        creando = true
        validar()
        binding.btnCrear.text = "Creando cuenta…"

        auth.createUserWithEmailAndPassword(correo, contrasena)
            .addOnSuccessListener { resultado ->
                val usuario = resultado.user ?: return@addOnSuccessListener

                // 1) Guardamos el nombre en la cuenta (lo usan el saludo y el checkout)
                usuario.updateProfile(userProfileChangeRequest { displayName = nombre })

                // 2) Guardamos sus datos en Firestore con el rol "cliente" (HU-03)
                val datos = hashMapOf(
                    "nombre" to nombre,
                    "correo" to correo,
                    "telefono" to telefono,
                    "rol" to "cliente",
                    "aceptoAviso" to FieldValue.serverTimestamp(),
                    "creado" to FieldValue.serverTimestamp()
                )
                db.collection("usuarios").document(usuario.uid).set(datos)
                    .addOnCompleteListener {
                        aviso("¡Cuenta creada! Bienvenido, $nombre")
                        setResult(Activity.RESULT_OK)   // avisa al Login que también se cierre
                        finish()
                    }
            }
            .addOnFailureListener { e ->
                creando = false
                binding.btnCrear.text = "Crear cuenta"
                validar()
                if (e is FirebaseAuthUserCollisionException) {
                    binding.etCorreo.error = "Este correo ya está registrado"
                } else {
                    aviso("No se pudo crear la cuenta: ${e.message}")
                }
            }
    }

    private fun abrirEnlace(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            aviso("No se pudo abrir el enlace")
        }
    }

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()

    companion object {
        // Se publican en Firebase Hosting (HU-18)
        private const val URL_AVISO = "https://tandemmg-1cc8a.web.app/privacidad.html"
        private const val URL_TERMINOS = "https://tandemmg-1cc8a.web.app/terminos.html"
    }
}