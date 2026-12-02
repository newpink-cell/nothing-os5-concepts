package dev.yehia.nothing.money

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.yehia.nothing.design.CircleButton
import dev.yehia.nothing.design.ConceptScaffold
import dev.yehia.nothing.design.GlassSheet
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NavItem
import dev.yehia.nothing.design.NavPill
import dev.yehia.nothing.design.NothingTheme
import dev.yehia.nothing.design.UndoBar
import kotlinx.coroutines.delay

private val navItems = listOf(
    NavItem("Overview", NGlyph.Overview),
    NavItem("Activity", NGlyph.Activity),
    NavItem("Budgets", NGlyph.Budgets),
)

sealed interface Sheet {
    data class EditTxn(val txn: Txn?) : Sheet
    data class EditCategory(val category: Category?) : Sheet
    data class EditRecurring(val recurring: Recurring?) : Sheet
    data object Settings : Sheet
}

/** Filters the Activity tab can be opened with. */
enum class ActivityFilter { ALL, SPENDING, INCOME, AUTO, REVIEW }

@Composable
fun MoneyApp(repo: MoneyRepo, request: MutableState<String?>) {
    val v = repo.version.intValue
    val settings = repo.settings
    NothingTheme(accentMode = settings.accent) {
        if (!settings.onboarded) {
            Onboarding(repo)
        } else {
            MoneyMain(repo, v, request)
        }
    }
}

@Composable
private fun MoneyMain(repo: MoneyRepo, v: Int, request: MutableState<String?>) {
    val context = LocalContext.current
    val settings = repo.settings
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var activityFilter by remember { mutableStateOf(ActivityFilter.ALL) }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var lastSheet by remember { mutableStateOf<Sheet?>(null) }
    var undo by remember { mutableStateOf<Txn?>(null) }
    SideEffect { if (sheet != null) lastSheet = sheet }

    // Requests from the widget, shortcuts and CI: add, settings, or a tab number.
    val pending = request.value
    LaunchedEffect(pending) {
        when (pending) {
            null -> Unit
            "add" -> sheet = Sheet.EditTxn(null)
            "settings" -> sheet = Sheet.Settings
            "0", "1", "2" -> tab = pending.toInt()
        }
        request.value = null
    }
    LaunchedEffect(Unit) { repo.postDueRecurring() }
    LaunchedEffect(undo) {
        if (undo != null) {
            delay(4500)
            undo = null
        }
    }

    val fmt = remember(v) { settings.format }
    val cats = remember(v) { repo.categories() }
    val allCats = remember(v) { repo.categories(includeArchived = true) }
    val range = remember(v, offset) { Cycles.range(offset, settings.cycleStart) }
    val txns = remember(v, offset) { repo.transactions(range.first, range.second) }
    val summary = remember(v, offset) { summarize(txns, cats, range.first, range.second) }
    val recurring = remember(v) { repo.recurring() }
    val hasAny = remember(v) { repo.hasAnyTransactions() }

    ConceptScaffold(
        nav = {
            NavPill(navItems, tab, { tab = it }, Modifier.weight(1f))
            CircleButton(NGlyph.Plus, { sheet = Sheet.EditTxn(null) }, size = 64.dp, accent = true)
        },
        overlay = {
            AnimatedVisibility(
                visible = undo != null,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                UndoBar("Entry deleted", "Undo", {
                    undo?.let { repo.addTxn(it.copy(id = 0)) }
                    undo = null
                })
            }
            GlassSheet(visible = sheet != null, onDismiss = { sheet = null }) {
                when (val cur = sheet ?: lastSheet) {
                    is Sheet.EditTxn -> key(cur) {
                        TxnEditor(
                            txn = cur.txn,
                            categories = cats,
                            fmt = fmt,
                            onSave = { t ->
                                if (t.id == 0L) repo.addTxn(t) else repo.updateTxn(t)
                                sheet = null
                            },
                            onDelete = { t ->
                                repo.deleteTxn(t)
                                undo = t
                                sheet = null
                            },
                        )
                    }
                    is Sheet.EditCategory -> key(cur) {
                        CategoryEditor(
                            category = cur.category,
                            fmt = fmt,
                            spent = cur.category?.let { summary.byCategory[it.id] } ?: 0L,
                            onSave = { c ->
                                if (c.id == 0L) repo.addCategory(c.name, c.glyph, c.budget) else repo.updateCategory(c)
                                sheet = null
                            },
                            onArchive = { c ->
                                repo.updateCategory(c.copy(archived = true))
                                sheet = null
                            },
                        )
                    }
                    is Sheet.EditRecurring -> key(cur) {
                        RecurringEditor(
                            recurring = cur.recurring,
                            categories = cats,
                            fmt = fmt,
                            onSave = { r ->
                                if (r.id == 0L) repo.addRecurring(r) else repo.updateRecurring(r)
                                sheet = null
                            },
                            onDelete = { r ->
                                repo.deleteRecurring(r)
                                sheet = null
                            },
                        )
                    }
                    Sheet.Settings -> SettingsSheet(repo, onExport = { CsvExport.share(context, repo) })
                    null -> Unit
                }
            }
        },
    ) {
        Crossfade(targetState = tab, label = "tab") { t ->
            when (t) {
                0 -> Overview(
                    s = summary,
                    fmt = fmt,
                    allCategories = allCats,
                    hasAny = hasAny,
                    offset = offset,
                    onOffset = { offset = it.coerceAtMost(0) },
                    onSettings = { sheet = Sheet.Settings },
                    onEdit = { sheet = Sheet.EditTxn(it) },
                    onAdd = { sheet = Sheet.EditTxn(null) },
                    onSample = { repo.loadSample() },
                    onBudgets = { tab = 2 },
                    onActivity = { f ->
                        activityFilter = f
                        tab = 1
                    },
                )
                1 -> ActivityScreen(
                    s = summary,
                    fmt = fmt,
                    categories = allCats,
                    offset = offset,
                    onOffset = { offset = it.coerceAtMost(0) },
                    initialFilter = activityFilter,
                    onEdit = { sheet = Sheet.EditTxn(it) },
                )
                else -> BudgetsScreen(
                    s = summary,
                    fmt = fmt,
                    recurring = recurring,
                    categories = cats,
                    onEditCategory = { sheet = Sheet.EditCategory(it) },
                    onEditRecurring = { sheet = Sheet.EditRecurring(it) },
                )
            }
        }
    }
}

/** Used by Overview and Activity to label a row. */
fun txnTitle(t: Txn, categories: List<Category>): String =
    t.note.ifBlank { categories.firstOrNull { it.id == t.categoryId }?.name ?: if (t.kind == Kind.INCOME) "Income" else "Spending" }

fun txnGlyph(t: Txn, categories: List<Category>): Char = when {
    t.kind == Kind.INCOME -> '+'
    else -> categories.firstOrNull { it.id == t.categoryId }?.glyph ?: '-'
}
