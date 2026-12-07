package com.tuapp.tabatatrainer.data.backup

/**
 * Estado de las copias (spec 017, D2 y RF-3; `plan.md` §2), guardado en las preferencias `backup`. Kotlin puro.
 * Lo lee Ajustes (T-03) y el aviso de Home si la última copia falló.
 */
data class BackupStatus(
    /** Hora de la última copia buena (null = aún no hay) */
    val lastOkMs: Long? = null,
    /** Nombre del archivo de la última copia buena */
    val lastFile: String? = null,
    /** Sesiones que tenía la última copia buena */
    val lastSessions: Int? = null,
    /** Hora y motivo del último fallo (null = ninguno) */
    val lastErrorMs: Long? = null,
    val lastError: String? = null,
    /** false en Android 9 o menos: no hay copia automática (spec 017, casos límite) */
    val supported: Boolean = true
) {
    /** D2: la última copia intentada falló (el fallo es más nuevo que la última buena) */
    val lastFailed: Boolean
        get() = lastErrorMs != null && (lastOkMs == null || lastErrorMs > lastOkMs)
}

/** Resultado de una copia */
sealed interface BackupResult {
    data class Done(val fileName: String, val sessions: Int, val bytes: Long) : BackupResult
    data class Failed(val reason: String) : BackupResult
    /** Android 9 o menos */
    data object Unsupported : BackupResult
}

/** Resultado de «Importar copia…» (spec 017, D5 y RF-4; T-04) */
sealed interface ImportResult {
    data class Done(val newSessions: Int, val alreadyOnPhone: Int, val newDevices: Int) : ImportResult
    /** La copia no se puede importar (versión, no es de la app): [BackupCheck.message] */
    data class Refused(val check: BackupCheck) : ImportResult
    data class Failed(val reason: String) : ImportResult
}
