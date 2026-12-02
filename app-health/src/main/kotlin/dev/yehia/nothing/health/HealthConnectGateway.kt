package dev.yehia.nothing.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Volume
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.math.roundToInt

/** Everything Health reads from and writes to Health Connect. Each read fails soft to "no data". */
class HealthConnectGateway(private val context: Context) {

    val status: Int get() = HealthConnectClient.getSdkStatus(context)
    val available: Boolean get() = status == HealthConnectClient.SDK_AVAILABLE

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun granted(): Set<String> =
        if (!available) emptySet() else runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    suspend fun snapshot(now: LocalDateTime, granted: Set<String>, settings: HealthSettings): HealthSnapshot {
        val zone = ZoneId.systemDefault()
        val today = now.toLocalDate()
        val midnight = today.atStartOfDay(zone).toInstant()
        val nowI = now.atZone(zone).toInstant()
        val todayRange = TimeRangeFilter.between(midnight, nowI)
        fun can(p: String) = p in granted
        val origins = mutableSetOf<String>()

        // Steps, distance, energy, exercise: one aggregate call.
        val metrics = buildSet<AggregateMetric<*>> {
            if (can(READ_STEPS)) add(StepsRecord.COUNT_TOTAL)
            if (can(READ_DISTANCE)) add(DistanceRecord.DISTANCE_TOTAL)
            if (can(READ_ACTIVE_ENERGY)) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (can(READ_TOTAL_ENERGY)) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
            if (can(READ_EXERCISE)) add(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL)
            if (can(READ_HYDRATION)) add(HydrationRecord.VOLUME_TOTAL)
        }
        val agg = if (metrics.isEmpty()) null else runCatching { client.aggregate(AggregateRequest(metrics, todayRange)) }.getOrNull()
        agg?.dataOrigins?.forEach { origins += it.packageName }
        val steps = agg?.get(StepsRecord.COUNT_TOTAL)?.toInt()
        val active = agg?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories
        val total = agg?.get(TotalCaloriesBurnedRecord.ENERGY_TOTAL)?.inKilocalories

        // Steps by hour.
        val hourly = MutableList(24) { 0 }
        if (can(READ_STEPS)) {
            runCatching {
                client.aggregateGroupByDuration(
                    AggregateGroupByDurationRequest(setOf(StepsRecord.COUNT_TOTAL), todayRange, Duration.ofHours(1)),
                )
            }.getOrNull()?.forEach { g ->
                val hour = g.startTime.atZone(zone).hour
                hourly[hour] += (g.result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
            }
        }

        // Heart rate today, averaged into 10-minute slots.
        val heart = if (can(READ_HEART)) {
            val samples = readAll(HeartRateRecord::class, todayRange) { it.samples }
            samples.groupBy { s -> ((Duration.between(midnight, s.time).toMinutes()) / 10).toInt().coerceIn(0, 143) }
                .map { (slot, list) -> slot to list.map { it.beatsPerMinute }.average().roundToInt() }
                .sortedBy { it.first }
        } else {
            emptyList()
        }

        val resting = if (can(READ_RESTING)) {
            readAll(RestingHeartRateRecord::class, TimeRangeFilter.between(nowI.minus(Duration.ofDays(7)), nowI)) { listOf(it) }
                .maxByOrNull { it.time }?.beatsPerMinute?.toInt()
        } else {
            null
        }

        // Sleep: last night, and the last 7 nights.
        var sleep: Sleep? = null
        val week = MutableList<Int?>(7) { null }
        if (can(READ_SLEEP)) {
            val from = today.minusDays(7).atTime(18, 0).atZone(zone).toInstant()
            val sessions = readAll(SleepSessionRecord::class, TimeRangeFilter.between(from, nowI)) { listOf(it) }
            sessions.forEach { origins += it.metadata.dataOrigin.packageName }
            val byNight = sessions.groupBy { it.endTime.atZone(zone).toLocalDate() }
            for (i in 0 until 7) {
                val night = today.minusDays((6 - i).toLong())
                byNight[night]?.let { list -> week[i] = list.sumOf { toSleep(it, zone).asleepMinutes } }
            }
            sleep = byNight[today]?.maxByOrNull { it.endTime }?.let { toSleep(it, zone) }
        }

        // 12 weeks of daily steps for trends.
        val daily = mutableMapOf<LocalDate, Int>()
        if (can(READ_STEPS)) {
            val start = today.minusDays(84).atStartOfDay()
            runCatching {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(start, today.atStartOfDay()), Period.ofDays(1)),
                )
            }.getOrNull()?.forEach { g ->
                daily[g.startTime.toLocalDate()] = (g.result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
            }
        }

        // Resting heart rate, weekly averages.
        val restingTrend = MutableList<Int?>(12) { null }
        if (can(READ_RESTING)) {
            val start = today.minusWeeks(12).atStartOfDay()
            runCatching {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(setOf(RestingHeartRateRecord.BPM_AVG), TimeRangeFilter.between(start, now), Period.ofWeeks(1)),
                )
            }.getOrNull()?.forEachIndexed { i, g -> if (i < 12) restingTrend[i] = g.result[RestingHeartRateRecord.BPM_AVG]?.toInt() }
        }

        // Health Connect's total (which includes glasses this app wrote) plus any kept on the phone.
        val waterHc = agg?.get(HydrationRecord.VOLUME_TOTAL)?.inMilliliters?.roundToInt() ?: 0
        val water = waterHc + settings.localWater(today)

        return HealthSnapshot(
            now = now,
            steps = if (can(READ_STEPS)) steps ?: 0 else null,
            hourly = hourly,
            distanceKm = agg?.get(DistanceRecord.DISTANCE_TOTAL)?.inKilometers,
            energyKcal = (active ?: total)?.roundToInt(),
            energyActive = active != null,
            exerciseMin = agg?.get(ExerciseSessionRecord.EXERCISE_DURATION_TOTAL)?.toMinutes()?.toInt(),
            heart = heart,
            restingHr = resting,
            sleep = sleep,
            week = week,
            dailySteps = daily,
            restingTrend = restingTrend,
            waterMl = water,
            sources = origins.filter { it != context.packageName }.map { sourceName(it) }.distinct(),
            sample = false,
        )
    }

    private suspend fun <T : androidx.health.connect.client.records.Record, R> readAll(
        type: kotlin.reflect.KClass<T>,
        range: TimeRangeFilter,
        expand: (T) -> List<R>,
    ): List<R> {
        val out = mutableListOf<R>()
        var token: String? = null
        var pages = 0
        do {
            val response = runCatching {
                client.readRecords(ReadRecordsRequest(type, range, pageToken = token))
            }.getOrNull() ?: break
            response.records.forEach { out += expand(it) }
            token = response.pageToken
            pages++
        } while (token != null && pages < 10)
        return out
    }

    private fun toSleep(r: SleepSessionRecord, zone: ZoneId): Sleep {
        val bed = r.startTime.atZone(zone).toLocalTime()
        val wake = r.endTime.atZone(zone).toLocalTime()
        val stages = r.stages.sortedBy { it.startTime }
        if (stages.isEmpty()) {
            return Sleep(bed, wake, listOf(SleepSegment(Stage.LIGHT, minutesBetween(r.startTime, r.endTime).coerceAtLeast(1))), staged = false)
        }
        val segments = stages.map { s ->
            val stage = when (s.stage) {
                SleepSessionRecord.STAGE_TYPE_AWAKE,
                SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
                SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> Stage.AWAKE
                SleepSessionRecord.STAGE_TYPE_REM -> Stage.REM
                SleepSessionRecord.STAGE_TYPE_DEEP -> Stage.DEEP
                else -> Stage.LIGHT
            }
            SleepSegment(stage, minutesBetween(s.startTime, s.endTime).coerceAtLeast(1))
        }
        val staged = stages.any {
            it.stage == SleepSessionRecord.STAGE_TYPE_REM || it.stage == SleepSessionRecord.STAGE_TYPE_DEEP ||
                it.stage == SleepSessionRecord.STAGE_TYPE_LIGHT
        }
        return Sleep(bed, wake, segments, staged)
    }

    // ---------------------------------------------------------------- water

    /** Logs one glass. Returns true when it went to Health Connect, false when kept on the phone. */
    suspend fun addWater(ml: Int, granted: Set<String>, settings: HealthSettings): Boolean {
        val today = LocalDate.now()
        if (available && WRITE_HYDRATION in granted) {
            val id = "water-" + UUID.randomUUID().toString()
            val now = ZonedDateTime.now()
            val ok = runCatching {
                client.insertRecords(
                    listOf(
                        HydrationRecord(
                            startTime = now.toInstant().minusSeconds(60),
                            startZoneOffset = now.offset,
                            endTime = now.toInstant(),
                            endZoneOffset = now.offset,
                            volume = Volume.milliliters(ml.toDouble()),
                            metadata = Metadata.manualEntry(clientRecordId = id),
                        ),
                    ),
                )
            }.isSuccess
            if (ok) {
                settings.setWaterIds(today, settings.waterIds(today) + id)
                return true
            }
        }
        settings.setLocalWater(today, settings.localWater(today) + ml)
        return false
    }

    /** True when there is a glass logged by this app today that can be taken back. */
    fun canRemoveWater(settings: HealthSettings): Boolean {
        val today = LocalDate.now()
        return settings.waterIds(today).isNotEmpty() || settings.localWater(today) > 0
    }

    /** Takes back the last glass this app logged today. */
    suspend fun removeWater(ml: Int, granted: Set<String>, settings: HealthSettings) {
        val today = LocalDate.now()
        if (settings.localWater(today) > 0) {
            settings.setLocalWater(today, settings.localWater(today) - ml)
            return
        }
        val ids = settings.waterIds(today)
        if (available && WRITE_HYDRATION in granted && ids.isNotEmpty()) {
            val ok = runCatching {
                client.deleteRecords(HydrationRecord::class, emptyList(), listOf(ids.last()))
            }.isSuccess
            if (ok) {
                settings.setWaterIds(today, ids.dropLast(1))
                return
            }
        }
        settings.setLocalWater(today, settings.localWater(today) - ml)
    }

    companion object {
        val READ_STEPS = HealthPermission.getReadPermission(StepsRecord::class)
        val READ_DISTANCE = HealthPermission.getReadPermission(DistanceRecord::class)
        val READ_ACTIVE_ENERGY = HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)
        val READ_TOTAL_ENERGY = HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
        val READ_EXERCISE = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
        val READ_HEART = HealthPermission.getReadPermission(HeartRateRecord::class)
        val READ_RESTING = HealthPermission.getReadPermission(RestingHeartRateRecord::class)
        val READ_SLEEP = HealthPermission.getReadPermission(SleepSessionRecord::class)
        val READ_HYDRATION = HealthPermission.getReadPermission(HydrationRecord::class)
        val WRITE_HYDRATION = HealthPermission.getWritePermission(HydrationRecord::class)

        val ALL: Set<String> = setOf(
            READ_STEPS, READ_DISTANCE, READ_ACTIVE_ENERGY, READ_TOTAL_ENERGY, READ_EXERCISE,
            READ_HEART, READ_RESTING, READ_SLEEP, READ_HYDRATION, WRITE_HYDRATION,
        )

        private val knownSources = mapOf(
            "com.google.android.apps.fitness" to "Google Fit",
            "com.google.android.apps.healthdata" to "Health Connect",
            "com.samsung.android.app.shealth" to "Samsung Health",
            "com.fitbit.FitbitMobile" to "Fitbit",
            "com.google.android.apps.wearables.maestro.companion" to "Pixel Watch",
            "com.nothing.cmf.watch" to "CMF Watch",
            "com.nothing.smartcenter" to "Nothing X",
            "com.garmin.android.apps.connectmobile" to "Garmin Connect",
            "com.huawei.health" to "Huawei Health",
            "com.xiaomi.wearable" to "Mi Fitness",
            "com.mc.amazfit1" to "Zepp",
            "com.withings.wiscale2" to "Withings",
            "com.strava" to "Strava",
            "com.ouraring.oura" to "Oura",
        )

        fun sourceName(pkg: String): String = knownSources[pkg]
            ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}
