package com.tuapp.tabatatrainer.data.backup

/** Qué se copia de una copia al móvil (spec 017, D5 y RF-4; `plan.md` §4) */
data class BackupImportPlan(
    /** Sesiones de la copia que no están en el móvil (orden de la copia) */
    val newSessionIds: List<String>,
    /** Sesiones de la copia que ya estaban en el móvil */
    val alreadyOnPhone: Int,
    /** Sensores emparejados de la copia que faltan en el móvil */
    val newDeviceIds: List<String>,
    /** Por tabla, las columnas que se copian (comunes a la copia y al móvil; las hijas sin `id`) */
    val columns: Map<String, List<String>>
)

/**
 * Juntar una copia con la base del móvil, sin duplicar ni borrar (spec 017, D5 y RF-4; `plan.md` §4). Kotlin puro.
 *
 * Sustituye a la unión por `ATTACH DATABASE` (T-01): en Android, `ATTACH` sobre la conexión de Room apaga su WAL para
 * toda la vida de la app. El servicio lee la copia con su propia conexión y escribe fila a fila en una transacción de
 * Room con lo que dice [plan].
 * - Entran solo las sesiones cuyo `id` no está en el móvil, con sus lecturas, puntos GPS, puntos de interés y vueltas
 *   **sin la columna `id`** (Room les da números nuevos: los de la copia chocarían con los del móvil).
 * - Entran los sensores emparejados que falten (por `deviceId`).
 */
object BackupImport {

    const val SESSIONS = "workout_sessions"
    const val DEVICES = "device_profiles"

    /** Tablas que cuelgan de una sesión por `sessionId` */
    val CHILD_TABLES = listOf("sensor_readings", "gps_points", "poi_points", "lap_records")

    /** Ids por consulta (`IN (?, …)`), por debajo del límite de 999 variables de SQLite antiguo */
    const val CHUNK = 500

    private val NAME = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    /**
     * [phoneColumns] / [copyColumns]: por tabla, sus columnas (`PRAGMA table_info`); una tabla que falte en uno de los
     * dos no se copia (salvo la de sesiones, que es obligatoria).
     * @throws IllegalArgumentException si falta la tabla de sesiones, una columna clave o un nombre no es válido
     */
    fun plan(
        copySessionIds: List<String>,
        phoneSessionIds: Collection<String>,
        copyDeviceIds: List<String>,
        phoneDeviceIds: Collection<String>,
        phoneColumns: Map<String, List<String>>,
        copyColumns: Map<String, List<String>>
    ): BackupImportPlan {
        fun common(table: String): List<String>? {
            val phone = phoneColumns[table] ?: return null
            val copy = copyColumns[table]?.toSet() ?: return null
            return phone.filter { it in copy }.onEach { require(NAME.matches(it)) { "Nombre de columna no válido: $it" } }
        }

        val columns = mutableMapOf<String, List<String>>()
        val sessionCols = requireNotNull(common(SESSIONS)) { "Falta la tabla $SESSIONS" }
        require("id" in sessionCols) { "$SESSIONS sin columna id" }
        columns[SESSIONS] = sessionCols
        CHILD_TABLES.forEach { table ->
            val cols = common(table)?.filter { it != "id" } ?: return@forEach
            require("sessionId" in cols) { "$table sin columna sessionId" }
            columns[table] = cols
        }
        common(DEVICES)?.let { cols ->
            require("deviceId" in cols) { "$DEVICES sin columna deviceId" }
            columns[DEVICES] = cols
        }

        val onPhone = phoneSessionIds.toHashSet()
        val distinctCopy = copySessionIds.distinct()
        val newSessions = distinctCopy.filterNot { it in onPhone }
        val phoneDevices = phoneDeviceIds.toHashSet()
        val newDevices = if (DEVICES in columns) copyDeviceIds.distinct().filterNot { it in phoneDevices } else emptyList()
        return BackupImportPlan(newSessions, distinctCopy.size - newSessions.size, newDevices, columns)
    }

    /** `SELECT `a`, `b` FROM tabla WHERE clave IN (?, ?, …)` con [count] parámetros (leer la copia) */
    fun select(table: String, columns: List<String>, key: String, count: Int): String {
        require(count > 0) { "Sin ids" }
        require(columns.isNotEmpty()) { "Sin columnas" }
        (columns + table + key).forEach { require(NAME.matches(it)) { "Nombre no válido: $it" } }
        val placeholders = List(count) { "?" }.joinToString(", ")
        return "SELECT ${columns.joinToString(", ") { "`$it`" }} FROM $table WHERE $key IN ($placeholders)"
    }
}
