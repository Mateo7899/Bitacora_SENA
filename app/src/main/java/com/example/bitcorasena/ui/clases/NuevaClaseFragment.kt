package com.example.bitcorasena.ui.clases

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.bitcorasena.R
import com.example.bitcorasena.databinding.FragmentNuevaClaseBinding
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout

/**
 * Pantalla para registrar una nueva clase.
 * Solo valida los campos y confirma con un Snackbar (aún no guarda datos).
 */
class NuevaClaseFragment : Fragment() {

    private var _binding: FragmentNuevaClaseBinding? = null
    private val binding get() = requireNotNull(_binding)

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

        binding.botonGuardar.setOnClickListener {
            guardarClase()
        }
    }

    private fun guardarClase() {
        val ficha = binding.inputFicha.text?.toString()?.trim().orEmpty()
        val tema = binding.inputTema.text?.toString()?.trim().orEmpty()
        val fecha = binding.inputFecha.text?.toString()?.trim().orEmpty()

        binding.campoFicha.mostrarError(ficha.isEmpty(), R.string.error_ficha_vacia)
        binding.campoTema.mostrarError(tema.isEmpty(), R.string.error_tema_vacio)
        binding.campoFecha.mostrarError(fecha.isEmpty(), R.string.error_fecha_vacia)

        if (ficha.isEmpty() || tema.isEmpty() || fecha.isEmpty()) return

        val mensaje = getString(R.string.mensaje_datos_validos, ficha, tema, fecha)
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_LONG).show()
    }

    private fun TextInputLayout.mostrarError(vacio: Boolean, mensaje: Int) {
        error = if (vacio) getString(mensaje) else null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
