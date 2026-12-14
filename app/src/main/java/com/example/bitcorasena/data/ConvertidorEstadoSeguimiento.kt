package com.example.bitcorasena.data

import androidx.room.ProvidedTypeConverter
import androidx.room.TypeConverter

/**
 * Convierte el estado del seguimiento para guardarlo como texto
 * ("ABIERTO" o "CERRADO") en lugar de un número, y así el contenido de la
 * base queda legible.
 * Se registra en la base de datos con addTypeConverter().
 */
@ProvidedTypeConverter
class ConvertidorEstadoSeguimiento {

    @TypeConverter
    fun deEstadoATexto(estado: EstadoSeguimiento): String = estado.name

    @TypeConverter
    fun deTextoAEstado(valor: String): EstadoSeguimiento = EstadoSeguimiento.valueOf(valor)
}
