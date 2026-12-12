package com.example.bitcorasena

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.bitcorasena.databinding.ActivityMainBinding
import com.example.bitcorasena.ui.clases.NuevaClaseFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        aplicarInsetsDelSistema()

        // La pantalla visible corresponde al tab Clases.
        binding.barraInferior.bottomNavigation.selectedItemId = R.id.nav_clases

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.contenedor_pantallas, NuevaClaseFragment())
                .commit()
        }
    }

    /**
     * Con edge-to-edge el contenido pasa por debajo de las barras del sistema:
     * el inset superior y los laterales van al contenedor de pantallas, y el
     * inferior y los laterales a la barra inferior.
     */
    private fun aplicarInsetsDelSistema() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val barras = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.contenedorPantallas.updatePadding(
                left = barras.left,
                top = barras.top,
                right = barras.right
            )
            binding.barraInferior.root.updatePadding(
                left = barras.left,
                right = barras.right,
                bottom = barras.bottom
            )
            windowInsets
        }
    }
}
