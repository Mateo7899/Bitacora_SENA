package com.example.bitcorasena.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

// La anotación es necesaria para que Room resuelva LocalDate al compilar: sin
// ella KSP falla con "Cannot figure out how to save this property into database.
// You can consider adding a type converter for it.". La instancia real se aporta
// con addTypeConverter() junto a @ProvidedTypeConverter, que es el flujo
// soportado por Room para converters proporcionados en tiempo de ejecución.
@Database(entities = [Clase::class], version = 1, exportSchema = false)
@TypeConverters(ConvertidorFecha::class)
abstract class BitacoraDatabase : RoomDatabase() {

    abstract fun claseDao(): ClaseDao

    companion object {
        private const val NOMBRE_BASE_DATOS = "bitacora.db"

        @Volatile
        private var instancia: BitacoraDatabase? = null

        fun obtener(context: Context): BitacoraDatabase {
            return instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    BitacoraDatabase::class.java,
                    NOMBRE_BASE_DATOS
                )
                    .addTypeConverter(ConvertidorFecha())
                    .build()
                    .also { instancia = it }
            }
        }
    }
}
