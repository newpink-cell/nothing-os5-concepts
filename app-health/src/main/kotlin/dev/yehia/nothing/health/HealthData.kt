package dev.yehia.nothing.health

import android.content.Context
import dev.yehia.nothing.design.AccentMode
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class Stage(val label: String) { AWAKE("Awake"), REM("REM"), LIGHT("Light"), DEEP("Deep") }

data class SleepSegment(val stage: Stage, val minutes: Int)

/** One night. [staged] is false when the source only reports "asleep" without stages. */
data class Sleep(
    val bedtime: LocalTime,
    val wake: LocalTime,
    val segments: List<SleepSegment>,
    val staged: Boolean = true,
) {
    val inBedMinutes: Int get() = segments.sumOf { it.minutes }.coerceAtLeast(1)
    val asleepMinutes: Int get() = segments.filter { it.stage != Stage.AWAKE }.sumOf { it.minutes }
    val efficiency: Int get() = (asleepMinutes * 100f / inBedMinutes).roundToInt()
    fun minutesIn(stage: Stage) = segments.filter { it.stage == stage }.sumOf { it.minutes }
}

/** Everything the screens show. Null means "no data for this yet". */
data class HealthSnapshot(
    val now: LocalDateTime,
    val steps: Int?,
    val hourly: List<Int>,
    val distanceKm: Double?,
    val energyKcal: Int?,
    val energyActive: Boolean,
    val exerciseMin: Int?,
    val heart: List<Pair<Int, Int>>,
    val restingHr: Int?,
    val sleep: Sleep?,
    val week: List<Int?>,
    val dailySteps: Map<LocalDate, Int>,
    val restingTrend: List<Int?>,
    val waterMl: Int,
    val sources: List<String>,
    val sample: Boolean,
) {
    val currentHr: Int? get() = heart.lastOrNull()?.second
    val minHr: Int? get() = heart.minOfOrNull { it.second }
    val maxHr: Int? get() = heart.maxOfOrNull { it.second }
    val hasActivity: Boolean get() = (steps ?: 0) > 0 || hourly.any { it > 0 }

    /** 7 rows (Mon..Sun) by 12 week columns, levels 0..4. -1 marks days in the future. */
    fun heatmap(goal: Int): List<IntArray> {
        val today = now.toLocalDate()
        val firstMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(11)
        return List(7) { d ->
            IntArray(12) { w ->
                val date = firstMonday.plusWeeks(w.toLong()).plusDays(d.toLong())
                val v = when {
                    date.isAfter(today) -> -1
                    date == today -> steps ?: 0
                    else -> dailySteps[date] ?: 0
                }
                when {
                    v < 0 -> 0
                    v == 0 -> 0
                    v < goal * 0.5 -> 1
                    v < goal * 0.8 -> 2
                    v < goal -> 3
                    else -> 4
                }
            }
        }
    }

    /** Average daily steps for each of the last 12 weeks (only days with data). */
    fun weeklySteps(): List<Int> {
        val today = now.toLocalDate()
        val firstMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(11)
        return (0 until 12).map { w ->
            val days = (0 until 7).map { firstMonday.plusWeeks(w.toLong()).plusDays(it.toLong()) }
                .filter { !it.isAfter(today) && it != today }
                .mapNotNull { dailySteps[it]?.takeIf { v -> v > 0 } }
            if (days.isEmpty()) 0 else days.sum() / days.size
        }
    }
}

/** Goals, look, sample mode, and the last numbers the widget can show without asking Health Connect. */
class HealthSettings(context: Context) {
    private val prefs = context.getSharedPreferences("health_settings", Context.MODE_PRIVATE)

    var accent: AccentMode
        get() = runCatching { AccentMode.valueOf(prefs.getString("accent", AccentMode.Classic.name)!!) }
            .getOrDefault(AccentMode.Classic)
        set(v) = prefs.edit().putString("accent", v.name).apply()

    var stepGoal: Int
        get() = prefs.getInt("step_goal", 8000)
        set(v) = prefs.edit().putInt("step_goal", v.coerceIn(1000, 50000)).apply()

    var waterGoal: Int
        get() = prefs.getInt("water_goal", 8)
        set(v) = prefs.edit().putInt("water_goal", v.coerceIn(1, 16)).apply()

    var glassMl: Int
        get() = prefs.getInt("glass_ml", 250)
        set(v) = prefs.edit().putInt("glass_ml", v).apply()

    var sample: Boolean
        get() = prefs.getBoolean("sample", false)
        set(v) = prefs.edit().putBoolean("sample", v).apply()

    /** Water logged on this phone when Health Connect writing is not allowed. */
    fun localWater(date: LocalDate): Int = prefs.getInt("water_" + date.toEpochDay(), 0)
    fun setLocalWater(date: LocalDate, ml: Int) = prefs.edit().putInt("water_" + date.toEpochDay(), ml.coerceAtLeast(0)).apply()

    /** Water in sample mode, kept apart from real glasses. Starts the day at three glasses. */
    fun sampleWater(date: LocalDate): Int = prefs.getInt("sample_water_" + date.toEpochDay(), 750)
    fun setSampleWater(date: LocalDate, ml: Int) =
        prefs.edit().putInt("sample_water_" + date.toEpochDay(), ml.coerceAtLeast(0)).apply()

    /** Client record ids of water this app wrote today, newest last, so a glass can be taken back. */
    fun waterIds(date: LocalDate): List<String> =
        (prefs.getString("water_ids_" + date.toEpochDay(), "") ?: "").split(',').filter { it.isNotBlank() }
    fun setWaterIds(date: LocalDate, ids: List<String>) =
        prefs.edit().putString("water_ids_" + date.toEpochDay(), ids.joinToString(",")).apply()

    fun cache(steps: Int?, at: LocalDateTime) = prefs.edit()
        .putInt("cache_steps", steps ?: -1)
        .putLong("cache_day", at.toLocalDate().toEpochDay())
        .putString("cache_time", at.toLocalTime().withSecond(0).withNano(0).toString())
        .apply()

    /** Cached steps for today, or null if the cache is from another day or empty. */
    fun cachedSteps(today: LocalDate = LocalDate.now()): Pair<Int, String>? {
        if (prefs.getLong("cache_day", -1) != today.toEpochDay()) return null
        val s = prefs.getInt("cache_steps", -1)
        return if (s < 0) null else s to (prefs.getString("cache_time", "") ?: "")
    }
}

/** Sample data for demos, seeded by date so it looks the same all day and changes daily. */
object HealthDemo {
    private val profile = floatArrayOf(
        0f, 0f, 0f, 0f, 0f, 0.1f, 0.6f, 2.2f, 4.6f, 3.1f, 2.2f, 2.6f,
        4.9f, 3.4f, 2.4f, 2.5f, 3.2f, 5.4f, 6.3f, 4.2f, 2.6f, 1.5f, 0.7f, 0.2f,
    )

    private fun dayTotal(date: LocalDate): Int = 6200 + Random(date.toEpochDay() * 7 + 3).nextInt(6200)

    private fun hourly(date: LocalDate, now: LocalDateTime): List<Int> {
        val total = dayTotal(date)
        val rnd = Random(date.toEpochDay() * 13)
        val weights = profile.map { it * (0.75f + rnd.nextFloat() * 0.5f) }
        val sum = weights.sum()
        return weights.mapIndexed { h, w ->
            val full = total * w / sum
            when {
                h < now.hour -> full.roundToInt()
                h == now.hour -> (full * now.minute / 60f).roundToInt()
                else -> 0
            }
        }
    }

    private fun sleep(date: LocalDate): Sleep {
        val rnd = Random(date.toEpochDay() * 17)
        val bed = LocalTime.of(23, 10).plusMinutes(rnd.nextLong(45))
        val segments = mutableListOf<SleepSegment>()
        segments += SleepSegment(Stage.AWAKE, 6 + rnd.nextInt(8))
        for (cycle in 0 until 5) {
            segments += SleepSegment(Stage.LIGHT, 18 + rnd.nextInt(16))
            segments += SleepSegment(Stage.DEEP, (34 - cycle * 7 + rnd.nextInt(10)).coerceAtLeast(4))
            segments += SleepSegment(Stage.LIGHT, 10 + rnd.nextInt(12))
            segments += SleepSegment(Stage.REM, 10 + cycle * 6 + rnd.nextInt(8))
            if (rnd.nextFloat() < 0.45f) segments += SleepSegment(Stage.AWAKE, 2 + rnd.nextInt(5))
        }
        return Sleep(bed, bed.plusMinutes(segments.sumOf { it.minutes }.toLong()), segments)
    }

    fun snapshot(now: LocalDateTime, waterMl: Int): HealthSnapshot {
        val today = now.toLocalDate()
        val hourly = hourly(today, now)
        val rnd = Random(today.toEpochDay() * 31)
        val maxHour = (hourly.maxOrNull() ?: 1).coerceAtLeast(1)
        val slots = now.hour * 6 + now.minute / 10 + 1
        val heart = (0 until slots).map { i ->
            val hour = i / 6
            val base = if (hour < 7) 54f else 62f
            val v = base + hourly.getOrElse(hour) { 0 } * 26f / maxHour + sin(i / 3.0).toFloat() * 3f + rnd.nextFloat() * 6f
            i to v.roundToInt().coerceIn(48, 150)
        }
        val steps = hourly.sum()
        val daily = (1..84).associate { back -> today.minusDays(back.toLong()).let { it to dayTotal(it) } }
        return HealthSnapshot(
            now = now,
            steps = steps,
            hourly = hourly,
            distanceKm = steps * 0.00074,
            energyKcal = (steps * 0.046).roundToInt(),
            energyActive = true,
            exerciseMin = steps / 165,
            heart = heart,
            restingHr = 56 + Random(today.toEpochDay()).nextInt(5),
            sleep = sleep(today),
            week = (6 downTo 0).map { sleep(today.minusDays(it.toLong())).asleepMinutes },
            dailySteps = daily,
            restingTrend = List(12) { 56 + (it % 4) },
            waterMl = waterMl,
            sources = listOf("Sample data"),
            sample = true,
        )
    }
}

fun minutesBetween(a: java.time.Instant, b: java.time.Instant): Int = Duration.between(a, b).toMinutes().toInt()

fun daysAgo(date: LocalDate, today: LocalDate = LocalDate.now()): Long = ChronoUnit.DAYS.between(date, today)
