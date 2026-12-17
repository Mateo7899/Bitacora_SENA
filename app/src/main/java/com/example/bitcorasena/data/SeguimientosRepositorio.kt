package com.example.bitcorasena.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/**
 * Envoltorio fino sobre el DAO: la interfaz que usan las pantallas.
 */
class SeguimientosRepositorio(private val dao: SeguimientoDao) {

    suspend fun insertar(seguimiento: Seguimiento) = dao.insertar(seguimiento)

    suspend fun obtenerPorId(id: Long): Seguimiento? = dao.obtenerPorId(id)

    suspend fun actualizar(seguimiento: Seguimiento) = dao.actualizar(seguimiento)

    suspend fun actualizarEstado(id: Long, estado: EstadoSeguimiento) =
        dao.actualizarEstado(id, estado)

    suspend fun eliminar(id: Long) = dao.eliminarPorId(id)

    fun observarTodos(): Flow<List<SeguimientoConClase>> = dao.observarTodos()

    companion object {
        @Volatile
        private var instancia: SeguimientosRepositorio? = null

        fun obtener(context: Context): SeguimientosRepositorio {
            return instancia ?: synchronized(this) {
                instancia ?: SeguimientosRepositorio(
                    BitacoraDatabase.obtener(context.applicationContext).seguimientoDao()
                ).also { instancia = it }
            }
        }
    }
}
