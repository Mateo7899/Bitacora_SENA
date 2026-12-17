package com.example.bitcorasena.data

/** Resultado del intento de borrar una clase, con conteos para mensaje de bloqueo. */
data class ResultadoBorradoClase(
    val eliminada: Boolean,
    val observaciones: Int,
    val seguimientos: Int
)
