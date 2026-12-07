package com.tuapp.tabatatrainer.data.backup

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Nombre de una copia de la base (spec 017, D3; `plan.md` §1): `tabata_20261207_1642_v13.db` (hora local, al minuto;
 * v = versión del esquema de Room). Kotlin puro.
 */
data class BackupName(
    /** Hora de la copia (al minuto) */
    val timeMs: Long,
    /** Versión del esquema de Room de la copia */
    val schemaVersion: Int
) {
    companion object {
        const val FOLDER = "Documents/TabataTrainer/Copias/"

        private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")

        // Android añade « (1)» antes de la extensión si el nombre ya existe (spec 017, casos límite)
        private val PATTERN = Regex("""^tabata_(\d{8}_\d{4})_v(\d{1,4})(?: \(\d+\))?\.db$""")

        fun format(timeMs: Long, schemaVersion: Int, zone: ZoneId = ZoneId.systemDefault()): String {
            val stamp = LocalDateTime.ofInstant(Instant.ofEpochMilli(timeMs), zone).format(STAMP)
            return "tabata_${stamp}_v$schemaVersion.db"
        }

        /** null si no es un nombre de copia de la app */
        fun parse(name: String, zone: ZoneId = ZoneId.systemDefault()): BackupName? {
            val m = PATTERN.matchEntire(name) ?: return null
            val time = runCatching { LocalDateTime.parse(m.groupValues[1], STAMP) }.getOrNull() ?: return null
            return BackupName(time.atZone(zone).toInstant().toEpochMilli(), m.groupValues[2].toInt())
        }
    }
}
