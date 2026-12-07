package com.gregorio.tandemmg

import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.gregorio.tandemmg.databinding.ActivityMainBinding
import com.gregorio.tandemmg.ui.InicioFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Solo la primera vez; al girar la pantalla Android restaura el Fragment solo
        if (savedInstanceState == null) mostrar(InicioFragment())
        marcar(binding.icInicio, binding.txtInicio)

        binding.navInicio.setOnClickListener {
            mostrar(InicioFragment())
            marcar(binding.icInicio, binding.txtInicio)
        }
        binding.navBuscar.setOnClickListener { proximamente("Buscar") }
        binding.navPedidos.setOnClickListener { proximamente("Pedidos") }
        binding.navPerfil.setOnClickListener { proximamente("Perfil") }
        binding.fabCarrito.setOnClickListener { proximamente("Carrito") }
    }

    private fun mostrar(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.contenedor, fragment)
            .commit()
    }

    /** Pinta de rosa la pestaña activa y de gris claro las demás */
    private fun marcar(icono: ImageView, texto: TextView) {
        val inactivo = ContextCompat.getColor(this, R.color.tandem_borde)
        val activo = ContextCompat.getColor(this, R.color.tandem_rosa)
        listOf(
            binding.icInicio to binding.txtInicio,
            binding.icBuscar to binding.txtBuscar,
            binding.icPedidos to binding.txtPedidos,
            binding.icPerfil to binding.txtPerfil
        ).forEach { (ic, tx) ->
            ic.setColorFilter(inactivo)
            tx.setTextColor(inactivo)
        }
        icono.setColorFilter(activo)
        texto.setTextColor(activo)
    }

    private fun proximamente(seccion: String) =
        Toast.makeText(this, "$seccion: próximamente", Toast.LENGTH_SHORT).show()
}