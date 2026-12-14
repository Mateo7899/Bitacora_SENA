package com.example.bitcorasena.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SeguimientoDao {

    @Insert
    suspend fun insertar(seguimiento: Seguimiento)

    @Query("UPDATE seguimientos SET estado = :estado WHERE id = :id")
    suspend fun actualizarEstado(id: Long, estado: EstadoSeguimiento)

    /**
     * Seguimientos más recientes primero. A igual fecha, gana el último
     * registrado.
     */
    @Transaction
    @Query("SELECT * FROM seguimientos ORDER BY fecha DESC, id DESC")
    fun observarTodos(): Flow<List<SeguimientoConClase>>
}
