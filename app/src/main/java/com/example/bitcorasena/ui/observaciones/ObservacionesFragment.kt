package com.example.bitcorasena.ui.observaciones

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.bitcorasena.R
import com.example.bitcorasena.data.EstadoObservacion
import com.example.bitcorasena.data.Observacion
import com.example.bitcorasena.data.ObservacionConClase
import com.example.bitcorasena.data.ObservacionesRepositorio
import com.example.bitcorasena.databinding.FragmentObservacionesBinding
import com.example.bitcorasena.databinding.ItemObservacionBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class ObservacionesFragment : Fragment() {

    private var _binding: FragmentObservacionesBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val repositorio: ObservacionesRepositorio by lazy {
        ObservacionesRepositorio.obtener(requireContext().applicationContext)
    }

    private val formatoFecha: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentObservacionesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.encabezadoPantalla.tituloPantalla.text = getString(R.string.tab_observaciones)
        binding.encabezadoPantalla.subtituloPantalla.text =
            getString(R.string.subtitulo_observaciones)

        observarObservaciones()

        // El botón se deshabilita al navegar a Nueva observación; se repone de
        // forma explícita cada vez que se crea la vista de esta pantalla.
        binding.botonNuevaObservacion.isEnabled = true

        binding.botonNuevaObservacion.setOnClickListener {
            abrirFormularioObservacion(null)
        }
    }

    /**
     * La lista se refresca sola con el Flow de Room: al volver de Nueva
     * observación, o al cambiar un estado, llega la lista actualizada.
     */
    private fun observarObservaciones() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repositorio.observarTodas()
                    .catch { error ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar las observaciones", error)
                        mostrarError()
                    }
                    .collect { observaciones ->
                        pintarObservaciones(observaciones)
                    }
            }
        }
    }

    private fun pintarObservaciones(observaciones: List<ObservacionConClase>) {
        binding.listaObservaciones.removeAllViews()

        val hayObservaciones = observaciones.isNotEmpty()
        binding.listaObservaciones.isVisible = hayObservaciones
        binding.textoVacio.isVisible = !hayObservaciones
        binding.textoVacio.text = getString(R.string.vacio_observaciones)

        observaciones.forEach { observacionConClase ->
            val item = ItemObservacionBinding.inflate(
                layoutInflater,
                binding.listaObservaciones,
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
            pintarEstado(item, observacion.estado)

            item.botonEstado.isEnabled = true
            item.botonEstado.setOnClickListener {
                alternarEstado(item.botonEstado, observacion)
            }
            item.root.setOnClickListener {
                abrirFormularioObservacion(observacion.id)
            }

            binding.listaObservaciones.addView(item.root)
        }
    }

    private fun pintarEstado(item: ItemObservacionBinding, estado: EstadoObservacion) {
        val esPendiente = estado == EstadoObservacion.PENDIENTE
        val estadoActual = getString(
            if (esPendiente) R.string.estado_pendiente else R.string.estado_resuelta
        )

        item.botonEstado.setText(
            if (esPendiente) R.string.estado_pendiente else R.string.estado_resuelta
        )

        // El estado se anuncia una sola vez con stateDescription; la
        // descripción del botón solo indica la acción que hace al tocarlo.
        ViewCompat.setStateDescription(item.botonEstado, estadoActual)
        item.botonEstado.contentDescription = getString(
            if (esPendiente) R.string.accion_marcar_resuelta else R.string.accion_marcar_pendiente
        )

        val fondo = if (esPendiente) R.color.fondo_estado_pendiente else R.color.fondo_estado_resuelta
        val texto = if (esPendiente) R.color.texto_estado_pendiente else R.color.texto_estado_resuelta
        val contexto = item.root.context

        item.botonEstado.backgroundTintList = ContextCompat.getColorStateList(contexto, fondo)
        item.botonEstado.setTextColor(ContextCompat.getColorStateList(contexto, texto))
    }

    /**
     * Alterna el estado de la observación. Mientras se actualiza, el control
     * queda deshabilitado para evitar dobles toques.
     */
    private fun alternarEstado(boton: View, observacion: Observacion) {
        if (!boton.isEnabled) return

        val nuevoEstado = if (observacion.estado == EstadoObservacion.PENDIENTE) {
            EstadoObservacion.RESUELTA
        } else {
            EstadoObservacion.PENDIENTE
        }

        boton.isEnabled = false

        // La actualización se ata al ciclo de vida del fragment para que una
        // recreación de la vista no cancele la escritura. El repintado lo hace
        // el Flow cuando Room notifica el cambio.
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repositorio.actualizarEstado(observacion.id, nuevoEstado)
                }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                Log.e(ETIQUETA_LOG, "No se pudo cambiar el estado de la observación", error)
                // Sin binding no hay vista viva: no se intenta mostrar el aviso.
                _binding?.root?.let { raiz ->
                    if (isAdded && raiz.isAttachedToWindow) {
                        Snackbar.make(
                            raiz,
                            R.string.error_actualizar_observacion,
                            Snackbar.LENGTH_LONG
                        ).show()
                    }
                }
            } finally {
                // Se usa la referencia capturada de la vista: la lista pudo
                // haberse vuelto a pintar y el binding ya no debe tocarse.
                boton.isEnabled = true
            }
        }
    }

    private fun abrirFormularioObservacion(observacionId: Long?) {
        val actual = parentFragmentManager.findFragmentById(R.id.contenedor_pantallas)
        if (actual is NuevaObservacionFragment) return
        if (parentFragmentManager.isStateSaved) return

        // Deshabilita el bot��n para evitar dobles toques mientras se procesa.
        binding.botonNuevaObservacion.isEnabled = false

        val fragmento = NuevaObservacionFragment().apply {
            if (observacionId != null) {
                arguments = Bundle().apply {
                    putLong(ARG_OBSERVACION_ID, observacionId)
                }
            }
        }

        // commit() es as��ncrono; addToBackStack se mantiene para que el
        // bot��n atrǭs del sistema vuelva a la lista de Observaciones.
        parentFragmentManager.beginTransaction()
            .replace(R.id.contenedor_pantallas, fragmento)
            .addToBackStack(null)
            .commit()
    }

    private fun mostrarError() {
        _binding?.let { vista ->
            vista.listaObservaciones.removeAllViews()
            vista.listaObservaciones.isVisible = false
            vista.textoVacio.isVisible = true
            vista.textoVacio.text = getString(R.string.error_cargar_observaciones)
        }
    }

    private fun formatearFecha(fecha: LocalDate): String = fecha.format(formatoFecha)

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ETIQUETA_LOG = "ObservacionesFragment"
        const val ARG_OBSERVACION_ID = "observacion_id"
    }
}
