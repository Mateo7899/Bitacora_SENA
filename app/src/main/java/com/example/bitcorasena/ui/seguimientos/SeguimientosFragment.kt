package com.example.bitcorasena.ui.seguimientos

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
import com.example.bitcorasena.data.EstadoSeguimiento
import com.example.bitcorasena.data.Seguimiento
import com.example.bitcorasena.data.SeguimientoConClase
import com.example.bitcorasena.data.SeguimientosRepositorio
import com.example.bitcorasena.databinding.FragmentSeguimientosBinding
import com.example.bitcorasena.databinding.ItemSeguimientoBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class SeguimientosFragment : Fragment() {

    private var _binding: FragmentSeguimientosBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val repositorio: SeguimientosRepositorio by lazy {
        SeguimientosRepositorio.obtener(requireContext().applicationContext)
    }

    private val formatoFecha: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSeguimientosBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.encabezadoPantalla.tituloPantalla.text = getString(R.string.tab_seguimientos)
        binding.encabezadoPantalla.subtituloPantalla.text =
            getString(R.string.subtitulo_seguimientos)

        observarSeguimientos()

        // El botón se deshabilita al navegar a Nuevo seguimiento; se repone de
        // forma explícita cada vez que se crea la vista de esta pantalla.
        binding.botonNuevoSeguimiento.isEnabled = true

        binding.botonNuevoSeguimiento.setOnClickListener {
            abrirFormularioSeguimiento(null)
        }
    }

    /**
     * La lista se refresca sola con el Flow de Room: al volver de Nuevo
     * seguimiento, o al cambiar un estado, llega la lista actualizada.
     */
    private fun observarSeguimientos() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repositorio.observarTodos()
                    .catch { error ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar los seguimientos", error)
                        mostrarError()
                    }
                    .collect { seguimientos ->
                        pintarSeguimientos(seguimientos)
                    }
            }
        }
    }

    private fun pintarSeguimientos(seguimientos: List<SeguimientoConClase>) {
        binding.listaSeguimientos.removeAllViews()

        val haySeguimientos = seguimientos.isNotEmpty()
        binding.listaSeguimientos.isVisible = haySeguimientos
        binding.textoVacio.isVisible = !haySeguimientos
        binding.textoVacio.text = getString(R.string.vacio_seguimientos)

        seguimientos.forEach { seguimientoConClase ->
            val item = ItemSeguimientoBinding.inflate(
                layoutInflater,
                binding.listaSeguimientos,
                false
            )
            val seguimiento = seguimientoConClase.seguimiento

            item.textoDetalle.text = seguimiento.detalle
            item.textoMeta.text = getString(
                R.string.detalle_seguimiento,
                seguimientoConClase.clase.ficha,
                seguimientoConClase.clase.tema,
                formatearFecha(seguimiento.fecha)
            )
            pintarEstado(item, seguimiento.estado)

            item.botonEstado.isEnabled = true
            item.botonEstado.setOnClickListener {
                alternarEstado(item.botonEstado, seguimiento)
            }
            item.root.setOnClickListener {
                abrirFormularioSeguimiento(seguimiento.id)
            }

            binding.listaSeguimientos.addView(item.root)
        }
    }

    private fun pintarEstado(item: ItemSeguimientoBinding, estado: EstadoSeguimiento) {
        val esAbierto = estado == EstadoSeguimiento.ABIERTO
        val estadoActual = getString(
            if (esAbierto) R.string.estado_abierto else R.string.estado_cerrado
        )

        item.botonEstado.setText(
            if (esAbierto) R.string.estado_abierto else R.string.estado_cerrado
        )

        // El estado se anuncia una sola vez con stateDescription; la
        // descripción del botón solo indica la acción que hace al tocarlo.
        ViewCompat.setStateDescription(item.botonEstado, estadoActual)
        item.botonEstado.contentDescription = getString(
            if (esAbierto) R.string.accion_marcar_cerrado else R.string.accion_marcar_abierto
        )

        val fondo = if (esAbierto) R.color.fondo_estado_abierto else R.color.fondo_estado_cerrado
        val texto = if (esAbierto) R.color.texto_estado_abierto else R.color.texto_estado_cerrado
        val contexto = item.root.context

        item.botonEstado.backgroundTintList = ContextCompat.getColorStateList(contexto, fondo)
        item.botonEstado.setTextColor(ContextCompat.getColorStateList(contexto, texto))
    }

    /**
     * Alterna el estado del seguimiento. Mientras se actualiza, el control
     * queda deshabilitado para evitar dobles toques.
     */
    private fun alternarEstado(boton: View, seguimiento: Seguimiento) {
        if (!boton.isEnabled) return

        val nuevoEstado = if (seguimiento.estado == EstadoSeguimiento.ABIERTO) {
            EstadoSeguimiento.CERRADO
        } else {
            EstadoSeguimiento.ABIERTO
        }

        boton.isEnabled = false

        // La actualización se ata al ciclo de vida del fragment para que una
        // recreación de la vista no cancele la escritura. El repintado lo hace
        // el Flow cuando Room notifica el cambio.
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repositorio.actualizarEstado(seguimiento.id, nuevoEstado)
                }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (error: Exception) {
                Log.e(ETIQUETA_LOG, "No se pudo cambiar el estado del seguimiento", error)
                // Sin binding no hay vista viva: no se intenta mostrar el aviso.
                _binding?.root?.let { raiz ->
                    if (isAdded && raiz.isAttachedToWindow) {
                        Snackbar.make(
                            raiz,
                            R.string.error_actualizar_seguimiento,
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

    private fun abrirFormularioSeguimiento(seguimientoId: Long?) {
        val actual = parentFragmentManager.findFragmentById(R.id.contenedor_pantallas)
        if (actual is NuevoSeguimientoFragment) return
        if (parentFragmentManager.isStateSaved) return

        // Deshabilita el bot�n para evitar dobles toques mientras se procesa.
        binding.botonNuevoSeguimiento.isEnabled = false

        val fragmento = NuevoSeguimientoFragment().apply {
            if (seguimientoId != null) {
                arguments = Bundle().apply {
                    putLong(ARG_SEGUIMIENTO_ID, seguimientoId)
                }
            }
        }

        // commit() es as�ncrono; addToBackStack se mantiene para que el
        // bot�n atr�s del sistema vuelva a la lista de Seguimientos.
        parentFragmentManager.beginTransaction()
            .replace(R.id.contenedor_pantallas, fragmento)
            .addToBackStack(null)
            .commit()
    }

    private fun mostrarError() {
        _binding?.let { vista ->
            vista.listaSeguimientos.removeAllViews()
            vista.listaSeguimientos.isVisible = false
            vista.textoVacio.isVisible = true
            vista.textoVacio.text = getString(R.string.error_cargar_seguimientos)
        }
    }

    private fun formatearFecha(fecha: LocalDate): String = fecha.format(formatoFecha)

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ETIQUETA_LOG = "SeguimientosFragment"
        const val ARG_SEGUIMIENTO_ID = "seguimiento_id"
    }
}
