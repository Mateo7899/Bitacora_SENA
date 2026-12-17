package com.example.bitcorasena.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ObservacionDao {

    @Insert
    suspend fun insertar(observacion: Observacion)

    @Query("SELECT * FROM observaciones WHERE id = :id LIMIT 1")
    suspend fun obtenerPorId(id: Long): Observacion?

    @Update
    suspend fun actualizar(observacion: Observacion)

    @Query("UPDATE observaciones SET estado = :estado WHERE id = :id")
    suspend fun actualizarEstado(id: Long, estado: EstadoObservacion)

    @Query("DELETE FROM observaciones WHERE id = :id")
    suspend fun eliminarPorId(id: Long)

    /**
     * Observaciones mǭs recientes primero. A igual fecha, gana la ǧltima
     * registrada.
     */
    @Transaction
    @Query("SELECT * FROM observaciones ORDER BY fecha DESC, id DESC")
    fun observarTodas(): Flow<List<ObservacionConClase>>
}
