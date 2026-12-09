package com.tuapp.tabatatrainer.util.steps

import com.tuapp.tabatatrainer.util.profile.Sex
import java.time.Instant
import java.time.ZoneId

/**
 * Spec 021 (plan §1): resumen del día como la pantalla de Samsung Health, con la bici incluida. Kotlin puro.
 *
 * - P5: los pasos del móvil de un minuto con pedaleo no cuentan como «caminando».
 * - P6: tiempo de actividad = minutos caminando con [MIN_ACTIVE_STEPS] pasos o más + minutos con pedaleo.
 * - P7: distancia = pasos caminando × zancada + km de las salidas en bici.
 * - P8: kcal de la actividad = caminar ([WALK_KCAL_PER_KG_KM]) + bici (Keytel con pulso; sin pulso, [BIKE_MET] MET).
 * - P9: kcal totales = reposo (Mifflin-St Jeor, por la parte del día pasada) + actividad.
 * - P10: una cifra que necesita un dato del perfil que falta sale null y el dato va a [Summary.missing].
 * - Spec 023, P5: las vueltas sin sesión ([BikeMinute]) se suman a las de las sesiones minuto a minuto antes de todo
 *   lo demás. P9: sus calorías, por tiempo ([BIKE_MET] MET, minutos con vueltas); sin distancia.
 */
object DailyActivitySummary {
    const val MIN_ACTIVE_STEPS = 60L
    const val STRIDE_PER_HEIGHT = 0.415
    const val WALK_KCAL_PER_KG_KM = 0.5
    const val BIKE_MET = 6.0
    private const val KJ_PER_KCAL = 4.184
    private const val DAY_MS = 86_400_000L

    /** Datos del perfil que usan las fórmulas; [ageYears] ya calculada */
    data class Body(val weightKg: Float?, val heightCm: Int?, val ageYears: Int?, val sex: Sex?)

    enum class ProfileField { WEIGHT, HEIGHT, AGE, SEX }

    /** Una salida en bici de hoy; [avgHr] null si no hubo pulso */
    data class BikeRide(val distanceKm: Double, val durationMs: Long, val avgHr: Int?)

    data class HourBar(val hour: Int, val walkingSteps: Long, val bikeSteps: Long)

    data class Summary(
        val walkingSteps: Long,
        val bikeSteps: Long,
        val totalSteps: Long,
        val activeMinutes: Int,
        val walkingKm: Double?,
        val bikeKm: Double,
        val distanceKm: Double?,
        val activityKcal: Double?,
        val restingKcal: Double?,
        val totalKcal: Double?,
        /** 24 barras, de 0 a 23 h */
        val hourly: List<HourBar>,
        val missing: Set<ProfileField>,
    )

    /**
     * @param stepMinutes pasos del móvil por minuto de hoy
     * @param cadence lecturas de cadencia de hoy (como en la spec 020)
     * @param rides salidas en bici de hoy
     * @param measuredStrideM zancada media medida en las rutas a pie (m); null si no hay
     * @param dayStartMs medianoche local de hoy
     * @param freeBikeMinutes vueltas de pedal del contador del sensor por minuto de hoy (spec 023). En los minutos que
     *   también tienen vueltas de una sesión cuenta el mayor de los dos, nunca la suma (P4): miden el mismo pedaleo y
     *   la sesión no ve lo pedaleado antes del play, en pausa ni tras terminar
     */
    fun compute(
        stepMinutes: List<StepMinute>,
        cadence: List<DailySteps.CadenceSample>,
        rides: List<BikeRide>,
        body: Body,
        measuredStrideM: Double?,
        dayStartMs: Long,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        freeBikeMinutes: List<BikeMinute> = emptyList(),
    ): Summary {
        val missing = mutableSetOf<ProfileField>()

        // Pasos (P5) y tiempo de actividad (P6)
        val revolutions = DailySteps.revolutionsByMinute(cadence).toMutableMap()
        val sessionMinutes = revolutions.keys.toSet()
        // Más de 300 vueltas en un minuto no es pedalear (defensa ante un contador que salta, 09/12 17:05)
        val counted = freeBikeMinutes.filter { it.revolutions in 1..CrankRevolutionCounter.MAX_RPM }
        counted.forEach {
            revolutions.merge(DailySteps.minuteStart(it.minuteStartMs), it.revolutions.toDouble()) { a, b -> maxOf(a, b) }
        }
        // Calorías por 6 MET solo en los minutos sin sesión (los de la sesión van por la sesión)
        val freeMinutes = counted.filter { DailySteps.minuteStart(it.minuteStartMs) !in sessionMinutes }
        val walking = stepMinutes
            .filter { it.steps > 0 && DailySteps.minuteStart(it.minuteStartMs) !in revolutions }
        val walkingSteps = walking.sumOf { it.steps }
        val bikeSteps = DailySteps.bikeSteps(revolutions.values.sum())
        val activeMinutes = walking.count { it.steps >= MIN_ACTIVE_STEPS } + revolutions.size

        // Barras por hora
        val walkByHour = LongArray(24)
        walking.forEach { walkByHour[hourOf(it.minuteStartMs, zone)] += it.steps }
        val revsByHour = DoubleArray(24)
        revolutions.forEach { (minute, r) -> revsByHour[hourOf(minute, zone)] += r }
        val hourly = (0 until 24).map { HourBar(it, walkByHour[it], DailySteps.bikeSteps(revsByHour[it])) }

        // Distancia (P7)
        val stride = measuredStrideM ?: body.heightCm?.let { it / 100.0 * STRIDE_PER_HEIGHT }
        if (stride == null && walkingSteps > 0) missing += ProfileField.HEIGHT
        val walkingKm = if (walkingSteps == 0L) 0.0 else stride?.let { walkingSteps * it / 1000.0 }
        val bikeKm = rides.sumOf { it.distanceKm }
        val distanceKm = walkingKm?.plus(bikeKm)

        // Calorías de la actividad (P8)
        val walkKcal = when {
            walkingKm == null -> null
            walkingKm == 0.0 -> 0.0
            body.weightKg == null -> { missing += ProfileField.WEIGHT; null }
            else -> WALK_KCAL_PER_KG_KM * body.weightKg * walkingKm
        }
        // Se calculan todas para apuntar todos los datos que faltan
        val perRide = rides.map { rideKcal(it, body, missing) } + freeBikeKcal(freeMinutes, body, missing)
        val bikeKcal = if (perRide.any { it == null }) null else perRide.sumOf { it ?: 0.0 }
        val activityKcal = walkKcal?.let { w -> bikeKcal?.let { w + it } }

        // Reposo y total (P9)
        val dayFraction = ((nowMs - dayStartMs).toDouble() / DAY_MS).coerceIn(0.0, 1.0)
        val restingKcal = restingKcalPerDay(body, missing)?.times(dayFraction)
        val totalKcal = restingKcal?.let { r -> activityKcal?.let { r + it } }

        return Summary(
            walkingSteps = walkingSteps,
            bikeSteps = bikeSteps,
            totalSteps = walkingSteps + bikeSteps,
            activeMinutes = activeMinutes,
            walkingKm = walkingKm,
            bikeKm = bikeKm,
            distanceKm = distanceKm,
            activityKcal = activityKcal,
            restingKcal = restingKcal,
            totalKcal = totalKcal,
            hourly = hourly,
            missing = missing,
        )
    }

    /** Keytel (kcal/min) con pulso; sin pulso, MET. Null si falta un dato (se apunta en [missing]). */
    internal fun rideKcal(ride: BikeRide, body: Body, missing: MutableSet<ProfileField>): Double? {
        val minutes = ride.durationMs.coerceAtLeast(0L) / 60_000.0
        if (minutes == 0.0) return 0.0
        val kg = body.weightKg
        if (kg == null) missing += ProfileField.WEIGHT
        if (ride.avgHr == null) return kg?.let { BIKE_MET * it * minutes / 60.0 }
        if (body.ageYears == null) missing += ProfileField.AGE
        if (body.sex == null) missing += ProfileField.SEX
        val age = body.ageYears ?: return null
        val sex = body.sex ?: return null
        kg ?: return null
        val hr = ride.avgHr.toDouble()
        val kjPerMin = when (sex) {
            Sex.MALE -> -55.0969 + 0.6309 * hr + 0.1988 * kg + 0.2017 * age
            Sex.FEMALE -> -20.4022 + 0.4472 * hr - 0.1263 * kg + 0.074 * age
        }
        return (kjPerMin / KJ_PER_KCAL).coerceAtLeast(0.0) * minutes
    }

    /** Spec 023, P9: minutos con vueltas sin sesión × [BIKE_MET] MET. Null si falta el peso (se apunta en [missing]). */
    internal fun freeBikeKcal(minutes: List<BikeMinute>, body: Body, missing: MutableSet<ProfileField>): Double? {
        val count = minutes.map { DailySteps.minuteStart(it.minuteStartMs) }.distinct().size
        if (count == 0) return 0.0
        val kg = body.weightKg ?: run { missing += ProfileField.WEIGHT; return null }
        return BIKE_MET * kg * count / 60.0
    }

    /** Mifflin-St Jeor (kcal en 24 h). Null si falta un dato (se apunta en [missing]). */
    internal fun restingKcalPerDay(body: Body, missing: MutableSet<ProfileField>): Double? {
        if (body.weightKg == null) missing += ProfileField.WEIGHT
        if (body.heightCm == null) missing += ProfileField.HEIGHT
        if (body.ageYears == null) missing += ProfileField.AGE
        if (body.sex == null) missing += ProfileField.SEX
        val kg = body.weightKg ?: return null
        val cm = body.heightCm ?: return null
        val age = body.ageYears ?: return null
        val sex = body.sex ?: return null
        val base = 10.0 * kg + 6.25 * cm - 5.0 * age
        return base + if (sex == Sex.MALE) 5.0 else -161.0
    }

    private fun hourOf(timeMs: Long, zone: ZoneId): Int = Instant.ofEpochMilli(timeMs).atZone(zone).hour
}
