package com.example.bitcorasena.data

import androidx.room.Embedded
import androidx.room.Relation

/**
 * Observación junto con la clase a la que pertenece.
 * Se usa en la lista para mostrar la ficha y el tema sin consultas extra
 * desde la pantalla.
 */
data class ObservacionConClase(
    @Embedded val observacion: Observacion,
    @Relation(parentColumn = "claseId", entityColumn = "id")
    val clase: Clase
)
