package dev.yehia.nothing.money

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.yehia.nothing.design.AccentMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.random.Random

enum class Category(val label: String, val glyph: Char, val budget: Double) {
    FOOD("Food", 'F', 450.0),
    TRANSPORT("Transport", 'T', 180.0),
    BILLS("Bills", 'B', 820.0),
    SHOPPING("Shopping", 'S', 300.0),
    LEISURE("Leisure", 'L', 160.0),
    HEALTH("Health", 'H', 90.0),
}

val TOTAL_BUDGET: Double = Category.entries.sumOf { it.budget }

data class Txn(
    val id: Long,
    val amount: Double,
    val category: Category,
    val merchant: String,
    val time: LocalDateTime,
    val userAdded: Boolean = false,
)

/** Budget cycles run payday to payday (the 18th), like most UK banking apps. */
object Cycle {
    const val START_DAY = 18

    fun start(today: LocalDate): LocalDate =
        if (today.dayOfMonth >= START_DAY) today.withDayOfMonth(START_DAY)
        else today.minusMonths(1).withDayOfMonth(START_DAY)

    fun end(today: LocalDate): LocalDate = start(today).plusMonths(1).minusDays(1)
}

private fun round2(v: Double) = Math.round(v * 100) / 100.0

/** Deterministic demo data, generated relative to today so the app always looks lived in. */
object DemoData {
    private val merchants = mapOf(
        Category.FOOD to listOf("Pret A Manger", "Sainsbury's", "Dishoom", "Gail's Bakery", "Wasabi", "Leon", "Waitrose"),
        Category.TRANSPORT to listOf("TfL", "TfL", "TfL", "Uber", "Lime"),
        Category.SHOPPING to listOf("Uniqlo", "Muji", "IKEA", "Amazon", "Rough Trade"),
        Category.LEISURE to listOf("Picturehouse", "Barbican", "Padel Club", "Dice"),
        Category.HEALTH to listOf("Boots", "PureGym"),
    )

    private data class Bill(val dayOffset: Int, val name: String, val amount: Double)

    private val bills = listOf(
        Bill(0, "Council Tax", 142.00),
        Bill(2, "Octopus Energy", 96.40),
        Bill(5, "Vodafone", 22.00),
        Bill(9, "Netflix", 10.99),
        Bill(12, "Spotify", 11.99),
        Bill(14, "Thames Water", 38.50),
        Bill(20, "Hyperoptic", 32.00),
    )

    fun generate(now: LocalDateTime): List<Txn> {
        val today = now.toLocalDate()
        val start = Cycle.start(today)
        val out = mutableListOf<Txn>()
        var d = start
        while (!d.isAfter(today)) {
            val rnd = Random(d.toEpochDay())
            val dayIdx = ChronoUnit.DAYS.between(start, d).toInt()
            bills.filter { it.dayOffset == dayIdx }.forEachIndexed { k, b ->
                out += Txn(d.toEpochDay() * 100 + k, b.amount, Category.BILLS, b.name, d.atTime(8, 5 + k))
            }
            val noSpend = dayIdx > 0 && d != today && rnd.nextFloat() < 0.16f
            if (!noSpend) {
                val count = 1 + rnd.nextInt(4)
                repeat(count) { k ->
                    val roll = rnd.nextFloat()
                    val cat = when {
                        roll < 0.50f -> Category.FOOD
                        roll < 0.78f -> Category.TRANSPORT
                        roll < 0.88f -> Category.SHOPPING
                        roll < 0.96f -> Category.LEISURE
                        else -> Category.HEALTH
                    }
                    val amount = when (cat) {
                        Category.FOOD -> 3.2 + rnd.nextDouble() * 22.0
                        Category.TRANSPORT -> 1.75 + rnd.nextDouble() * 10.0
                        Category.SHOPPING -> 12.0 + rnd.nextDouble() * 58.0
                        Category.LEISURE -> 8.0 + rnd.nextDouble() * 28.0
                        else -> 4.0 + rnd.nextDouble() * 18.0
                    }
                    val names = merchants.getValue(cat)
                    val time = d.atTime(8 + rnd.nextInt(13), rnd.nextInt(60))
                    if (!time.isAfter(now)) {
                        out += Txn(d.toEpochDay() * 100 + 20 + k, round2(amount), cat, names[rnd.nextInt(names.size)], time)
                    }
                }
            }
            d = d.plusDays(1)
        }
        return out
    }
}

class MoneyStore(context: Context) {
    private val prefs = context.getSharedPreferences("money", Context.MODE_PRIVATE)

    val userTxns = mutableStateListOf<Txn>().apply { addAll(loadUser()) }

    var accent by mutableStateOf(
        runCatching { AccentMode.valueOf(prefs.getString("accent", AccentMode.Classic.name)!!) }
            .getOrDefault(AccentMode.Classic),
    )
        private set

    fun updateAccent(mode: AccentMode) {
        accent = mode
        prefs.edit().putString("accent", mode.name).apply()
    }

    fun add(amount: Double, category: Category, merchant: String) {
        val t = Txn(
            id = System.currentTimeMillis(),
            amount = round2(amount),
            category = category,
            merchant = merchant.ifBlank { category.label },
            time = LocalDateTime.now(),
            userAdded = true,
        )
        userTxns.add(t)
        save()
    }

    fun all(now: LocalDateTime): List<Txn> {
        val start = Cycle.start(now.toLocalDate())
        return (DemoData.generate(now) + userTxns.filter { !it.time.toLocalDate().isBefore(start) })
            .sortedByDescending { it.time }
    }

    private fun loadUser(): List<Txn> {
        val raw = prefs.getString("user_txns", "") ?: ""
        return raw.split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
            val parts = line.split("|", limit = 5)
            if (parts.size < 5) return@mapNotNull null
            runCatching {
                Txn(
                    id = parts[0].toLong(),
                    amount = parts[1].toDouble(),
                    category = Category.valueOf(parts[2]),
                    merchant = parts[4],
                    time = LocalDateTime.ofEpochSecond(parts[3].toLong(), 0, ZoneOffset.UTC),
                    userAdded = true,
                )
            }.getOrNull()
        }
    }

    private fun save() {
        val raw = userTxns.joinToString("\n") {
            "${it.id}|${it.amount}|${it.category.name}|${it.time.toEpochSecond(ZoneOffset.UTC)}|${it.merchant.replace("\n", " ")}"
        }
        prefs.edit().putString("user_txns", raw).apply()
    }
}

data class MoneySummary(
    val today: LocalDate,
    val start: LocalDate,
    val end: LocalDate,
    val txns: List<Txn>,
    val spent: Double,
    val budget: Double,
    val daysTotal: Int,
    val dayIndex: Int,
    val daily: List<Double>,
    val byCategory: Map<Category, Double>,
    val todaySpent: Double,
    val todayCount: Int,
    val noSpendDays: Int,
    val last7NoSpend: List<Boolean>,
) {
    val left: Double get() = budget - spent
    val daysLeft: Int get() = daysTotal - dayIndex
    val perDayLeft: Double get() = if (daysLeft > 0) (left / daysLeft).coerceAtLeast(0.0) else 0.0
    val pace: Float get() = (dayIndex + 1f) / daysTotal
    val progress: Float get() = (spent / budget).toFloat()
    val aheadOfPace: Boolean get() = progress > pace
}

fun summarize(txns: List<Txn>, today: LocalDate): MoneySummary {
    val start = Cycle.start(today)
    val end = Cycle.end(today)
    val daysTotal = ChronoUnit.DAYS.between(start, end).toInt() + 1
    val dayIndex = ChronoUnit.DAYS.between(start, today).toInt()
    val daily = MutableList(daysTotal) { 0.0 }
    txns.forEach { t ->
        val i = ChronoUnit.DAYS.between(start, t.time.toLocalDate()).toInt()
        if (i in 0 until daysTotal) daily[i] += t.amount
    }
    val todayTx = txns.filter { it.time.toLocalDate() == today }
    val noSpend = (0 until dayIndex).count { daily[it] == 0.0 }
    val last7 = (6 downTo 0).map { back ->
        val i = dayIndex - back
        i in 0 until daysTotal && i < dayIndex && daily[i] == 0.0
    }
    return MoneySummary(
        today = today,
        start = start,
        end = end,
        txns = txns,
        spent = txns.sumOf { it.amount },
        budget = TOTAL_BUDGET,
        daysTotal = daysTotal,
        dayIndex = dayIndex,
        daily = daily,
        byCategory = Category.entries.associateWith { c -> txns.filter { it.category == c }.sumOf { it.amount } },
        todaySpent = todayTx.sumOf { it.amount },
        todayCount = todayTx.size,
        noSpendDays = noSpend,
        last7NoSpend = last7,
    )
}
