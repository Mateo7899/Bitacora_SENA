package com.example.bitcorasena

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.example.bitcorasena.databinding.ActivityMainBinding
import com.example.bitcorasena.ui.clases.ClasesFragment
import com.example.bitcorasena.ui.clases.NuevaClaseFragment
import com.example.bitcorasena.ui.historial.HistorialFragment
import com.example.bitcorasena.ui.inicio.InicioFragment
import com.example.bitcorasena.ui.observaciones.NuevaObservacionFragment
import com.example.bitcorasena.ui.observaciones.ObservacionesFragment
import com.example.bitcorasena.ui.perfil.PerfilFragment
import com.example.bitcorasena.ui.seguimientos.NuevoSeguimientoFragment
import com.example.bitcorasena.ui.seguimientos.SeguimientosFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        aplicarInsetsDelSistema()
        configurarNavegacionInferior(savedInstanceState)
    }

    /**
     * Con edge-to-edge el contenido pasa por debajo de las barras del sistema:
     * el inset superior y los laterales van al contenedor de pantallas, y el
     * inferior y los laterales a la barra inferior.
     *
     * El inset inferior se suma como padding adicional al root de la barra
     * (wrap_content), así la barra crece hacia arriba y el BottomNavigationView
     * no pierde altura. Se captura el padding base una sola vez para no
     * acumularlo en reaplicaciones del listener.
     */
    private fun aplicarInsetsDelSistema() {
        val paddingInferiorBaseBarra = binding.barraInferior.root.paddingBottom
        // Se desactiva el manejo automático de insets del BNV para evitar
        // doble aplicación/recorte; el padding lo aplica el root de la barra.
        ViewCompat.setOnApplyWindowInsetsListener(binding.barraInferior.bottomNavigation) { _, insets ->
            insets
        }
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
                bottom = paddingInferiorBaseBarra + barras.bottom
            )
            windowInsets
        }
    }

    private fun configurarNavegacionInferior(savedInstanceState: Bundle?) {
        binding.barraInferior.bottomNavigation.setOnItemSelectedListener { item ->
            abrirPestana(item.itemId)
            true
        }
        binding.barraInferior.bottomNavigation.setOnItemReselectedListener {
            // Sin acción al volver a tocar la pestaña actual.
        }

        // Pestaña inicial: Inicio. Solo al crear por primera vez para no duplicar
        // el fragment que el sistema restaura tras un cambio de configuración.
        if (savedInstanceState == null) {
            binding.barraInferior.bottomNavigation.selectedItemId = R.id.nav_inicio
            // La asignación de selectedItemId dispara el listener; esta llamada queda
            // como único punto de entrada seguro gracias a la guarda de abrirPestana().
            abrirPestana(R.id.nav_inicio)
        }
    }

    private fun abrirPestana(itemId: Int) {
        // Con estado guardado no se pueden ejecutar transacciones; commitNow()
        // lanzaría excepción, así que se sale sin tocar el contenedor.
        if (supportFragmentManager.isStateSaved) return

        val fragmentActual = supportFragmentManager.findFragmentById(R.id.contenedor_pantallas)
        if (fragmentActual != null && correspondeAPestana(fragmentActual, itemId)) {
            return
        }

        // Limpia pantallas hijas (por ejemplo Nueva clase) solo cuando exista algo
        // en el back stack, y de forma síncrona para no mezclar transacciones.
        if (supportFragmentManager.backStackEntryCount > 0) {
            supportFragmentManager.popBackStackImmediate(
                null,
                FragmentManager.POP_BACK_STACK_INCLUSIVE
            )
        }

        // Tras el pop, el fragment visible puede ser ya el de la pestaña destino
        // (por ejemplo, volver de Nueva clase a la pestaña Clases). Se vuelve a
        // comprobar para evitar un replace innecesario.
        val fragmentVisible = supportFragmentManager.findFragmentById(R.id.contenedor_pantallas)
        if (fragmentVisible != null && correspondeAPestana(fragmentVisible, itemId)) {
            return
        }

        // commitNow(): navegación síncrona e idempotente (evita doble carga cuando
        // selectedItemId dispara el listener y también se llama explícitamente).
        // No se usa con addToBackStack.
        supportFragmentManager.beginTransaction()
            .replace(R.id.contenedor_pantallas, crearFragment(itemId))
            .commitNow()
    }

    private fun crearFragment(itemId: Int): Fragment {
        return when (itemId) {
            R.id.nav_inicio -> InicioFragment()

            R.id.nav_clases -> ClasesFragment()

            R.id.nav_seguimientos -> SeguimientosFragment()

            R.id.nav_observaciones -> ObservacionesFragment()

            R.id.nav_perfil -> PerfilFragment.newInstance()

            else -> InicioFragment()
        }
    }

    private fun crearFormulario(itemId: Int): Fragment? {
        return when (itemId) {
            R.id.nav_clases -> NuevaClaseFragment()
            R.id.nav_seguimientos -> NuevoSeguimientoFragment()
            R.id.nav_observaciones -> NuevaObservacionFragment()
            else -> null
        }
    }

    /**
     * Selecciona una pestaña de la barra inferior. La asignación dispara el
     * listener de navegación y reutiliza la lógica existente de abrirPestana().
     * Si la pestaña ya está seleccionada, el sistema no vuelve a notificar.
     */
    fun seleccionarPestana(itemId: Int) {
        binding.barraInferior.bottomNavigation.selectedItemId = itemId
    }

    /**
     * Abre el formulario de la pestaña indicada desde otra pantalla (por
     * ejemplo, los accesos rápidos de Inicio). Primero selecciona la pestaña
     * para dejar visible su lista base y luego apila el formulario encima.
     *
     * Se usa commit() (no commitNow()) porque addToBackStack es incompatible
     * con commitNow(). El back stack se mantiene para que el botón atrás y el
     * guardado exitoso vuelvan con popBackStack() a la lista de la pestaña.
     */
    fun abrirFormulario(itemId: Int) {
        if (supportFragmentManager.isStateSaved) return

        val formulario = crearFormulario(itemId) ?: return

        // Evita reabrir el mismo formulario si ya quedó visible (doble toque rápido).
        val actual = supportFragmentManager.findFragmentById(R.id.contenedor_pantallas)
        if (actual != null && actual.javaClass == formulario.javaClass) return

        // Deja activa la pestaña destino antes de apilar el formulario.
        seleccionarPestana(itemId)

        if (supportFragmentManager.isStateSaved) return

        supportFragmentManager.beginTransaction()
            .replace(R.id.contenedor_pantallas, formulario)
            .addToBackStack(null)
            .commit()
        // Se ejecuta de inmediato para que el formulario quede aplicado y un
        // segundo toque rápido lo detecte por javaClass antes de apilar otro.
        supportFragmentManager.executePendingTransactions()
    }

    /**
     * Abre la pantalla Historial apilada sobre Inicio. No crea una pestaña nueva.
     */
    fun abrirHistorial() {
        if (supportFragmentManager.isStateSaved) return

        val actual = supportFragmentManager.findFragmentById(R.id.contenedor_pantallas)
        if (actual is HistorialFragment) return

        // Deja activa la pestaña Inicio antes de apilar el historial.
        seleccionarPestana(R.id.nav_inicio)

        if (supportFragmentManager.isStateSaved) return

        supportFragmentManager.beginTransaction()
            .replace(R.id.contenedor_pantallas, HistorialFragment())
            .addToBackStack(null)
            .commit()
        supportFragmentManager.executePendingTransactions()
    }

    private fun correspondeAPestana(fragment: Fragment, itemId: Int): Boolean {
        return when (itemId) {
            R.id.nav_inicio -> fragment is InicioFragment || fragment is HistorialFragment
            // NuevaClaseFragment es una pantalla hija de la pestaña Clases: debe
            // tratarse como "ya en Clases" para que al rotar/restaurar la selección
            // no se haga pop ni replace y se conserve lo digitado.
            R.id.nav_clases -> fragment is ClasesFragment || fragment is NuevaClaseFragment
            // NuevoSeguimientoFragment es una pantalla hija de la pestaña
            // Seguimientos: se trata como "ya en Seguimientos" para que al
            // rotar/restaurar no se haga pop ni replace y se conserve lo digitado.
            R.id.nav_seguimientos -> fragment is SeguimientosFragment ||
                fragment is NuevoSeguimientoFragment
            // NuevaObservacionFragment es una pantalla hija de la pestaña
            // Observaciones: se trata como "ya en Observaciones" para que al
            // rotar/restaurar no se haga pop ni replace y se conserve lo digitado.
            R.id.nav_observaciones -> fragment is ObservacionesFragment ||
                fragment is NuevaObservacionFragment
            R.id.nav_perfil -> fragment is PerfilFragment
            else -> false
        }
    }
}