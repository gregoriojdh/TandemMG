package com.gregorio.tandemmg

import android.content.Intent

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.databinding.ActivityCarritoBinding
import com.gregorio.tandemmg.ui.CarritoAdapter
import java.util.Locale

class CarritoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCarritoBinding
    private lateinit var adapter: CarritoAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCarritoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = CarritoAdapter(
            onMas = { CarritoRepository.cambiarCantidad(it.clave, it.cantidad + 1) },
            onMenos = { CarritoRepository.cambiarCantidad(it.clave, it.cantidad - 1) },
            onEliminar = { CarritoRepository.eliminar(it.clave) }
        )
        binding.rvCarrito.layoutManager = LinearLayoutManager(this)
        binding.rvCarrito.adapter = adapter
        binding.rvCarrito.isNestedScrollingEnabled = false

        binding.btnAtras.setOnClickListener { finish() }
        binding.btnVerRegalos.setOnClickListener { finish() }

        // El aviso solo aparece si no hay sesión iniciada
        binding.avisoInvitado.isVisible = FirebaseAuth.getInstance().currentUser == null

        binding.btnContinuar.setOnClickListener {
            when {
                CarritoRepository.items.value.isNullOrEmpty() ->
                    aviso("Agrega al menos un producto")

                // Invitado: primero inicia sesión. El carrito se conserva.
                FirebaseAuth.getInstance().currentUser == null -> {
                    aviso("Inicia sesión para confirmar tu pedido")
                    startActivity(Intent(this, LoginActivity::class.java))
                }

                else -> startActivity(Intent(this, CheckoutActivity::class.java))
            }
        }

        // Cada vez que el carrito cambia, la pantalla se redibuja sola
        // Cada vez que el carrito cambia, la pantalla se redibuja sola
        // Cada vez que el carrito cambia, la pantalla se redibuja sola
        CarritoRepository.items.observe(this) { lista ->
            adapter.submitList(lista.toList())
            val vacio = lista.isEmpty()
            binding.vistaVacia.isVisible = vacio
            binding.resumen.isVisible = !vacio
            binding.barraInferior.isVisible = !vacio
            binding.avisoInvitado.isVisible = !vacio && FirebaseAuth.getInstance().currentUser == null

            val piezas = lista.sumOf { it.cantidad }
            binding.tvConteo.text = piezas.toString()

            // Subtotal (precio normal) → Descuento (promoción) → Total
            val descuento = CarritoRepository.ahorro()
            binding.tvSubtotal.text = formatear(lista.sumOf { it.subtotal })
            binding.filaDescuento.isVisible = descuento > 0
            binding.tvDescuento.text = "−" + formatear(descuento)
            binding.tvTotal.text = formatear(CarritoRepository.total())
        }
    }

    private fun formatear(valor: Double) = String.format(Locale("es", "MX"), "$%,.0f", valor)

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_SHORT).show()
}