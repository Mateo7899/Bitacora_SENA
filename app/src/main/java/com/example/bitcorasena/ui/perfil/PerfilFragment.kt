package com.example.bitcorasena.ui.perfil

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.bitcorasena.MainActivity
import com.example.bitcorasena.R
import com.example.bitcorasena.data.CopiaSeguridadLocal
import com.example.bitcorasena.data.PerfilLocal
import com.example.bitcorasena.databinding.FragmentPerfilBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PerfilFragment : Fragment() {

    private var _binding: FragmentPerfilBinding? = null
    private val binding get() = requireNotNull(_binding)

    private lateinit var perfilLocal: PerfilLocal
    private var operacionEnCurso = false

    private val launcherExportar = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        ejecutarExportacion(uri)
    }

    private val launcherImportar = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        ejecutarValidacionYConfirmarImportacion(uri)
    }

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

        binding.botonExportarCopia.setOnClickListener {
            if (operacionEnCurso) return@setOnClickListener
            mostrarConfirmacionExportar()
        }

        binding.botonImportarCopia.setOnClickListener {
            if (operacionEnCurso) return@setOnClickListener
            mostrarAvisoAntesDeImportar()
        }
    }

    private fun mostrarConfirmacionExportar() {
        val contexto = context ?: return
        MaterialAlertDialogBuilder(contexto)
            .setTitle(R.string.titulo_exportar_copia)
            .setMessage(R.string.mensaje_confirmar_exportacion)
            .setNegativeButton(R.string.dialogo_cancelar_copia, null)
            .setPositiveButton(R.string.accion_exportar) { _, _ ->
                launcherExportar.launch(CopiaSeguridadLocal.nombreArchivoSugerido())
            }
            .show()
    }

    private fun mostrarAvisoAntesDeImportar() {
        val contexto = context ?: return
        MaterialAlertDialogBuilder(contexto)
            .setTitle(R.string.titulo_importar_copia)
            .setMessage(R.string.mensaje_confirmar_importacion)
            .setNegativeButton(R.string.dialogo_cancelar_copia, null)
            .setPositiveButton(R.string.accion_importar) { _, _ ->
                launcherImportar.launch(arrayOf("application/octet-stream", "application/zip", "*/*"))
            }
            .show()
    }

    private fun ejecutarExportacion(uri: android.net.Uri) {
        val contextoApp = context?.applicationContext ?: return
        cambiarEstadoOperacion(true)
        viewLifecycleOwner.lifecycleScope.launch {
            val resultado = withContext(Dispatchers.IO) {
                runCatching { CopiaSeguridadLocal.exportar(contextoApp, uri) }
                    .onFailure { if (it is CancellationException) throw it }
            }
            if (_binding == null) return@launch
            cambiarEstadoOperacion(false)
            resultado.onSuccess {
                Toast.makeText(contextoApp, R.string.mensaje_exportacion_exitosa, Toast.LENGTH_LONG).show()
            }.onFailure {
                mostrarError(getString(R.string.error_exportar_copia))
            }
        }
    }

    private fun ejecutarValidacionYConfirmarImportacion(uri: android.net.Uri) {
        val contextoApp = context?.applicationContext ?: return
        cambiarEstadoOperacion(true)
        viewLifecycleOwner.lifecycleScope.launch {
            val resultado = withContext(Dispatchers.IO) {
                runCatching { CopiaSeguridadLocal.validarYPreparar(contextoApp, uri) }
                    .onFailure { if (it is CancellationException) throw it }
            }
            if (_binding == null) {
                // Libera temporales si la vista ya no existe.
                resultado.getOrNull()?.tempDir?.deleteRecursively()
                return@launch
            }
            cambiarEstadoOperacion(false)
            resultado.onSuccess { preparada ->
                mostrarConfirmacionImportacion(preparada)
            }.onFailure { e ->
                val mensaje = if (esErrorDeValidacion(e)) {
                    getString(R.string.error_importar_copia_invalida)
                } else {
                    getString(R.string.error_importar_copia_lectura)
                }
                mostrarError(mensaje)
            }
        }
    }

    private fun mostrarConfirmacionImportacion(preparada: CopiaSeguridadLocal.ImportacionPreparada) {
        val contexto = context ?: run {
            preparada.tempDir.deleteRecursively()
            return
        }
        MaterialAlertDialogBuilder(contexto)
            .setTitle(R.string.titulo_importar_copia)
            .setMessage(R.string.mensaje_confirmar_importacion)
            .setNegativeButton(R.string.dialogo_cancelar_copia) { _, _ ->
                preparada.tempDir.deleteRecursively()
            }
            .setOnCancelListener {
                preparada.tempDir.deleteRecursively()
            }
            .setPositiveButton(R.string.accion_importar) { _, _ ->
                ejecutarImportacion(preparada)
            }
            .show()
    }

    private fun ejecutarImportacion(preparada: CopiaSeguridadLocal.ImportacionPreparada) {
        val contextoApp = context?.applicationContext ?: run {
            preparada.tempDir.deleteRecursively()
            return
        }
        cambiarEstadoOperacion(true)
        viewLifecycleOwner.lifecycleScope.launch {
            val resultado = withContext(Dispatchers.IO) {
                runCatching { CopiaSeguridadLocal.aplicarImportacion(contextoApp, preparada) }
                    .onFailure { if (it is CancellationException) throw it }
            }
            resultado.onSuccess {
                Toast.makeText(contextoApp, R.string.mensaje_importacion_exitosa, Toast.LENGTH_LONG).show()
                // Reinicia aunque la vista ya no exista para no dejar el proceso en estado inconsistente.
                reiniciarApp(contextoApp)
            }.onFailure {
                if (_binding == null) return@launch
                cambiarEstadoOperacion(false)
                mostrarError(getString(R.string.error_importar_copia))
            }
        }
    }

    private fun reiniciarApp(contextoApp: android.content.Context) {
        val intent = Intent(contextoApp, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        contextoApp.startActivity(intent)
        activity?.finish()
        Runtime.getRuntime().exit(0)
    }

    private fun cambiarEstadoOperacion(enCurso: Boolean) {
        operacionEnCurso = enCurso
        val habilitar = !enCurso
        _binding?.let {
            it.botonGuardarPerfil.isEnabled = habilitar
            it.botonExportarCopia.isEnabled = habilitar
            it.botonImportarCopia.isEnabled = habilitar
        }
    }

    private fun mostrarError(mensaje: String) {
        val contexto = context ?: return
        MaterialAlertDialogBuilder(contexto)
            .setMessage(mensaje)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun esErrorDeValidacion(error: Throwable): Boolean {
        val mensaje = error.message.orEmpty()
        return mensaje.contains("inv?lid", ignoreCase = true) ||
            mensaje.contains("incompat", ignoreCase = true) ||
            error is org.json.JSONException ||
            error is java.util.zip.ZipException ||
            error is android.database.sqlite.SQLiteException ||
            error is IllegalStateException
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(): PerfilFragment = PerfilFragment()
    }
}
