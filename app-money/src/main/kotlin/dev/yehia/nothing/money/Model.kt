package dev.yehia.nothing.money

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

enum class Kind { EXPENSE, INCOME }

enum class Source { MANUAL, RECURRING, NOTIFICATION, SAMPLE }

data class Category(
    val id: Long,
    val name: String,
    val glyph: Char,
    val budget: Long,
    val sort: Int,
    val archived: Boolean = false,
)

data class Txn(
    val id: Long = 0,
    val amount: Long,
    val kind: Kind,
    val categoryId: Long?,
    val note: String,
    val time: Instant,
    val source: Source = Source.MANUAL,
    val review: Boolean = false,
    val recurringId: Long? = null,
    val fingerprint: String? = null,
) {
    val date: LocalDate get() = time.atZone(ZoneId.systemDefault()).toLocalDate()
}

data class Recurring(
    val id: Long = 0,
    val name: String,
    val amount: Long,
    val kind: Kind,
    val categoryId: Long?,
    val day: Int,
    val lastPosted: String?,
    val active: Boolean = true,
)

/** Amounts are stored in minor units (piastres, pence, cents). */
class MoneyFormat(val code: String) {
    private val currency: Currency? = runCatching { Currency.getInstance(code) }.getOrNull()
    val decimals: Int = (currency?.defaultFractionDigits ?: 2).coerceAtLeast(0)
    private val factor: Long = pow10(decimals)

    /** Symbol for dot-matrix and mono text. EGP uses E£, a few others use their sign, the rest use the code. */
    val symbol: String = when (code) {
        "GBP" -> "£"
        "USD" -> "$"
        "EUR" -> "€"
        "EGP" -> "E£"
        else -> ""
    }

    fun toMinor(major: Double): Long = Math.round(major * factor)

    fun parseTyped(typed: String): Long = toMinor(typed.toDoubleOrNull() ?: 0.0)

    fun wholeDigits(minor: Long): String = String.format(Locale.UK, "%,d", abs(minor) / factor)

    fun fraction(minor: Long): String =
        if (decimals == 0) "" else "." + (abs(minor) % factor).toString().padStart(decimals, '0')

    /** "E£1,284.60" or "SAR 1,284.60". */
    fun full(minor: Long, signed: Boolean = false): String {
        val sign = if (minor < 0) "-" else if (signed) "+" else ""
        val body = wholeDigits(minor) + fraction(minor)
        return if (symbol.isNotEmpty()) "$sign$symbol$body" else "$sign$code $body"
    }

    /** Rounded to whole units: "E£1,285". */
    fun whole(minor: Long): String {
        val rounded = Math.round(abs(minor).toDouble() / factor)
        val body = String.format(Locale.UK, "%,d", rounded)
        val sign = if (minor < 0) "-" else ""
        return if (symbol.isNotEmpty()) "$sign$symbol$body" else "$sign$code $body"
    }

    /** The dot-matrix hero: symbol plus whole units, when the symbol has glyphs. */
    fun dotWhole(minor: Long): String = (if (symbol.isNotEmpty()) symbol else "") + wholeDigits(minor)

    companion object {
        fun pow10(n: Int): Long {
            var f = 1L
            repeat(n) { f *= 10 }
            return f
        }

        val COMMON = listOf("EGP", "USD", "EUR", "GBP", "SAR", "AED", "KWD", "QAR", "MAD", "TRY", "INR", "JPY")

        fun deviceDefault(): String =
            runCatching { Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull() ?: "EGP"
    }
}

/** Budget cycles run from a chosen payday to the day before the next one. */
object Cycles {
    fun startFor(date: LocalDate, startDay: Int): LocalDate =
        if (date.dayOfMonth >= startDay) date.withDayOfMonth(startDay)
        else date.minusMonths(1).withDayOfMonth(startDay)

    /** Cycle [offset] cycles before the current one (0 = current). Returns start and inclusive end. */
    fun range(offset: Int, startDay: Int, today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> {
        val start = startFor(today, startDay).plusMonths(offset.toLong())
        return start to start.plusMonths(1).minusDays(1)
    }
}

data class CycleSummary(
    val start: LocalDate,
    val end: LocalDate,
    val today: LocalDate,
    val isCurrent: Boolean,
    val txns: List<Txn>,
    val categories: List<Category>,
    val spent: Long,
    val income: Long,
    val budget: Long,
    val daysTotal: Int,
    val dayIndex: Int,
    val daily: List<Long>,
    val byCategory: Map<Long?, Long>,
    val todaySpent: Long,
    val todayCount: Int,
    val noSpendDays: Int,
    val last7NoSpend: List<Boolean>,
    val reviewCount: Int,
) {
    val left: Long get() = budget - spent
    val daysLeft: Int get() = if (isCurrent) daysTotal - dayIndex else 0
    val perDayLeft: Long get() = if (daysLeft > 0) (left / daysLeft).coerceAtLeast(0) else 0
    val pace: Float get() = if (isCurrent) (dayIndex + 1f) / daysTotal else 1f
    val progress: Float get() = if (budget > 0) spent.toFloat() / budget else 0f
    val aheadOfPace: Boolean get() = budget > 0 && progress > pace
    val hasBudget: Boolean get() = budget > 0
}

fun summarize(
    txns: List<Txn>,
    categories: List<Category>,
    start: LocalDate,
    end: LocalDate,
    today: LocalDate = LocalDate.now(),
): CycleSummary {
    val isCurrent = !today.isBefore(start) && !today.isAfter(end)
    val daysTotal = ChronoUnit.DAYS.between(start, end).toInt() + 1
    val dayIndex = if (isCurrent) ChronoUnit.DAYS.between(start, today).toInt() else daysTotal - 1
    val daily = MutableList(daysTotal) { 0L }
    val expenses = txns.filter { it.kind == Kind.EXPENSE }
    expenses.forEach { t ->
        val i = ChronoUnit.DAYS.between(start, t.date).toInt()
        if (i in 0 until daysTotal) daily[i] += t.amount
    }
    val todayTx = expenses.filter { it.date == today }
    val closedDays = if (isCurrent) dayIndex else daysTotal
    val last7 = (6 downTo 0).map { back ->
        val i = dayIndex - back
        i in 0 until daysTotal && i < closedDays && daily[i] == 0L
    }
    return CycleSummary(
        start = start,
        end = end,
        today = today,
        isCurrent = isCurrent,
        txns = txns,
        categories = categories,
        spent = expenses.sumOf { it.amount },
        income = txns.filter { it.kind == Kind.INCOME }.sumOf { it.amount },
        budget = categories.sumOf { it.budget },
        daysTotal = daysTotal,
        dayIndex = dayIndex,
        daily = daily,
        byCategory = expenses.groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amount } },
        todaySpent = todayTx.sumOf { it.amount },
        todayCount = todayTx.size,
        noSpendDays = (0 until closedDays).count { daily[it] == 0L },
        last7NoSpend = last7,
        reviewCount = txns.count { it.review },
    )
}
