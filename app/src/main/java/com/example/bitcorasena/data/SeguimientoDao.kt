package com.example.bitcorasena.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SeguimientoDao {

    @Insert
    suspend fun insertar(seguimiento: Seguimiento)

    @Query("SELECT * FROM seguimientos WHERE id = :id LIMIT 1")
    suspend fun obtenerPorId(id: Long): Seguimiento?

    @Update
    suspend fun actualizar(seguimiento: Seguimiento)

    @Query("UPDATE seguimientos SET estado = :estado WHERE id = :id")
    suspend fun actualizarEstado(id: Long, estado: EstadoSeguimiento)

    @Query("DELETE FROM seguimientos WHERE id = :id")
    suspend fun eliminarPorId(id: Long)

    /**
     * Seguimientos m�s recientes primero. A igual fecha, gana el �ltimo
     * registrado.
     */
    @Transaction
    @Query("SELECT * FROM seguimientos ORDER BY fecha DESC, id DESC")
    fun observarTodos(): Flow<List<SeguimientoConClase>>
}
