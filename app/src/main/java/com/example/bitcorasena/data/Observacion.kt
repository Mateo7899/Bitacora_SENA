package com.example.bitcorasena.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Observación de una clase: algo que no se cumplió o falló.
 * La descripción es obligatoria.
 * No se permite borrar una clase que tenga observaciones (RESTRICT).
 */
@Entity(
    tableName = "observaciones",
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
data class Observacion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val claseId: Long,
    val fecha: LocalDate,
    val descripcion: String,
    val estado: EstadoObservacion
)
