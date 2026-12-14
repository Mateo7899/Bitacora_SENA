package com.example.bitcorasena.data

import androidx.room.ProvidedTypeConverter
import androidx.room.TypeConverter

/**
 * Convierte el estado de la observación para guardarlo como texto
 * ("PENDIENTE" o "RESUELTA") en lugar de un número, y así el contenido de la
 * base queda legible.
 * Se registra en la base de datos con addTypeConverter().
 */
@ProvidedTypeConverter
class ConvertidorEstado {

    @TypeConverter
    fun deEstadoATexto(estado: EstadoObservacion): String = estado.name

    @TypeConverter
    fun deTextoAEstado(valor: String): EstadoObservacion = EstadoObservacion.valueOf(valor)
}
