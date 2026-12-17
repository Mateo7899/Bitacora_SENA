package com.example.bitcorasena.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Exporta e importa una copia de seguridad de la app.
 * El archivo es un ZIP con exactamente 3 entradas:
 * metadata.json, bitacora.db y perfil.json.
 */
object CopiaSeguridadLocal {

    private const val APP_NOMBRE = "BitacoraSENA"
    private const val SCHEMA_VERSION = 3
    private const val NOMBRE_BD = "bitacora.db"
    private const val ENTRADA_METADATA = "metadata.json"
    private const val ENTRADA_BD = "bitacora.db"
    private const val ENTRADA_PERFIL = "perfil.json"

    private const val MAX_METADATA_BYTES = 128 * 1024L
    private const val MAX_PERFIL_BYTES = 128 * 1024L
    private const val MAX_BD_BYTES = 100L * 1024L * 1024L
    private const val MAX_ENTRADAS = 3
    private const val MAX_TOTAL_BYTES = MAX_METADATA_BYTES + MAX_PERFIL_BYTES + MAX_BD_BYTES

    private val TABLAS_ESPERADAS = listOf("clases", "observaciones", "seguimientos")

    data class PerfilRespaldo(val nombre: String, val areaPrograma: String)

    data class ImportacionPreparada(
        val tempDir: File,
        val archivoBdTemporal: File,
        val perfil: PerfilRespaldo
    )

    fun nombreArchivoSugerido(): String {
        val fecha = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        return "bitacora-sena-respaldo-$fecha.bksena"
    }

    fun exportar(context: Context, uriDestino: Uri) {
        val appContext = context.applicationContext
        val db = BitacoraDatabase.obtener(appContext)
        // Checkpoint WAL para que el archivo principal contenga todos los datos.
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { cursor ->
            if (!cursor.moveToFirst()) {
                error("No se pudo preparar la base de datos para exportar.")
            }
            val busy = cursor.getInt(cursor.getColumnIndexOrThrow("busy"))
            val log = cursor.getInt(cursor.getColumnIndexOrThrow("log"))
            val checkpointed = cursor.getInt(cursor.getColumnIndexOrThrow("checkpointed"))
            // busy != 0 o checkpoint no completado => copia potencialmente inconsistente.
            val checkpointCompleto = log >= 0 && checkpointed == log
            if (busy != 0 || !checkpointCompleto) {
                error("No se pudo preparar la base de datos para exportar.")
            }
        }

        val archivoBd = appContext.getDatabasePath(NOMBRE_BD)
        if (!archivoBd.exists()) {
            error("No se encontr? la base de datos.")
        }

        val perfil = PerfilLocal(appContext).let {
            PerfilRespaldo(it.obtenerNombre(), it.obtenerAreaPrograma())
        }
        val metadata = JSONObject()
            .put("app", APP_NOMBRE)
            .put("schemaVersion", SCHEMA_VERSION)
            .put("exportedAt", OffsetDateTime.now().toString())
            .toString()
        val perfilJson = JSONObject()
            .put("nombre", perfil.nombre)
            .put("areaPrograma", perfil.areaPrograma)
            .toString()

        val resolver = appContext.contentResolver
        resolver.openOutputStream(uriDestino)?.use { salidaRaw ->
            ZipOutputStream(BufferedOutputStream(salidaRaw)).use { zip ->
                escribirEntradaTexto(zip, ENTRADA_METADATA, metadata)
                escribirEntradaArchivo(zip, ENTRADA_BD, archivoBd)
                escribirEntradaTexto(zip, ENTRADA_PERFIL, perfilJson)
                zip.finish()
            }
        } ?: error("No se pudo abrir el destino.")
    }

    /**
     * Valida el archivo y deja una copia temporal de la BD lista para aplicar.
     * No modifica la BD actual ni el perfil.
     */
    fun validarYPreparar(context: Context, uriOrigen: Uri): ImportacionPreparada {
        val appContext = context.applicationContext
        val tempDir = File(appContext.cacheDir, "importacion_respaldo").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }

        var metadataBytes: ByteArray? = null
        var perfilBytes: ByteArray? = null
        var dbTemp: File? = null
        var entradas = 0
        var totalLeido = 0L
        val nombresVistos = mutableSetOf<String>()

        try {
            val resolver = appContext.contentResolver
            val entradaStream = resolver.openInputStream(uriOrigen)
                ?: error("No se pudo abrir el archivo.")

            entradaStream.use { raw ->
                ZipInputStream(BufferedInputStream(raw)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        entradas++
                        if (entradas > MAX_ENTRADAS) error("Archivo inv?lido.")
                        val nombre = entry.name
                        if (nombre !in setOf(ENTRADA_METADATA, ENTRADA_BD, ENTRADA_PERFIL)) {
                            error("Archivo inv?lido.")
                        }
                        if (!nombresVistos.add(nombre)) error("Archivo inv?lido.")
                        if (entry.isDirectory) error("Archivo inv?lido.")

                        when (nombre) {
                            ENTRADA_METADATA -> {
                                metadataBytes = leerEntradaLimitada(zip, MAX_METADATA_BYTES).also {
                                    totalLeido += it.size
                                }
                            }
                            ENTRADA_PERFIL -> {
                                perfilBytes = leerEntradaLimitada(zip, MAX_PERFIL_BYTES).also {
                                    totalLeido += it.size
                                }
                            }
                            ENTRADA_BD -> {
                                val destino = File(tempDir, "bitacora_importada.db")
                                val leidos = copiarEntradaAArchivo(zip, destino, MAX_BD_BYTES)
                                totalLeido += leidos
                                dbTemp = destino
                            }
                        }
                        if (totalLeido > MAX_TOTAL_BYTES) error("Archivo inv?lido.")
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            }

            if (nombresVistos.size != MAX_ENTRADAS || metadataBytes == null || perfilBytes == null || dbTemp == null) {
                error("Archivo inv?lido.")
            }

            val metadata = JSONObject(String(metadataBytes!!, Charsets.UTF_8))
            val app = metadata.optString("app")
            val schemaVersion = metadata.optInt("schemaVersion", -1)
            if (app != APP_NOMBRE || schemaVersion != SCHEMA_VERSION) {
                error("Archivo incompatible.")
            }

            val perfilJson = JSONObject(String(perfilBytes!!, Charsets.UTF_8))
            if (!perfilJson.has("nombre") || !perfilJson.has("areaPrograma")) {
                error("Archivo inv?lido.")
            }
            val perfil = PerfilRespaldo(
                nombre = perfilJson.optString("nombre", ""),
                areaPrograma = perfilJson.optString("areaPrograma", "")
            )

            validarBaseDatos(dbTemp!!)

            return ImportacionPreparada(
                tempDir = tempDir,
                archivoBdTemporal = dbTemp!!,
                perfil = perfil
            )
        } catch (e: Exception) {
            tempDir.deleteRecursively()
            throw e
        }
    }

    /**
     * Reemplaza la BD actual por la importada validada. Solo si el reemplazo de
     * la BD termina bien restaura el perfil. Si falla, restaura la BD y el perfil previos.
     */
    fun aplicarImportacion(context: Context, preparada: ImportacionPreparada) {
        val appContext = context.applicationContext
        val dbFile = appContext.getDatabasePath(NOMBRE_BD)
        dbFile.parentFile?.mkdirs()

        val backupDb = File(dbFile.parentFile, "$NOMBRE_BD.bak")
        val backupWal = File(dbFile.parentFile, "$NOMBRE_BD-wal.bak")
        val backupShm = File(dbFile.parentFile, "$NOMBRE_BD-shm.bak")
        val wal = File(dbFile.parentFile, "$NOMBRE_BD-wal")
        val shm = File(dbFile.parentFile, "$NOMBRE_BD-shm")

        listOf(backupDb, backupWal, backupShm).forEach { if (it.exists()) it.delete() }

        val perfilLocal = PerfilLocal(appContext)
        val perfilAnterior = PerfilRespaldo(
            nombre = perfilLocal.obtenerNombre(),
            areaPrograma = perfilLocal.obtenerAreaPrograma()
        )
        val habiaBd = dbFile.exists()
        var respaldoCreado = false
        var reemplazoIniciado = false
        var perfilAplicado = false
        try {
            // Cierra Room antes de respaldar/reemplazar archivos para obtener una copia consistente.
            BitacoraDatabase.cerrarInstancia()

            // Respalda estado actual (db y, si existen, wal/shm).
            val habiaWal = wal.exists()
            val habiaShm = shm.exists()
            if (habiaBd) copiarArchivo(dbFile, backupDb)
            if (habiaWal) copiarArchivo(wal, backupWal)
            if (habiaShm) copiarArchivo(shm, backupShm)
            respaldoCreado = true

            // Reemplaza BD y elimina WAL/SHM residuales del destino.
            reemplazoIniciado = true
            copiarArchivo(preparada.archivoBdTemporal, dbFile)
            eliminarSiExiste(wal)
            eliminarSiExiste(shm)

            // Solo si la BD se reemplaz? bien se restaura el perfil.
            perfilLocal.guardar(preparada.perfil.nombre, preparada.perfil.areaPrograma)
            perfilAplicado = true
        } catch (e: Exception) {
            // Intenta restaurar el estado anterior (BD y perfil) sin mezclar datos.
            try {
                BitacoraDatabase.cerrarInstancia()
                if (reemplazoIniciado && respaldoCreado) {
                    if (backupDb.exists()) {
                        copiarArchivo(backupDb, dbFile)
                    } else if (!habiaBd && dbFile.exists()) {
                        // No hab?a BD previa: elimina la copia fallida.
                        eliminarSiExiste(dbFile)
                    }
                    if (backupWal.exists()) copiarArchivo(backupWal, wal) else eliminarSiExiste(wal)
                    if (backupShm.exists()) copiarArchivo(backupShm, shm) else eliminarSiExiste(shm)
                }
            } catch (_: Exception) {
                // Se prioriza reportar el error original.
            }
            try {
                if (perfilAplicado || reemplazoIniciado) {
                    perfilLocal.guardar(perfilAnterior.nombre, perfilAnterior.areaPrograma)
                }
            } catch (_: Exception) {
                // Se prioriza reportar el error original.
            }
            throw e
        } finally {
            listOf(backupDb, backupWal, backupShm).forEach { archivo ->
                try {
                    eliminarSiExiste(archivo)
                } catch (_: Exception) {
                    // Limpieza best-effort; no debe ocultar el resultado de la importaci?n.
                }
            }
            preparada.tempDir.deleteRecursively()
        }
    }

    private fun validarBaseDatos(archivoBd: File) {
        var db: SQLiteDatabase? = null
        try {
            db = SQLiteDatabase.openDatabase(
                archivoBd.path,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getString(0).lowercase(Locale.ROOT) != "ok") {
                    error("BD inv?lida.")
                }
            }
            db.rawQuery("PRAGMA user_version", null).use { cursor ->
                if (!cursor.moveToFirst() || cursor.getInt(0) != SCHEMA_VERSION) {
                    error("BD incompatible.")
                }
            }
            val tablas = mutableSetOf<String>()
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table'",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    tablas.add(cursor.getString(0))
                }
            }
            if (!tablas.containsAll(TABLAS_ESPERADAS)) {
                error("BD inv?lida.")
            }
        } finally {
            try {
                db?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun escribirEntradaTexto(zip: ZipOutputStream, nombre: String, contenido: String) {
        val bytes = contenido.toByteArray(Charsets.UTF_8)
        zip.putNextEntry(ZipEntry(nombre))
        zip.write(bytes)
        zip.closeEntry()
    }

    private fun escribirEntradaArchivo(zip: ZipOutputStream, nombre: String, archivo: File) {
        zip.putNextEntry(ZipEntry(nombre))
        FileInputStream(archivo).use { input ->
            input.copyTo(zip)
        }
        zip.closeEntry()
    }

    private fun leerEntradaLimitada(zip: ZipInputStream, maxBytes: Long): ByteArray {
        val salida = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val leidos = zip.read(buffer)
            if (leidos == -1) break
            total += leidos
            if (total > maxBytes) error("Archivo inv?lido.")
            salida.write(buffer, 0, leidos)
        }
        return salida.toByteArray()
    }

    private fun copiarEntradaAArchivo(zip: ZipInputStream, destino: File, maxBytes: Long): Long {
        FileOutputStream(destino).use { salida ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0L
            while (true) {
                val leidos = zip.read(buffer)
                if (leidos == -1) break
                total += leidos
                if (total > maxBytes) error("Archivo inv?lido.")
                salida.write(buffer, 0, leidos)
            }
            salida.flush()
            return total
        }
    }

    private fun copiarArchivo(origen: File, destino: File) {
        FileInputStream(origen).use { input ->
            FileOutputStream(destino).use { output ->
                input.copyTo(output)
                output.fd.sync()
            }
        }
    }

    private fun eliminarSiExiste(archivo: File) {
        if (archivo.exists() && !archivo.delete()) {
            error("No se pudo reemplazar la base de datos de forma segura.")
        }
    }
}
