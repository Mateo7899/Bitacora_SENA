package com.example.bitcorasena.ui.observaciones

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.bitcorasena.R
import com.example.bitcorasena.databinding.FragmentPantallaVaciaBinding

class ObservacionesFragment : Fragment() {

    private var _binding: FragmentPantallaVaciaBinding? = null
    private val binding get() = requireNotNull(_binding)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPantallaVaciaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.encabezadoPantalla.tituloPantalla.text = getString(R.string.tab_observaciones)
        binding.encabezadoPantalla.subtituloPantalla.text = getString(
            requireArguments().getInt(ARG_SUBTITULO_RES_ID)
        )
        binding.textoVacio.text = getString(
            requireArguments().getInt(ARG_MENSAJE_VACIO_RES_ID)
        )
        binding.iconoVacio.setImageResource(
            requireArguments().getInt(ARG_ICONO_RES_ID)
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_SUBTITULO_RES_ID = "arg_subtitulo_res_id"
        private const val ARG_MENSAJE_VACIO_RES_ID = "arg_mensaje_vacio_res_id"
        private const val ARG_ICONO_RES_ID = "arg_icono_res_id"

        fun newInstance(subtituloResId: Int, mensajeVacioResId: Int, iconoResId: Int): ObservacionesFragment {
            return ObservacionesFragment().apply {
                arguments = Bundle().apply {
                    putInt(ARG_SUBTITULO_RES_ID, subtituloResId)
                    putInt(ARG_MENSAJE_VACIO_RES_ID, mensajeVacioResId)
                    putInt(ARG_ICONO_RES_ID, iconoResId)
                }
            }
        }
    }
}
