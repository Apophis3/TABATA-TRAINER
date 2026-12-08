package com.tuapp.tabatatrainer.data.backup

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Textos del apartado «Copias de seguridad» de Ajustes y del aviso de Home (spec 017, D2 y D5; `plan.md` §3). */
object BackupStatusText {

    const val FOLDER = "Carpeta: Documentos/TabataTrainer/Copias (en el PC se ve como «Documents»)"
    const val HOME_WARNING = "La última copia falló · Ver en Ajustes"
    const val UNSUPPORTED = "Copias automáticas: necesitan Android 10 o superior"
    const val IMPORT_HELP =
        "Elige un archivo tabata_….db: se añaden las sesiones que no estén en el móvil. No se borra ni se cambia nada."
    const val IMPORT_BLOCKED = "Detén la ruta para importar"

    private val TIME = DateTimeFormatter.ofPattern("HH:mm")
    private val DATE = DateTimeFormatter.ofPattern("dd/MM")

    /** «Última copia: hoy 16:42 (27 sesiones)» */
    fun lastCopy(status: BackupStatus, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        if (!status.supported) return UNSUPPORTED
        val ok = status.lastOkMs ?: return "Aún no hay copias"
        val sessions = status.lastSessions?.let { " (${sessions(it)})" } ?: ""
        return "Última copia: ${moment(ok, nowMs, zone)}$sessions"
    }

    /** null si la última copia no falló (D2) */
    fun lastError(status: BackupStatus, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String? {
        if (!status.lastFailed) return null
        val at = status.lastErrorMs?.let { " (${moment(it, nowMs, zone)})" } ?: ""
        val why = status.lastError?.let { ": $it" } ?: ""
        return "La última copia falló$at$why"
    }

    /** Lo que sale tras «Hacer copia ahora» */
    fun result(result: BackupResult): String = when (result) {
        is BackupResult.Done -> "Copia hecha: ${result.fileName} (${sessions(result.sessions)})"
        is BackupResult.Failed -> "No se pudo hacer la copia: ${result.reason}"
        BackupResult.Unsupported -> UNSUPPORTED
    }

    /** Lo que sale tras «Importar copia…» (D5) */
    fun importResult(result: ImportResult): String = when (result) {
        is ImportResult.Done -> {
            val verb = if (result.newSessions == 1) "Importada" else "Importadas"
            val devices = when (result.newDevices) {
                0 -> ""
                1 -> ", 1 sensor"
                else -> ", ${result.newDevices} sensores"
            }
            "$verb ${sessions(result.newSessions)} (${result.alreadyOnPhone} ya estaban$devices)"
        }
        is ImportResult.Refused -> result.check.message ?: "No se pudo importar la copia"
        is ImportResult.Failed -> "No se pudo importar la copia: ${result.reason}"
    }

    /** Mosaico de Ajustes (spec 022): «hoy 16:42», «ayer 09:05» o «05/12 18:30» */
    fun shortMoment(ms: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String = moment(ms, nowMs, zone)

    private fun sessions(n: Int) = if (n == 1) "1 sesión" else "$n sesiones"

    /** «hoy 16:42», «ayer 09:05» o «05/12 18:30» */
    private fun moment(ms: Long, nowMs: Long, zone: ZoneId): String {
        val at = Instant.ofEpochMilli(ms).atZone(zone)
        val today: LocalDate = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val day = when (at.toLocalDate()) {
            today -> "hoy"
            today.minusDays(1) -> "ayer"
            else -> at.format(DATE)
        }
        return "$day ${at.format(TIME)}"
    }
}
