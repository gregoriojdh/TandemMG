package com.gregorio.tandemmg

import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.firebase.auth.FirebaseAuth
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.ActivityCheckoutBinding
import com.gregorio.tandemmg.model.ItemCarrito
import java.util.Calendar
import java.util.Locale

class CheckoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCheckoutBinding
    private val pedidoRepository = PedidoRepository()

    private var entregaADomicilio = true
    private var fechaElegida: String? = null
    private var enviando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val usuario = FirebaseAuth.getInstance().currentUser
        val items = CarritoRepository.itemsConPrecioFinal()
        // Por seguridad: sin sesión o con carrito vacío no se puede estar aquí
        if (usuario == null || items.isEmpty()) {
            finish()
            return
        }

        binding.etNombre.setText(usuario.displayName ?: "")
        mostrarResumen(items)
        marcarEntrega(true)

        binding.btnAtras.setOnClickListener { finish() }
        binding.opcionDomicilio.setOnClickListener { marcarEntrega(true) }
        binding.opcionPunto.setOnClickListener { marcarEntrega(false) }
        binding.btnFecha.setOnClickListener { elegirFecha() }
        binding.btnEnviar.setOnClickListener { enviarPedido() }
    }

    private fun mostrarResumen(items: List<ItemCarrito>) {
        val piezas = items.sumOf { it.cantidad }
        binding.tvPiezas.text = if (piezas == 1) "1 producto" else "$piezas productos"
        // Subtotal (precio normal) → Descuento (promoción) → Total
        val total = CarritoRepository.total()
        val descuento = CarritoRepository.ahorro()
        binding.tvSubtotal.text = formatear(total + descuento)
        binding.filaDescuento.isVisible = descuento > 0
        binding.tvDescuento.text = "−" + formatear(descuento)
        binding.tvTotal.text = formatear(total)
    }

    private fun marcarEntrega(domicilio: Boolean) {
        entregaADomicilio = domicilio
        binding.rbDomicilio.isChecked = domicilio
        binding.rbPunto.isChecked = !domicilio
        binding.opcionDomicilio.setBackgroundResource(
            if (domicilio) R.drawable.bg_opcion_seleccionada else R.drawable.bg_opcion
        )
        binding.opcionPunto.setBackgroundResource(
            if (domicilio) R.drawable.bg_opcion else R.drawable.bg_opcion_seleccionada
        )
        binding.etDireccion.isVisible = domicilio   // la dirección solo se pide a domicilio
    }

    private fun elegirFecha() {
        val hoy = Calendar.getInstance()
        val dialogo = DatePickerDialog(this, { _, anio, mes, dia ->
            fechaElegida = String.format(Locale("es", "MX"), "%02d/%02d/%d", dia, mes + 1, anio)
            binding.tvFecha.text = fechaElegida
        }, hoy.get(Calendar.YEAR), hoy.get(Calendar.MONTH), hoy.get(Calendar.DAY_OF_MONTH))
        // No se puede pedir para antes de mañana: el regalo se hace a mano
        dialogo.datePicker.minDate = hoy.timeInMillis + 24L * 60 * 60 * 1000
        dialogo.show()
    }

    private fun enviarPedido() {
        if (enviando) return

        val nombre = binding.etNombre.text.toString().trim()
        val telefono = binding.etTelefono.text.toString().trim()
        val direccion = binding.etDireccion.text.toString().trim()

        // Validaciones antes de guardar
        if (nombre.isEmpty()) { binding.etNombre.error = "Escribe un nombre"; return }
        if (telefono.length != 10 || !telefono.all { it.isDigit() }) {
            binding.etTelefono.error = "Deben ser 10 dígitos"; return
        }
        if (entregaADomicilio && direccion.isEmpty()) {
            binding.etDireccion.error = "Escribe la dirección"; return
        }
        if (fechaElegida == null) { aviso("Elige la fecha en que lo necesitas"); return }

        val usuario = FirebaseAuth.getInstance().currentUser ?: return
        val items = CarritoRepository.itemsConPrecioFinal()   // precios ya con promoción
        val total = CarritoRepository.total()
        val ahorro = CarritoRepository.ahorro()
        val entrega = if (entregaADomicilio) "Envío a domicilio" else "Recoger en punto de entrega"

        enviando = true
        binding.tvEnviar.text = "Guardando pedido…"

        pedidoRepository.guardarPedido(
            clienteId = usuario.uid,
            nombre = nombre,
            correo = usuario.email ?: "",
            telefono = telefono,
            entrega = entrega,
            direccion = if (entregaADomicilio) direccion else "",
            fechaDeseada = fechaElegida!!,
            items = items,
            total = total,
            onListo = { idPedido ->
                val mensaje = armarMensaje(idPedido, nombre, telefono, entrega, direccion, items, total)
                CarritoRepository.vaciar()
                abrirWhatsApp(mensaje)
            },
            onError = { e ->
                enviando = false
                binding.tvEnviar.text = "Enviar pedido por WhatsApp"
                aviso("No se pudo guardar el pedido: ${e.message}")
            }
        )
    }

    /** Arma el mensaje prellenado que llega al WhatsApp de Tandem M&G */
    private fun armarMensaje(
        idPedido: String, nombre: String, telefono: String, entrega: String,
        direccion: String, items: List<ItemCarrito>, total: Double
    ): String {
        val sb = StringBuilder()
        sb.append("¡Hola, Tandem M&G! Quiero hacer este pedido:\n\n")
        items.forEach { item ->
            sb.append("• ${item.cantidad} x ${item.nombre}")
            item.color?.let { sb.append(" (${it})") }
            sb.append(" — ${formatear(item.subtotal)}\n")
            if (item.texto.isNotBlank()) sb.append("   Texto: \"${item.texto}\"\n")
            if (item.fotoUri != null) sb.append("   Lleva foto: te la envío por este chat\n")
        }
        val descuento = CarritoRepository.ahorro()
        if (descuento > 0) sb.append("\nDescuento por promoción: −${formatear(descuento)}")
        sb.append("\nTotal estimado: ${formatear(total)}\n")
        val ahorro = items.sumOf { it.cantidad * 0.0 }   // (no se usa: el ahorro va abajo)
        sb.append("Entrega: $entrega\n")
        if (direccion.isNotBlank() && entrega.startsWith("Envío")) sb.append("Dirección: $direccion\n")
        sb.append("Para el: $fechaElegida\n\n")
        sb.append("Nombre: $nombre\nTeléfono: $telefono\n")
        sb.append("Folio: ${idPedido.take(6).uppercase()}")
        return sb.toString()
    }

    private fun abrirWhatsApp(mensaje: String) {
        val url = "https://wa.me/$WHATSAPP_NEGOCIO?text=" + Uri.encode(mensaje)

        // Regresamos al Inicio para que, al volver de WhatsApp, el cliente esté en el catálogo
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            aviso("Pedido registrado. Envía el mensaje en WhatsApp para confirmarlo.")
        } catch (e: ActivityNotFoundException) {
            aviso("Tu pedido se guardó, pero no encontramos WhatsApp en este teléfono")
        }
        finish()
    }

    private fun formatear(valor: Double) = String.format(Locale("es", "MX"), "$%,.0f", valor)

    private fun aviso(texto: String) = Toast.makeText(this, texto, Toast.LENGTH_LONG).show()

    companion object {
        // Número de WhatsApp de Tandem M&G con lada de México (52)
        private const val WHATSAPP_NEGOCIO = "529612046972"
    }
}