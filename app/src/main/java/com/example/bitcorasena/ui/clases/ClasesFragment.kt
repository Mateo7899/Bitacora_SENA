package com.example.bitcorasena.ui.clases

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.bitcorasena.R
import com.example.bitcorasena.data.Clase
import com.example.bitcorasena.data.ClasesRepositorio
import com.example.bitcorasena.databinding.FragmentClasesBinding
import com.example.bitcorasena.databinding.ItemClaseBinding
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class ClasesFragment : Fragment() {

    private var _binding: FragmentClasesBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val repositorio: ClasesRepositorio by lazy {
        ClasesRepositorio.obtener(requireContext().applicationContext)
    }

    private val formatoFecha: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentClasesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.encabezadoPantalla.tituloPantalla.text = getString(R.string.tab_clases)
        binding.encabezadoPantalla.subtituloPantalla.text = getString(R.string.subtitulo_clases)

        observarClases()

        // El botón se deshabilita al navegar a Nueva clase; se repone de forma
        // explícita cada vez que se crea la vista de esta pantalla.
        binding.botonNuevaClase.isEnabled = true

        binding.botonNuevaClase.setOnClickListener {
            abrirFormularioClase(null)
        }
    }

    /**
     * La lista se refresca sola con el Flow de Room: al volver de Nueva clase
     * el fragment vuelve a STARTED y recibe la lista actualizada.
     */
    private fun observarClases() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                repositorio.observarTodas()
                    .catch { error ->
                        Log.e(ETIQUETA_LOG, "No se pudieron cargar las clases", error)
                        mostrarError()
                    }
                    .collect { clases ->
                        pintarClases(clases)
                    }
            }
        }
    }

    private fun pintarClases(clases: List<Clase>) {
        binding.listaClases.removeAllViews()

        val hayClases = clases.isNotEmpty()
        binding.listaClases.isVisible = hayClases
        binding.textoVacio.isVisible = !hayClases
        binding.textoVacio.text = getString(R.string.vacio_clases)

        clases.forEach { clase ->
            val item = ItemClaseBinding.inflate(layoutInflater, binding.listaClases, false)
            item.textoTema.text = clase.tema
            item.textoDetalle.text = getString(
                R.string.detalle_clase,
                clase.ficha,
                formatearFecha(clase.fecha)
            )
            item.root.setOnClickListener {
                abrirFormularioClase(clase.id)
            }
            binding.listaClases.addView(item.root)
        }
    }

    private fun abrirFormularioClase(claseId: Long?) {
        val actual = parentFragmentManager.findFragmentById(R.id.contenedor_pantallas)
        if (actual is NuevaClaseFragment) return
        if (parentFragmentManager.isStateSaved) return

        // Deshabilita el botón para evitar dobles toques mientras se procesa.
        binding.botonNuevaClase.isEnabled = false

        val fragmento = NuevaClaseFragment().apply {
            if (claseId != null) {
                arguments = Bundle().apply {
                    putLong(ARG_CLASE_ID, claseId)
                }
            }
        }

        // commit() es asíncrono; por eso se deshabilita el botón para evitar
        // dobles toques. No se usa commitNow() porque es incompatible con
        // addToBackStack. addToBackStack se mantiene para que el botón atrás
        // vuelva a la lista de Clases.
        parentFragmentManager.beginTransaction()
            .replace(R.id.contenedor_pantallas, fragmento)
            .addToBackStack(null)
            .commit()
    }

    private fun formatearFecha(fecha: LocalDate): String = fecha.format(formatoFecha)

    private fun mostrarError() {
        _binding?.let { vista ->
            vista.listaClases.removeAllViews()
            vista.listaClases.isVisible = false
            vista.textoVacio.isVisible = true
            vista.textoVacio.text = getString(R.string.error_cargar_clases)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ETIQUETA_LOG = "ClasesFragment"
        const val ARG_CLASE_ID = "clase_id"
    }
}
