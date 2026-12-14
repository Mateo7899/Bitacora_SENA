package com.example.bitcorasena.ui.seguimientos

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Filter
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.bitcorasena.R
import com.example.bitcorasena.data.Clase
import com.example.bitcorasena.data.ClasesRepositorio
import com.example.bitcorasena.data.EstadoSeguimiento
import com.example.bitcorasena.data.Seguimiento
import com.example.bitcorasena.data.SeguimientosRepositorio
import com.example.bitcorasena.databinding.FragmentNuevoSeguimientoBinding
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pantalla para registrar un nuevo seguimiento.
 * La clase se elige de un desplegable (solo lectura), la fecha con un
 * selector de calendario y todo se guarda en Room.
 */
class NuevoSeguimientoFragment : Fragment() {

    private var _binding: FragmentNuevoSeguimientoBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val repositorio: SeguimientosRepositorio by lazy {
        SeguimientosRepositorio.obtener(requireContext().applicationContext)
    }

    private val clasesRepositorio: ClasesRepositorio by lazy {
        ClasesRepositorio.obtener(requireContext().applicationContext)
    }

    private val formatoFecha: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("es"))

    // Formato corto de la fecha para distinguir clases con igual ficha y tema
    // en las opciones del desplegable.
    private val formatoFechaClase: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

    private var clases: List<Clase> = emptyList()
    private var clasesCargadas = false
    private var claseSeleccionadaId: Long? = null
    private var fechaSeleccionada: LocalDate? = null
    private var estadoSeleccionado: EstadoSeguimiento = EstadoSeguimiento.ABIERTO
    private var guardando = false
    private var pendienteVolver = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conserva la fecha, la clase y el estado al rotar o recrear la pantalla.
        fechaSeleccionada = savedInstanceState
            ?.getString(ESTADO_FECHA_SELECCIONADA)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        claseSeleccionadaId = savedInstanceState
            ?.getLong(ESTADO_CLASE_SELECCIONADA, SIN_CLASE)
            ?.takeIf { id -> id != SIN_CLASE }
        estadoSeleccionado = savedInstanceState
            ?.getString(ESTADO_ESTADO)
            ?.let { nombre -> runCatching { EstadoSeguimiento.valueOf(nombre) }.getOrNull() }
            ?: EstadoSeguimiento.ABIERTO
        pendienteVolver = savedInstanceState?.getBoolean(ESTADO_PENDIENTE_VOLVER) == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        fechaSeleccionada?.let { fecha ->
            outState.putString(ESTADO_FECHA_SELECCIONADA, fecha.toString())
        }
        outState.putLong(ESTADO_CLASE_SELECCIONADA, claseSeleccionadaId ?: SIN_CLASE)
        outState.putString(ESTADO_ESTADO, estadoSeleccionado.name)
        outState.putBoolean(ESTADO_PENDIENTE_VOLVER, pendienteVolver)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNuevoSeguimientoBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.botonAtras.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        configurarDesplegableClases()
        observarClases()

        // Mientras no llegue la primera lista de clases la pantalla está en
        // estado de carga: no se puede elegir clase ni guardar.
        binding.campoClase.isEnabled = false
        binding.botonGuardar.isEnabled = false

        configurarCampoFecha()
        // El diálogo del calendario se recrea tras un cambio de configuración:
        // hay que volver a engancharle el listener para que "Aceptar" guarde la
        // fecha elegida.
        reengancharSelectorFecha()
        fechaSeleccionada?.let { pintarFechaEnCampo(it) }

        configurarEstado()

        // El campo y el botón se habilitan cuando llega la primera lista de
        // clases (ver actualizarDesplegableClases()).
        binding.botonGuardar.setOnClickListener {
            guardarSeguimiento()
        }
    }

    override fun onResume() {
        super.onResume()

        // Reintenta el regreso si el estado estaba guardado cuando terminó el
        // guardado (por ejemplo, si la pantalla quedó en segundo plano).
        if (pendienteVolver) {
            volverALaLista()
        }
    }

    /**
     * La clase no se escribe: solo se elige de la lista. El campo abre el
     * desplegable al tocarlo, igual que el icono del final del campo.
     */
    private fun configurarDesplegableClases() {
        with(binding.inputClase) {
            keyListener = null
            threshold = 0
            isClickable = true
            setOnClickListener { mostrarClases() }
            setOnItemClickListener { _, _, posicion, _ ->
                val clase = clases.getOrNull(posicion) ?: return@setOnItemClickListener
                claseSeleccionadaId = clase.id
                binding.campoClase.error = null
            }
        }
    }

    private fun mostrarClases() {
        val adaptador = binding.inputClase.adapter
        // Sin la primera emisión o sin clases no se abre un desplegable vacío.
        if (!clasesCargadas || adaptador == null || adaptador.count == 0) return
        binding.inputClase.showDropDown()
    }

    /**
     * La lista de clases llega de Room y se refresca sola. Con ella se arma el
     * desplegable y se restaura la clase elegida (por id) tras rotar.
     */
    private fun observarClases() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                clasesRepositorio.observarTodas()
                    .catch { error ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar las clases", error)
                        clasesCargadas = true
                        _binding?.let { vista ->
                            vista.campoClase.isEnabled = false
                            vista.campoClase.error = getString(R.string.error_cargar_clases)
                            vista.botonGuardar.isEnabled = false
                        }
                    }
                    .collect { lista ->
                        clases = lista
                        actualizarDesplegableClases()
                    }
            }
        }
    }

    private fun actualizarDesplegableClases() {
        clasesCargadas = true

        val etiquetas = clases.map { clase ->
            getString(
                R.string.opcion_clase,
                clase.ficha,
                clase.tema,
                clase.fecha.format(formatoFechaClase)
            )
        }

        // Se reutiliza el mismo adaptador para no cerrar el desplegable si
        // está abierto cuando llega una nueva emisión.
        val adaptador = binding.inputClase.adapter as? AdaptadorSinFiltro
            ?: AdaptadorSinFiltro(requireContext()).also { binding.inputClase.setAdapter(it) }
        adaptador.actualizar(etiquetas)

        if (clases.isEmpty()) {
            // Sin clases no se puede registrar un seguimiento: se explica qué
            // falta y se impide elegir o guardar.
            claseSeleccionadaId = null
            binding.inputClase.setText("", false)
            binding.campoClase.error = getString(R.string.error_sin_clases)
            binding.campoClase.isEnabled = false
            binding.botonGuardar.isEnabled = false
            return
        }

        binding.campoClase.isEnabled = true
        binding.campoClase.error = null
        binding.botonGuardar.isEnabled = !guardando

        // Restaura o conserva la clase elegida si todavía existe.
        val indice = clases.indexOfFirst { clase -> clase.id == claseSeleccionadaId }
        if (indice >= 0) {
            binding.inputClase.setText(etiquetas[indice], false)
        } else {
            claseSeleccionadaId = null
            binding.inputClase.setText("", false)
        }
    }

    /**
     * La fecha no se escribe: el campo es de solo lectura y abre el calendario
     * al tocarlo, igual que el icono del final del campo.
     */
    private fun configurarCampoFecha() {
        with(binding.inputFecha) {
            keyListener = null
            isCursorVisible = false
            isFocusable = false
            isFocusableInTouchMode = false
            isLongClickable = false
            isClickable = true
            setOnClickListener { abrirSelectorFecha() }
        }
        binding.campoFecha.setOnClickListener { abrirSelectorFecha() }
        binding.campoFecha.setEndIconOnClickListener { abrirSelectorFecha() }
    }

    private fun configurarEstado() {
        val chipSeleccionado = when (estadoSeleccionado) {
            EstadoSeguimiento.ABIERTO -> binding.chipAbierto
            EstadoSeguimiento.CERRADO -> binding.chipCerrado
        }
        binding.grupoEstado.check(chipSeleccionado.id)

        // Con selección única y obligatoria siempre hay un chip marcado.
        binding.grupoEstado.setOnCheckedStateChangeListener { _, ids ->
            when (ids.firstOrNull()) {
                R.id.chip_cerrado -> estadoSeleccionado = EstadoSeguimiento.CERRADO
                R.id.chip_abierto -> estadoSeleccionado = EstadoSeguimiento.ABIERTO
            }
        }
    }

    private fun abrirSelectorFecha() {
        if (parentFragmentManager.isStateSaved) return
        if (parentFragmentManager.findFragmentByTag(ETIQUETA_SELECTOR_FECHA) != null) return

        // MaterialDatePicker trabaja en UTC: la selección inicial y la fecha
        // elegida se convierten con ZoneOffset.UTC, nunca con la zona del equipo.
        val seleccionInicial = fechaSeleccionada
            ?.atStartOfDay(ZoneOffset.UTC)
            ?.toInstant()
            ?.toEpochMilli()

        val constructor = MaterialDatePicker.Builder.datePicker()
            .setTitleText(getString(R.string.etiqueta_fecha))
        if (seleccionInicial != null) {
            constructor.setSelection(seleccionInicial)
        }

        val selector = constructor.build()
        selector.addOnPositiveButtonClickListener { milisegundos ->
            aplicarFechaSeleccionada(milisegundos)
        }

        selector.show(parentFragmentManager, ETIQUETA_SELECTOR_FECHA)
    }

    /**
     * Vuelve a enganchar el listener del diálogo restaurado por el sistema.
     */
    private fun reengancharSelectorFecha() {
        @Suppress("UNCHECKED_CAST")
        val selector = parentFragmentManager
            .findFragmentByTag(ETIQUETA_SELECTOR_FECHA) as? MaterialDatePicker<Long>
            ?: return

        selector.addOnPositiveButtonClickListener { milisegundos ->
            aplicarFechaSeleccionada(milisegundos)
        }
    }

    private fun aplicarFechaSeleccionada(milisegundos: Long) {
        val fecha = Instant.ofEpochMilli(milisegundos)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()

        fechaSeleccionada = fecha
        _binding?.let { pintarFechaEnCampo(fecha) }
    }

    private fun pintarFechaEnCampo(fecha: LocalDate) {
        binding.inputFecha.setText(fecha.format(formatoFecha))
        binding.campoFecha.error = null
    }

    private fun guardarSeguimiento() {
        // Evita una doble inserción si se toca varias veces el botón y no
        // permite guardar antes de que llegue la lista de clases.
        if (guardando || !clasesCargadas) return

        val detalle = binding.inputDetalle.text?.toString()?.trim().orEmpty()
        val fecha = fechaSeleccionada
        val clase = clases.firstOrNull { it.id == claseSeleccionadaId }

        if (clases.isEmpty()) {
            binding.campoClase.error = getString(R.string.error_sin_clases)
        } else {
            binding.campoClase.mostrarError(clase == null, R.string.error_clase_no_seleccionada)
        }
        binding.campoFecha.mostrarError(fecha == null, R.string.error_fecha_no_seleccionada)
        binding.campoDetalle.mostrarError(
            detalle.isEmpty(),
            R.string.error_detalle_vacio
        )

        if (clase == null || fecha == null || detalle.isEmpty()) return

        val seguimiento = Seguimiento(
            claseId = clase.id,
            fecha = fecha,
            detalle = detalle,
            estado = estadoSeleccionado
        )

        guardando = true
        binding.botonGuardar.isEnabled = false

        // El guardado se ata al ciclo de vida del fragment y no al de la vista:
        // así una recreación de la vista no lo interrumpe ni permite guardar dos veces.
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repositorio.insertar(seguimiento)
                }
                volverALaLista()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                Log.e(ETIQUETA_LOG, "No se pudo guardar el seguimiento", error)
                guardando = false
                _binding?.let { vista ->
                    // Solo se rehabilita si la pantalla sigue en condiciones de
                    // guardar, igual que en actualizarDesplegableClases().
                    vista.botonGuardar.isEnabled = clasesCargadas && clases.isNotEmpty()
                    if (isAdded && vista.root.isAttachedToWindow) {
                        Snackbar.make(
                            vista.root,
                            R.string.error_guardar_seguimiento,
                            Snackbar.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    private fun volverALaLista() {
        if (isAdded && !parentFragmentManager.isStateSaved) {
            pendienteVolver = false
            // popBackStack() no devuelve valor en androidx.fragment, así que se
            // comprueba el back stack antes de llamarlo. Sin entradas no hay a
            // dónde volver: se navega explícitamente a la lista para no dejar
            // la pantalla bloqueada con el botón deshabilitado.
            if (parentFragmentManager.backStackEntryCount > 0) {
                parentFragmentManager.popBackStack()
            } else {
                guardando = false
                // Se usa commit() y no commitNow(): esta ruta puede ejecutarse
                // desde onResume() y el FragmentManager está ejecutando
                // transacciones; commitNow() lanzaría IllegalStateException.
                parentFragmentManager.beginTransaction()
                    .replace(R.id.contenedor_pantallas, SeguimientosFragment())
                    .commit()
            }
        } else {
            // Se reintenta en onResume para no perder el regreso.
            pendienteVolver = true
        }
    }

    private fun TextInputLayout.mostrarError(vacio: Boolean, mensaje: Int) {
        error = if (vacio) getString(mensaje) else null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    /**
     * Adaptador del desplegable que siempre muestra todas las clases: el
     * campo no se escribe, así que no debe filtrarse por el texto ya elegido.
     */
    private class AdaptadorSinFiltro(contexto: Context) :
        ArrayAdapter<String>(
            contexto,
            android.R.layout.simple_list_item_1,
            mutableListOf<String>()
        ) {

        private var todasLasEtiquetas: List<String> = emptyList()

        fun actualizar(etiquetas: List<String>) {
            todasLasEtiquetas = etiquetas.toList()
            clear()
            addAll(todasLasEtiquetas)
            notifyDataSetChanged()
        }

        override fun getFilter(): Filter = object : Filter() {
            override fun performFiltering(constraint: CharSequence?): FilterResults =
                FilterResults().apply {
                    values = todasLasEtiquetas
                    count = todasLasEtiquetas.size
                }

            override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
                // La lista del adaptador ya contiene todas las clases.
            }
        }
    }

    companion object {
        private const val ETIQUETA_SELECTOR_FECHA = "selector_fecha_seguimiento"
        private const val ESTADO_FECHA_SELECCIONADA = "estado_fecha_seleccionada_seguimiento"
        private const val ESTADO_CLASE_SELECCIONADA = "estado_clase_seleccionada_seguimiento"
        private const val ESTADO_ESTADO = "estado_estado_seguimiento"
        private const val ESTADO_PENDIENTE_VOLVER = "estado_pendiente_volver_seguimiento"
        private const val SIN_CLASE = -1L
        private const val ETIQUETA_LOG = "NuevoSeguimientoFragment"
    }
}
