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
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pantalla para registrar una nueva clase.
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
    private var pendienteVolver = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Conserva la fecha elegida y el regreso pendiente al rotar o al
        // recrear la pantalla.
        fechaSeleccionada = savedInstanceState
            ?.getString(ESTADO_FECHA_SELECCIONADA)
            ?.let(LocalDate::parse)
        pendienteVolver = savedInstanceState?.getBoolean(ESTADO_PENDIENTE_VOLVER) == true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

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

        configurarCampoFecha()
        // El diálogo del calendario se recrea tras un cambio de configuración:
        // hay que volver a engancharle el listener para que "Aceptar" guarde la
        // fecha elegida.
        reengancharSelectorFecha()
        fechaSeleccionada?.let { pintarFechaEnCampo(it) }

        // Si el guardado anterior sigue en curso, el botón sigue deshabilitado.
        binding.botonGuardar.isEnabled = !guardando
        binding.botonGuardar.setOnClickListener {
            guardarClase()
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

    private fun guardarClase() {
        // Evita una doble inserción si se toca varias veces el botón.
        if (guardando) return

        val ficha = binding.inputFicha.text?.toString()?.trim().orEmpty()
        val tema = binding.inputTema.text?.toString()?.trim().orEmpty()
        // La descripción es opcional: no se valida.
        val descripcion = binding.inputDescripcion.text?.toString()?.trim().orEmpty()
        val fecha = fechaSeleccionada

        binding.campoFicha.mostrarError(ficha.isEmpty(), R.string.error_ficha_vacia)
        binding.campoTema.mostrarError(tema.isEmpty(), R.string.error_tema_vacio)
        binding.campoFecha.mostrarError(fecha == null, R.string.error_fecha_no_seleccionada)

        if (ficha.isEmpty() || tema.isEmpty() || fecha == null) return

        val clase = Clase(
            ficha = ficha,
            tema = tema,
            fecha = fecha,
            descripcion = descripcion
        )

        guardando = true
        binding.botonGuardar.isEnabled = false

        // El guardado se ata al ciclo de vida del fragment y no al de la vista:
        // así una recreación de la vista no lo interrumpe ni permite guardar dos veces.
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repositorio.insertar(clase)
                }
                volverALaLista()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                Log.e(ETIQUETA_LOG, "No se pudo guardar la clase", error)
                guardando = false
                _binding?.let { vista ->
                    vista.botonGuardar.isEnabled = true
                    Snackbar.make(vista.root, R.string.error_guardar_clase, Snackbar.LENGTH_LONG)
                        .show()
                }
            }
        }
    }

    private fun volverALaLista() {
        if (isAdded && !parentFragmentManager.isStateSaved) {
            pendienteVolver = false
            parentFragmentManager.popBackStack()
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

    companion object {
        private const val ETIQUETA_SELECTOR_FECHA = "selector_fecha"
        private const val ESTADO_FECHA_SELECCIONADA = "estado_fecha_seleccionada"
        private const val ESTADO_PENDIENTE_VOLVER = "estado_pendiente_volver"
        private const val ETIQUETA_LOG = "NuevaClaseFragment"
    }
}
