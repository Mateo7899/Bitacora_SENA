package com.example.bitcorasena.ui.clases

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.bitcorasena.R
import com.example.bitcorasena.data.Clase
import com.example.bitcorasena.data.ClasesRepositorio
import com.example.bitcorasena.databinding.FragmentNuevaClaseBinding
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import android.database.sqlite.SQLiteConstraintException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pantalla para registrar o editar una clase.
 * La fecha se elige con un selector de calendario y se guarda en Room.
 */
class NuevaClaseFragment : Fragment() {

    private var _binding: FragmentNuevaClaseBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val repositorio: ClasesRepositorio by lazy {
        ClasesRepositorio.obtener(requireContext().applicationContext)
    }

    private val formatoFecha: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.forLanguageTag("es"))

    private var fechaSeleccionada: LocalDate? = null
    private var guardando = false
    private var eliminando = false
    private var pendienteVolver = false

    // Edici�n: id de la clase cargada (0 = nueva clase).
    private var claseId: Long = 0L
    private var datosCargados = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        claseId = savedInstanceState?.getLong(ESTADO_CLASE_ID)
            ?: arguments?.getLong(ARG_CLASE_ID, 0L)
            ?: 0L

        // Conserva la fecha elegida y el regreso pendiente al rotar o al
        // recrear la pantalla.
        fechaSeleccionada = savedInstanceState
            ?.getString(ESTADO_FECHA_SELECCIONADA)
            ?.let(LocalDate::parse)
        pendienteVolver = savedInstanceState?.getBoolean(ESTADO_PENDIENTE_VOLVER) == true
        datosCargados = savedInstanceState?.getBoolean(ESTADO_DATOS_CARGADOS) == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putLong(ESTADO_CLASE_ID, claseId)
        outState.putBoolean(ESTADO_DATOS_CARGADOS, datosCargados)
        fechaSeleccionada?.let { fecha ->
            outState.putString(ESTADO_FECHA_SELECCIONADA, fecha.toString())
        }
        outState.putBoolean(ESTADO_PENDIENTE_VOLVER, pendienteVolver)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNuevaClaseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.botonAtras.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        binding.tituloPantalla.text = getString(
            if (esModoEdicion()) R.string.titulo_editar_clase else R.string.titulo_nueva_clase
        )
        binding.subtituloPantalla.text = getString(R.string.subtitulo_nueva_clase)

        configurarCampoFecha()
        // El di�logo del calendario se recrea tras un cambio de configuraci�n:
        // hay que volver a engancharle el listener para que "Aceptar" guarde la
        // fecha elegida.
        reengancharSelectorFecha()
        fechaSeleccionada?.let { pintarFechaEnCampo(it) }

        configurarBotonEliminar()

        // En modo edici�n, carga desde BD solo si a�n no se han cargado los datos.
        // El flag datosCargados se persiste: tras rotaci�n/recreaci�n con datos ya
        // cargados (o editados por el usuario) no se vuelve a consultar para no
        // pisar cambios. Si la carga inicial se interrumpi� o fall�, s� reintenta.
        if (esModoEdicion() && !datosCargados) {
            cargarClaseParaEdicion()
        }

        // Si el guardado anterior sigue en curso, o si es edici�n y a�n no se
        // cargaron los datos, el bot�n debe permanecer deshabilitado.
        binding.botonGuardar.isEnabled = puedeGuardarAhora()
        binding.botonGuardar.setOnClickListener {
            guardarClase()
        }
    }

    override fun onResume() {
        super.onResume()

        // Reintenta el regreso si el estado estaba guardado cuando termin� el
        // guardado (por ejemplo, si la pantalla qued� en segundo plano).
        if (pendienteVolver) {
            volverALaLista()
        }
    }

    private fun configurarCampoFecha() {
        binding.inputFecha.apply {
            isFocusable = false
            isFocusableInTouchMode = false
            isLongClickable = false
            isClickable = true
            setOnClickListener { abrirSelectorFecha() }
        }
        binding.campoFecha.setOnClickListener { abrirSelectorFecha() }
        binding.campoFecha.setEndIconOnClickListener { abrirSelectorFecha() }
    }

    private fun abrirSelectorFecha() {
        if (parentFragmentManager.isStateSaved) return
        if (parentFragmentManager.findFragmentByTag(ETIQUETA_SELECTOR_FECHA) != null) return

        // MaterialDatePicker trabaja en UTC: la selecci�n inicial y la fecha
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
     * Vuelve a enganchar el listener del di�logo restaurado por el sistema.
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

    private fun cargarClaseParaEdicion() {
        val id = claseId
        if (id <= 0L) return

        // Se ata a la vista: si rota antes de terminar, se cancela y en la
        // recreaci�n se conf�a en el estado restaurado (sin reconsultar BD).
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val clase = withContext(Dispatchers.IO) {
                    repositorio.obtenerPorId(id)
                }
                // Si la vista ya no existe o ya hubo restauraci�n/carga, no pisar.
                val vista = _binding ?: return@launch
                if (datosCargados) return@launch
                if (clase == null) {
                    // Se deshabilita guardar para evitar un update silencioso sin datos.
                    vista.botonGuardar.isEnabled = false
                    configurarBotonEliminar()
                    Snackbar.make(vista.root, R.string.error_cargar_clases, Snackbar.LENGTH_LONG)
                        .show()
                    return@launch
                }

                vista.inputFicha.setText(clase.ficha)
                vista.inputTema.setText(clase.tema)
                vista.inputDescripcion.setText(clase.descripcion)
                fechaSeleccionada = clase.fecha
                pintarFechaEnCampo(clase.fecha)
                datosCargados = true
                configurarBotonEliminar()
                vista.botonGuardar.isEnabled = puedeGuardarAhora()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                Log.e(ETIQUETA_LOG, "No se pudo cargar la clase para editar", error)
                _binding?.let { vista ->
                    vista.botonGuardar.isEnabled = puedeGuardarAhora()
                    configurarBotonEliminar()
                    Snackbar.make(vista.root, R.string.error_cargar_clases, Snackbar.LENGTH_LONG)
                        .show()
                }
            }
        }
    }

    private fun guardarClase() {
        // Evita una doble inserci�n si se toca varias veces el bot�n.
        if (guardando) return
        if (esModoEdicion() && !datosCargados) return

        val ficha = binding.inputFicha.text?.toString()?.trim().orEmpty()
        val tema = binding.inputTema.text?.toString()?.trim().orEmpty()
        // La descripci�n es opcional: no se valida.
        val descripcion = binding.inputDescripcion.text?.toString()?.trim().orEmpty()
        val fecha = fechaSeleccionada

        binding.campoFicha.mostrarError(ficha.isEmpty(), R.string.error_ficha_vacia)
        binding.campoTema.mostrarError(tema.isEmpty(), R.string.error_tema_vacio)
        binding.campoFecha.mostrarError(fecha == null, R.string.error_fecha_no_seleccionada)

        if (ficha.isEmpty() || tema.isEmpty() || fecha == null) return

        guardando = true
        binding.botonGuardar.isEnabled = false
        binding.botonEliminar.isEnabled = false

        // El guardado se ata al ciclo de vida del fragment y no al de la vista:
        // as� una recreaci�n de la vista no lo interrumpe ni permite guardar dos veces.
        lifecycleScope.launch {
            try {
                withContext(NonCancellable) {
                    withContext(Dispatchers.IO) {
                        if (esModoEdicion()) {
                            repositorio.actualizar(
                                Clase(
                                    id = claseId,
                                    ficha = ficha,
                                    tema = tema,
                                    fecha = fecha,
                                    descripcion = descripcion
                                )
                            )
                        } else {
                            repositorio.insertar(
                                Clase(
                                    ficha = ficha,
                                    tema = tema,
                                    fecha = fecha,
                                    descripcion = descripcion
                                )
                            )
                        }
                    }
                    volverALaLista()
                }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                Log.e(ETIQUETA_LOG, "No se pudo guardar la clase", error)
                guardando = false
                _binding?.let { vista ->
                    configurarBotonEliminar()
                    vista.botonGuardar.isEnabled = puedeGuardarAhora()
                    Snackbar.make(vista.root, R.string.error_guardar_clase, Snackbar.LENGTH_LONG)
                        .show()
                }
            }
        }
    }

    private fun volverALaLista() {
        if (isAdded && !parentFragmentManager.isStateSaved) {
            pendienteVolver = false
            // popBackStack() no devuelve valor en androidx.fragment, as?? que se
            // comprueba el back stack antes de llamarlo. Sin entradas no hay a
            // d??nde volver: se navega expl??citamente a la lista para no dejar
            // la pantalla bloqueada con el bot??n deshabilitado.
            if (parentFragmentManager.backStackEntryCount > 0) {
                parentFragmentManager.popBackStack()
            } else {
                guardando = false
                // Se usa commit() y no commitNow(): esta ruta puede ejecutarse
                // desde onResume() y el FragmentManager est?? ejecutando
                // transacciones; commitNow() lanzar??a IllegalStateException.
                parentFragmentManager.beginTransaction()
                    .replace(R.id.contenedor_pantallas, ClasesFragment())
                    .commit()
            }
        } else {
            // Se reintenta en onResume para no perder el regreso.
            pendienteVolver = true
        }
    }

    private fun configurarBotonEliminar() {
        val mostrar = esModoEdicion() && datosCargados
        binding.botonEliminar.visibility = if (mostrar) View.VISIBLE else View.GONE
        binding.botonEliminar.isEnabled = puedeEliminarAhora()
        binding.botonEliminar.setOnClickListener {
            confirmarEliminacion()
        }
    }

    private fun confirmarEliminacion() {
        if (!esModoEdicion() || !datosCargados || eliminando || guardando) return
        val dialogo = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialogo_eliminar_titulo)
            .setMessage(R.string.dialogo_eliminar_clase)
            .setNegativeButton(R.string.dialogo_cancelar, null)
            .setPositiveButton(R.string.dialogo_confirmar_eliminar) { _, _ ->
                eliminarClase()
            }
            .create()
        dialogo.setOnShowListener {
            dialogo.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
                .setTextColor(requireContext().getColor(R.color.sena_rojo))
        }
        dialogo.show()
    }

    private fun eliminarClase() {
        val id = claseId
        if (!esModoEdicion() || !datosCargados || eliminando || guardando || id <= 0L) return

        eliminando = true
        binding.botonEliminar.isEnabled = false
        binding.botonGuardar.isEnabled = false

        // lifecycleScope (no viewLifecycleOwner) para que el borrado sobreviva a recreaci�n de vista.
        lifecycleScope.launch {
            try {
                withContext(NonCancellable) {
                    val resultado = withContext(Dispatchers.IO) {
                        repositorio.eliminarSiNoTieneDependencias(id)
                    }
                    if (resultado.eliminada) {
                        volverALaLista()
                    } else {
                        eliminando = false
                        _binding?.let { vista ->
                            configurarBotonEliminar()
                            vista.botonGuardar.isEnabled = puedeGuardarAhora()
                            mostrarMensajeBloqueo(vista.root, resultado.observaciones, resultado.seguimientos)
                        }
                    }
                }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                Log.e(ETIQUETA_LOG, "No se pudo eliminar la clase", error)
                // Si falla por FK (RESTRICT), mostrar mismo mensaje de bloqueo con conteos.
                if (error is SQLiteConstraintException) {
                    try {
                        val conteos = withContext(Dispatchers.IO + NonCancellable) {
                            val obs = repositorio.contarObservaciones(id)
                            val segs = repositorio.contarSeguimientos(id)
                            obs to segs
                        }
                        eliminando = false
                        _binding?.let { vista ->
                            configurarBotonEliminar()
                            vista.botonGuardar.isEnabled = puedeGuardarAhora()
                            mostrarMensajeBloqueo(vista.root, conteos.first, conteos.second)
                        }
                        return@launch
                    } catch (conteoError: Exception) {
                        Log.e(ETIQUETA_LOG, "No se pudieron consultar dependencias de la clase", conteoError)
                    }
                }
                eliminando = false
                _binding?.let { vista ->
                    configurarBotonEliminar()
                    vista.botonGuardar.isEnabled = puedeGuardarAhora()
                    Snackbar.make(vista.root, R.string.error_eliminar_clase, Snackbar.LENGTH_LONG)
                        .show()
                }
            }
        }
    }

    private fun mostrarMensajeBloqueo(vista: View, observaciones: Int, seguimientos: Int) {
        Snackbar.make(
            vista,
            getString(R.string.error_clase_tiene_dependencias, observaciones, seguimientos),
            Snackbar.LENGTH_LONG
        ).show()
    }

    private fun puedeGuardarAhora(): Boolean {
        return !guardando && !eliminando && (!esModoEdicion() || datosCargados)
    }

    private fun puedeEliminarAhora(): Boolean {
        return esModoEdicion() && datosCargados && !eliminando && !guardando
    }

    private fun esModoEdicion(): Boolean = claseId > 0L

    private fun TextInputLayout.mostrarError(vacio: Boolean, mensaje: Int) {
        error = if (vacio) getString(mensaje) else null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ETIQUETA_SELECTOR_FECHA = "selector_fecha"
        private const val ESTADO_FECHA_SELECCIONADA = "estado_fecha_seleccionada"
        private const val ESTADO_PENDIENTE_VOLVER = "estado_pendiente_volver"
        private const val ESTADO_CLASE_ID = "estado_clase_id"
        private const val ESTADO_DATOS_CARGADOS = "estado_datos_cargados"
        private const val ETIQUETA_LOG = "NuevaClaseFragment"
        const val ARG_CLASE_ID = "clase_id"
    }
}
