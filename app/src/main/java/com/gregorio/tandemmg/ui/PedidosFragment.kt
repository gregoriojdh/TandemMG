package com.gregorio.tandemmg.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.gregorio.tandemmg.DetallePedidoActivity
import com.gregorio.tandemmg.LoginActivity
import com.gregorio.tandemmg.MainActivity
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.FragmentPedidosBinding
import com.gregorio.tandemmg.model.Pedido
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** HU-09: el cliente ve sus pedidos y en qué paso va cada uno. */
class PedidosFragment : Fragment(R.layout.fragment_pedidos) {

    private var _binding: FragmentPedidosBinding? = null
    private val binding get() = _binding!!

    private val repositorio = PedidoRepository()
    private lateinit var adapter: PedidoAdapter
    private val mx = Locale("es", "MX")

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPedidosBinding.bind(view)

        adapter = PedidoAdapter { pedido ->
            val intent = Intent(requireContext(), DetallePedidoActivity::class.java)
            intent.putExtra(DetallePedidoActivity.EXTRA_ID, pedido.id)
            startActivity(intent)
        }
        binding.rvPedidos.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPedidos.adapter = adapter
    }

    // Se recarga cada vez que entras: si hiciste un pedido nuevo, ya aparece
    override fun onResume() {
        super.onResume()
        cargar()
    }

    private fun cargar() {
        val usuario = FirebaseAuth.getInstance().currentUser
        if (usuario == null) {
            mostrarVacio(invitado = true)
            return
        }
        binding.progreso.isVisible = true
        repositorio.obtenerPedidosDe(usuario.uid,
            onListo = { lista ->
                if (_binding == null) return@obtenerPedidosDe
                binding.progreso.isVisible = false
                if (lista.isEmpty()) mostrarVacio(invitado = false) else mostrarLista(lista)
            },
            onError = {
                if (_binding == null) return@obtenerPedidosDe
                binding.progreso.isVisible = false
                Toast.makeText(requireContext(), "No pudimos cargar tus pedidos. Revisa tu conexión.", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun mostrarLista(lista: List<Pedido>) {
        binding.estadoVacio.isVisible = false
        binding.rvPedidos.isVisible = true
        adapter.submitList(lista)

        val enCurso = lista.count { !it.terminado }
        binding.tvResumen.text =
            "${lista.size} pedido${if (lista.size != 1) "s" else ""} · $enCurso en curso"

        // Próxima entrega: la fechaDeseada más cercana (de hoy en adelante) de los pedidos en curso
        val hoy = inicioDeHoy()
        val proxima = lista.filter { !it.terminado }
            .mapNotNull { leerFecha(it.fechaDeseada) }
            .filter { !it.before(hoy) }
            .minOrNull()

        binding.cardProxima.isVisible = proxima != null
        if (proxima != null) {
            binding.tvProximaFecha.text = SimpleDateFormat("EEEE d 'de' MMMM", mx)
                .format(proxima).replaceFirstChar { it.uppercase() }
        }
        ajustarEspacioLista()
    }

    private fun mostrarVacio(invitado: Boolean) {
        binding.rvPedidos.isVisible = false
        binding.cardProxima.isVisible = false
        binding.estadoVacio.isVisible = true
        binding.tvResumen.text = "Sigue el estado de tus regalos"

        if (invitado) {
            binding.ivVacio.setImageResource(R.drawable.ic_candado)
            binding.tvVacioTitulo.text = "Inicia sesión para ver tus pedidos"
            binding.tvVacioMensaje.text = "Así guardamos tu historial y te avisamos cómo va."
            binding.btnVacio.text = "Iniciar sesión"
            binding.btnVacio.setOnClickListener {
                startActivity(Intent(requireContext(), LoginActivity::class.java))
            }
        } else {
            binding.ivVacio.setImageResource(R.drawable.ic_regalo)
            binding.tvVacioTitulo.text = "Aún no tienes pedidos"
            binding.tvVacioMensaje.text = "Elige un regalo del catálogo y aquí verás cómo va."
            binding.btnVacio.text = "Ver catálogo"
            binding.btnVacio.setOnClickListener { (activity as? MainActivity)?.irAInicio() }
        }
    }

    /** post{}: espera a que el encabezado esté dibujado para medir su altura real */
    private fun ajustarEspacioLista() {
        binding.encabezado.post {
            if (_binding == null) return@post
            binding.rvPedidos.setPadding(
                binding.rvPedidos.paddingLeft,
                binding.encabezado.height + dp(12),
                binding.rvPedidos.paddingRight,
                binding.rvPedidos.paddingBottom
            )
        }
    }

    /** La fecha deseada se guardó como texto; probamos los formatos más comunes. */
    private fun leerFecha(texto: String): Date? {
        val formatos = listOf("dd/MM/yyyy", "d/M/yyyy", "yyyy-MM-dd", "d 'de' MMMM 'de' yyyy", "EEEE d 'de' MMMM 'de' yyyy")
        for (f in formatos) {
            try {
                val sdf = SimpleDateFormat(f, mx).apply { isLenient = false }
                return sdf.parse(texto.trim()) ?: continue
            } catch (e: Exception) { /* probamos el siguiente formato */ }
        }
        return null
    }

    private fun inicioDeHoy(): Date = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.time

    private fun dp(valor: Int) = (valor * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}