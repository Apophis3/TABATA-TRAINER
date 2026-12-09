package com.tuapp.tabatatrainer.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkoutSessionEntity::class,
        SensorReadingEntity::class,
        GpsPointEntity::class,
        PoiEntity::class,           // ← NUEVO: Puntos de Interés
        LapEntity::class,           // ← NUEVO: Vueltas/Laps
        DeviceProfileEntity::class, // ← NUEVO: Perfiles de dispositivos
        StepMinuteEntity::class,    // Pasos del podómetro propio por minuto (spec 021)
        BikeMinuteEntity::class     // Vueltas de pedal sin sesión por minuto (spec 023)
    ],
    version = 16,                    // 16: bike_minutes (spec 023) · 15: step_minutes (spec 021) · 14: papelera y tramos (spec 019) · 13: workout_sessions.sport (spec 011) · 12:sensor_readings.stepCadence y lap_records.label (spec 010) · 11: workout_sessions.strideBySpeed (spec 009) · 10: lap_records con type/typeNumber/steps/cadenceSource (9: pasos y zancada)
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun sessionDao(): SessionDao
    abstract fun sensorReadingDao(): SensorReadingDao
    abstract fun gpsDao(): GpsDao
    abstract fun deviceProfileDao(): DeviceProfileDao
    abstract fun stepMinuteDao(): StepMinuteDao
    abstract fun bikeMinuteDao(): BikeMinuteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tabata_trainer_db"
                )
                    // Migraciones explícitas: al cambiar el esquema NO se pierden las sesiones.
                    // Solo se borra la DB si se instala una versión más antigua de la app.
                    .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
