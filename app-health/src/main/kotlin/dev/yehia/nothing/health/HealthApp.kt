package dev.yehia.nothing.health

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.yehia.nothing.design.CardHeader
import dev.yehia.nothing.design.CircleButton
import dev.yehia.nothing.design.ConceptScaffold
import dev.yehia.nothing.design.DotColumns
import dev.yehia.nothing.design.DotHeatmap
import dev.yehia.nothing.design.DotPlot
import dev.yehia.nothing.design.DotRing
import dev.yehia.nothing.design.DotText
import dev.yehia.nothing.design.Fmt
import dev.yehia.nothing.design.GlassSheet
import dev.yehia.nothing.design.Hairline
import dev.yehia.nothing.design.Label
import dev.yehia.nothing.design.LookSettings
import dev.yehia.nothing.design.LucentCardColumn
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NIcon
import dev.yehia.nothing.design.NText
import dev.yehia.nothing.design.NavItem
import dev.yehia.nothing.design.NavPill
import dev.yehia.nothing.design.NothingTheme
import dev.yehia.nothing.design.ScreenColumn
import dev.yehia.nothing.design.ScreenHeader
import dev.yehia.nothing.design.SegmentMeter
import dev.yehia.nothing.design.SplitBar
import dev.yehia.nothing.design.TickScale
import dev.yehia.nothing.design.TileShape
import dev.yehia.nothing.design.lucentCard
import dev.yehia.nothing.design.pressable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val navItems = listOf(
    NavItem("Today", NGlyph.Today),
    NavItem("Sleep", NGlyph.Moon),
    NavItem("Heart", NGlyph.Heart),
    NavItem("Trends", NGlyph.Trends),
)

private val dateFmt = DateTimeFormatter.ofPattern("EEE dd MMM", Locale.UK)
private val hm = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

fun hoursMinutes(min: Int): String = "${min / 60}h ${String.format(Locale.UK, "%02d", min % 60)}m"
fun clockOf(min: Int): String = "${min / 60}:${String.format(Locale.UK, "%02d", min % 60)}"

@Composable
fun HealthApp(store: HealthStore, startTab: Int, startSheet: String?) {
    NothingTheme(accentMode = store.accent) {
        val context = LocalContext.current
        var tab by rememberSaveable { mutableIntStateOf(startTab.coerceIn(0, 3)) }
        var sheet by rememberSaveable { mutableStateOf(startSheet) }
        val s = remember { HealthDemo.summary(LocalDateTime.now()) }

        ConceptScaffold(
            nav = { NavPill(navItems, tab, { tab = it }, Modifier.weight(1f)) },
            overlay = {
                GlassSheet(visible = sheet == "settings", onDismiss = { sheet = null }) {
                    LookSettings("Health", store.accent) {
                        store.updateAccent(it)
                        HealthWidget.refreshAll(context)
                    }
                }
                if (sheet == "widget") WidgetPreview(s) { sheet = null }
            },
        ) {
            Crossfade(targetState = tab, label = "tab") { t ->
                when (t) {
                    0 -> TodayScreen(
                        s = s,
                        water = store.water,
                        onWater = {
                            store.setWater(it)
                            HealthWidget.refreshAll(context)
                        },
                        onSettings = { sheet = "settings" },
                        onOpen = { tab = it },
                    )
                    1 -> SleepScreen(s)
                    2 -> HeartScreen(s)
                    else -> TrendsScreen(s)
                }
            }
        }
    }
}

@Composable
private fun PulseDot(size: Dp = 8.dp) {
    val p = NothingTheme.palette
    val pulse = rememberInfiniteTransition(label = "pulse")
    val k by pulse.animateFloat(0.7f, 1.25f, infiniteRepeatable(tween(560), RepeatMode.Reverse), label = "pulse")
    Box(Modifier.size(size).scale(k).clip(CircleShape).background(p.accent))
}

@Composable
private fun Stat(label: String, value: String, unit: String, modifier: Modifier) {
    val p = NothingTheme.palette
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Label(label, color = p.text3)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            NText(value, NothingTheme.type.valueLarge)
            Spacer(Modifier.width(3.dp))
            NText(unit, NothingTheme.type.value, color = p.text2, modifier = Modifier.padding(bottom = 1.dp))
        }
    }
}

@Composable
private fun VDivider() {
    Box(Modifier.width(1.dp).height(36.dp).background(NothingTheme.palette.hairline))
}

// ------------------------------------------------------------------ Today

@Composable
private fun TodayScreen(
    s: HealthSummary,
    water: Int,
    onWater: (Int) -> Unit,
    onSettings: () -> Unit,
    onOpen: (Int) -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Health", s.now.format(dateFmt), trailing = { CircleButton(NGlyph.More, onSettings) })

        Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
            DotRing(
                progress = s.steps.toFloat() / s.goal,
                dots = 84,
                dotRadius = 3.dp,
                modifier = Modifier.size(276.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Label("Steps", color = p.text3)
                Spacer(Modifier.height(14.dp))
                DotText(Fmt.int(s.steps), pitch = 6.dp, offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f))
                Spacer(Modifier.height(14.dp))
                if (s.steps >= s.goal) Label("Goal reached", color = p.accent)
                else Label("${Fmt.int(s.goal - s.steps)} to go", color = p.text2)
            }
        }

        Row(
            Modifier.fillMaxWidth().lucentCard().padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stat("Distance", String.format(Locale.UK, "%.1f", s.km), "km", Modifier.weight(1f))
            VDivider()
            Stat("Energy", s.kcal.toString(), "kcal", Modifier.weight(1f))
            VDivider()
            Stat("Active", s.activeMinutes.toString(), "min", Modifier.weight(1f))
        }

        LucentCardColumn {
            val peak = s.hourly.indices.maxByOrNull { s.hourly[it] } ?: 0
            CardHeader("By hour", value = "Peak ${String.format(Locale.UK, "%02d", peak)}:00")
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

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.weight(1f).aspectRatio(0.92f).lucentCard(TileShape).pressable { onOpen(2) }.padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Heart", Modifier.weight(1f))
                    PulseDot()
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    DotText(s.currentHr.toString(), pitch = 4.6.dp)
                    Spacer(Modifier.width(6.dp))
                    Label("bpm", color = p.text3)
                }
                DotPlot(
                    values = s.heart.takeLast(24).map { it.toFloat() },
                    min = 45f,
                    max = 125f,
                    modifier = Modifier.fillMaxWidth().height(34.dp),
                )
            }
            Column(
                Modifier.weight(1f).aspectRatio(0.92f).lucentCard(TileShape).pressable { onOpen(1) }.padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Sleep", Modifier.weight(1f))
                    NIcon(NGlyph.Moon, size = 16.dp, color = p.text3)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    DotText(clockOf(s.sleep.asleepMinutes), pitch = 4.6.dp)
                    Spacer(Modifier.width(6.dp))
                    Label("hrs", color = p.text3)
                }
                Hypnogram(s.sleep, Modifier.fillMaxWidth().height(34.dp), showLabels = false)
            }
        }

        LucentCardColumn {
            CardHeader("Water", value = "$water of ${HealthStore.WATER_GOAL} glasses", valueColor = p.text)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in 0 until HealthStore.WATER_GOAL) {
                    val filled = i < water
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .then(
                                if (filled) Modifier.background(p.inverse)
                                else Modifier.border(1.dp, p.hairline, CircleShape),
                            )
                            .pressable { onWater(if (i + 1 == water) i else i + 1) },
                        contentAlignment = Alignment.Center,
                    ) {
                        NIcon(NGlyph.Drop, size = 16.dp, color = if (filled) p.onInverse else p.text3)
                    }
                }
            }
            Label("Tap a glass to log it", color = p.text3)
        }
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
private fun SleepScreen(s: HealthSummary) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    val sl = s.sleep
    ScreenColumn {
        ScreenHeader("Sleep", "Last night")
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
                Label("${sl.efficiency}% efficiency", color = p.text2)
            }
        }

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

        LucentCardColumn {
            CardHeader("This week", value = "Avg " + hoursMinutes(s.week.sum() / s.week.size))
            DotColumns(
                values = s.week.map { it / 600f },
                rows = 10,
                highlightIndex = 6,
                modifier = Modifier.fillMaxWidth().height(110.dp),
                dotScale = 0.5f,
            )
            Row(Modifier.fillMaxWidth()) {
                (6 downTo 0).forEach { back ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Label(s.now.toLocalDate().minusDays(back.toLong()).dayOfWeek.name.take(1), color = if (back == 0) p.accent else p.text3)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Heart

@Composable
private fun HeartScreen(s: HealthSummary) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Heart", "Today")
        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("Now", Modifier.weight(1f))
                PulseDot(10.dp)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                DotText(s.currentHr.toString(), pitch = 9.dp, offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f))
                Spacer(Modifier.width(8.dp))
                NText("bpm", t.valueLarge, color = p.text2)
            }
            Spacer(Modifier.height(16.dp))
            Row {
                Label("Resting ${s.restingHr}", Modifier.weight(1f), color = p.text)
                Label("Range ${s.minHr} to ${s.maxHr}", color = p.text2)
            }
        }

        LucentCardColumn {
            CardHeader("Today", value = "Every 10 min")
            Row(Modifier.fillMaxWidth().height(168.dp)) {
                Column(Modifier.width(32.dp).fillMaxHeight()) {
                    // Guide labels positioned to match guides at 140 / 100 / 60 on a 40..160 scale.
                    Spacer(Modifier.weight(20f))
                    Label("140", color = p.text3)
                    Spacer(Modifier.weight(40f))
                    Label("100", color = p.text3)
                    Spacer(Modifier.weight(40f))
                    Label("60", color = p.text3)
                    Spacer(Modifier.weight(20f))
                }
                DotPlot(
                    values = s.heart.map { it.toFloat() },
                    min = 40f,
                    max = 160f,
                    slots = 144,
                    guides = listOf(60f, 100f, 140f),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(Modifier.fillMaxWidth().padding(start = 32.dp)) {
                TickScale(listOf("00", "06", "12", "18", "24"), ticks = 25)
            }
        }

        LucentCardColumn {
            CardHeader("Zones")
            val zones = listOf(
                Triple("Rest", "Under 90", s.heart.count { it < 90 }),
                Triple("Fat burn", "90 to 119", s.heart.count { it in 90..119 }),
                Triple("Cardio", "120 to 139", s.heart.count { it in 120..139 }),
                Triple("Peak", "140 and up", s.heart.count { it >= 140 }),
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

// ------------------------------------------------------------------ Trends

@Composable
private fun TrendsScreen(s: HealthSummary) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Trends", "Last 12 weeks")
        LucentCardColumn {
            CardHeader("Activity", value = "Steps per day")
            val todayRow = s.now.dayOfWeek.value - 1
            Row(Modifier.fillMaxWidth().height(170.dp)) {
                Column(Modifier.width(24.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { Label(it, color = p.text3) }
                }
                DotHeatmap(
                    levels = s.heatmap,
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
                Label("More", color = p.text3)
            }
        }

        val weeks = s.weeklySteps
        val stepsDelta = if (weeks.size >= 3 && weeks[9] > 0) (weeks[10] - weeks[9]) * 100 / weeks[9] else 0
        val sleepAvg = s.week.sum() / s.week.size
        LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
            TrendRow("Steps", Fmt.int(weeks.getOrElse(10) { 0 }), "per day", stepsDelta, weeks.map { it / 12000f })
            Hairline(Modifier.padding(horizontal = 12.dp))
            TrendRow("Sleep", hoursMinutes(sleepAvg), "per night", -3, s.week.map { it / 600f })
            Hairline(Modifier.padding(horizontal = 12.dp))
            TrendRow("Resting heart", s.restingHr.toString(), "bpm", -2, List(12) { 0.45f + (it % 4) * 0.05f })
            Hairline(Modifier.padding(horizontal = 12.dp))
            TrendRow("Active", (weeks.getOrElse(10) { 0 } / 165).toString(), "min a day", 6, weeks.map { it / 14000f })
        }
    }
}

@Composable
private fun TrendRow(name: String, value: String, unit: String, deltaPct: Int, spark: List<Float>) {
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
            Label(
                (if (deltaPct >= 0) "+" else "-") + kotlin.math.abs(deltaPct) + "%",
                color = if (deltaPct >= 0) p.text else p.accent,
            )
            Spacer(Modifier.height(8.dp))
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

// ------------------------------------------------------------------ Widget preview (for screenshots)

@Composable
private fun WidgetPreview(s: HealthSummary, onClose: () -> Unit) {
    val context = LocalContext.current
    val bmp = remember(s) { HealthWidget.render(context, s.steps, s.goal).asImageBitmap() }
    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF26292E), Color(0xFF0B0B0B), Color(0xFF14202B))),
        ).pressable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Image(bmp, contentDescription = "Health widget", modifier = Modifier.size(184.dp).clip(RoundedCornerShape(28.dp)))
    }
}
