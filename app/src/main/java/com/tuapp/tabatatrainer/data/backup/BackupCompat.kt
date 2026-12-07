package com.tuapp.tabatatrainer.data.backup

/** Resultado de mirar una copia antes de importarla (spec 017, D5 y casos límite) */
enum class BackupCheck(val message: String?) {
    /** Misma versión que la app: se junta tal cual */
    SAME(null),

    /** Más antigua y con migraciones hasta la de la app: se migra en la caché y se junta */
    MIGRATE(null),

    /** Más nueva que la app */
    TOO_NEW("Actualiza la app para importar esta copia"),

    /** Más antigua, sin migraciones hasta hoy (p. ej. anterior a la v4 o la v7) */
    TOO_OLD("Copia demasiado antigua para importarla"),

    /** Sin versión de Room o sin la tabla de sesiones: no es una copia de la app */
    NOT_OURS("Este archivo no es una copia de Tabata Trainer")
}

/** Decide si una copia se puede importar (spec 017, D5; `plan.md` §1 y §4). Kotlin puro. */
object BackupCompat {

    /**
     * [copyVersion] = `PRAGMA user_version` de la copia (Room guarda ahí su versión; 0 o null = no es de Room).
     * [migrations] = pares (desde, hasta) de las migraciones de la app (`DatabaseMigrations.ALL_MIGRATIONS`).
     */
    fun check(
        copyVersion: Int?,
        hasSessionsTable: Boolean,
        appVersion: Int,
        migrations: Set<Pair<Int, Int>>
    ): BackupCheck = when {
        copyVersion == null || copyVersion <= 0 || !hasSessionsTable -> BackupCheck.NOT_OURS
        copyVersion > appVersion -> BackupCheck.TOO_NEW
        copyVersion == appVersion -> BackupCheck.SAME
        canMigrate(copyVersion, appVersion, migrations) -> BackupCheck.MIGRATE
        else -> BackupCheck.TOO_OLD
    }

    /** ¿Hay una cadena de migraciones (como las encadena Room, solo hacia arriba) de [from] a [to]? */
    fun canMigrate(from: Int, to: Int, migrations: Set<Pair<Int, Int>>): Boolean {
        val reached = mutableSetOf(from)
        val pending = ArrayDeque(listOf(from))
        while (pending.isNotEmpty()) {
            val v = pending.removeFirst()
            if (v == to) return true
            migrations.filter { it.first == v && it.second > v && it.second <= to && it.second !in reached }
                .forEach { reached += it.second; pending.addLast(it.second) }
        }
        return false
    }
}
