package com.example.bitcorasena.ui.historial

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Filter
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.bitcorasena.R
import com.example.bitcorasena.data.ClasesRepositorio
import com.example.bitcorasena.data.EstadoObservacion
import com.example.bitcorasena.data.EstadoSeguimiento
import com.example.bitcorasena.data.ObservacionesRepositorio
import com.example.bitcorasena.data.SeguimientosRepositorio
import com.example.bitcorasena.databinding.FragmentHistorialBinding
import com.example.bitcorasena.databinding.ItemHistorialBinding
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class HistorialFragment : Fragment() {

    private var _binding: FragmentHistorialBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val clasesRepositorio: ClasesRepositorio by lazy {
        ClasesRepositorio.obtener(requireContext().applicationContext)
    }
    private val seguimientosRepositorio: SeguimientosRepositorio by lazy {
        SeguimientosRepositorio.obtener(requireContext().applicationContext)
    }
    private val observacionesRepositorio: ObservacionesRepositorio by lazy {
        ObservacionesRepositorio.obtener(requireContext().applicationContext)
    }

    private val formatoFecha: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("es"))
    private val formatoFechaDetalle: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

    private var registros: List<RegistroHistorial> = emptyList()
    private var fichas: List<String> = emptyList()
    private var fichaSeleccionada: String? = null
    private var fechaDesde: LocalDate? = null
    private var fechaHasta: LocalDate? = null
    // Evita registrar el mismo listener más de una vez sobre la misma instancia del picker
    // (por ejemplo, al recrearse la vista sin recrear el fragmento).
    private val selectoresFechaReenganchados = mutableMapOf<String, Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fichaSeleccionada = savedInstanceState?.getString(ESTADO_FICHA)
        fechaDesde = savedInstanceState?.getString(ESTADO_FECHA_DESDE)?.let(LocalDate::parse)
        fechaHasta = savedInstanceState?.getString(ESTADO_FECHA_HASTA)?.let(LocalDate::parse)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        fichaSeleccionada?.let { outState.putString(ESTADO_FICHA, it) }
        fechaDesde?.let { outState.putString(ESTADO_FECHA_DESDE, it.toString()) }
        fechaHasta?.let { outState.putString(ESTADO_FECHA_HASTA, it.toString()) }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistorialBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.encabezadoPantalla.tituloPantalla.text = getString(R.string.titulo_historial)
        binding.encabezadoPantalla.subtituloPantalla.text = getString(R.string.subtitulo_historial)

        configurarFiltroFicha()
        configurarCamposFecha()
        reengancharSelectoresFecha()
        binding.botonLimpiarFiltros.setOnClickListener { limpiarFiltros() }

        pintarFecha(binding.inputFechaDesde, fechaDesde)
        pintarFecha(binding.inputFechaHasta, fechaHasta)
        observarHistorial()
    }

    private fun configurarFiltroFicha() {
        with(binding.inputFicha) {
            keyListener = null
            threshold = 0
            isClickable = true
            setOnClickListener { mostrarFichas() }
            setOnItemClickListener { _, _, posicion, _ ->
                val opcion = fichasConOpcionTodas().getOrNull(posicion) ?: return@setOnItemClickListener
                val opcionTodas = getString(R.string.hint_todas_las_fichas)
                fichaSeleccionada = if (opcion == opcionTodas) null else opcion
                // Asegura que el campo muestre el texto visible de "todas", no un valor interno.
                binding.inputFicha.setText(opcion, false)
                binding.campoFicha.error = null
                aplicarFiltrosYPintar()
            }
        }
        binding.campoFicha.setEndIconOnClickListener { mostrarFichas() }
    }

    private fun mostrarFichas() {
        val adaptador = binding.inputFicha.adapter ?: return
        if (adaptador.count == 0) return
        binding.inputFicha.showDropDown()
    }

    private fun fichasConOpcionTodas(): List<String> =
        listOf(getString(R.string.hint_todas_las_fichas)) + fichas

    private fun actualizarOpcionesFicha() {
        val opciones = fichasConOpcionTodas()
        val adaptador = binding.inputFicha.adapter as? AdaptadorSinFiltro
            ?: AdaptadorSinFiltro(requireContext()).also { binding.inputFicha.setAdapter(it) }
        adaptador.actualizar(opciones)

        val seleccion = fichaSeleccionada
        if (seleccion != null && seleccion !in fichas) {
            fichaSeleccionada = null
        }
        val texto = fichaSeleccionada ?: getString(R.string.hint_todas_las_fichas)
        binding.inputFicha.setText(texto, false)
    }

    private fun configurarCamposFecha() {
        configurarCampoFecha(binding.inputFechaDesde, binding.campoFechaDesde) {
            abrirSelectorFecha(Selector.DESDE)
        }
        configurarCampoFecha(binding.inputFechaHasta, binding.campoFechaHasta) {
            abrirSelectorFecha(Selector.HASTA)
        }
    }

    private fun configurarCampoFecha(
        input: com.google.android.material.textfield.TextInputEditText,
        campo: com.google.android.material.textfield.TextInputLayout,
        abrir: () -> Unit
    ) {
        with(input) {
            keyListener = null
            isCursorVisible = false
            isFocusable = false
            isFocusableInTouchMode = false
            isLongClickable = false
            isClickable = true
            setOnClickListener { abrir() }
        }
        campo.setOnClickListener { abrir() }
        campo.setEndIconOnClickListener { abrir() }
    }

    private fun abrirSelectorFecha(selector: Selector) {
        if (parentFragmentManager.isStateSaved) return
        val tag = selector.tag
        if (parentFragmentManager.findFragmentByTag(tag) != null) return

        val actual = when (selector) {
            Selector.DESDE -> fechaDesde
            Selector.HASTA -> fechaHasta
        }
        val seleccionInicial = actual?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        val constructor = MaterialDatePicker.Builder.datePicker()
            .setTitleText(getString(selector.titulo))
        if (seleccionInicial != null) constructor.setSelection(seleccionInicial)
        val picker = constructor.build()
        picker.addOnPositiveButtonClickListener { milisegundos ->
            aplicarFechaSeleccionada(selector, milisegundos)
        }
        picker.show(parentFragmentManager, tag)
    }

    private fun reengancharSelectoresFecha() {
        Selector.values().forEach { selector ->
            @Suppress("UNCHECKED_CAST")
            val picker = parentFragmentManager.findFragmentByTag(selector.tag)
                as? MaterialDatePicker<Long> ?: run {
                    // No hay picker restaurado: permitir reintentar cuando exista.
                    selectoresFechaReenganchados.remove(selector.tag)
                    return@forEach
                }
            val idPicker = System.identityHashCode(picker)
            if (selectoresFechaReenganchados[selector.tag] == idPicker) return@forEach
            picker.addOnPositiveButtonClickListener { milisegundos ->
                aplicarFechaSeleccionada(selector, milisegundos)
            }
            selectoresFechaReenganchados[selector.tag] = idPicker
        }
    }

    private fun aplicarFechaSeleccionada(selector: Selector, milisegundos: Long) {
        val fecha = Instant.ofEpochMilli(milisegundos).atZone(ZoneOffset.UTC).toLocalDate()
        val desde = if (selector == Selector.DESDE) fecha else fechaDesde
        val hasta = if (selector == Selector.HASTA) fecha else fechaHasta
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            _binding?.let {
                Snackbar.make(it.root, R.string.error_rango_fechas, Snackbar.LENGTH_LONG).show()
            }
            return
        }
        when (selector) {
            Selector.DESDE -> {
                fechaDesde = fecha
                _binding?.let { pintarFecha(it.inputFechaDesde, fecha) }
            }
            Selector.HASTA -> {
                fechaHasta = fecha
                _binding?.let { pintarFecha(it.inputFechaHasta, fecha) }
            }
        }
        aplicarFiltrosYPintar()
    }

    private fun pintarFecha(input: com.google.android.material.textfield.TextInputEditText, fecha: LocalDate?) {
        input.setText(fecha?.format(formatoFecha).orEmpty())
    }

    private fun limpiarFiltros() {
        fichaSeleccionada = null
        fechaDesde = null
        fechaHasta = null
        binding.inputFicha.setText(getString(R.string.hint_todas_las_fichas), false)
        binding.inputFechaDesde.setText("")
        binding.inputFechaHasta.setText("")
        aplicarFiltrosYPintar()
    }

    private fun observarHistorial() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var errorClases = false
                var errorSeguimientos = false
                var errorObservaciones = false
                var avisoErrorMostrado = false

                val clasesFlow = clasesRepositorio.observarTodas()
                    .onEach { errorClases = false }
                    .catch { e ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar clases", e)
                        errorClases = true; emit(emptyList())
                    }
                val seguimientosFlow = seguimientosRepositorio.observarTodos()
                    .onEach { errorSeguimientos = false }
                    .catch { e ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar seguimientos", e)
                        errorSeguimientos = true; emit(emptyList())
                    }
                val observacionesFlow = observacionesRepositorio.observarTodas()
                    .onEach { errorObservaciones = false }
                    .catch { e ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar observaciones", e)
                        errorObservaciones = true; emit(emptyList())
                    }

                combine(clasesFlow, seguimientosFlow, observacionesFlow) { clases, seguimientos, observaciones ->
                    val lista = mutableListOf<RegistroHistorial>()
                    clases.forEach { c ->
                        lista += RegistroHistorial(
                            fecha = c.fecha,
                            tipo = TipoRegistro.CLASE,
                            id = c.id,
                            ficha = c.ficha,
                            titulo = c.tema,
                            detalle = getString(R.string.detalle_historial_clase, c.ficha, formatearFechaDetalle(c.fecha))
                        )
                    }
                    seguimientos.forEach { sc ->
                        val s = sc.seguimiento
                        val estado = when (s.estado) {
                            EstadoSeguimiento.ABIERTO -> getString(R.string.estado_abierto)
                            EstadoSeguimiento.CERRADO -> getString(R.string.estado_cerrado)
                        }
                        lista += RegistroHistorial(
                            fecha = s.fecha,
                            tipo = TipoRegistro.SEGUIMIENTO,
                            id = s.id,
                            ficha = sc.clase.ficha,
                            titulo = s.detalle,
                            detalle = getString(
                                R.string.detalle_historial_seguimiento,
                                sc.clase.ficha, sc.clase.tema, estado
                            )
                        )
                    }
                    observaciones.forEach { oc ->
                        val o = oc.observacion
                        val estado = when (o.estado) {
                            EstadoObservacion.PENDIENTE -> getString(R.string.estado_pendiente)
                            EstadoObservacion.RESUELTA -> getString(R.string.estado_resuelta)
                        }
                        lista += RegistroHistorial(
                            fecha = o.fecha,
                            tipo = TipoRegistro.OBSERVACION,
                            id = o.id,
                            ficha = oc.clase.ficha,
                            titulo = o.descripcion,
                            detalle = getString(
                                R.string.detalle_historial_observacion,
                                oc.clase.ficha, oc.clase.tema, estado
                            )
                        )
                    }
                    lista
                }.collect { lista ->
                    registros = lista.sortedWith(
                        compareByDescending<RegistroHistorial> { it.fecha }
                            .thenBy { it.tipo.orden }
                            .thenByDescending { it.id }
                    )
                    fichas = registros.map { it.ficha }.distinct().sorted()
                    actualizarOpcionesFicha()
                    val hayError = errorClases || errorSeguimientos || errorObservaciones
                    if (hayError && !avisoErrorMostrado) {
                        _binding?.let {
                            Snackbar.make(it.root, R.string.error_cargar_historial, Snackbar.LENGTH_LONG).show()
                        }
                        avisoErrorMostrado = true
                    } else if (!hayError) {
                        // Si la fuente se recupera, permitir avisar ante un fallo futuro.
                        avisoErrorMostrado = false
                    }
                    aplicarFiltrosYPintar()
                }
            }
        }
    }

    private fun aplicarFiltrosYPintar() {
        val ficha = fichaSeleccionada
        val desde = fechaDesde
        val hasta = fechaHasta
        val filtrados = registros.filter { r ->
            val okFicha = ficha == null || r.ficha == ficha
            val okDesde = desde == null || !r.fecha.isBefore(desde)
            val okHasta = hasta == null || !r.fecha.isAfter(hasta)
            okFicha && okDesde && okHasta
        }
        pintarLista(filtrados)
    }

    private fun pintarLista(lista: List<RegistroHistorial>) {
        val b = _binding ?: return
        b.listaHistorial.removeAllViews()
        val hay = lista.isNotEmpty()
        b.listaHistorial.isVisible = hay
        b.textoVacio.isVisible = !hay
        b.textoVacio.text = getString(
            if (fichaSeleccionada == null && fechaDesde == null && fechaHasta == null)
                R.string.vacio_historial
            else
                R.string.vacio_historial_filtros
        )

        lista.forEach { r ->
            val item = ItemHistorialBinding.inflate(layoutInflater, b.listaHistorial, false)
            item.textoTipo.text = getString(r.tipo.etiqueta)
            item.textoPrincipal.text = r.titulo
            item.textoDetalle.text = r.detalle
            item.textoFecha.text = formatearFechaDetalle(r.fecha)
            item.iconoTipo.setImageResource(r.tipo.icono)
            b.listaHistorial.addView(item.root)
        }
    }

    private fun formatearFechaDetalle(fecha: LocalDate): String = fecha.format(formatoFechaDetalle)

    override fun onDestroyView() {
        super.onDestroyView()
        // La vista se destruye en rotación; los listeners se reenganchan por identidad del picker.
        _binding = null
    }

    private enum class Selector(val tag: String, val titulo: Int) {
        DESDE("selector_fecha_desde_historial", R.string.etiqueta_fecha_desde),
        HASTA("selector_fecha_hasta_historial", R.string.etiqueta_fecha_hasta)
    }

    private enum class TipoRegistro(val etiqueta: Int, val icono: Int, val orden: Int) {
        CLASE(R.string.tipo_historial_clase, R.drawable.ic_clases, 0),
        SEGUIMIENTO(R.string.tipo_historial_seguimiento, R.drawable.ic_seguimientos, 1),
        OBSERVACION(R.string.tipo_historial_observacion, R.drawable.ic_observaciones, 2)
    }

    private data class RegistroHistorial(
        val fecha: LocalDate,
        val tipo: TipoRegistro,
        val id: Long,
        val ficha: String,
        val titulo: String,
        val detalle: String
    )

    private class AdaptadorSinFiltro(contexto: Context) :
        ArrayAdapter<String>(contexto, android.R.layout.simple_list_item_1, mutableListOf()) {
        private var todas: List<String> = emptyList()
        fun actualizar(opciones: List<String>) {
            todas = opciones.toList()
            clear(); addAll(todas); notifyDataSetChanged()
        }
        override fun getFilter(): Filter = object : Filter() {
            override fun performFiltering(constraint: CharSequence?): FilterResults =
                FilterResults().apply { values = todas; count = todas.size }
            override fun publishResults(constraint: CharSequence?, results: FilterResults?) {}
        }
    }

    companion object {
        private const val ETIQUETA_LOG = "HistorialFragment"
        private const val ESTADO_FICHA = "historial_ficha"
        private const val ESTADO_FECHA_DESDE = "historial_fecha_desde"
        private const val ESTADO_FECHA_HASTA = "historial_fecha_hasta"
    }
}
