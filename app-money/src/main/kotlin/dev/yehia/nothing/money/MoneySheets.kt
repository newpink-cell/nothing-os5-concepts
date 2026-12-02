package dev.yehia.nothing.money

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.yehia.nothing.design.AboutNote
import dev.yehia.nothing.design.Chip
import dev.yehia.nothing.design.DotFont
import dev.yehia.nothing.design.DotText
import dev.yehia.nothing.design.Hairline
import dev.yehia.nothing.design.Keypad
import dev.yehia.nothing.design.Label
import dev.yehia.nothing.design.LookSettings
import dev.yehia.nothing.design.LucentBackdrop
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NIcon
import dev.yehia.nothing.design.NText
import dev.yehia.nothing.design.NothingTheme
import dev.yehia.nothing.design.PillButton
import dev.yehia.nothing.design.Segmented
import dev.yehia.nothing.design.SettingRow
import dev.yehia.nothing.design.Stepper
import dev.yehia.nothing.design.Toggle
import dev.yehia.nothing.design.groupTyped
import dev.yehia.nothing.design.lucentCard
import dev.yehia.nothing.design.pressable
import dev.yehia.nothing.design.typeAmountKey
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFmt = DateTimeFormatter.ofPattern("EEE dd MMM", Locale.UK)

/** Converts stored minor units back into what the keypad would have typed. */
private fun typedOf(minor: Long, fmt: MoneyFormat): String {
    if (minor == 0L) return ""
    val f = MoneyFormat.pow10(fmt.decimals)
    val whole = minor / f
    val frac = minor % f
    return if (fmt.decimals == 0 || frac == 0L) whole.toString() else "$whole." + frac.toString().padStart(fmt.decimals, '0').trimEnd('0')
}

/** Big dot-matrix amount being typed, with a blinking accent cursor. */
@Composable
private fun AmountDisplay(fmt: MoneyFormat, typed: String) {
    val p = NothingTheme.palette
    val prefix = if (fmt.symbol.isNotEmpty() && DotFont.supports(fmt.symbol)) fmt.symbol else ""
    val display = prefix + groupTyped(typed)
    BoxWithConstraints(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.CenterStart) {
        val cells = DotFont.widthInCells(display) + 2 + if (prefix.isEmpty()) 6 else 0
        val pitch = min(8.dp, maxWidth / cells)
        val blink = rememberInfiniteTransition(label = "cursor")
        val a by blink.animateFloat(1f, 0f, infiniteRepeatable(tween(520), RepeatMode.Reverse), label = "cursor")
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (prefix.isEmpty()) NText(fmt.code, NothingTheme.type.valueLarge, color = p.text2, modifier = Modifier.padding(end = 8.dp))
            DotText(display, pitch = pitch, color = if (typed.isEmpty()) p.text3 else p.text)
            Spacer(Modifier.width(pitch))
            Box(Modifier.width(pitch * 0.8f).height(pitch * 7).alpha(a).background(p.accent, RoundedCornerShape(50)))
        }
    }
}

@Composable
private fun TextInput(value: String, onChange: (String) -> Unit, placeholder: String, maxLength: Int = 40) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    Box(
        Modifier.fillMaxWidth().height(48.dp).lucentCard(RoundedCornerShape(16.dp)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) NText(placeholder, t.body, color = p.text3)
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(maxLength)) },
            singleLine = true,
            textStyle = t.body.copy(color = p.text),
            cursorBrush = SolidColor(p.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CategoryChips(categories: List<Category>, selected: Long?, onSelect: (Long?) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEach { c -> Chip(c.name, selected == c.id, { onSelect(c.id) }) }
    }
}

// ------------------------------------------------------------------ transaction editor

@Composable
fun ColumnScope.TxnEditor(
    txn: Txn?,
    categories: List<Category>,
    fmt: MoneyFormat,
    onSave: (Txn) -> Unit,
    onDelete: (Txn) -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    val zone = ZoneId.systemDefault()
    var kind by remember { mutableStateOf(txn?.kind ?: Kind.EXPENSE) }
    var typed by remember { mutableStateOf(typedOf(txn?.amount ?: 0L, fmt)) }
    var categoryId by remember { mutableStateOf(txn?.categoryId ?: categories.firstOrNull()?.id) }
    var note by remember { mutableStateOf(txn?.note ?: "") }
    var date by remember { mutableStateOf(txn?.date ?: LocalDate.now()) }
    val amount = fmt.parseTyped(typed)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(if (txn == null) "New entry" else "Edit entry", Modifier.weight(1f))
        if (txn != null) NIcon(NGlyph.Trash, Modifier.pressable { onDelete(txn) }, size = 22.dp, color = p.accent)
    }
    if (txn?.review == true) {
        NText("Auto-logged from a notification in another currency. Check the amount, then save.", t.bodySmall, color = p.accent)
    }
    Segmented(listOf("Spending", "Income"), if (kind == Kind.EXPENSE) 0 else 1, { kind = if (it == 0) Kind.EXPENSE else Kind.INCOME }, Modifier.fillMaxWidth())
    AmountDisplay(fmt, typed)
    if (kind == Kind.EXPENSE && categories.isNotEmpty()) CategoryChips(categories, categoryId) { categoryId = it }
    TextInput(note, { note = it }, if (kind == Kind.EXPENSE) "Where was it?" else "From where?")
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Today", date == LocalDate.now(), { date = LocalDate.now() })
        Chip("Yesterday", date == LocalDate.now().minusDays(1), { date = LocalDate.now().minusDays(1) })
        Spacer(Modifier.weight(1f))
        NIcon(NGlyph.ChevronLeft, Modifier.pressable { date = date.minusDays(1) }, size = 22.dp, color = p.text2)
        Label(date.format(dateFmt), Modifier.padding(horizontal = 6.dp))
        NIcon(
            NGlyph.ChevronRight,
            Modifier.pressable { if (date.isBefore(LocalDate.now())) date = date.plusDays(1) },
            size = 22.dp,
            color = if (date.isBefore(LocalDate.now())) p.text2 else p.text3,
        )
    }
    Keypad({ typed = typeAmountKey(typed, it, decimals = fmt.decimals) }, showDot = fmt.decimals > 0)
    PillButton(
        text = if (amount > 0) "Save ${fmt.full(amount)}" else "Enter an amount",
        onClick = {
            if (amount > 0) {
                val time = when {
                    txn != null && txn.date == date -> txn.time
                    date == LocalDate.now() -> java.time.Instant.now()
                    else -> date.atTime(LocalTime.NOON).atZone(zone).toInstant()
                }
                onSave(
                    (txn ?: Txn(amount = amount, kind = kind, categoryId = null, note = "", time = time)).copy(
                        amount = amount,
                        kind = kind,
                        categoryId = if (kind == Kind.EXPENSE) categoryId else null,
                        note = note.trim(),
                        time = time,
                        review = false,
                    ),
                )
            }
        },
        accent = true,
        enabled = amount > 0,
        modifier = Modifier.fillMaxWidth(),
    )
}

// ------------------------------------------------------------------ category editor

@Composable
fun ColumnScope.CategoryEditor(
    category: Category?,
    fmt: MoneyFormat,
    spent: Long,
    onSave: (Category) -> Unit,
    onArchive: (Category) -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    var name by remember { mutableStateOf(category?.name ?: "") }
    var glyph by remember { mutableStateOf(category?.glyph?.toString() ?: "") }
    var typed by remember { mutableStateOf(typedOf(category?.budget ?: 0L, fmt)) }
    val budget = fmt.parseTyped(typed)
    val g = (glyph.firstOrNull() ?: name.firstOrNull() ?: '?').uppercaseChar().let { if (DotFont.supports(it.toString())) it else '?' }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(if (category == null) "New category" else "Category", Modifier.weight(1f))
        if (category != null) Label("Archive", Modifier.pressable { onArchive(category) }.padding(4.dp), color = p.accent)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 14.dp)) { DotText(g.toString(), pitch = 5.dp) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextInput(name, { name = it }, "Name", 24)
            TextInput(glyph, { glyph = it.takeLast(1).uppercase(Locale.ROOT) }, "Badge letter", 1)
        }
    }
    if (category != null) Label("Spent this cycle ${fmt.whole(spent)}", color = p.text3)
    Label("Budget per cycle")
    AmountDisplay(fmt, typed)
    Keypad({ typed = typeAmountKey(typed, it, decimals = fmt.decimals) }, showDot = fmt.decimals > 0)
    PillButton(
        text = "Save",
        onClick = {
            if (name.isNotBlank()) {
                onSave((category ?: Category(0, "", '?', 0, 0)).copy(name = name.trim(), glyph = g, budget = budget))
            }
        },
        enabled = name.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    )
    NText("Archiving hides a category from budgets and pickers. Its past entries stay.", t.bodySmall, color = p.text3)
}

// ------------------------------------------------------------------ recurring editor

@Composable
fun ColumnScope.RecurringEditor(
    recurring: Recurring?,
    categories: List<Category>,
    fmt: MoneyFormat,
    onSave: (Recurring) -> Unit,
    onDelete: (Recurring) -> Unit,
) {
    val p = NothingTheme.palette
    var name by remember { mutableStateOf(recurring?.name ?: "") }
    var kind by remember { mutableStateOf(recurring?.kind ?: Kind.EXPENSE) }
    var typed by remember { mutableStateOf(typedOf(recurring?.amount ?: 0L, fmt)) }
    var categoryId by remember { mutableStateOf(recurring?.categoryId ?: categories.firstOrNull { it.name == "Bills" }?.id ?: categories.firstOrNull()?.id) }
    var day by remember { mutableIntStateOf(recurring?.day ?: LocalDate.now().dayOfMonth) }
    var active by remember { mutableStateOf(recurring?.active ?: true) }
    val amount = fmt.parseTyped(typed)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(if (recurring == null) "New recurring" else "Recurring", Modifier.weight(1f))
        if (recurring != null) NIcon(NGlyph.Trash, Modifier.pressable { onDelete(recurring) }, size = 22.dp, color = p.accent)
    }
    TextInput(name, { name = it }, "Name, like Rent or Netflix")
    Segmented(listOf("Spending", "Income"), if (kind == Kind.EXPENSE) 0 else 1, { kind = if (it == 0) Kind.EXPENSE else Kind.INCOME }, Modifier.fillMaxWidth())
    if (kind == Kind.EXPENSE) CategoryChips(categories, categoryId) { categoryId = it }
    SettingRow("Day of the month", subtitle = "Posts on the ${ordinal(day)} at 09:00") {
        Stepper(day.toString(), { day = if (day <= 1) 31 else day - 1 }, { day = if (day >= 31) 1 else day + 1 })
    }
    if (recurring != null) SettingRow("Active") { Toggle(active, { active = it }) }
    AmountDisplay(fmt, typed)
    Keypad({ typed = typeAmountKey(typed, it, decimals = fmt.decimals) }, showDot = fmt.decimals > 0)
    PillButton(
        text = "Save",
        onClick = {
            if (amount > 0 && name.isNotBlank()) {
                onSave(
                    (recurring ?: Recurring(name = "", amount = 0, kind = kind, categoryId = null, day = day, lastPosted = null)).copy(
                        name = name.trim(), amount = amount, kind = kind, categoryId = if (kind == Kind.EXPENSE) categoryId else null,
                        day = day, active = active,
                    ),
                )
            }
        },
        accent = true,
        enabled = amount > 0 && name.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    )
}

// ------------------------------------------------------------------ settings

@Composable
fun ColumnScope.SettingsSheet(repo: MoneyRepo, onExport: () -> Unit) {
    val context = LocalContext.current
    val p = NothingTheme.palette
    val t = NothingTheme.type
    val s = repo.settings
    val v = repo.version.intValue
    var confirmWipe by remember { mutableStateOf(false) }
    val access = remember(v) { PaymentListener.hasAccess(context) }

    LookSettings("Money", s.accent) {
        s.accent = it
        repo.changed()
    }
    Hairline()
    Label("Currency")
    val codes = (listOf(s.currency) + MoneyFormat.COMMON).distinct()
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        codes.forEach { c ->
            Chip(c, c == s.currency, {
                s.currency = c
                repo.changed()
            })
        }
    }
    NText("Changing currency relabels amounts. It does not convert them.", t.bodySmall, color = p.text3)
    SettingRow("Payday", subtitle = "Cycles run from the ${ordinal(s.cycleStart)} to the day before the next") {
        Stepper(
            s.cycleStart.toString(),
            {
                s.cycleStart = if (s.cycleStart <= 1) 28 else s.cycleStart - 1
                repo.changed()
            },
            {
                s.cycleStart = if (s.cycleStart >= 28) 1 else s.cycleStart + 1
                repo.changed()
            },
        )
    }
    Hairline()
    SettingRow(
        "Auto-log from notifications",
        subtitle = when {
            !s.captureEnabled -> "Logs payments from bank, wallet and SMS notifications"
            access -> "On. Parsed on this phone, nothing leaves it"
            else -> "Needs notification access to work"
        },
    ) {
        Toggle(s.captureEnabled, {
            s.captureEnabled = it
            repo.changed()
            if (it && !access) context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
    }
    if (s.captureEnabled && !access) {
        Chip("Grant notification access", true, {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
    }
    if (s.captureEnabled) {
        val seen = s.seenApps.map { it.substringBefore('|') to it.substringAfter('|') }.sortedBy { it.second }
        if (seen.isEmpty()) {
            NText(
                "Waiting for the first payment notification. Entries it logs are marked Auto, and ones in another currency are flagged for review.",
                t.bodySmall,
                color = p.text3,
            )
        } else {
            Label("Log from these apps")
            seen.forEach { (pkg, label) ->
                SettingRow(label) {
                    Toggle(pkg !in s.blockedApps, { on ->
                        s.blockedApps = if (on) s.blockedApps - pkg else s.blockedApps + pkg
                        repo.changed()
                    })
                }
            }
        }
    }
    Hairline()
    Label("Data")
    SettingRow("Export as CSV", subtitle = "Every entry, ready for a spreadsheet", onClick = onExport) {
        NIcon(NGlyph.Share, size = 20.dp, color = p.text2)
    }
    val hasSample = remember(v) { repo.hasSample() }
    SettingRow(
        if (hasSample) "Remove sample data" else "Try with sample data",
        subtitle = if (hasSample) "Deletes only the sample entries" else "Adds two cycles of example spending, marked Sample",
        onClick = { if (hasSample) repo.clearSample() else repo.loadSample() },
    )
    SettingRow(
        if (confirmWipe) "Tap again to erase everything" else "Erase all data",
        subtitle = "Entries, categories and recurring items. This cannot be undone.",
        onClick = {
            if (confirmWipe) repo.wipe() else confirmWipe = true
        },
    )
    Hairline()
    AboutNote("Money")
}

// ------------------------------------------------------------------ onboarding

@Composable
fun Onboarding(repo: MoneyRepo) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    val s = repo.settings
    var currency by remember { mutableStateOf(s.currency) }
    var payday by remember { mutableIntStateOf(1) }
    var typed by remember { mutableStateOf("") }
    val fmt = MoneyFormat(currency)
    val budget = fmt.parseTyped(typed)

    fun finish(sample: Boolean) {
        s.currency = currency
        s.cycleStart = payday
        // Sample data needs budgets to show pace, so use a typical one if none was typed.
        repo.ensureDefaults(if (sample && budget == 0L) fmt.toMinor(20000.0) else budget)
        if (sample) repo.loadSample()
        s.onboarded = true
        repo.changed()
    }

    Box(Modifier.fillMaxSize()) {
        LucentBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            DotText("MONEY", pitch = 7.dp, offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f))
            NText("Spending that runs on your pay cycle. Three things and you're in.", t.body, color = p.text2)
            Hairline()
            Label("Currency")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf(s.currency) + MoneyFormat.COMMON).distinct().forEach { c -> Chip(c, c == currency, { currency = c }) }
            }
            SettingRow("Payday", subtitle = "Your budget resets on the ${ordinal(payday)} each month") {
                Stepper(payday.toString(), { payday = if (payday <= 1) 28 else payday - 1 }, { payday = if (payday >= 28) 1 else payday + 1 })
            }
            Label("Spending budget per cycle")
            Column(
                Modifier.fillMaxWidth().lucentCard().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AmountDisplay(fmt, typed)
                Keypad({ typed = typeAmountKey(typed, it, decimals = fmt.decimals) }, showDot = fmt.decimals > 0)
                NText("Split across seven categories to start. Change any of them later in Budgets.", t.bodySmall, color = p.text3)
            }
            PillButton("Start", { finish(sample = false) }, Modifier.fillMaxWidth(), accent = true)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Label("Explore with sample data instead", Modifier.pressable { finish(sample = true) }.padding(10.dp), color = p.text2)
            }
            AboutNote("Money")
        }
    }
}
