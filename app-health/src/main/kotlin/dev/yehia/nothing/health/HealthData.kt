package dev.yehia.nothing.health

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.yehia.nothing.design.AccentMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class Stage(val label: String) { AWAKE("Awake"), REM("REM"), LIGHT("Light"), DEEP("Deep") }

data class SleepSegment(val stage: Stage, val minutes: Int)

data class Sleep(
    val bedtime: LocalTime,
    val wake: LocalTime,
    val segments: List<SleepSegment>,
) {
    val inBedMinutes: Int get() = segments.sumOf { it.minutes }
    val asleepMinutes: Int get() = segments.filter { it.stage != Stage.AWAKE }.sumOf { it.minutes }
    val efficiency: Int get() = (asleepMinutes * 100f / inBedMinutes).roundToInt()
    fun minutesIn(stage: Stage) = segments.filter { it.stage == stage }.sumOf { it.minutes }
}

data class HealthSummary(
    val now: LocalDateTime,
    val steps: Int,
    val goal: Int,
    val hourly: List<Int>,
    val heart: List<Int>,
    val restingHr: Int,
    val sleep: Sleep,
    val week: List<Int>,
    val heatmap: List<IntArray>,
    val weeklySteps: List<Int>,
) {
    val km: Double get() = steps * 0.00074
    val kcal: Int get() = (steps * 0.046).roundToInt()
    val activeMinutes: Int get() = steps / 165
    val currentHr: Int get() = heart.lastOrNull() ?: restingHr
    val minHr: Int get() = heart.minOrNull() ?: restingHr
    val maxHr: Int get() = heart.maxOrNull() ?: restingHr
}

/** Deterministic demo data, seeded by date so it looks the same all day and changes daily. */
object HealthDemo {
    const val STEP_GOAL = 8000

    private val profile = floatArrayOf(
        0f, 0f, 0f, 0f, 0f, 0.1f, 0.6f, 2.2f, 4.6f, 3.1f, 2.2f, 2.6f,
        4.9f, 3.4f, 2.4f, 2.5f, 3.2f, 5.4f, 6.3f, 4.2f, 2.6f, 1.5f, 0.7f, 0.2f,
    )

    fun dayTotal(date: LocalDate): Int = 6200 + Random(date.toEpochDay() * 7 + 3).nextInt(6200)

    fun hourly(date: LocalDate, now: LocalDateTime? = null): List<Int> {
        val total = dayTotal(date)
        val rnd = Random(date.toEpochDay() * 13)
        val weights = profile.map { it * (0.75f + rnd.nextFloat() * 0.5f) }
        val sum = weights.sum()
        return weights.mapIndexed { h, w ->
            val full = total * w / sum
            when {
                now == null || date.isBefore(now.toLocalDate()) -> full.roundToInt()
                h < now.hour -> full.roundToInt()
                h == now.hour -> (full * now.minute / 60f).roundToInt()
                else -> 0
            }
        }
    }

    private fun heart(now: LocalDateTime, hourly: List<Int>): List<Int> {
        val rnd = Random(now.toLocalDate().toEpochDay() * 31)
        val slots = now.hour * 6 + now.minute / 10 + 1
        val maxHour = (hourly.maxOrNull() ?: 1).coerceAtLeast(1)
        return (0 until slots).map { i ->
            val hour = i / 6
            val asleep = hour < 7
            val base = if (asleep) 54f else 62f
            val activity = hourly.getOrElse(hour) { 0 } * 26f / maxHour
            val workout = if (hour == 18 && i % 6 in 1..4) 52f + rnd.nextFloat() * 18f else 0f
            val wobble = sin(i / 3.0).toFloat() * 3f + rnd.nextFloat() * 6f
            (base + activity + workout + wobble).roundToInt().coerceIn(48, 150)
        }
    }

    fun sleep(date: LocalDate): Sleep {
        val rnd = Random(date.toEpochDay() * 17)
        val bed = LocalTime.of(23, 10).plusMinutes(rnd.nextLong(45))
        val segments = mutableListOf<SleepSegment>()
        segments += SleepSegment(Stage.AWAKE, 6 + rnd.nextInt(8))
        for (cycle in 0 until 5) {
            val deep = (34 - cycle * 7 + rnd.nextInt(10)).coerceAtLeast(4)
            val rem = 10 + cycle * 6 + rnd.nextInt(8)
            segments += SleepSegment(Stage.LIGHT, 18 + rnd.nextInt(16))
            segments += SleepSegment(Stage.DEEP, deep)
            segments += SleepSegment(Stage.LIGHT, 10 + rnd.nextInt(12))
            segments += SleepSegment(Stage.REM, rem)
            if (rnd.nextFloat() < 0.45f) segments += SleepSegment(Stage.AWAKE, 2 + rnd.nextInt(5))
        }
        val total = segments.sumOf { it.minutes }
        return Sleep(bed, bed.plusMinutes(total.toLong()), segments)
    }

    fun summary(now: LocalDateTime): HealthSummary {
        val today = now.toLocalDate()
        val hourly = hourly(today, now)
        val heatmap = List(7) { IntArray(12) }
        val firstMonday = today.minusDays((today.dayOfWeek.value - 1).toLong()).minusWeeks(11)
        val weekly = mutableListOf<Int>()
        for (w in 0 until 12) {
            var sum = 0
            var n = 0
            for (d in 0 until 7) {
                val date = firstMonday.plusWeeks(w.toLong()).plusDays(d.toLong())
                val steps = when {
                    date.isAfter(today) -> -1
                    date == today -> hourly.sum()
                    else -> dayTotal(date)
                }
                heatmap[d][w] = when {
                    steps < 0 -> 0
                    steps < 6500 -> 1
                    steps < 8000 -> 2
                    steps < 10000 -> 3
                    else -> 4
                }
                if (steps >= 0 && date != today) {
                    sum += steps
                    n++
                }
            }
            weekly += if (n > 0) sum / n else 0
        }
        return HealthSummary(
            now = now,
            steps = hourly.sum(),
            goal = STEP_GOAL,
            hourly = hourly,
            heart = heart(now, hourly),
            restingHr = 56 + Random(today.toEpochDay()).nextInt(5),
            sleep = sleep(today),
            week = (6 downTo 0).map { sleep(today.minusDays(it.toLong())).asleepMinutes },
            heatmap = heatmap,
            weeklySteps = weekly,
        )
    }
}

class HealthStore(context: Context) {
    private val prefs = context.getSharedPreferences("health", Context.MODE_PRIVATE)

    var accent by mutableStateOf(
        runCatching { AccentMode.valueOf(prefs.getString("accent", AccentMode.Classic.name)!!) }
            .getOrDefault(AccentMode.Classic),
    )
        private set

    fun updateAccent(mode: AccentMode) {
        accent = mode
        prefs.edit().putString("accent", mode.name).apply()
    }

    private val todayKey = "water_" + LocalDate.now().toEpochDay()

    /** Glasses of water today. Until you log one, a believable demo value based on the hour. */
    private val waterState = mutableIntStateOf(
        prefs.getInt(todayKey, ((LocalTime.now().hour - 7) / 2).coerceIn(0, 8)),
    )
    val water: Int get() = waterState.intValue

    fun setWater(glasses: Int) {
        waterState.intValue = glasses.coerceIn(0, WATER_GOAL)
        prefs.edit().putInt(todayKey, waterState.intValue).apply()
    }

    companion object {
        const val WATER_GOAL = 8
    }
}
