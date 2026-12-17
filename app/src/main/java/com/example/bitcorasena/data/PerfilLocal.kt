package com.example.bitcorasena.data

import android.content.Context

class PerfilLocal(context: Context) {

    private val preferencias = context.applicationContext.getSharedPreferences(
        NOMBRE_ARCHIVO,
        Context.MODE_PRIVATE
    )

    fun obtenerNombre(): String {
        return preferencias.getString(CLAVE_NOMBRE, "").orEmpty()
    }

    fun obtenerAreaPrograma(): String {
        return preferencias.getString(CLAVE_AREA_PROGRAMA, "").orEmpty()
    }

    fun guardar(nombre: String, areaPrograma: String) {
        preferencias.edit()
            .putString(CLAVE_NOMBRE, nombre.trim())
            .putString(CLAVE_AREA_PROGRAMA, areaPrograma.trim())
            .apply()
    }

    companion object {
        private const val NOMBRE_ARCHIVO = "perfil_docente"
        private const val CLAVE_NOMBRE = "nombre"
        private const val CLAVE_AREA_PROGRAMA = "area_programa"
    }
}
