package com.example.bitcorasena.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Clase registrada por el docente.
 * La descripción es opcional: se guarda vacía cuando no se escribe nada.
 */
@Entity(tableName = "clases")
data class Clase(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ficha: String,
    val tema: String,
    val fecha: LocalDate,
    val descripcion: String = ""
)
