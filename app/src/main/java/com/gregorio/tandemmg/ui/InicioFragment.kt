package com.gregorio.tandemmg.ui

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.chip.Chip
import com.google.firebase.auth.FirebaseAuth
import com.gregorio.tandemmg.DetalleProductoActivity
import com.gregorio.tandemmg.MainActivity
import com.gregorio.tandemmg.NotificacionesActivity
import com.gregorio.tandemmg.R
import com.gregorio.tandemmg.data.AvisosRepository
import com.gregorio.tandemmg.data.CarritoRepository
import com.gregorio.tandemmg.data.PedidoRepository
import com.gregorio.tandemmg.databinding.FragmentInicioBinding
import com.gregorio.tandemmg.model.ItemCarrito
import com.gregorio.tandemmg.model.Producto
import com.gregorio.tandemmg.viewmodel.CatalogoViewModel

class InicioFragment : Fragment(R.layout.fragment_inicio) {

    private var _binding: FragmentInicioBinding? = null
    private val binding get() = _binding!!

    // activityViewModels: el mismo ViewModel lo compartirán Inicio y Buscar
    private val viewModel: CatalogoViewModel by activityViewModels()
    private lateinit var adapter: ProductoAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentInicioBinding.bind(view)

        configurarSaludo()
        configurarLista()
        observarViewModel()

        binding.btnEmpezar.setOnClickListener {
            binding.scroll.smoothScrollTo(0, binding.encabezadoProductos.top)
        }
        binding.tvVerTodo.setOnClickListener { viewModel.filtrar(CatalogoViewModel.TODOS) }
        binding.barraBusqueda.setOnClickListener { (activity as? MainActivity)?.irABuscar() }
        binding.tvError.setOnClickListener { viewModel.cargarProductos() }

        // Campana: abre la pantalla de avisos
        binding.btnNotificaciones.setOnClickListener {
            startActivity(Intent(requireContext(), NotificacionesActivity::class.java))
        }
    }

    private fun configurarSaludo() {
        val usuario = FirebaseAuth.getInstance().currentUser
        val nombre = usuario?.displayName?.takeIf { it.isNotBlank() }
            ?: usuario?.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() }
            ?: "Invitado"
        binding.tvSaludo.text = nombre
    }

    /**
     * Prende el puntito rosa si algún pedido cambió de estado
     * desde la última vez que el cliente abrió los avisos.
     */
    private fun revisarAvisos() {
        val usuario = FirebaseAuth.getInstance().currentUser
        if (usuario == null) {
            binding.puntoNotificaciones.isVisible = false
            return
        }
        PedidoRepository().obtenerPedidosDe(usuario.uid,
            onListo = { pedidos ->
                if (_binding == null) return@obtenerPedidosDe   // ya salió de la pantalla
                binding.puntoNotificaciones.isVisible =
                    AvisosRepository.hayNuevos(requireContext(), pedidos)
            },
            onError = { /* sin conexión: dejamos el puntito como estaba */ }
        )
    }

    private fun configurarLista() {
        adapter = ProductoAdapter(
            onClick = { producto -> abrirDetalle(producto) },
            onAgregar = { producto -> agregarRapido(producto) },
            onFavorito = { producto, esFavorito ->
                aviso(
                    if (esFavorito) "${producto.nombre} agregado a favoritos"
                    else "${producto.nombre} quitado de favoritos"
                )
            }
        )
        // 2 columnas vertical, 4 en horizontal
        val horizontal = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        binding.rvProductos.layoutManager = GridLayoutManager(requireContext(), if (horizontal) 4 else 2)
        binding.rvProductos.adapter = adapter
        binding.rvProductos.isNestedScrollingEnabled = false
    }

    private fun abrirDetalle(producto: Producto) {
        val intent = Intent(requireContext(), DetalleProductoActivity::class.java)
        intent.putExtra(DetalleProductoActivity.EXTRA_ID, producto.id)
        startActivity(intent)
    }

    /**
     * Agregado rápido desde el catálogo: 1 pieza, con el primer color
     * (si el producto tiene colores), sin texto y sin foto.
     * Para elegir otro color o subir foto, el cliente entra al Detalle.
     */
    private fun agregarRapido(producto: Producto) {
        val color = producto.colores.firstOrNull()
        val item = ItemCarrito(
            clave = "${producto.id}|${color?.nombre.orEmpty()}||",
            productoId = producto.id,
            nombre = producto.nombre,
            imagenUrl = producto.imagenUrl,
            precioUnitario = producto.precio + (color?.extra ?: 0.0),
            cantidad = 1,
            color = color?.nombre,
            texto = "",
            fotoUri = null
        )
        CarritoRepository.agregar(item)
        aviso("${producto.nombre} agregado al carrito")
    }

    private fun observarViewModel() {
        viewModel.productos.observe(viewLifecycleOwner) { lista ->
            adapter.submitList(lista)
            binding.tvTituloSeccion.text =
                if (viewModel.categoriaSeleccionada == CatalogoViewModel.TODOS) "Los más pedidos"
                else viewModel.categoriaSeleccionada
        }
        viewModel.categorias.observe(viewLifecycleOwner) { mostrarChips(it) }
        viewModel.cargando.observe(viewLifecycleOwner) { binding.progreso.isVisible = it }
        viewModel.error.observe(viewLifecycleOwner) { mensaje ->
            binding.tvError.isVisible = mensaje != null
            binding.tvError.text = "$mensaje\n\nToca aquí para reintentar"
        }
    }

    private fun mostrarChips(categorias: List<String>) {
        val grupo = binding.chipsCategorias
        grupo.removeAllViews()
        val ctx = requireContext()
        categorias.forEach { categoria ->
            val chip = Chip(ctx).apply {
                id = View.generateViewId()
                text = categoria
                isCheckable = true
                isCheckedIconVisible = false
                chipBackgroundColor = ContextCompat.getColorStateList(ctx, R.color.chip_fondo)
                setTextColor(ContextCompat.getColorStateList(ctx, R.color.chip_texto))
                chipStrokeColor = ContextCompat.getColorStateList(ctx, R.color.tandem_borde)
                chipStrokeWidth = resources.displayMetrics.density
                chipMinHeight = 40 * resources.displayMetrics.density
                setOnClickListener { viewModel.filtrar(categoria) }
            }
            grupo.addView(chip)
            if (categoria == viewModel.categoriaSeleccionada) grupo.check(chip.id)
        }
    }

    private fun aviso(texto: String) =
        Toast.makeText(requireContext(), texto, Toast.LENGTH_SHORT).show()

    override fun onResume() {
        super.onResume()
        configurarSaludo()   // si el cliente acaba de iniciar sesión, ya sale su nombre
        revisarAvisos()      // al volver de Avisos, el puntito se apaga solo
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null   // evita fugas de memoria con ViewBinding en Fragments
    }
}