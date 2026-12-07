package com.gregorio.tandemmg.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.gregorio.tandemmg.data.ProductoRepository
import com.gregorio.tandemmg.model.Producto

/**
 * Guarda los productos y la categoría elegida.
 * Sobrevive al giro de pantalla: al rotar NO se vuelve a descargar todo.
 */
class CatalogoViewModel : ViewModel() {

    private val repository = ProductoRepository()
    private var todosLosProductos: List<Producto> = emptyList()

    // "_privado" se modifica aquí adentro; la pantalla solo puede leer la versión pública
    private val _productos = MutableLiveData<List<Producto>>()
    val productos: LiveData<List<Producto>> = _productos

    private val _categorias = MutableLiveData<List<String>>()
    val categorias: LiveData<List<String>> = _categorias

    private val _cargando = MutableLiveData(true)
    val cargando: LiveData<Boolean> = _cargando

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    var categoriaSeleccionada = TODOS
        private set

    init {
        cargarProductos()
    }

    fun cargarProductos() {
        _cargando.value = true
        repository.obtenerProductos(
            onResultado = { lista ->
                todosLosProductos = lista
                // Los chips salen de las categorías reales de Firestore
                _categorias.value = listOf(TODOS) + lista.map { it.categoria }.distinct()
                filtrar(categoriaSeleccionada)
                _cargando.value = false
            },
            onError = { e ->
                _error.value = "No se pudieron cargar los productos: ${e.message}"
                _cargando.value = false
            }
        )
    }

    fun filtrar(categoria: String) {
        categoriaSeleccionada = categoria
        _productos.value = if (categoria == TODOS) {
            todosLosProductos
        } else {
            todosLosProductos.filter { it.categoria == categoria }
        }
    }

    companion object {
        const val TODOS = "Todos"
    }
}