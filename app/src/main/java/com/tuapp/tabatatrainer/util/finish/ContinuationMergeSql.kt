package com.tuapp.tabatatrainer.util.finish

/**
 * Spec 019, plan §5: sentencias que unen un tramo nuevo (sesión temporal `:temp`) a la salida original (`:orig`).
 * Se ejecutan **en una transacción**, en este orden, y después se guarda la sesión original con las cifras de
 * [ContinuationMerge].
 *
 * 1. Puntos GPS: `segment` = el siguiente al mayor del original; `round` (vuelta en la que se grabó) desplazado
 *    por la última vuelta del original. Primero se cambian los números y luego el id: así las subconsultas solo
 *    ven filas del original, que no cambian.
 * 2. Lecturas de sensores y puntos de interés: `round` desplazado igual; los puntos de interés, además, con la
 *    distancia (`:dist`) y el tiempo en movimiento (`:secs`) del original sumados.
 * 3. Vueltas: número global y número dentro de su serie (`type`) a continuación de los del original; distancia de
 *    inicio y fin desplazada `:dist`. Van después de 1 y 2, que leen la última vuelta del original.
 * 4. Se borra la fila de la sesión temporal.
 *
 * Plantillas con nombres (`:orig`, `:temp`, `:dist`, `:secs`); [statements] las pasa a `?` con sus valores en orden
 * (`SupportSQLiteDatabase.execSQL(sql, args)`). Requiere la columna `gps_points.segment` (plan §2).
 * Kotlin puro (sin Android).
 */
object ContinuationMergeSql {

    data class Statement(val sql: String, val args: List<Any?>)

    // Las plantillas también las lee la prueba en Python sobre una copia de la base (tasks T-01): no cambiar el
    // formato (una cadena """…""" por sentencia, dentro de esta lista).
    val TEMPLATES: List<String> = listOf(
        """UPDATE gps_points SET segment = (SELECT COALESCE(MAX(g.segment), 0) + 1 FROM gps_points g WHERE g.sessionId = :orig), round = round + (SELECT COALESCE(MAX(l.lapNumber), 0) FROM lap_records l WHERE l.sessionId = :orig) WHERE sessionId = :temp""",
        """UPDATE gps_points SET sessionId = :orig WHERE sessionId = :temp""",
        """UPDATE sensor_readings SET round = round + (SELECT COALESCE(MAX(l.lapNumber), 0) FROM lap_records l WHERE l.sessionId = :orig), sessionId = :orig WHERE sessionId = :temp""",
        """UPDATE poi_points SET round = round + (SELECT COALESCE(MAX(l.lapNumber), 0) FROM lap_records l WHERE l.sessionId = :orig), distanceMeters = distanceMeters + :dist, elapsedSeconds = elapsedSeconds + :secs, sessionId = :orig WHERE sessionId = :temp""",
        """UPDATE lap_records SET lapNumber = lapNumber + (SELECT COALESCE(MAX(o.lapNumber), 0) FROM lap_records o WHERE o.sessionId = :orig), typeNumber = typeNumber + (SELECT COALESCE(MAX(o.typeNumber), 0) FROM lap_records o WHERE o.sessionId = :orig AND o.type = lap_records.type), startDistanceMeters = startDistanceMeters + :dist, endDistanceMeters = endDistanceMeters + :dist WHERE sessionId = :temp""",
        """UPDATE lap_records SET sessionId = :orig WHERE sessionId = :temp""",
        """DELETE FROM workout_sessions WHERE id = :temp"""
    )

    private val PARAM = Regex(":([a-z]+)")

    /**
     * @param originalId id de la salida original
     * @param tempId id de la sesión temporal del tramo nuevo
     * @param originalDistanceM distancia guardada del original (null → 0)
     * @param originalSeconds tiempo en movimiento guardado del original
     */
    fun statements(
        originalId: String,
        tempId: String,
        originalDistanceM: Float?,
        originalSeconds: Int
    ): List<Statement> {
        require(originalId != tempId) { "El tramo nuevo no puede ser la misma sesión" }
        val values = mapOf(
            "orig" to originalId,
            "temp" to tempId,
            "dist" to (originalDistanceM ?: 0f).toDouble(),
            "secs" to originalSeconds
        )
        return TEMPLATES.map { bind(it, values) }
    }

    /** Cambia cada `:nombre` por `?` y devuelve los valores en el orden en que aparecen. */
    fun bind(template: String, values: Map<String, Any?>): Statement {
        val args = mutableListOf<Any?>()
        val sql = PARAM.replace(template) { m ->
            val name = m.groupValues[1]
            require(values.containsKey(name)) { "Falta el valor de :$name" }
            args += values[name]
            "?"
        }
        return Statement(sql, args)
    }
}
