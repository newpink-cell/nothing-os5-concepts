package dev.yehia.nothing.money

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.yehia.nothing.design.CardHeader
import dev.yehia.nothing.design.Chip
import dev.yehia.nothing.design.CircleButton
import dev.yehia.nothing.design.DotColumns
import dev.yehia.nothing.design.DotFont
import dev.yehia.nothing.design.DotRing
import dev.yehia.nothing.design.DotText
import dev.yehia.nothing.design.EmptyCard
import dev.yehia.nothing.design.GlyphBadge
import dev.yehia.nothing.design.Hairline
import dev.yehia.nothing.design.Label
import dev.yehia.nothing.design.LucentCardColumn
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NIcon
import dev.yehia.nothing.design.NText
import dev.yehia.nothing.design.NothingTheme
import dev.yehia.nothing.design.ScreenColumn
import dev.yehia.nothing.design.SegmentMeter
import dev.yehia.nothing.design.TickScale
import dev.yehia.nothing.design.TileShape
import dev.yehia.nothing.design.lucentCard
import dev.yehia.nothing.design.pressable
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("EEE dd MMM", Locale.UK)
private val shortFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.UK)
private val ddFmt = DateTimeFormatter.ofPattern("dd", Locale.UK)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

// ------------------------------------------------------------------ shared pieces

/** Title with a cycle switcher underneath: < 18 NOV TO 17 DEC >. */
@Composable
fun CycleHeader(
    title: String,
    s: CycleSummary,
    offset: Int,
    onOffset: (Int) -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val p = NothingTheme.palette
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            NText(title, NothingTheme.type.title)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NIcon(NGlyph.ChevronLeft, Modifier.pressable { onOffset(offset - 1) }.padding(end = 6.dp), size = 18.dp, color = p.text2)
                Label("${s.start.format(shortFmt)} to ${s.end.format(shortFmt)}", color = p.text3)
                if (offset < 0) {
                    NIcon(NGlyph.ChevronRight, Modifier.pressable { onOffset(offset + 1) }.padding(start = 6.dp), size = 18.dp, color = p.text2)
                    Spacer(Modifier.width(6.dp))
                    Label("Now", Modifier.pressable { onOffset(0) }, color = p.accent)
                }
            }
        }
        if (trailing != null) trailing()
    }
}

/** Dot-matrix amount when the currency sign has glyphs, otherwise a mono code beside dot digits. */
@Composable
fun MoneyDots(fmt: MoneyFormat, minor: Long, pitch: Dp, withOff: Boolean = false, showFraction: Boolean = true) {
    val p = NothingTheme.palette
    val off = if (withOff) p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f) else null
    Row(verticalAlignment = Alignment.Bottom) {
        val dot = fmt.dotWhole(minor)
        if (fmt.symbol.isEmpty() || !DotFont.supports(dot)) {
            NText(fmt.code, NothingTheme.type.valueLarge, color = p.text2, modifier = Modifier.padding(end = 6.dp, bottom = 2.dp))
            DotText(fmt.wholeDigits(minor), pitch = pitch, offColor = off)
        } else {
            DotText(dot, pitch = pitch, offColor = off)
        }
        if (showFraction && fmt.decimals > 0) {
            Spacer(Modifier.width(6.dp))
            NText(fmt.fraction(minor), NothingTheme.type.valueLarge, color = p.text2, modifier = Modifier.padding(bottom = 2.dp))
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
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        NText(text, NothingTheme.type.headline, Modifier.weight(1f))
        if (action != null) Label(action, Modifier.pressable(onClick = onAction).padding(4.dp), color = NothingTheme.palette.accent)
    }
}

@Composable
fun TxnRow(t: Txn, categories: List<Category>, fmt: MoneyFormat, onClick: () -> Unit) {
    val p = NothingTheme.palette
    val ty = NothingTheme.type
    val cat = categories.firstOrNull { it.id == t.categoryId }
    val meta = buildList {
        add(if (t.kind == Kind.INCOME) "Income" else cat?.name ?: "Spending")
        add(t.time.atZone(ZoneId.systemDefault()).toLocalTime().format(timeFmt))
        when (t.source) {
            Source.NOTIFICATION -> add("Auto")
            Source.RECURRING -> add("Recurring")
            Source.SAMPLE -> add("Sample")
            Source.MANUAL -> Unit
        }
    }.joinToString(" · ")
    Row(Modifier.fillMaxWidth().pressable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphBadge(txnGlyph(t, categories), accent = t.review)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            NText(txnTitle(t, categories), ty.body, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Label(meta, color = if (t.review) p.accent else p.text3)
        }
        NText(
            if (t.kind == Kind.INCOME) fmt.full(t.amount, signed = true) else fmt.full(t.amount),
            ty.value,
            color = if (t.kind == Kind.INCOME) p.accent else p.text,
        )
    }
}

@Composable
private fun CategoryRow(c: Category, spent: Long, fmt: MoneyFormat) {
    val p = NothingTheme.palette
    val ty = NothingTheme.type
    val progress = if (c.budget > 0) spent.toFloat() / c.budget else 0f
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphBadge(c.glyph)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NText(c.name, ty.body, Modifier.weight(1f), maxLines = 1)
                NText(fmt.whole(spent), ty.value, color = if (progress > 1f) p.accent else p.text)
                if (c.budget > 0) NText(" / ${fmt.whole(c.budget)}", ty.value, color = p.text3)
            }
            Spacer(Modifier.height(8.dp))
            SegmentMeter(progress = progress, segments = 32, height = 8.dp)
        }
    }
}

// ------------------------------------------------------------------ Overview

@Composable
fun Overview(
    s: CycleSummary,
    fmt: MoneyFormat,
    allCategories: List<Category>,
    hasAny: Boolean,
    offset: Int,
    onOffset: (Int) -> Unit,
    onSettings: () -> Unit,
    onEdit: (Txn) -> Unit,
    onAdd: () -> Unit,
    onSample: () -> Unit,
    onBudgets: () -> Unit,
    onActivity: (ActivityFilter) -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        CycleHeader("Money", s, offset, onOffset, trailing = { CircleButton(NGlyph.More, onSettings) })

        if (!hasAny) {
            EmptyCard(
                title = "Log your first payment",
                body = "Tap + to add spending or income. Turn on auto-logging in settings to catch bank and wallet " +
                    "notifications, or explore with sample data first.",
                action = "Add payment",
                onAction = onAdd,
                secondary = "Try sample data",
                onSecondary = onSample,
            )
        }

        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(if (s.isCurrent) "Spent this cycle" else "Spent that cycle", Modifier.weight(1f))
                if (s.isCurrent && s.hasBudget) PaceTag(s.aheadOfPace)
            }
            Spacer(Modifier.height(16.dp))
            MoneyDots(fmt, s.spent, pitch = 7.dp, withOff = true)
            Spacer(Modifier.height(22.dp))
            if (s.hasBudget) {
                SegmentMeter(progress = s.progress, marker = if (s.isCurrent) s.pace else null, segments = 48, height = 30.dp)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    Label(fmt.whole(0), Modifier.weight(1f), color = p.text3)
                    Label("Budget ${fmt.whole(s.budget)}", color = p.text3)
                }
                Spacer(Modifier.height(14.dp))
                NText(
                    when {
                        s.left < 0 -> "Over budget by ${fmt.whole(-s.left)}."
                        s.isCurrent -> "${fmt.whole(s.left)} left for ${s.daysLeft} days. About ${fmt.whole(s.perDayLeft)} a day keeps you on budget."
                        else -> "${fmt.whole(s.left)} under budget. ${(s.progress * 100).toInt()}% used."
                    },
                    t.body,
                    color = p.text2,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NText("No budget yet.", t.body, color = p.text2, modifier = Modifier.weight(1f))
                    Chip("Set budgets", false, onBudgets)
                }
            }
            if (s.income > 0) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label("Income", Modifier.weight(1f))
                    NText(fmt.full(s.income, signed = true), t.value, color = p.accent)
                }
            }
        }

        if (s.reviewCount > 0) {
            Row(
                Modifier.fillMaxWidth().lucentCard().pressable { onActivity(ActivityFilter.REVIEW) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(p.accent))
                Spacer(Modifier.width(12.dp))
                NText("${s.reviewCount} auto-logged in another currency. Check the amounts.", t.bodySmall, Modifier.weight(1f))
                NIcon(NGlyph.ChevronRight, size = 18.dp, color = p.text2)
            }
        }

        if (s.spent > 0) {
            LucentCardColumn {
                CardHeader("Daily spend", value = "Avg ${fmt.whole(s.spent / (s.dayIndex + 1))}")
                val max = (s.daily.maxOrNull() ?: 1L).coerceAtLeast(1L)
                DotColumns(
                    values = s.daily.map { it.toFloat() / max },
                    rows = 9,
                    highlightIndex = if (s.isCurrent) s.dayIndex else null,
                    futureFrom = if (s.isCurrent) s.dayIndex + 1 else null,
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                )
                TickScale(
                    labels = listOf(
                        s.start.format(ddFmt),
                        s.start.plusDays((s.daysTotal / 2).toLong()).format(ddFmt),
                        s.end.format(ddFmt),
                    ),
                    ticks = s.daysTotal,
                )
            }
        }

        if (hasAny) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(
                    Modifier.weight(1f).aspectRatio(1f).lucentCard(TileShape).padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(if (s.isCurrent) "Today" else "Biggest day", Modifier.weight(1f))
                        Box(Modifier.size(8.dp).clip(CircleShape).background(p.accent))
                    }
                    MoneyDots(fmt, if (s.isCurrent) s.todaySpent else s.daily.maxOrNull() ?: 0L, pitch = 4.4.dp, showFraction = false)
                    Label(
                        if (s.isCurrent) if (s.todayCount == 1) "1 payment" else "${s.todayCount} payments" else s.start.plusDays(s.daily.indexOf(s.daily.maxOrNull() ?: 0L).toLong()).format(shortFmt),
                        color = p.text3,
                    )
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
                                Box(Modifier.size(10.dp).clip(CircleShape).background(if (on) p.text else p.dotOff))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Label(if (s.isCurrent) "Last 7 days" else "End of cycle", color = p.text3)
                    }
                }
            }
        }

        if (s.categories.isNotEmpty() && hasAny) {
            SectionTitle("Categories", "Edit", onBudgets)
            LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
                s.categories.sortedByDescending { s.byCategory[it.id] ?: 0L }.forEachIndexed { i, c ->
                    if (i > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                    CategoryRow(c, s.byCategory[c.id] ?: 0L, fmt)
                }
            }
        }

        if (s.txns.isNotEmpty()) {
            SectionTitle("Recent", "See all") { onActivity(ActivityFilter.ALL) }
            LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
                s.txns.take(5).forEachIndexed { i, tx ->
                    if (i > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                    TxnRow(tx, allCategories, fmt) { onEdit(tx) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Activity

@Composable
fun ActivityScreen(
    s: CycleSummary,
    fmt: MoneyFormat,
    categories: List<Category>,
    offset: Int,
    onOffset: (Int) -> Unit,
    initialFilter: ActivityFilter,
    onEdit: (Txn) -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var categoryFilter by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    val visible = s.txns.filter { tx ->
        val byKind = when (filter) {
            ActivityFilter.ALL -> true
            ActivityFilter.SPENDING -> tx.kind == Kind.EXPENSE
            ActivityFilter.INCOME -> tx.kind == Kind.INCOME
            ActivityFilter.AUTO -> tx.source == Source.NOTIFICATION
            ActivityFilter.REVIEW -> tx.review
        }
        byKind && (categoryFilter == null || tx.categoryId == categoryFilter) &&
            (query.isBlank() || txnTitle(tx, categories).contains(query, ignoreCase = true))
    }
    ScreenColumn {
        CycleHeader("Activity", s, offset, onOffset)
        Row(
            Modifier.fillMaxWidth().height(48.dp).lucentCard(RoundedCornerShape(50)).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NIcon(NGlyph.Search, size = 18.dp, color = p.text3)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) NText("Search", t.body, color = p.text3)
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
            listOf(
                ActivityFilter.ALL to "All", ActivityFilter.SPENDING to "Spending", ActivityFilter.INCOME to "Income",
                ActivityFilter.AUTO to "Auto", ActivityFilter.REVIEW to "Review",
            ).forEach { (f, label) ->
                Chip(label, filter == f && categoryFilter == null, {
                    filter = f
                    categoryFilter = null
                })
            }
            categories.filter { !it.archived }.forEach { c ->
                Chip(c.name, categoryFilter == c.id, { categoryFilter = if (categoryFilter == c.id) null else c.id })
            }
        }
        val totalOut = visible.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
        val totalIn = visible.filter { it.kind == Kind.INCOME }.sumOf { it.amount }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Label("${visible.size} entries", Modifier.weight(1f), color = p.text3)
            Label("Out ${fmt.whole(totalOut)}", color = p.text2)
            if (totalIn > 0) {
                Spacer(Modifier.width(10.dp))
                Label("In ${fmt.whole(totalIn)}", color = p.accent)
            }
        }
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                Label("Nothing here", color = p.text3)
            }
        }
        visible.groupBy { it.date }.forEach { (day, list) ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
                Label(if (day == LocalDate.now()) "Today" else day.format(dayFmt), Modifier.weight(1f))
                Label(fmt.full(list.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }), color = p.text3)
            }
            LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
                list.forEachIndexed { i, tx ->
                    if (i > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                    TxnRow(tx, categories, fmt) { onEdit(tx) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Budgets

@Composable
fun BudgetsScreen(
    s: CycleSummary,
    fmt: MoneyFormat,
    recurring: List<Recurring>,
    categories: List<Category>,
    onEditCategory: (Category?) -> Unit,
    onEditRecurring: (Recurring?) -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp)) {
            NText("Budgets", t.title)
            Spacer(Modifier.height(6.dp))
            Label(if (s.hasBudget) "${fmt.whole(s.budget)} per cycle" else "Tap a category to set its budget", color = p.text3)
        }
        if (s.hasBudget) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                DotRing(progress = s.progress, dots = 72, dotRadius = 3.2.dp, modifier = Modifier.size(248.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DotText("${(s.progress * 100).toInt().coerceAtMost(999)}%", pitch = 7.dp)
                    Spacer(Modifier.height(14.dp))
                    Label(if (s.left >= 0) "${fmt.whole(s.left)} left" else "${fmt.whole(-s.left)} over", color = if (s.left >= 0) p.text else p.accent)
                    Spacer(Modifier.height(4.dp))
                    Label(if (s.isCurrent) "${s.daysLeft} days to payday" else "Past cycle", color = p.text3)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Column(Modifier.weight(1f)) {
                    Label("Spent", color = p.text3)
                    Spacer(Modifier.height(4.dp))
                    NText(fmt.full(s.spent), t.valueLarge)
                }
                Column(Modifier.weight(1f)) {
                    Label("Pace", color = p.text3)
                    Spacer(Modifier.height(4.dp))
                    NText("${(s.pace * 100).toInt()}% of cycle", t.valueLarge)
                }
            }
        }
        val tiles: List<Category?> = categories + listOf(null)
        tiles.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { c ->
                    if (c != null) {
                        BudgetTile(c, s.byCategory[c.id] ?: 0L, fmt, Modifier.weight(1f)) { onEditCategory(c) }
                    } else {
                        Column(
                            Modifier.weight(1f).height(200.dp).lucentCard(TileShape).pressable { onEditCategory(null) }.padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NIcon(NGlyph.Plus, size = 28.dp, color = p.text2)
                            Spacer(Modifier.height(10.dp))
                            Label("Add category", color = p.text2)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        SectionTitle("Recurring", "Add") { onEditRecurring(null) }
        if (recurring.isEmpty()) {
            NText(
                "Rent, phone, subscriptions. Add them once and they post themselves on their day each month.",
                t.bodySmall,
                color = p.text3,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            LucentCardColumn(spacing = 0.dp, padding = 8.dp) {
                recurring.forEachIndexed { i, r ->
                    if (i > 0) Hairline(Modifier.padding(horizontal = 12.dp))
                    Row(Modifier.fillMaxWidth().pressable { onEditRecurring(r) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlyphBadge(if (r.kind == Kind.INCOME) '+' else categories.firstOrNull { it.id == r.categoryId }?.glyph ?: '-')
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            NText(r.name, t.body, maxLines = 1)
                            Spacer(Modifier.height(3.dp))
                            Label(
                                (if (r.active) "Every month on the ${ordinal(r.day)}" else "Paused"),
                                color = if (r.active) p.text3 else p.accent,
                            )
                        }
                        NText(fmt.full(r.amount, signed = r.kind == Kind.INCOME), t.value)
                    }
                }
            }
        }
    }
}

fun ordinal(n: Int): String = n.toString() + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}

@Composable
private fun BudgetTile(c: Category, spent: Long, fmt: MoneyFormat, modifier: Modifier, onClick: () -> Unit) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    val progress = if (c.budget > 0) spent.toFloat() / c.budget else 0f
    val over = c.budget in 1 until spent
    Column(modifier.height(200.dp).lucentCard(TileShape).pressable(onClick = onClick).padding(16.dp)) {
        Box(contentAlignment = Alignment.Center) {
            DotRing(progress, Modifier.size(64.dp), dots = 30, dotRadius = 2.dp)
            DotText(c.glyph.toString(), pitch = 2.6.dp)
        }
        Spacer(Modifier.height(16.dp))
        NText(c.name, t.headline, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        NText(
            if (c.budget > 0) "${fmt.whole(spent)} of ${fmt.whole(c.budget)}" else "${fmt.whole(spent)} spent",
            t.value,
            color = p.text2,
            maxLines = 1,
        )
        Spacer(Modifier.height(10.dp))
        Label(
            when {
                c.budget == 0L -> "No budget"
                over -> "Over by ${fmt.whole(spent - c.budget)}"
                else -> "${fmt.whole(c.budget - spent)} left"
            },
            color = if (over) p.accent else p.text3,
        )
    }
}
