package com.example.bitcorasena.ui.perfil

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.bitcorasena.R
import com.example.bitcorasena.data.PerfilLocal
import com.example.bitcorasena.databinding.FragmentPerfilBinding

class PerfilFragment : Fragment() {

    private var _binding: FragmentPerfilBinding? = null
    private val binding get() = requireNotNull(_binding)

    private lateinit var perfilLocal: PerfilLocal

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPerfilBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        perfilLocal = PerfilLocal(requireContext())

        binding.encabezadoPantalla.tituloPantalla.text = getString(R.string.tab_perfil)
        binding.encabezadoPantalla.subtituloPantalla.text = getString(R.string.subtitulo_perfil)

        cargarDatos()
        configurarAcciones()
    }

    private fun cargarDatos() {
        binding.inputNombre.setText(perfilLocal.obtenerNombre())
        binding.inputAreaPrograma.setText(perfilLocal.obtenerAreaPrograma())
    }

    private fun configurarAcciones() {
        binding.botonGuardarPerfil.setOnClickListener {
            val nombre = binding.inputNombre.text?.toString().orEmpty().trim()
            val areaPrograma = binding.inputAreaPrograma.text?.toString().orEmpty().trim()

            perfilLocal.guardar(nombre = nombre, areaPrograma = areaPrograma)

            // Refleja en pantalla los valores ya normalizados (sin espacios sobrantes).
            binding.inputNombre.setText(nombre)
            binding.inputAreaPrograma.setText(areaPrograma)

            Toast.makeText(
                requireContext(),
                R.string.mensaje_perfil_guardado,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(): PerfilFragment = PerfilFragment()
    }
}
