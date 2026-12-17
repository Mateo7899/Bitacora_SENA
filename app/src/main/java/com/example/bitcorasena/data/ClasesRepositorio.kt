package com.example.bitcorasena.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Envoltorio fino sobre el DAO: la interfaz que usan las pantallas.
 */
class ClasesRepositorio(private val dao: ClaseDao) {

    suspend fun insertar(clase: Clase) = dao.insertar(clase)

    suspend fun obtenerPorId(id: Long) = dao.obtenerPorId(id)

    suspend fun actualizar(clase: Clase) = dao.actualizar(clase)

    suspend fun contarObservaciones(claseId: Long): Int = dao.contarObservaciones(claseId)

    suspend fun contarSeguimientos(claseId: Long): Int = dao.contarSeguimientos(claseId)

    suspend fun eliminarSiNoTieneDependencias(id: Long): ResultadoBorradoClase =
        dao.eliminarSiNoTieneDependencias(id)

    fun observarTodas(): Flow<List<Clase>> = dao.observarTodas()

    companion object {
        @Volatile
        private var instancia: ClasesRepositorio? = null

        fun obtener(context: Context): ClasesRepositorio {
            return instancia ?: synchronized(this) {
                instancia ?: ClasesRepositorio(
                    BitacoraDatabase.obtener(context.applicationContext).claseDao()
                ).also { instancia = it }
            }
        }
    }
}
