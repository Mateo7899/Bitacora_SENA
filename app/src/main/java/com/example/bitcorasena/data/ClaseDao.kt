package com.example.bitcorasena.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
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

    @Query("SELECT COUNT(*) FROM observaciones WHERE claseId = :claseId")
    suspend fun contarObservaciones(claseId: Long): Int

    @Query("SELECT COUNT(*) FROM seguimientos WHERE claseId = :claseId")
    suspend fun contarSeguimientos(claseId: Long): Int

    @Query("DELETE FROM clases WHERE id = :id")
    suspend fun eliminarPorId(id: Long)

    /**
     * Borra la clase solo si no tiene observaciones ni seguimientos asociados.
     * Conteo y borrado van en la misma transacción para evitar condición de carrera.
     */
    @Transaction
    suspend fun eliminarSiNoTieneDependencias(id: Long): ResultadoBorradoClase {
        val observaciones = contarObservaciones(id)
        val seguimientos = contarSeguimientos(id)
        if (observaciones == 0 && seguimientos == 0) {
            eliminarPorId(id)
            return ResultadoBorradoClase(eliminada = true, observaciones = 0, seguimientos = 0)
        }
        return ResultadoBorradoClase(
            eliminada = false,
            observaciones = observaciones,
            seguimientos = seguimientos
        )
    }

    /**
     * Clases m�s recientes primero. A igual fecha, gana la �ltima registrada.
     */
    @Query("SELECT * FROM clases ORDER BY fecha DESC, id DESC")
    fun observarTodas(): Flow<List<Clase>>
}
