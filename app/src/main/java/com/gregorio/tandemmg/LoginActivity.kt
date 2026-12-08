package com.gregorio.tandemmg

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.gregorio.tandemmg.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val auth = FirebaseAuth.getInstance()
    private var contrasenaVisible = false

    // Si el cliente crea su cuenta desde aquí, al volver cerramos el Login también
    private val abrirRegistro =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
            if (resultado.resultCode == Activity.RESULT_OK) finish()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Si ya tiene sesión, no tiene nada que hacer aquí
        if (auth.currentUser != null) {
            finish()
            return
        }

        binding.btnAtras.setOnClickListener { finish() }
        binding.tvInvitado.setOnClickListener { finish() }
        binding.tvIrRegistro.setOnClickListener {
            abrirRegistro.launch(Intent(this, RegisterActivity::class.java))
        }
        binding.btnOjo.setOnClickListener { alternarContrasena() }
        binding.tvOlvide.setOnClickListener { recuperarContrasena() }
        binding.btnIniciar.setOnClickListener { iniciarSesion() }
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

    private fun iniciarSesion() {
        val correo = binding.etCorreo.text.toString().trim()
        val contrasena = binding.etContrasena.text.toString()

        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            binding.etCorreo.error = "Correo no válido"
            return
        }
        if (contrasena.isEmpty()) {
            binding.etContrasena.error = "Escribe tu contraseña"
            return
        }

        binding.btnIniciar.isEnabled = false
        binding.btnIniciar.text = "Iniciando sesión…"

        auth.signInWithEmailAndPassword(correo, contrasena)
            .addOnSuccessListener {
                aviso("¡Bienvenido de nuevo!")
                finish()   // regresa al carrito (o a donde venía), ya con sesión
            }
            .addOnFailureListener {
                binding.btnIniciar.isEnabled = true
                binding.btnIniciar.text = "Iniciar sesión"
                // Mensaje genérico: no revelamos si el correo existe o no
                aviso("Correo o contraseña incorrectos")
            }
    }

    /** HU-05: Firebase envía un enlace para crear una nueva contraseña */
    private fun recuperarContrasena() {
        val correo = binding.etCorreo.text.toString().trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            binding.etCorreo.error = "Escribe aquí tu correo y vuelve a tocar el enlace"
            binding.etCorreo.requestFocus()
            return
        }
        auth.sendPasswordResetEmail(correo)
            .addOnSuccessListener { aviso("Te enviamos un enlace a $correo para crear una nueva contraseña") }
            .addOnFailureListener { aviso("No pudimos enviar el enlace. Revisa el correo.") }
    }

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()
}