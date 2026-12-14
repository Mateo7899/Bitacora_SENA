package com.example.bitcorasena.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ObservacionDao {

    @Insert
    suspend fun insertar(observacion: Observacion)

    @Query("UPDATE observaciones SET estado = :estado WHERE id = :id")
    suspend fun actualizarEstado(id: Long, estado: EstadoObservacion)

    /**
     * Observaciones más recientes primero. A igual fecha, gana la última
     * registrada.
     */
    @Transaction
    @Query("SELECT * FROM observaciones ORDER BY fecha DESC, id DESC")
    fun observarTodas(): Flow<List<ObservacionConClase>>
}
