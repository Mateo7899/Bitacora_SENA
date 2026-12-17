package com.example.bitcorasena.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Envoltorio fino sobre el DAO: la interfaz que usan las pantallas.
 */
class ObservacionesRepositorio(private val dao: ObservacionDao) {

    suspend fun insertar(observacion: Observacion) = dao.insertar(observacion)

    suspend fun obtenerPorId(id: Long): Observacion? = dao.obtenerPorId(id)

    suspend fun actualizar(observacion: Observacion) = dao.actualizar(observacion)

    suspend fun actualizarEstado(id: Long, estado: EstadoObservacion) =
        dao.actualizarEstado(id, estado)

    suspend fun eliminar(id: Long) = dao.eliminarPorId(id)

    fun observarTodas(): Flow<List<ObservacionConClase>> = dao.observarTodas()

    companion object {
        @Volatile
        private var instancia: ObservacionesRepositorio? = null

        fun obtener(context: Context): ObservacionesRepositorio {
            return instancia ?: synchronized(this) {
                instancia ?: ObservacionesRepositorio(
                    BitacoraDatabase.obtener(context.applicationContext).observacionDao()
                ).also { instancia = it }
            }
        }
    }
}
