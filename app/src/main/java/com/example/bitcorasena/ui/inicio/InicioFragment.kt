package com.example.bitcorasena.ui.inicio

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.bitcorasena.MainActivity
import com.example.bitcorasena.R
import com.example.bitcorasena.data.Clase
import com.example.bitcorasena.data.ClasesRepositorio
import com.example.bitcorasena.data.EstadoObservacion
import com.example.bitcorasena.data.ObservacionConClase
import com.example.bitcorasena.data.ObservacionesRepositorio
import com.example.bitcorasena.data.PerfilLocal
import com.example.bitcorasena.databinding.FragmentInicioBinding
import com.example.bitcorasena.databinding.ItemClaseBinding
import com.example.bitcorasena.databinding.ItemObservacionBinding
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class InicioFragment : Fragment() {

    private var _binding: FragmentInicioBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val clasesRepositorio: ClasesRepositorio by lazy {
        ClasesRepositorio.obtener(requireContext().applicationContext)
    }

    private val observacionesRepositorio: ObservacionesRepositorio by lazy {
        ObservacionesRepositorio.obtener(requireContext().applicationContext)
    }

    private val perfilLocal: PerfilLocal by lazy {
        PerfilLocal(requireContext())
    }

    private val formatoFecha: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInicioBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.encabezadoPantalla.tituloPantalla.text = getString(R.string.tab_inicio)
        binding.encabezadoPantalla.subtituloPantalla.text = getString(R.string.subtitulo_inicio)

        actualizarSaludo()
        configurarAcciones()
        observarResumen()
    }

    override fun onResume() {
        super.onResume()
        // Refresca el saludo al volver de Perfil (el nombre puede haber cambiado).
        if (_binding != null) {
            actualizarSaludo()
        }
    }

    private fun actualizarSaludo() {
        val nombre = perfilLocal.obtenerNombre().trim()
        binding.textoSaludo.text = if (nombre.isNotEmpty()) {
            getString(R.string.saludo_inicio_con_nombre, nombre)
        } else {
            getString(R.string.saludo_inicio)
        }
    }

    private fun configurarAcciones() {
        binding.accionNuevaClase.setOnClickListener {
            if (parentFragmentManager.isStateSaved) return@setOnClickListener
            (activity as? MainActivity)?.abrirFormulario(R.id.nav_clases)
        }
        binding.accionNuevoSeguimiento.setOnClickListener {
            if (parentFragmentManager.isStateSaved) return@setOnClickListener
            (activity as? MainActivity)?.abrirFormulario(R.id.nav_seguimientos)
        }
        binding.accionNuevaObservacion.setOnClickListener {
            if (parentFragmentManager.isStateSaved) return@setOnClickListener
            (activity as? MainActivity)?.abrirFormulario(R.id.nav_observaciones)
        }
        binding.accionHistorial.setOnClickListener {
            if (parentFragmentManager.isStateSaved) return@setOnClickListener
            (activity as? MainActivity)?.abrirHistorial()
        }

        binding.botonVerTodasClases.setOnClickListener {
            (activity as? MainActivity)?.seleccionarPestana(R.id.nav_clases)
        }
        binding.botonVerTodasObservaciones.setOnClickListener {
            (activity as? MainActivity)?.seleccionarPestana(R.id.nav_observaciones)
        }
    }

    /**
     * Combina clases y observaciones para pintar el resumen en una sola
     * colecta. Al volver a STARTED (por ejemplo, tras guardar un registro)
     * Room emite la lista actualizada y la pantalla se refresca sola.
     */
    private fun observarResumen() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var errorClases = false
                var errorObservaciones = false

                val clasesFlow = clasesRepositorio.observarTodas()
                    .onEach { errorClases = false }
                    .catch { error ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar las clases", error)
                        errorClases = true
                        emit(emptyList())
                    }

                val observacionesFlow = observacionesRepositorio.observarTodas()
                    .onEach { errorObservaciones = false }
                    .catch { error ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar las observaciones", error)
                        errorObservaciones = true
                        emit(emptyList())
                    }

                clasesFlow.combine(observacionesFlow) { clases, observaciones ->
                    ResumenInicio(clases = clases, observaciones = observaciones)
                }.collect { resumen ->
                    pintarResumen(resumen, errorClases, errorObservaciones)
                }
            }
        }
    }

    private fun pintarResumen(
        resumen: ResumenInicio,
        errorClases: Boolean,
        errorObservaciones: Boolean
    ) {
        if (errorClases) {
            emitirEstadoClasesError()
        } else {
            val hoy = LocalDate.now()
            val clasesHoy = resumen.clases.count { it.fecha == hoy }
            binding.numeroClasesHoy.text = clasesHoy.toString()
            pintarClasesRecientes(resumen.clases.take(MAXIMO_RECIENTES))
        }

        if (errorObservaciones) {
            emitirEstadoObservacionesError()
        } else {
            val pendientes = resumen.observaciones.filter {
                it.observacion.estado == EstadoObservacion.PENDIENTE
            }
            binding.numeroObservacionesPendientes.text = pendientes.size.toString()
            pintarObservacionesPendientes(pendientes.take(MAXIMO_RECIENTES))
        }
    }

    private fun pintarClasesRecientes(clases: List<Clase>) {
        binding.listaClasesRecientes.removeAllViews()

        val hayClases = clases.isNotEmpty()
        binding.listaClasesRecientes.isVisible = hayClases
        binding.textoVacioClases.isVisible = !hayClases
        binding.textoVacioClases.text = getString(R.string.vacio_clases)

        clases.forEach { clase ->
            val item = ItemClaseBinding.inflate(
                layoutInflater,
                binding.listaClasesRecientes,
                false
            )
            item.textoTema.text = clase.tema
            item.textoDetalle.text = getString(
                R.string.detalle_clase,
                clase.ficha,
                formatearFecha(clase.fecha)
            )
            binding.listaClasesRecientes.addView(item.root)
        }
    }

    private fun pintarObservacionesPendientes(observaciones: List<ObservacionConClase>) {
        binding.listaObservacionesPendientes.removeAllViews()

        val hayObservaciones = observaciones.isNotEmpty()
        binding.listaObservacionesPendientes.isVisible = hayObservaciones
        binding.textoVacioObservaciones.isVisible = !hayObservaciones
        binding.textoVacioObservaciones.text = getString(R.string.vacio_observaciones_pendientes)

        observaciones.forEach { observacionConClase ->
            val item = ItemObservacionBinding.inflate(
                layoutInflater,
                binding.listaObservacionesPendientes,
                false
            )
            val observacion = observacionConClase.observacion

            item.textoDescripcion.text = observacion.descripcion
            item.textoDetalle.text = getString(
                R.string.detalle_observacion,
                observacionConClase.clase.ficha,
                observacionConClase.clase.tema,
                formatearFecha(observacion.fecha)
            )
            pintarEstadoPendiente(item)
            binding.listaObservacionesPendientes.addView(item.root)
        }
    }

    /**
     * En Inicio el estado se muestra solo como información (chip estático).
     * Se deja habilitado para conservar el color del selector de pendiente;
     * isClickable=false y isFocusable=false evitan que parezca accionable.
     * Se oculta del lector de pantalla porque la sección ya indica "pendientes"
     * y el estado no se puede alternar desde Inicio.
     */
    private fun pintarEstadoPendiente(item: ItemObservacionBinding) {
        val contexto = item.root.context

        item.botonEstado.setText(R.string.estado_pendiente)
        item.botonEstado.isClickable = false
        item.botonEstado.isFocusable = false
        item.botonEstado.setOnClickListener(null)
        item.botonEstado.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        item.botonEstado.backgroundTintList =
            ContextCompat.getColorStateList(contexto, R.color.fondo_estado_pendiente)
        item.botonEstado.setTextColor(
            ContextCompat.getColorStateList(contexto, R.color.texto_estado_pendiente)
        )
    }

    private fun emitirEstadoClasesError() {
        _binding?.let { vista ->
            vista.listaClasesRecientes.removeAllViews()
            vista.listaClasesRecientes.isVisible = false
            vista.textoVacioClases.isVisible = true
            vista.textoVacioClases.text = getString(R.string.error_cargar_clases)
            vista.numeroClasesHoy.text = 0.toString()
        }
    }

    private fun emitirEstadoObservacionesError() {
        _binding?.let { vista ->
            vista.listaObservacionesPendientes.removeAllViews()
            vista.listaObservacionesPendientes.isVisible = false
            vista.textoVacioObservaciones.isVisible = true
            vista.textoVacioObservaciones.text = getString(R.string.error_cargar_observaciones)
            vista.numeroObservacionesPendientes.text = 0.toString()
        }
    }

    private fun formatearFecha(fecha: LocalDate): String = fecha.format(formatoFecha)

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class ResumenInicio(
        val clases: List<Clase>,
        val observaciones: List<ObservacionConClase>
    )

    companion object {
        private const val ETIQUETA_LOG = "InicioFragment"
        private const val MAXIMO_RECIENTES = 3
    }
}