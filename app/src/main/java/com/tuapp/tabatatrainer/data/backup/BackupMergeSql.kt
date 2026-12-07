package com.tuapp.tabatatrainer.data.backup

/**
 * Sentencias SQL para juntar una copia con la base del móvil (spec 017, D5 y RF-4; `plan.md` §1 y §4). Kotlin puro.
 *
 * La copia va adjunta como [ALIAS] (`ATTACH DATABASE … AS backup`) y con la misma versión que la app (migrada antes si
 * hacía falta). Juntar, no sustituir:
 * - Entran solo las sesiones cuyo `id` no está ya en el móvil (tabla temporal [NEW_IDS]).
 * - De esas sesiones entran sus lecturas, puntos GPS, puntos de interés y vueltas, **sin la columna `id`**: Room les
 *   da números nuevos (los de la copia chocarían con los del móvil).
 * - Entran los sensores emparejados que falten (`INSERT OR IGNORE` por `deviceId`).
 * Lo que hay en el móvil no se toca.
 *
 * Orden en la T-04: [prepare], contar con [COUNT_NEW_SESSIONS], [COUNT_COPY_SESSIONS] y [COUNT_NEW_DEVICES], [insert]
 * (en una transacción) y [CLEANUP].
 */
object BackupMergeSql {

    const val ALIAS = "backup"
    const val NEW_IDS = "import_ids"
    const val SESSIONS = "workout_sessions"
    const val DEVICES = "device_profiles"

    /** Tablas que cuelgan de una sesión por `sessionId` */
    val CHILD_TABLES = listOf("sensor_readings", "gps_points", "poi_points", "lap_records")

    private val NAME = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    val prepare: List<String> = listOf(
        "DROP TABLE IF EXISTS temp.$NEW_IDS",
        "CREATE TEMP TABLE $NEW_IDS AS SELECT id FROM $ALIAS.$SESSIONS " +
            "WHERE id NOT IN (SELECT id FROM main.$SESSIONS)"
    )

    const val COUNT_NEW_SESSIONS = "SELECT COUNT(*) FROM temp.$NEW_IDS"
    const val COUNT_COPY_SESSIONS = "SELECT COUNT(*) FROM $ALIAS.$SESSIONS"
    const val COUNT_NEW_DEVICES = "SELECT COUNT(*) FROM $ALIAS.$DEVICES " +
        "WHERE deviceId NOT IN (SELECT deviceId FROM main.$DEVICES)"

    const val CLEANUP = "DROP TABLE IF EXISTS temp.$NEW_IDS"

    /**
     * Los `INSERT` de la unión. [columns] = por tabla, las columnas comunes a la base del móvil y a la copia
     * (`PRAGMA table_info`). Una tabla hija o de sensores que falte se salta; sin [SESSIONS] no hay nada que juntar.
     * @throws IllegalArgumentException si falta la tabla de sesiones, una columna clave o un nombre no es válido
     */
    fun insert(columns: Map<String, List<String>>): List<String> {
        val sessionCols = requireNotNull(columns[SESSIONS]) { "Falta la tabla $SESSIONS" }
        require("id" in sessionCols) { "$SESSIONS sin columna id" }
        val out = mutableListOf(
            "INSERT INTO main.$SESSIONS (${list(sessionCols)}) SELECT ${list(sessionCols)} FROM $ALIAS.$SESSIONS " +
                "WHERE id IN (SELECT id FROM temp.$NEW_IDS)"
        )
        CHILD_TABLES.forEach { table ->
            val cols = columns[table]?.filter { it != "id" } ?: return@forEach
            require("sessionId" in cols) { "$table sin columna sessionId" }
            out += "INSERT INTO main.$table (${list(cols)}) SELECT ${list(cols)} FROM $ALIAS.$table " +
                "WHERE sessionId IN (SELECT id FROM temp.$NEW_IDS)"
        }
        columns[DEVICES]?.let { cols ->
            require("deviceId" in cols) { "$DEVICES sin columna deviceId" }
            out += "INSERT OR IGNORE INTO main.$DEVICES (${list(cols)}) SELECT ${list(cols)} FROM $ALIAS.$DEVICES"
        }
        return out
    }

    private fun list(cols: List<String>): String {
        require(cols.isNotEmpty()) { "Tabla sin columnas" }
        cols.forEach { require(NAME.matches(it)) { "Nombre de columna no válido: $it" } }
        return cols.joinToString(", ") { "`$it`" }
    }
}
