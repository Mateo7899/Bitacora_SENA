package com.example.bitcorasena.ui.clases

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.bitcorasena.R
import com.example.bitcorasena.databinding.FragmentClasesBinding

class ClasesFragment : Fragment() {

    private var _binding: FragmentClasesBinding? = null
    private val binding get() = requireNotNull(_binding)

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

        binding.botonNuevaClase.setOnClickListener {
            val actual = parentFragmentManager.findFragmentById(R.id.contenedor_pantallas)
            if (actual is NuevaClaseFragment) return@setOnClickListener
            if (parentFragmentManager.isStateSaved) return@setOnClickListener

            // Deshabilita el botón para evitar dobles toques mientras se procesa.
            binding.botonNuevaClase.isEnabled = false

            // commit() es asíncrono; por eso se deshabilita el botón para evitar
            // dobles toques. No se usa commitNow() porque es incompatible con
            // addToBackStack. addToBackStack se mantiene para que el botón atrás
            // vuelva a la lista de Clases.
            parentFragmentManager.beginTransaction()
                .replace(R.id.contenedor_pantallas, NuevaClaseFragment())
                .addToBackStack(null)
                .commit()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}