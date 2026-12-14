package com.example.bitcorasena.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Seguimiento asociado a una clase: registra un avance o situación a revisar.
 * El detalle es obligatorio.
 * No se permite borrar una clase que tenga seguimientos (RESTRICT).
 */
@Entity(
    tableName = "seguimientos",
    foreignKeys = [
        ForeignKey(
            entity = Clase::class,
            parentColumns = ["id"],
            childColumns = ["claseId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("claseId")]
)
data class Seguimiento(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val claseId: Long,
    val fecha: LocalDate,
    val detalle: String,
    val estado: EstadoSeguimiento
)
