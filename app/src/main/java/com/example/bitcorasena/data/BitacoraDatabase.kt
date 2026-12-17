package com.example.bitcorasena.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// La anotación es necesaria para que Room resuelva LocalDate y los enums
// al compilar: sin ella KSP falla con "Cannot figure out how to save this
// property into database. You can consider adding a type converter for it.".
// Las instancias reales se aportan con addTypeConverter() junto a
// @ProvidedTypeConverter, que es el flujo soportado por Room para converters
// proporcionados en tiempo de ejecución.
@Database(
    entities = [Clase::class, Observacion::class, Seguimiento::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(
    ConvertidorFecha::class,
    ConvertidorEstado::class,
    ConvertidorEstadoSeguimiento::class
)
abstract class BitacoraDatabase : RoomDatabase() {

    abstract fun claseDao(): ClaseDao

    abstract fun observacionDao(): ObservacionDao

    abstract fun seguimientoDao(): SeguimientoDao

    companion object {
        private const val NOMBRE_BASE_DATOS = "bitacora.db"

        /**
         * Pasa de la versión 1 a la 2 agregando la tabla de observaciones.
         * Solo crea la tabla nueva: la tabla clases queda intacta y con sus
         * datos. El SQL debe coincidir exactamente con el esquema que genera
         * Room para poder validarlo al abrir una base existente.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `observaciones` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`claseId` INTEGER NOT NULL, " +
                        "`fecha` INTEGER NOT NULL, " +
                        "`descripcion` TEXT NOT NULL, " +
                        "`estado` TEXT NOT NULL, " +
                        "FOREIGN KEY(`claseId`) REFERENCES `clases`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE RESTRICT)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_observaciones_claseId` " +
                        "ON `observaciones` (`claseId`)"
                )
            }
        }

        /**
         * Pasa de la versión 2 a la 3 agregando la tabla de seguimientos.
         * Solo crea la tabla nueva y su índice: las tablas clases y
         * observaciones quedan intactas y con sus datos, por lo que no se
         * pierde información existente. El SQL debe coincidir exactamente
         * con el esquema que genera Room (nombres, tipos, nullabilidad,
         * PK, FK e índice) para que la validación de Room al abrir una base
         * existente sea correcta.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `seguimientos` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`claseId` INTEGER NOT NULL, " +
                        "`fecha` INTEGER NOT NULL, " +
                        "`detalle` TEXT NOT NULL, " +
                        "`estado` TEXT NOT NULL, " +
                        "FOREIGN KEY(`claseId`) REFERENCES `clases`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE RESTRICT )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_seguimientos_claseId` " +
                        "ON `seguimientos` (`claseId`)"
                )
            }
        }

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
                    .addTypeConverter(ConvertidorEstado())
                    .addTypeConverter(ConvertidorEstadoSeguimiento())
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instancia = it }
            }
        }

        /**
         * Cierra y limpia la instancia singleton. Se usa al importar una copia
         * para liberar la conexión antes de reemplazar el archivo de BD.
         */
        fun cerrarInstancia() {
            synchronized(this) {
                instancia?.close()
                instancia = null
            }
        }
    }
}
