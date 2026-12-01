package dev.yehia.nothing.money

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.yehia.nothing.design.CardHeader
import dev.yehia.nothing.design.Chip
import dev.yehia.nothing.design.CircleButton
import dev.yehia.nothing.design.ConceptScaffold
import dev.yehia.nothing.design.DotColumns
import dev.yehia.nothing.design.DotFont
import dev.yehia.nothing.design.DotRing
import dev.yehia.nothing.design.DotText
import dev.yehia.nothing.design.Fmt
import dev.yehia.nothing.design.GlassSheet
import dev.yehia.nothing.design.GlyphBadge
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
import dev.yehia.nothing.design.PillButton
import dev.yehia.nothing.design.ScreenColumn
import dev.yehia.nothing.design.ScreenHeader
import dev.yehia.nothing.design.SegmentMeter
import dev.yehia.nothing.design.TickScale
import dev.yehia.nothing.design.TileShape
import dev.yehia.nothing.design.lucentCard
import dev.yehia.nothing.design.pressable
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val navItems = listOf(
    NavItem("Overview", NGlyph.Overview),
    NavItem("Activity", NGlyph.Activity),
    NavItem("Budgets", NGlyph.Budgets),
)

private val dayFmt = DateTimeFormatter.ofPattern("EEE dd MMM", Locale.UK)
private val shortFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.UK)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

@Composable
fun MoneyApp(store: MoneyStore, startTab: Int, startSheet: String?) {
    NothingTheme(accentMode = store.accent) {
        val context = LocalContext.current
        var tab by rememberSaveable { mutableIntStateOf(startTab.coerceIn(0, 2)) }
        var sheet by rememberSaveable { mutableStateOf(startSheet) }
        val now = remember { LocalDateTime.now() }
        val userCount = store.userTxns.size
        val txns = remember(userCount) { store.all(now) }
        val summary = remember(txns) { summarize(txns, now.toLocalDate()) }

        ConceptScaffold(
            nav = {
                NavPill(navItems, tab, { tab = it }, Modifier.weight(1f))
                CircleButton(NGlyph.Plus, { sheet = "add" }, size = 64.dp, accent = true)
            },
            overlay = {
                GlassSheet(visible = sheet == "add", onDismiss = { sheet = null }) {
                    AddPayment(onSave = { amount, cat, merchant ->
                        store.add(amount, cat, merchant)
                        MoneyWidget.refreshAll(context)
                        sheet = null
                    })
                }
                GlassSheet(visible = sheet == "settings", onDismiss = { sheet = null }) {
                    LookSettings("Money", store.accent) {
                        store.updateAccent(it)
                        MoneyWidget.refreshAll(context)
                    }
                }
                if (sheet == "widget") WidgetPreview(summary) { sheet = null }
            },
        ) {
            Crossfade(targetState = tab, label = "tab") { t ->
                when (t) {
                    0 -> Overview(summary, onSettings = { sheet = "settings" }, onSeeAll = { tab = 1 })
                    1 -> ActivityScreen(summary)
                    else -> BudgetsScreen(summary)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Overview

@Composable
private fun Overview(s: MoneySummary, onSettings: () -> Unit, onSeeAll: () -> Unit) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader(
            title = "Money",
            meta = "${s.start.format(shortFmt)} to ${s.end.format(shortFmt)}",
            trailing = { CircleButton(NGlyph.More, onSettings) },
        )

        // Hero: dot-matrix total with pence in mono, then the pace meter.
        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label("Spent this cycle", Modifier.weight(1f))
                PaceTag(s.aheadOfPace)
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                DotText(
                    "£" + Fmt.int(s.spent.toLong()),
                    pitch = 7.dp,
                    offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f),
                )
                Spacer(Modifier.width(6.dp))
                NText(Fmt.pence(s.spent), t.valueLarge, color = p.text2, modifier = Modifier.padding(bottom = 2.dp))
            }
            Spacer(Modifier.height(22.dp))
            SegmentMeter(progress = s.progress, marker = s.pace, segments = 48, height = 30.dp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Label("£0", Modifier.weight(1f), color = p.text3)
                Label("Budget ${Fmt.pounds(s.budget)}", color = p.text3)
            }
            Spacer(Modifier.height(14.dp))
            NText(
                "${Fmt.pounds(s.left)} left for ${s.daysLeft} days. About ${Fmt.pounds(s.perDayLeft)} a day keeps you on budget.",
                t.body,
                color = p.text2,
            )
        }

        LucentCardColumn {
            CardHeader("Daily spend", value = "Avg ${Fmt.pounds(s.spent / (s.dayIndex + 1))}")
            val max = (s.daily.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
            DotColumns(
                values = s.daily.map { (it / max).toFloat() },
                rows = 9,
                highlightIndex = s.dayIndex,
                futureFrom = s.dayIndex + 1,
                modifier = Modifier.fillMaxWidth().height(96.dp),
            )
            TickScale(
                labels = listOf(
                    s.start.format(DateTimeFormatter.ofPattern("dd")),
                    s.start.plusDays((s.daysTotal / 2).toLong()).format(DateTimeFormatter.ofPattern("dd")),
                    s.end.format(DateTimeFormatter.ofPattern("dd")),
                ),
                ticks = s.daysTotal,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.weight(1f).aspectRatio(1f).lucentCard(TileShape).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Today", Modifier.weight(1f))
                    Box(Modifier.size(8.dp).clip(CircleShape).background(p.accent))
                }
                DotText(Fmt.pounds(s.todaySpent), pitch = 5.dp)
                Label("${s.todayCount} payments", color = p.text3)
            }
            Column(
                Modifier.weight(1f).aspectRatio(1f).lucentCard(TileShape).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Label("No-spend days")
                DotText(s.noSpendDays.toString(), pitch = 5.dp)
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.last7NoSpend.forEach { on ->
                            Box(
                                Modifier.size(10.dp).clip(CircleShape)
                                    .background(if (on) p.text else p.dotOff),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Label("Last 7 days", color = p.text3)
                }
            }
        }

        SectionTitle("Categories")
        LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
            Category.entries.sortedByDescending { s.byCategory[it] ?: 0.0 }.forEachIndexed { i, c ->
                if (i > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                CategoryRow(c, s.byCategory[c] ?: 0.0)
            }
        }

        SectionTitle("Recent", action = "See all", onAction = onSeeAll)
        LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
            s.txns.take(5).forEachIndexed { i, tx ->
                if (i > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                TxnRow(tx)
            }
        }
    }
}

@Composable
private fun PaceTag(ahead: Boolean) {
    val p = NothingTheme.palette
    Row(
        Modifier.clip(RoundedCornerShape(50)).lucentCard(RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(if (ahead) p.accent else p.text))
        Spacer(Modifier.width(6.dp))
        Label(if (ahead) "Ahead of pace" else "On pace", color = p.text)
    }
}

@Composable
private fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        NText(text, NothingTheme.type.headline, Modifier.weight(1f))
        if (action != null) {
            Label(action, Modifier.pressable(onClick = onAction).padding(4.dp), color = NothingTheme.palette.accent)
        }
    }
}

@Composable
private fun CategoryRow(c: Category, spent: Double) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    val progress = (spent / c.budget).toFloat()
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphBadge(c.glyph)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NText(c.label, t.body, Modifier.weight(1f))
                NText(Fmt.pounds(spent), t.value, color = if (progress > 1f) p.accent else p.text)
                NText(" / ${Fmt.pounds(c.budget)}", t.value, color = p.text3)
            }
            Spacer(Modifier.height(8.dp))
            SegmentMeter(progress = progress, segments = 32, height = 8.dp)
        }
    }
}

@Composable
private fun TxnRow(tx: Txn) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphBadge(tx.category.glyph, accent = tx.userAdded)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            NText(tx.merchant, t.body, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Label("${tx.category.label} · ${tx.time.format(timeFmt)}", color = p.text3)
        }
        NText(Fmt.poundsExact(tx.amount), t.value)
    }
}

// ------------------------------------------------------------------ Activity

@Composable
private fun ActivityScreen(s: MoneySummary) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val visible = s.txns.filter { tx ->
        (filter == null || tx.category.name == filter) &&
            (query.isBlank() || tx.merchant.contains(query, ignoreCase = true))
    }
    ScreenColumn {
        ScreenHeader("Activity", "${s.txns.size} payments this cycle")
        Row(
            Modifier.fillMaxWidth().height(48.dp).lucentCard(RoundedCornerShape(50)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NIcon(NGlyph.Search, size = 18.dp, color = p.text3)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) NText("Search merchants", t.body, color = p.text3)
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = t.body.copy(color = p.text),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("All", filter == null, { filter = null })
            Category.entries.forEach { c ->
                Chip(c.label, filter == c.name, { filter = if (filter == c.name) null else c.name })
            }
        }
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                Label("Nothing here yet", color = p.text3)
            }
        }
        visible.groupBy { it.time.toLocalDate() }.forEach { (day, list) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
                Label(if (day == s.today) "Today" else day.format(dayFmt), Modifier.weight(1f))
                Label(Fmt.poundsExact(list.sumOf { it.amount }), color = p.text3)
            }
            LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
                list.forEachIndexed { i, tx ->
                    if (i > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                    TxnRow(tx)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Budgets

@Composable
private fun BudgetsScreen(s: MoneySummary) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Budgets", "${Fmt.pounds(s.budget)} per cycle")
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            DotRing(
                progress = s.progress,
                dots = 72,
                dotRadius = 3.2.dp,
                modifier = Modifier.size(248.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                DotText("${(s.progress * 100).toInt()}%", pitch = 7.dp)
                Spacer(Modifier.height(14.dp))
                Label("${Fmt.pounds(s.left)} left", color = p.text)
                Spacer(Modifier.height(4.dp))
                Label("${s.daysLeft} days to payday", color = p.text3)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Column(Modifier.weight(1f)) {
                Label("Spent", color = p.text3)
                Spacer(Modifier.height(4.dp))
                NText(Fmt.poundsExact(s.spent), t.valueLarge)
            }
            Column(Modifier.weight(1f)) {
                Label("Pace", color = p.text3)
                Spacer(Modifier.height(4.dp))
                NText("${(s.pace * 100).toInt()}% of cycle", t.valueLarge)
            }
        }
        Category.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { c -> BudgetTile(c, s.byCategory[c] ?: 0.0, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun BudgetTile(c: Category, spent: Double, modifier: Modifier) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    val progress = (spent / c.budget).toFloat()
    val over = progress > 1f
    Column(modifier.lucentCard(TileShape).padding(16.dp)) {
        Box(contentAlignment = Alignment.Center) {
            DotRing(progress, Modifier.size(64.dp), dots = 30, dotRadius = 2.dp)
            DotText(c.glyph.toString(), pitch = 2.6.dp)
        }
        Spacer(Modifier.height(16.dp))
        NText(c.label, t.headline)
        Spacer(Modifier.height(4.dp))
        NText("${Fmt.pounds(spent)} of ${Fmt.pounds(c.budget)}", t.value, color = p.text2)
        Spacer(Modifier.height(10.dp))
        Label(
            if (over) "Over by ${Fmt.pounds(spent - c.budget)}" else "${Fmt.pounds(c.budget - spent)} left",
            color = if (over) p.accent else p.text3,
        )
    }
}

// ------------------------------------------------------------------ Add payment

@Composable
private fun ColumnScope.AddPayment(onSave: (Double, Category, String) -> Unit) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Category.FOOD) }
    var merchant by remember { mutableStateOf("") }
    val value = amount.toDoubleOrNull() ?: 0.0

    Row(verticalAlignment = Alignment.CenterVertically) {
        Label("New payment", Modifier.weight(1f))
        Label(LocalDateTime.now().format(timeFmt), color = p.text3)
    }

    // Amount display
    val display = "£" + formatTyped(amount)
    BoxWithConstraints(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.CenterStart) {
        val cells = DotFont.widthInCells(display) + 2
        val pitch = min(8.dp, maxWidth / cells)
        val blink = rememberInfiniteTransition(label = "cursor")
        val a by blink.animateFloat(1f, 0f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "cursor")
        Row(verticalAlignment = Alignment.CenterVertically) {
            DotText(display, pitch = pitch, color = if (amount.isEmpty()) p.text3 else p.text)
            Spacer(Modifier.width(pitch))
            Box(Modifier.width(pitch * 0.8f).height(pitch * 7).alpha(a).background(p.accent, RoundedCornerShape(50)))
        }
    }

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.entries.filter { it != Category.BILLS }.forEach { c ->
            Chip(c.label, category == c, { category = c })
        }
    }

    Box(
        Modifier.fillMaxWidth().height(48.dp).lucentCard(RoundedCornerShape(16.dp)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (merchant.isEmpty()) NText("Where was it?", t.body, color = p.text3)
        BasicTextField(
            value = merchant,
            onValueChange = { merchant = it.take(32) },
            singleLine = true,
            textStyle = t.body.copy(color = p.text),
            cursorBrush = SolidColor(p.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "<")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(
                        Modifier.weight(1f).height(54.dp).lucentCard(RoundedCornerShape(18.dp))
                            .pressable { amount = typeKey(amount, k) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (k == "<") NIcon(NGlyph.Backspace, size = 22.dp)
                        else NText(k, t.valueLarge)
                    }
                }
            }
        }
    }

    PillButton(
        text = if (value > 0) "Add ${Fmt.poundsExact(value)}" else "Add payment",
        onClick = { if (value > 0) onSave(value, category, merchant.trim()) },
        accent = true,
        enabled = value > 0,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun typeKey(current: String, key: String): String = when (key) {
    "<" -> current.dropLast(1)
    "." -> if (current.contains('.')) current else if (current.isEmpty()) "0." else "$current."
    else -> {
        val dot = current.indexOf('.')
        when {
            dot >= 0 && current.length - dot > 2 -> current
            dot < 0 && current.length >= 6 -> current
            current == "0" -> key
            else -> current + key
        }
    }
}

private fun formatTyped(raw: String): String {
    if (raw.isEmpty()) return "0"
    val parts = raw.split('.')
    val whole = parts[0].toLongOrNull()?.let { Fmt.int(it) } ?: "0"
    return if (raw.contains('.')) "$whole.${parts.getOrElse(1) { "" }}" else whole
}

// ------------------------------------------------------------------ Widget preview (for screenshots)

@Composable
private fun WidgetPreview(s: MoneySummary, onClose: () -> Unit) {
    val context = LocalContext.current
    val bmp = remember(s) { MoneyWidget.render(context, s).asImageBitmap() }
    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF2B2B2B), Color(0xFF0B0B0B), Color(0xFF3A1214))),
        ).pressable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Image(bmp, contentDescription = "Money widget", modifier = Modifier.size(184.dp).clip(RoundedCornerShape(28.dp)))
    }
}
