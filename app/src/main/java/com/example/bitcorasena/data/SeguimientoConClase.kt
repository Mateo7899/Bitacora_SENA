package com.example.bitcorasena.data

import androidx.room.Embedded
import androidx.room.Relation

/**
 * Seguimiento junto con la clase a la que pertenece.
 * Se usa en la lista para mostrar la ficha y el tema sin consultas extra
 * desde la pantalla.
 */
data class SeguimientoConClase(
    @Embedded val seguimiento: Seguimiento,
    @Relation(parentColumn = "claseId", entityColumn = "id")
    val clase: Clase
)
