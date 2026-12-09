package com.gregorio.tandemmg

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.databinding.ActivityMainBinding
import com.gregorio.tandemmg.ui.BuscarFragment
import com.gregorio.tandemmg.ui.InicioFragment
import com.gregorio.tandemmg.ui.PedidosFragment
import com.gregorio.tandemmg.ui.PerfilFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Solo la primera vez; al girar la pantalla Android restaura el Fragment solo
        if (savedInstanceState == null) mostrar(InicioFragment())
        marcar(binding.icInicio, binding.txtInicio)

        binding.navInicio.setOnClickListener { irAInicio() }
        binding.navBuscar.setOnClickListener { irABuscar() }
        binding.navPedidos.setOnClickListener { irAPedidos() }
        binding.navPerfil.setOnClickListener {
            mostrar(PerfilFragment())
            marcar(binding.icPerfil, binding.txtPerfil)
        }

        binding.fabCarrito.setOnClickListener {
            startActivity(Intent(this, CarritoActivity::class.java))
        }

        // El número del botón central se actualiza solo cuando cambia el carrito
        CarritoRepository.totalPiezas.observe(this) { piezas ->
            binding.tvBadgeCarrito.isVisible = piezas > 0
            binding.tvBadgeCarrito.text = if (piezas > 9) "9+" else piezas.toString()
        }
    }

    // Al volver de Login, Registro o de otra app: cargamos los favoritos de la cuenta actual
    override fun onResume() {
        super.onResume()
        com.gregorio.tandemmg.data.FavoritosRepository.sincronizar()
    }

    /** La usa la barra de abajo y también Pedidos ("Ver catálogo") para regresar a Inicio */
    fun irAInicio() {
        mostrar(InicioFragment())
        marcar(binding.icInicio, binding.txtInicio)
    }

    /** La usa la barra de abajo y también la barra de búsqueda de Inicio */
    fun irABuscar() {
        mostrar(BuscarFragment())
        marcar(binding.icBuscar, binding.txtBuscar)
    }

    /** La usa la barra de abajo y también "Mis pedidos" en Perfil */
    fun irAPedidos() {
        mostrar(PedidosFragment())
        marcar(binding.icPedidos, binding.txtPedidos)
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
}