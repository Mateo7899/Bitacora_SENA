package com.example.bitcorasena.data

import androidx.room.ProvidedTypeConverter
import androidx.room.TypeConverter
import java.time.LocalDate

/**
 * Convierte la fecha para guardarla como número (días desde 1970-01-01)
 * en lugar de texto, y así poder ordenar por fecha directamente en SQLite.
 * Se registra en la base de datos con addTypeConverter().
 */
@ProvidedTypeConverter
class ConvertidorFecha {

    @TypeConverter
    fun deFechaAEntero(fecha: LocalDate): Long = fecha.toEpochDay()

    @TypeConverter
    fun deEnteroAFecha(valor: Long): LocalDate = LocalDate.ofEpochDay(valor)
}
