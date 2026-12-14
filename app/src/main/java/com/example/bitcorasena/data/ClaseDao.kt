package com.example.bitcorasena.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClaseDao {

    @Insert
    suspend fun insertar(clase: Clase)

    @Query("SELECT * FROM clases WHERE id = :id LIMIT 1")
    suspend fun obtenerPorId(id: Long): Clase?

    @Update
    suspend fun actualizar(clase: Clase)

    /**
     * Clases más recientes primero. A igual fecha, gana la última registrada.
     */
    @Query("SELECT * FROM clases ORDER BY fecha DESC, id DESC")
    fun observarTodas(): Flow<List<Clase>>
}
