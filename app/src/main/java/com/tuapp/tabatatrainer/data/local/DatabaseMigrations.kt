package com.tuapp.tabatatrainer.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migraciones de la base de datos Room
 * 
 * Historial de versiones:
 * - Versión 1-3: Versiones iniciales (sin migraciones específicas)
 * - Versión 4: Base estable con workout_sessions, sensor_readings, gps_points
 * - Versión 5: Añadidas tablas poi_points y lap_records
 * - Versión 6: Añadida columna heartRate2 a sensor_readings
 * - Versión 7: Añadida tabla device_profiles para persistencia de sensores
 * - Versión 9: Añadidos totalSteps, avgStrideM y avgStepCadence a workout_sessions
 * - Versión 10: lap_records distingue vueltas AUTO/MANUAL (type, typeNumber) y guarda steps y cadenceSource
 * - Versión 11: workout_sessions.strideBySpeed (zancada por tramos de velocidad, spec 009)
 * - Versión 12: sensor_readings.stepCadence (pasos/min por segundo) y lap_records.label (actividad), spec 010
 */
object DatabaseMigrations {

    /**
     * Migración de versión 4 a 5
     * Añade las tablas poi_points y lap_records
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Crear tabla poi_points
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS poi_points (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    sessionId TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    latitude REAL NOT NULL,
                    longitude REAL NOT NULL,
                    altitude REAL,
                    name TEXT,
                    description TEXT,
                    phase TEXT NOT NULL,
                    round INTEGER NOT NULL,
                    heartRate INTEGER,
                    speedKmh REAL,
                    distanceMeters REAL,
                    elapsedSeconds INTEGER NOT NULL
                )
            """.trimIndent())

            // Crear tabla lap_records
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS lap_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    sessionId TEXT NOT NULL,
                    lapNumber INTEGER NOT NULL,
                    startTimestamp INTEGER NOT NULL,
                    endTimestamp INTEGER NOT NULL,
                    startDistanceMeters REAL NOT NULL,
                    endDistanceMeters REAL NOT NULL,
                    avgSpeedKmh REAL NOT NULL,
                    maxSpeedKmh REAL NOT NULL,
                    avgHeartRate INTEGER,
                    maxHeartRate INTEGER,
                    avgCadence REAL,
                    elevationGain REAL
                )
            """.trimIndent())

            // Crear índices para mejorar rendimiento
            database.execSQL("""
                CREATE INDEX IF NOT EXISTS index_poi_points_sessionId 
                ON poi_points(sessionId)
            """.trimIndent())

            database.execSQL("""
                CREATE INDEX IF NOT EXISTS index_lap_records_sessionId 
                ON lap_records(sessionId)
            """.trimIndent())
        }
    }

    /**
     * Migración de versión 5 a 6
     * Añade la columna heartRate2 a la tabla sensor_readings
     */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Verificar si la columna heartRate2 ya existe antes de añadirla
            val cursor = database.query("PRAGMA table_info(sensor_readings)")
            var columnExists = false
            try {
                while (cursor.moveToNext()) {
                    val columnName = cursor.getString(cursor.getColumnIndexOrThrow("name"))
                    if (columnName == "heartRate2") {
                        columnExists = true
                        break
                    }
                }
            } finally {
                cursor.close()
            }
            
            // Solo añadir la columna si no existe
            if (!columnExists) {
                database.execSQL("""
                    ALTER TABLE sensor_readings 
                    ADD COLUMN heartRate2 INTEGER
                """.trimIndent())
            }
        }
    }

    /**
     * Migración de versión 6 a 7
     * Añade la tabla device_profiles para persistencia de sensores conocidos
     */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Crear tabla device_profiles
            // IMPORTANTE: El orden de las columnas y los valores por defecto deben coincidir exactamente con Room
            database.execSQL("""
                CREATE TABLE IF NOT EXISTS device_profiles (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    deviceId TEXT NOT NULL,
                    sensorType TEXT NOT NULL,
                    protocolType TEXT NOT NULL,
                    deviceName TEXT,
                    macAddress TEXT,
                    antDeviceNumber INTEGER,
                    alias TEXT,
                    isFavorite INTEGER NOT NULL,
                    lastConnected INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    connectionCount INTEGER NOT NULL
                )
            """.trimIndent())
            
            // Insertar valores por defecto para registros existentes (si los hay)
            // Esto no es necesario para una tabla nueva, pero lo dejamos por si acaso

            // Crear índices para mejorar rendimiento
            database.execSQL("""
                CREATE UNIQUE INDEX IF NOT EXISTS index_device_profiles_deviceId 
                ON device_profiles(deviceId)
            """.trimIndent())

            database.execSQL("""
                CREATE INDEX IF NOT EXISTS index_device_profiles_sensorType 
                ON device_profiles(sensorType)
            """.trimIndent())

            database.execSQL("""
                CREATE INDEX IF NOT EXISTS index_device_profiles_macAddress 
                ON device_profiles(macAddress)
            """.trimIndent())

            database.execSQL("""
                CREATE INDEX IF NOT EXISTS index_device_profiles_antDeviceNumber 
                ON device_profiles(antDeviceNumber)
            """.trimIndent())
        }
    }

    /**
     * Migración de versión 8 a 9: pasos del podómetro en la sesión
     */
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE workout_sessions ADD COLUMN totalSteps INTEGER")
            database.execSQL("ALTER TABLE workout_sessions ADD COLUMN avgStrideM REAL")
            database.execSQL("ALTER TABLE workout_sessions ADD COLUMN avgStepCadence REAL")
        }
    }

    /**
     * Sentencias de la migración 9 → 10 (spec 006, T-04). `lap_records` estaba siempre vacía
     * (nadie llamaba a `insertLap`), por lo que los DEFAULT solo cubren el hipotético caso de filas previas.
     */
    val MIGRATION_9_10_STATEMENTS = listOf(
        "ALTER TABLE lap_records ADD COLUMN type TEXT NOT NULL DEFAULT 'MANUAL'",
        "ALTER TABLE lap_records ADD COLUMN typeNumber INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE lap_records ADD COLUMN steps INTEGER",
        "ALTER TABLE lap_records ADD COLUMN cadenceSource TEXT"
    )

    /**
     * Migración de versión 9 a 10: vueltas AUTO/MANUAL con numeración propia por serie
     */
    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(database: SupportSQLiteDatabase) {
            MIGRATION_9_10_STATEMENTS.forEach { database.execSQL(it) }
        }
    }

    /** Sentencias de la migración 10 → 11 (spec 009, R4): zancada por tramos de velocidad. */
    val MIGRATION_10_11_STATEMENTS = listOf(
        "ALTER TABLE workout_sessions ADD COLUMN strideBySpeed TEXT"
    )

    /**
     * Migración de versión 10 a 11: columna nullable, las sesiones antiguas quedan con null
     */
    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(database: SupportSQLiteDatabase) {
            MIGRATION_10_11_STATEMENTS.forEach { database.execSQL(it) }
        }
    }

    /**
     * Sentencias de la migración 11 → 12 (spec 010): pasos/min de cada segundo (R5) y actividad de la
     * vuelta (fase B). Las dos columnas son nullable: las filas antiguas quedan con null.
     */
    val MIGRATION_11_12_STATEMENTS = listOf(
        "ALTER TABLE sensor_readings ADD COLUMN stepCadence INTEGER",
        "ALTER TABLE lap_records ADD COLUMN label TEXT"
    )

    /**
     * Migración de versión 11 a 12: vueltas por actividad (andar / correr / parado)
     */
    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(database: SupportSQLiteDatabase) {
            MIGRATION_11_12_STATEMENTS.forEach { database.execSQL(it) }
        }
    }

    /**
     * Sentencias de la migración 12 → 13 (spec 011, RF-2.1): deporte de la ruta. Columna nullable: las sesiones
     * antiguas quedan con null y no se reescriben (RF-2.2).
     */
    val MIGRATION_12_13_STATEMENTS = listOf(
        "ALTER TABLE workout_sessions ADD COLUMN sport TEXT"
    )

    /**
     * Migración de versión 12 a 13: modo bici (a pie / bici)
     */
    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(database: SupportSQLiteDatabase) {
            MIGRATION_12_13_STATEMENTS.forEach { database.execSQL(it) }
        }
    }

    /**
     * Sentencias de la migración 13 → 14 (spec 019, plan §2): papelera (`deletedAt`), tramo de cada punto GPS
     * (`segment`) y enlace del tramo nuevo de «Seguir esta salida» con su salida (`continuesSessionId`). Las sesiones
     * y los puntos existentes quedan con null / 0: visibles y en el primer tramo. Probadas con
     * `specs/019-stop-confirmation/herramientas/migration_sql_test.py` sobre una copia de la base del S22.
     */
    val MIGRATION_13_14_STATEMENTS = listOf(
        "ALTER TABLE workout_sessions ADD COLUMN deletedAt INTEGER",
        "ALTER TABLE gps_points ADD COLUMN segment INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE workout_sessions ADD COLUMN continuesSessionId TEXT"
    )

    /**
     * Migración de versión 13 a 14: papelera y tramos (Terminar con confirmación)
     */
    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(database: SupportSQLiteDatabase) {
            MIGRATION_13_14_STATEMENTS.forEach { database.execSQL(it) }
        }
    }

    /**
     * Sentencias de la migración 14 → 15 (spec 021, plan §2): tabla de pasos del podómetro propio por minuto. Igual
     * que la crea Room para `StepMinuteEntity`. No toca ninguna tabla que ya hubiera. Probada con
     * `specs/021-own-pedometer/herramientas/migration_sql_test.py` sobre una copia de la base del S22.
     */
    val MIGRATION_14_15_STATEMENTS = listOf(
        "CREATE TABLE IF NOT EXISTS `step_minutes` (`minuteStartMs` INTEGER NOT NULL, `steps` INTEGER NOT NULL, " +
            "PRIMARY KEY(`minuteStartMs`))"
    )

    /**
     * Migración de versión 14 a 15: podómetro propio (pasos por minuto)
     */
    val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(database: SupportSQLiteDatabase) {
            MIGRATION_14_15_STATEMENTS.forEach { database.execSQL(it) }
        }
    }

    /**
     * Sentencias de la migración 15 → 16 (spec 023, plan §2): tabla de vueltas de pedal sin sesión por minuto. Igual
     * que la crea Room para `BikeMinuteEntity`. No toca ninguna tabla que ya hubiera. Probada con
     * `specs/023-bike-without-session/herramientas/migration_sql_test.py` sobre una copia de la base del S22.
     */
    val MIGRATION_15_16_STATEMENTS = listOf(
        "CREATE TABLE IF NOT EXISTS `bike_minutes` (`minuteStartMs` INTEGER NOT NULL, `revolutions` INTEGER NOT NULL, " +
            "PRIMARY KEY(`minuteStartMs`))"
    )

    /**
     * Migración de versión 15 a 16: bici sin sesión (vueltas por minuto)
     */
    val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(database: SupportSQLiteDatabase) {
            MIGRATION_15_16_STATEMENTS.forEach { database.execSQL(it) }
        }
    }

    /**
     * Lista de todas las migraciones disponibles
     */
    val ALL_MIGRATIONS = arrayOf(
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
        MIGRATION_8_9,
        MIGRATION_9_10,
        MIGRATION_10_11,
        MIGRATION_11_12,
        MIGRATION_12_13,
        MIGRATION_13_14,
        MIGRATION_14_15,
        MIGRATION_15_16
    )
}
