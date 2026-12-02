package dev.yehia.nothing.money

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.mutableIntStateOf
import dev.yehia.nothing.design.AccentMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.random.Random

private class MoneyDb(context: Context) : SQLiteOpenHelper(context, "money.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE category(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, glyph TEXT NOT NULL, " +
                "budget INTEGER NOT NULL DEFAULT 0, sort INTEGER NOT NULL DEFAULT 0, archived INTEGER NOT NULL DEFAULT 0)",
        )
        db.execSQL(
            "CREATE TABLE txn(id INTEGER PRIMARY KEY AUTOINCREMENT, amount INTEGER NOT NULL, kind INTEGER NOT NULL, " +
                "category_id INTEGER, note TEXT NOT NULL DEFAULT '', time INTEGER NOT NULL, source INTEGER NOT NULL DEFAULT 0, " +
                "review INTEGER NOT NULL DEFAULT 0, recurring_id INTEGER, fingerprint TEXT)",
        )
        db.execSQL("CREATE INDEX txn_time ON txn(time)")
        db.execSQL(
            "CREATE TABLE recurring(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, amount INTEGER NOT NULL, " +
                "kind INTEGER NOT NULL DEFAULT 0, category_id INTEGER, day INTEGER NOT NULL, last_posted TEXT, " +
                "active INTEGER NOT NULL DEFAULT 1)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
}

/** User preferences that are not rows. */
class MoneySettings(context: Context) {
    private val prefs = context.getSharedPreferences("money_settings", Context.MODE_PRIVATE)

    var currency: String
        get() = prefs.getString("currency", null) ?: MoneyFormat.deviceDefault()
        set(v) = prefs.edit().putString("currency", v).apply()

    var cycleStart: Int
        get() = prefs.getInt("cycle_start", 1).coerceIn(1, 28)
        set(v) = prefs.edit().putInt("cycle_start", v.coerceIn(1, 28)).apply()

    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(v) = prefs.edit().putBoolean("onboarded", v).apply()

    var accent: AccentMode
        get() = runCatching { AccentMode.valueOf(prefs.getString("accent", AccentMode.Classic.name)!!) }
            .getOrDefault(AccentMode.Classic)
        set(v) = prefs.edit().putString("accent", v.name).apply()

    var captureEnabled: Boolean
        get() = prefs.getBoolean("capture", false)
        set(v) = prefs.edit().putBoolean("capture", v).apply()

    var blockedApps: Set<String>
        get() = prefs.getStringSet("blocked", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("blocked", v).apply()

    /** Apps that have produced a payment notification, as "package|label". */
    var seenApps: Set<String>
        get() = prefs.getStringSet("seen", emptySet()) ?: emptySet()
        set(v) = prefs.edit().putStringSet("seen", v).apply()

    val format: MoneyFormat get() = MoneyFormat(currency)
}

/**
 * Single source of truth for Money. Calls are synchronous: the data set is small and SQLite
 * on a phone answers these queries in well under a frame.
 */
class MoneyRepo private constructor(private val app: Context) {
    private val db = MoneyDb(app)
    val settings = MoneySettings(app)

    /** Bumped after every write so Compose re-reads. */
    val version = mutableIntStateOf(0)

    fun changed() {
        version.intValue++
        MoneyWidget.refreshAll(app)
    }

    // ---------------------------------------------------------------- categories

    fun categories(includeArchived: Boolean = false): List<Category> {
        val where = if (includeArchived) null else "archived = 0"
        return db.readableDatabase.query("category", null, where, null, null, null, "sort, id").use { c ->
            buildList { while (c.moveToNext()) add(c.toCategory()) }
        }
    }

    fun category(id: Long?): Category? = if (id == null) null else categories(true).firstOrNull { it.id == id }

    fun addCategory(name: String, glyph: Char, budget: Long): Long {
        val sort = (categories(true).maxOfOrNull { it.sort } ?: 0) + 1
        val id = db.writableDatabase.insert("category", null, ContentValues().apply {
            put("name", name)
            put("glyph", glyph.uppercaseChar().toString())
            put("budget", budget)
            put("sort", sort)
        })
        changed()
        return id
    }

    fun updateCategory(c: Category) {
        db.writableDatabase.update("category", ContentValues().apply {
            put("name", c.name)
            put("glyph", c.glyph.uppercaseChar().toString())
            put("budget", c.budget)
            put("sort", c.sort)
            put("archived", if (c.archived) 1 else 0)
        }, "id = ?", arrayOf(c.id.toString()))
        changed()
    }

    fun ensureDefaults(totalBudget: Long = 0) {
        if (categories(true).isNotEmpty()) return
        val split = listOf(
            Triple("Food", 'F', 22), Triple("Transport", 'T', 10), Triple("Bills", 'B', 38),
            Triple("Shopping", 'S', 14), Triple("Leisure", 'L', 8), Triple("Health", 'H', 5),
            Triple("Other", 'O', 3),
        )
        val w = db.writableDatabase
        split.forEachIndexed { i, (name, glyph, pct) ->
            w.insert("category", null, ContentValues().apply {
                put("name", name)
                put("glyph", glyph.toString())
                put("budget", totalBudget * pct / 100)
                put("sort", i)
            })
        }
        changed()
    }

    fun otherCategoryId(): Long? =
        categories().firstOrNull { it.name.equals("Other", true) }?.id ?: categories().lastOrNull()?.id

    // ---------------------------------------------------------------- transactions

    fun transactions(from: LocalDate, toInclusive: LocalDate): List<Txn> {
        val zone = ZoneId.systemDefault()
        val a = from.atStartOfDay(zone).toInstant().toEpochMilli()
        val b = toInclusive.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return db.readableDatabase.query(
            "txn", null, "time >= ? AND time < ?", arrayOf(a.toString(), b.toString()), null, null, "time DESC, id DESC",
        ).use { c -> buildList { while (c.moveToNext()) add(c.toTxn()) } }
    }

    fun allTransactions(): List<Txn> =
        db.readableDatabase.query("txn", null, null, null, null, null, "time DESC, id DESC").use { c ->
            buildList { while (c.moveToNext()) add(c.toTxn()) }
        }

    fun hasAnyTransactions(): Boolean =
        db.readableDatabase.rawQuery("SELECT 1 FROM txn LIMIT 1", null).use { it.moveToFirst() }

    fun addTxn(t: Txn): Long {
        val id = db.writableDatabase.insert("txn", null, t.values())
        changed()
        return id
    }

    fun updateTxn(t: Txn) {
        db.writableDatabase.update("txn", t.values(), "id = ?", arrayOf(t.id.toString()))
        changed()
    }

    fun deleteTxn(t: Txn) {
        db.writableDatabase.delete("txn", "id = ?", arrayOf(t.id.toString()))
        changed()
    }

    /** True when a transaction with the same fingerprint exists within [minutes] of [around]. */
    fun isDuplicate(fingerprint: String, around: Instant, minutes: Long = 15): Boolean {
        val a = around.minusSeconds(minutes * 60).toEpochMilli()
        val b = around.plusSeconds(minutes * 60).toEpochMilli()
        return db.readableDatabase.rawQuery(
            "SELECT 1 FROM txn WHERE fingerprint = ? AND time BETWEEN ? AND ? LIMIT 1",
            arrayOf(fingerprint, a.toString(), b.toString()),
        ).use { it.moveToFirst() }
    }

    // ---------------------------------------------------------------- recurring

    fun recurring(): List<Recurring> =
        db.readableDatabase.query("recurring", null, null, null, null, null, "day, id").use { c ->
            buildList { while (c.moveToNext()) add(c.toRecurring()) }
        }

    /** New items first post on their next due date, never retroactively. */
    fun addRecurring(r: Recurring, today: LocalDate = LocalDate.now()) {
        val lastPosted = if (r.day >= today.dayOfMonth) YearMonth.from(today).minusMonths(1) else YearMonth.from(today)
        db.writableDatabase.insert("recurring", null, r.copy(lastPosted = lastPosted.toString()).values())
        postDueRecurring(today)
        changed()
    }

    fun updateRecurring(r: Recurring) {
        db.writableDatabase.update("recurring", r.values(), "id = ?", arrayOf(r.id.toString()))
        changed()
    }

    fun deleteRecurring(r: Recurring) {
        db.writableDatabase.delete("recurring", "id = ?", arrayOf(r.id.toString()))
        changed()
    }

    /** Posts every recurring item whose day has come since it last posted. Returns how many were added. */
    fun postDueRecurring(today: LocalDate = LocalDate.now()): Int {
        var added = 0
        val zone = ZoneId.systemDefault()
        val w = db.writableDatabase
        recurring().filter { it.active }.forEach { r ->
            var month = r.lastPosted?.let { runCatching { YearMonth.parse(it) }.getOrNull() }?.plusMonths(1)
                ?: YearMonth.from(today)
            var last: YearMonth? = null
            while (!month.isAfter(YearMonth.from(today))) {
                val due = month.atDay(r.day.coerceAtMost(month.lengthOfMonth()))
                if (due.isAfter(today)) break
                w.insert("txn", null, Txn(
                    amount = r.amount, kind = r.kind, categoryId = r.categoryId, note = r.name,
                    time = due.atTime(9, 0).atZone(zone).toInstant(), source = Source.RECURRING, recurringId = r.id,
                ).values())
                added++
                last = month
                month = month.plusMonths(1)
            }
            if (last != null) {
                w.update("recurring", ContentValues().apply { put("last_posted", last.toString()) }, "id = ?", arrayOf(r.id.toString()))
            }
        }
        if (added > 0) changed()
        return added
    }

    // ---------------------------------------------------------------- sample data and reset

    fun hasSample(): Boolean =
        db.readableDatabase.rawQuery("SELECT 1 FROM txn WHERE source = ? LIMIT 1", arrayOf(Source.SAMPLE.ordinal.toString()))
            .use { it.moveToFirst() }

    /** Adds two cycles of realistic sample spending, marked so it can be removed in one tap. */
    fun loadSample(today: LocalDate = LocalDate.now()) {
        ensureDefaults(settings.format.toMinor(20000.0))
        val cats = categories()
        fun cat(name: String) = cats.firstOrNull { it.name == name }?.id ?: cats.first().id
        val merchants = mapOf(
            "Food" to listOf("Carrefour", "Talabat", "Breadfast", "Starbucks", "Gourmet", "Koshary El Tahrir"),
            "Transport" to listOf("Uber", "Careem", "Metro", "Swvl"),
            "Shopping" to listOf("Amazon", "IKEA", "Noon", "Zara"),
            "Leisure" to listOf("Vox Cinemas", "Spotify", "Padel Club"),
            "Health" to listOf("Seif Pharmacy", "Gold's Gym"),
        )
        val fmt = settings.format
        val zone = ZoneId.systemDefault()
        val w = db.writableDatabase
        val (start, _) = Cycles.range(-1, settings.cycleStart, today)
        var d = start
        while (!d.isAfter(today)) {
            val rnd = Random(d.toEpochDay())
            if (d.dayOfMonth == settings.cycleStart) {
                w.insert("txn", null, Txn(amount = fmt.toMinor(30000.0), kind = Kind.INCOME, categoryId = null, note = "Salary",
                    time = d.atTime(9, 0).atZone(zone).toInstant(), source = Source.SAMPLE).values())
                w.insert("txn", null, Txn(amount = fmt.toMinor(6500.0), kind = Kind.EXPENSE, categoryId = cat("Bills"), note = "Rent",
                    time = d.atTime(10, 0).atZone(zone).toInstant(), source = Source.SAMPLE).values())
            }
            if (rnd.nextFloat() > 0.15f) {
                repeat(1 + rnd.nextInt(3)) {
                    val roll = rnd.nextFloat()
                    val (name, range) = when {
                        roll < 0.5f -> "Food" to (60.0..450.0)
                        roll < 0.78f -> "Transport" to (25.0..180.0)
                        roll < 0.88f -> "Shopping" to (200.0..1500.0)
                        roll < 0.96f -> "Leisure" to (100.0..600.0)
                        else -> "Health" to (80.0..400.0)
                    }
                    val amount = range.start + rnd.nextDouble() * (range.endInclusive - range.start)
                    val time = d.atTime(8 + rnd.nextInt(14), rnd.nextInt(60)).atZone(zone).toInstant()
                    if (time.isBefore(Instant.now())) {
                        val list = merchants.getValue(name)
                        w.insert("txn", null, Txn(amount = fmt.toMinor(amount), kind = Kind.EXPENSE, categoryId = cat(name),
                            note = list[rnd.nextInt(list.size)], time = time, source = Source.SAMPLE).values())
                    }
                }
            }
            d = d.plusDays(1)
        }
        changed()
    }

    fun clearSample() {
        db.writableDatabase.delete("txn", "source = ?", arrayOf(Source.SAMPLE.ordinal.toString()))
        changed()
    }

    fun wipe() {
        val w = db.writableDatabase
        w.delete("txn", null, null)
        w.delete("recurring", null, null)
        w.delete("category", null, null)
        settings.onboarded = false
        changed()
    }

    // ---------------------------------------------------------------- mapping

    private fun Cursor.str(col: String): String? = getColumnIndex(col).let { if (it < 0 || isNull(it)) null else getString(it) }
    private fun Cursor.long(col: String): Long? = getColumnIndex(col).let { if (it < 0 || isNull(it)) null else getLong(it) }
    private fun Cursor.int(col: String): Int = getColumnIndex(col).let { if (it < 0 || isNull(it)) 0 else getInt(it) }

    private fun Cursor.toCategory() = Category(
        id = long("id") ?: 0,
        name = str("name") ?: "",
        glyph = (str("glyph") ?: "?").firstOrNull() ?: '?',
        budget = long("budget") ?: 0,
        sort = int("sort"),
        archived = int("archived") == 1,
    )

    private fun Cursor.toTxn() = Txn(
        id = long("id") ?: 0,
        amount = long("amount") ?: 0,
        kind = Kind.entries.getOrElse(int("kind")) { Kind.EXPENSE },
        categoryId = long("category_id"),
        note = str("note") ?: "",
        time = Instant.ofEpochMilli(long("time") ?: 0),
        source = Source.entries.getOrElse(int("source")) { Source.MANUAL },
        review = int("review") == 1,
        recurringId = long("recurring_id"),
        fingerprint = str("fingerprint"),
    )

    private fun Cursor.toRecurring() = Recurring(
        id = long("id") ?: 0,
        name = str("name") ?: "",
        amount = long("amount") ?: 0,
        kind = Kind.entries.getOrElse(int("kind")) { Kind.EXPENSE },
        categoryId = long("category_id"),
        day = int("day").coerceIn(1, 31),
        lastPosted = str("last_posted"),
        active = int("active") == 1,
    )

    private fun Txn.values() = ContentValues().apply {
        put("amount", amount)
        put("kind", kind.ordinal)
        if (categoryId != null) put("category_id", categoryId) else putNull("category_id")
        put("note", note)
        put("time", time.toEpochMilli())
        put("source", source.ordinal)
        put("review", if (review) 1 else 0)
        if (recurringId != null) put("recurring_id", recurringId) else putNull("recurring_id")
        if (fingerprint != null) put("fingerprint", fingerprint) else putNull("fingerprint")
    }

    private fun Recurring.values() = ContentValues().apply {
        put("name", name)
        put("amount", amount)
        put("kind", kind.ordinal)
        if (categoryId != null) put("category_id", categoryId) else putNull("category_id")
        put("day", day)
        if (lastPosted != null) put("last_posted", lastPosted) else putNull("last_posted")
        put("active", if (active) 1 else 0)
    }

    companion object {
        @Volatile private var instance: MoneyRepo? = null

        fun get(context: Context): MoneyRepo =
            instance ?: synchronized(this) {
                instance ?: MoneyRepo(context.applicationContext).also { instance = it }
            }
    }
}
