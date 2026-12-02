package dev.yehia.nothing.health

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.yehia.nothing.design.CardHeader
import dev.yehia.nothing.design.CircleButton
import dev.yehia.nothing.design.DotColumns
import dev.yehia.nothing.design.DotHeatmap
import dev.yehia.nothing.design.DotPlot
import dev.yehia.nothing.design.DotPlotPoints
import dev.yehia.nothing.design.DotRing
import dev.yehia.nothing.design.DotText
import dev.yehia.nothing.design.EmptyCard
import dev.yehia.nothing.design.Fmt
import dev.yehia.nothing.design.Hairline
import dev.yehia.nothing.design.Label
import dev.yehia.nothing.design.LucentCardColumn
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NIcon
import dev.yehia.nothing.design.NText
import dev.yehia.nothing.design.NothingTheme
import dev.yehia.nothing.design.ScreenColumn
import dev.yehia.nothing.design.ScreenHeader
import dev.yehia.nothing.design.SegmentMeter
import dev.yehia.nothing.design.SplitBar
import dev.yehia.nothing.design.TickScale
import dev.yehia.nothing.design.TileShape
import dev.yehia.nothing.design.lucentCard
import dev.yehia.nothing.design.pressable
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val dateFmt = DateTimeFormatter.ofPattern("EEE dd MMM", Locale.UK)
private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

fun hoursMinutes(min: Int): String = "${min / 60}h ${String.format(Locale.UK, "%02d", min % 60)}m"
fun clockOf(min: Int): String = "${min / 60}:${String.format(Locale.UK, "%02d", min % 60)}"
private fun slotTime(slot: Int): String = LocalTime.of(0, 0).plusMinutes(slot * 10L).format(hm)

private const val ALLOW = "Allow access"

@Composable
private fun PulseDot(size: Dp = 8.dp) {
    val p = NothingTheme.palette
    val pulse = rememberInfiniteTransition(label = "pulse")
    val k by pulse.animateFloat(0.7f, 1.25f, infiniteRepeatable(tween(560), RepeatMode.Reverse), label = "pulse")
    Box(Modifier.size(size).scale(k).clip(CircleShape).background(p.accent))
}

@Composable
private fun Stat(label: String, value: String?, unit: String, modifier: Modifier) {
    val p = NothingTheme.palette
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Label(label, color = p.text3)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            NText(value ?: "--", NothingTheme.type.valueLarge, color = if (value == null) p.text3 else p.text)
            Spacer(Modifier.width(3.dp))
            NText(unit, NothingTheme.type.value, color = p.text2, modifier = Modifier.padding(bottom = 1.dp))
        }
    }
}

@Composable
private fun VDivider() {
    Box(Modifier.width(1.dp).height(36.dp).background(NothingTheme.palette.hairline))
}

private fun meta(s: HealthSnapshot, text: String): String = if (s.sample) "$text, sample data" else text

// ------------------------------------------------------------------ Today

@Composable
fun TodayScreen(
    s: HealthSnapshot,
    access: Access,
    stepGoal: Int,
    waterGoal: Int,
    glassMl: Int,
    canRemoveWater: Boolean,
    onWater: (Boolean) -> Unit,
    onSettings: () -> Unit,
    onOpen: (Int) -> Unit,
    onAllow: () -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Health", meta(s, s.now.format(dateFmt)), trailing = { CircleButton(NGlyph.More, onSettings) })

        val steps = s.steps
        if (!access.steps || steps == null) {
            EmptyCard(
                title = "Steps are off",
                body = "Allow steps in Health Connect to fill the ring, the hourly chart and your 12 week trend.",
                action = ALLOW,
                onAction = onAllow,
            )
        } else {
            Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                DotRing(
                    progress = steps.toFloat() / stepGoal,
                    dots = 84,
                    dotRadius = 3.dp,
                    modifier = Modifier.size(276.dp),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Label("Steps", color = p.text3)
                    Spacer(Modifier.height(14.dp))
                    DotText(Fmt.int(steps), pitch = 6.dp, offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f))
                    Spacer(Modifier.height(14.dp))
                    if (steps >= stepGoal) Label("Goal reached", color = p.accent)
                    else Label("${Fmt.int(stepGoal - steps)} to go", color = p.text2)
                }
            }
            if (!s.hasActivity && s.dailySteps.values.none { it > 0 }) {
                NText(
                    "No steps recorded yet. Health Connect needs an app that counts them, like Google Fit, " +
                        "Samsung Health or your watch's app.",
                    t.bodySmall,
                    color = p.text3,
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().lucentCard().padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stat("Distance", s.distanceKm?.let { String.format(Locale.UK, "%.1f", it) }, "km", Modifier.weight(1f))
            VDivider()
            Stat(if (s.energyActive) "Active" else "Energy", s.energyKcal?.toString(), "kcal", Modifier.weight(1f))
            VDivider()
            Stat("Exercise", s.exerciseMin?.toString(), "min", Modifier.weight(1f))
        }

        if (access.steps && s.steps != null) {
            LucentCardColumn {
                val peak = s.hourly.indices.maxByOrNull { s.hourly[it] } ?: 0
                CardHeader("By hour", value = if (s.hasActivity) "Peak ${String.format(Locale.UK, "%02d", peak)}:00" else "No steps yet")
                val max = (s.hourly.maxOrNull() ?: 1).coerceAtLeast(1)
                DotColumns(
                    values = s.hourly.map { it.toFloat() / max },
                    rows = 8,
                    highlightIndex = s.now.hour,
                    futureFrom = s.now.hour + 1,
                    modifier = Modifier.fillMaxWidth().height(84.dp),
                )
                TickScale(listOf("00", "06", "12", "18", "24"), ticks = 25)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.weight(1f).aspectRatio(0.92f).lucentCard(TileShape).pressable { onOpen(2) }.padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                val hr = s.currentHr
                val live = s.heart.lastOrNull()?.let { (slot, _) -> s.now.hour * 6 + s.now.minute / 10 - slot <= 1 } ?: false
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Heart", Modifier.weight(1f))
                    if (live) PulseDot() else NIcon(NGlyph.Heart, size = 16.dp, color = p.text3)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    DotText(hr?.toString() ?: (s.restingHr?.toString() ?: "--"), pitch = 4.6.dp, color = if (hr == null && s.restingHr == null) p.text3 else p.text)
                    Spacer(Modifier.width(6.dp))
                    Label(if (hr == null && s.restingHr != null) "resting" else "bpm", color = p.text3)
                }
                if (s.heart.isNotEmpty()) {
                    DotPlot(
                        values = s.heart.takeLast(24).map { it.second.toFloat() },
                        min = 45f,
                        max = 125f,
                        modifier = Modifier.fillMaxWidth().height(34.dp),
                    )
                } else {
                    Label(if (access.heart) "No readings today" else "Not allowed", color = p.text3)
                }
            }
            Column(
                Modifier.weight(1f).aspectRatio(0.92f).lucentCard(TileShape).pressable { onOpen(1) }.padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                val sl = s.sleep
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Sleep", Modifier.weight(1f))
                    NIcon(NGlyph.Moon, size = 16.dp, color = p.text3)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    DotText(sl?.let { clockOf(it.asleepMinutes) } ?: "--", pitch = 4.6.dp, color = if (sl == null) p.text3 else p.text)
                    Spacer(Modifier.width(6.dp))
                    Label("hrs", color = p.text3)
                }
                if (sl != null) {
                    Hypnogram(sl, Modifier.fillMaxWidth().height(34.dp), showLabels = false)
                } else {
                    Label(if (access.sleep) "Nothing last night" else "Not allowed", color = p.text3)
                }
            }
        }

        WaterCard(s.waterMl, waterGoal, glassMl, canRemoveWater, access.waterSync, s.sample, onWater)
    }
}

@Composable
private fun WaterCard(
    waterMl: Int,
    goal: Int,
    glassMl: Int,
    canRemove: Boolean,
    synced: Boolean,
    sample: Boolean,
    onWater: (Boolean) -> Unit,
) {
    val p = NothingTheme.palette
    val filled = waterMl / glassMl
    val slots = maxOf(goal, filled + 1).coerceAtMost(16)
    LucentCardColumn {
        CardHeader("Water", value = "$filled of $goal glasses", valueColor = if (filled >= goal) p.accent else p.text)
        (0 until slots).chunked(8).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                for (k in 0 until 8) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val i = row.getOrNull(k)
                        if (i != null) Glass(i, filled, goal, canRemove, onWater)
                    }
                }
            }
        }
        NText(
            when {
                sample -> "Tap + to log $glassMl ml. Tap the last glass to take it back."
                synced -> "Tap + to log $glassMl ml to Health Connect. Tap the last glass to take it back."
                else -> "Saved on this phone. Allow water in Health Connect to sync it."
            },
            NothingTheme.type.bodySmall,
            color = p.text3,
        )
    }
}

@Composable
private fun Glass(i: Int, filled: Int, goal: Int, canRemove: Boolean, onWater: (Boolean) -> Unit) {
    val p = NothingTheme.palette
    val isFilled = i < filled
    val isLast = i == filled - 1
    val extra = i >= goal
    Box(
        Modifier
            .size(34.dp)
            .clip(CircleShape)
            .then(
                when {
                    isFilled -> Modifier.background(if (extra) p.accent else p.inverse)
                    else -> Modifier.border(1.dp, p.hairline, CircleShape)
                },
            )
            .pressable(enabled = !isFilled || (isLast && canRemove)) { onWater(!isFilled) },
        contentAlignment = Alignment.Center,
    ) {
        NIcon(
            if (!isFilled && i == filled) NGlyph.Plus else NGlyph.Drop,
            size = 16.dp,
            color = when {
                isFilled && extra -> p.onAccent
                isFilled -> p.onInverse
                i == filled -> p.text2
                else -> p.text3
            },
        )
    }
}

// ------------------------------------------------------------------ Sleep

private fun stageColor(stage: Stage, text: Color, accent: Color): Color = when (stage) {
    Stage.AWAKE -> accent
    Stage.REM -> text.copy(alpha = text.alpha * 0.75f)
    Stage.LIGHT -> text.copy(alpha = text.alpha * 0.42f)
    Stage.DEEP -> text
}

/** Sleep stages as a micrographic: one lane per stage, time left to right. */
@Composable
fun Hypnogram(sleep: Sleep, modifier: Modifier, showLabels: Boolean = true) {
    val p = NothingTheme.palette
    val stages = Stage.entries
    Row(modifier) {
        if (showLabels) {
            Column(Modifier.width(56.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) {
                stages.forEach { Label(it.label, color = p.text3) }
            }
        }
        Canvas(Modifier.weight(1f).fillMaxHeight()) {
            val total = sleep.inBedMinutes.toFloat()
            val laneH = size.height / stages.size
            val barH = laneH * 0.42f
            var x = 0f
            sleep.segments.forEach { seg ->
                val w = size.width * seg.minutes / total
                val lane = stages.indexOf(seg.stage)
                val y = lane * laneH + (laneH - barH) / 2f
                drawRoundRect(
                    color = stageColor(seg.stage, p.text, p.accent),
                    topLeft = Offset(x, y),
                    size = Size((w - 1.5f).coerceAtLeast(barH), barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                )
                x += w
            }
        }
    }
}

@Composable
fun SleepScreen(s: HealthSnapshot, access: Access, onAllow: () -> Unit) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Sleep", meta(s, "Last night"))
        val sl = s.sleep
        when {
            !access.sleep -> EmptyCard(
                title = "Sleep is off",
                body = "Allow sleep in Health Connect to see last night's stages and your week.",
                action = ALLOW,
                onAction = onAllow,
            )
            sl == null -> EmptyCard(
                title = "No sleep last night",
                body = "Nothing was recorded. Sleep comes from a watch, a ring or a sleep app that writes to Health Connect.",
            )
            else -> {
                Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Label("Asleep")
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        DotText(clockOf(sl.asleepMinutes), pitch = 8.dp, offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f))
                        Spacer(Modifier.width(8.dp))
                        NText("hrs", t.valueLarge, color = p.text2)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row {
                        Label("${sl.bedtime.format(hm)} to ${sl.wake.format(hm)}", Modifier.weight(1f), color = p.text)
                        if (sl.staged) Label("${sl.efficiency}% efficiency", color = p.text2)
                    }
                }

                if (sl.staged) {
                    LucentCardColumn {
                        CardHeader("Stages", value = hoursMinutes(sl.inBedMinutes) + " in bed")
                        Hypnogram(sl, Modifier.fillMaxWidth().height(132.dp))
                        Row(Modifier.fillMaxWidth().padding(start = 56.dp)) {
                            TickScale(
                                listOf(sl.bedtime.format(hm), sl.bedtime.plusMinutes((sl.inBedMinutes / 2).toLong()).format(hm), sl.wake.format(hm)),
                                ticks = 17,
                            )
                        }
                    }

                    LucentCardColumn {
                        CardHeader("Breakdown")
                        val order = listOf(Stage.DEEP, Stage.REM, Stage.LIGHT, Stage.AWAKE)
                        SplitBar(order.map { sl.minutesIn(it).toFloat() to stageColor(it, p.text, p.accent) }, height = 12.dp)
                        order.forEachIndexed { i, st ->
                            if (i > 0) Hairline()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(stageColor(st, p.text, p.accent)))
                                Spacer(Modifier.width(12.dp))
                                NText(st.label, t.body, Modifier.weight(1f))
                                NText(hoursMinutes(sl.minutesIn(st)), t.value)
                                Spacer(Modifier.width(12.dp))
                                Label("${sl.minutesIn(st) * 100 / sl.inBedMinutes}%", color = p.text3)
                            }
                        }
                    }
                } else {
                    LucentCardColumn {
                        CardHeader("Stages")
                        NText(
                            "Your source records time asleep without stages. A watch or ring that tracks stages will fill this in.",
                            t.bodySmall,
                            color = p.text2,
                        )
                    }
                }
            }
        }

        val nights = s.week.filterNotNull()
        if (access.sleep && nights.isNotEmpty()) {
            LucentCardColumn {
                CardHeader("This week", value = "Avg " + hoursMinutes(nights.sum() / nights.size))
                DotColumns(
                    values = s.week.map { (it ?: 0) / 600f },
                    rows = 10,
                    highlightIndex = 6,
                    modifier = Modifier.fillMaxWidth().height(110.dp),
                    dotScale = 0.5f,
                )
                Row(Modifier.fillMaxWidth()) {
                    (6 downTo 0).forEach { back ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Label(
                                s.now.toLocalDate().minusDays(back.toLong()).dayOfWeek.name.take(1),
                                color = if (back == 0) p.accent else p.text3,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Heart

@Composable
fun HeartScreen(s: HealthSnapshot, access: Access, onAllow: () -> Unit) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Heart", meta(s, "Today"))
        val hr = s.currentHr
        when {
            !access.heart -> EmptyCard(
                title = "Heart rate is off",
                body = "Allow heart rate in Health Connect to see today's readings, zones and your resting trend.",
                action = ALLOW,
                onAction = onAllow,
            )
            hr == null && s.restingHr == null -> EmptyCard(
                title = "No readings today",
                body = "Heart rate comes from a watch or band that writes to Health Connect, like CMF Watch, Pixel Watch or Galaxy Watch.",
            )
            else -> {
                Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    val last = s.heart.lastOrNull()
                    val live = last != null && s.now.hour * 6 + s.now.minute / 10 - last.first <= 1
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(
                            when {
                                last == null -> "Resting"
                                live -> "Now"
                                else -> "Latest, at ${slotTime(last.first)}"
                            },
                            Modifier.weight(1f),
                        )
                        if (live) PulseDot(10.dp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        DotText((hr ?: s.restingHr).toString(), pitch = 9.dp, offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f))
                        Spacer(Modifier.width(8.dp))
                        NText("bpm", t.valueLarge, color = p.text2)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row {
                        Label(s.restingHr?.let { "Resting $it" } ?: "Resting --", Modifier.weight(1f), color = p.text)
                        if (s.minHr != null) Label("Range ${s.minHr} to ${s.maxHr}", color = p.text2)
                    }
                }

                if (s.heart.isNotEmpty()) {
                    LucentCardColumn {
                        CardHeader("Today", value = "Every 10 min")
                        Row(Modifier.fillMaxWidth().height(168.dp)) {
                            Column(Modifier.width(32.dp).fillMaxHeight()) {
                                // Guide labels sit on the 140, 100 and 60 guides of a 40 to 160 scale.
                                Spacer(Modifier.weight(20f))
                                Label("140", color = p.text3)
                                Spacer(Modifier.weight(40f))
                                Label("100", color = p.text3)
                                Spacer(Modifier.weight(40f))
                                Label("60", color = p.text3)
                                Spacer(Modifier.weight(20f))
                            }
                            DotPlotPoints(
                                points = s.heart.map { it.first to it.second.toFloat() },
                                slots = 144,
                                min = 40f,
                                max = 160f,
                                guides = listOf(60f, 100f, 140f),
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 32.dp)) {
                            TickScale(listOf("00", "06", "12", "18", "24"), ticks = 25)
                        }
                    }

                    LucentCardColumn {
                        CardHeader("Zones", value = "Time today")
                        val bpm = s.heart.map { it.second }
                        val zones = listOf(
                            Triple("Rest", "Under 90", bpm.count { it < 90 }),
                            Triple("Fat burn", "90 to 119", bpm.count { it in 90..119 }),
                            Triple("Cardio", "120 to 139", bpm.count { it in 120..139 }),
                            Triple("Peak", "140 and up", bpm.count { it >= 140 }),
                        )
                        val maxCount = (zones.maxOfOrNull { it.third } ?: 1).coerceAtLeast(1)
                        zones.forEachIndexed { i, (name, range, count) ->
                            if (i > 0) Hairline()
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NText(name, t.body, Modifier.weight(1f))
                                    NText(hoursMinutes(count * 10), t.value)
                                }
                                Spacer(Modifier.height(4.dp))
                                Label(range, color = p.text3)
                                Spacer(Modifier.height(8.dp))
                                SegmentMeter(
                                    progress = count.toFloat() / maxCount,
                                    segments = 40,
                                    height = 8.dp,
                                    color = if (i == 3) p.accent else p.text,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Trends

@Composable
fun TrendsScreen(s: HealthSnapshot, access: Access, stepGoal: Int, onAllow: () -> Unit) {
    val p = NothingTheme.palette
    ScreenColumn {
        ScreenHeader("Trends", meta(s, "Last 12 weeks"))
        val weeks = s.weeklySteps()
        val nights = s.week.filterNotNull()
        val resting = s.restingTrend.filterNotNull()
        val hasSteps = access.steps && weeks.any { it > 0 }

        if (!access.steps) {
            EmptyCard(
                title = "Steps are off",
                body = "Trends are built from your daily steps, sleep and resting heart rate. Allow them in Health Connect.",
                action = ALLOW,
                onAction = onAllow,
            )
        } else {
            LucentCardColumn {
                CardHeader("Activity", value = "Steps per day")
                val todayRow = s.now.dayOfWeek.value - 1
                Row(Modifier.fillMaxWidth().height(170.dp)) {
                    Column(Modifier.width(24.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { Label(it, color = p.text3) }
                    }
                    DotHeatmap(
                        levels = s.heatmap(stepGoal),
                        highlight = todayRow to 11,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Less", color = p.text3)
                    Spacer(Modifier.width(8.dp))
                    for (lvl in 0..4) {
                        Box(
                            Modifier.padding(horizontal = 3.dp).size(9.dp).clip(CircleShape)
                                .background(if (lvl == 0) p.dotOff else p.text.copy(alpha = 0.22f + 0.78f * lvl / 4f)),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Label("Goal", color = p.text3)
                }
            }
        }

        if (hasSteps || nights.isNotEmpty() || resting.isNotEmpty()) {
            LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
                var rows = 0
                if (hasSteps) {
                    rows++
                    val lastWeek = weeks[10]
                    val before = weeks[9]
                    val maxW = (weeks.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
                    TrendRow(
                        "Steps",
                        Fmt.int(lastWeek),
                        "a day last week",
                        if (before > 0 && lastWeek > 0) (lastWeek - before) * 100 / before else null,
                        weeks.map { it / maxW },
                    )
                }
                if (nights.isNotEmpty()) {
                    if (rows++ > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                    TrendRow("Sleep", hoursMinutes(nights.sum() / nights.size), "a night", null, s.week.map { (it ?: 0) / 600f })
                }
                if (resting.isNotEmpty()) {
                    if (rows++ > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                    val delta = if (resting.size >= 2) resting.last() - resting[resting.size - 2] else null
                    TrendRow(
                        "Resting heart",
                        resting.last().toString(),
                        "bpm",
                        delta,
                        s.restingTrend.map { v -> v?.let { ((it - 40) / 50f).coerceIn(0.05f, 1f) } ?: 0f },
                        deltaUnit = " bpm",
                        lowerIsBetter = true,
                    )
                }
            }
        } else if (access.steps) {
            EmptyCard(
                title = "Not enough history yet",
                body = "Trends appear after a few days of steps, sleep or heart data in Health Connect.",
            )
        }
    }
}

@Composable
private fun TrendRow(
    name: String,
    value: String,
    unit: String,
    delta: Int?,
    spark: List<Float>,
    deltaUnit: String = "%",
    lowerIsBetter: Boolean = false,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            NText(name, t.body)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                NText(value, t.valueLarge)
                Spacer(Modifier.width(4.dp))
                NText(unit, t.value, color = p.text3, modifier = Modifier.padding(bottom = 1.dp))
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            if (delta != null) {
                val good = if (lowerIsBetter) delta <= 0 else delta >= 0
                Label((if (delta >= 0) "+" else "-") + abs(delta) + deltaUnit, color = if (good) p.text else p.accent)
                Spacer(Modifier.height(8.dp))
            }
            DotColumns(
                values = spark,
                rows = 5,
                highlightIndex = spark.size - 1,
                modifier = Modifier.width(112.dp).height(30.dp),
                dotScale = 0.62f,
            )
        }
    }
}
