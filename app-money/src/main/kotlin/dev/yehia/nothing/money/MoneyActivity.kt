package dev.yehia.nothing.money

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MoneyActivity : ComponentActivity() {
    private val request = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repo = MoneyRepo.get(applicationContext)
        // CI screenshots skip onboarding with sample data in Egyptian pounds.
        if (intent.getBooleanExtra("sample", false) && !repo.settings.onboarded) {
            repo.settings.currency = "EGP"
            repo.loadSample()
            repo.settings.onboarded = true
        }
        repo.postDueRecurring()
        request.value = requestFrom(intent)
        setContent { MoneyApp(repo, request) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        request.value = requestFrom(intent)
    }

    override fun onResume() {
        super.onResume()
        MoneyRepo.get(applicationContext).postDueRecurring()
    }

    override fun onStop() {
        super.onStop()
        MoneyWidget.refreshAll(applicationContext)
    }

    /** Extras: sheet = add | settings, or tab = 0..2 (used by the widget, shortcuts and CI screenshots). */
    private fun requestFrom(intent: Intent?): String? {
        if (intent == null) return null
        intent.getStringExtra("sheet")?.let { return it }
        if (intent.hasExtra("tab")) return intent.getIntExtra("tab", 0).toString()
        if (intent.action == ACTION_ADD) return "add"
        return null
    }

    companion object {
        const val ACTION_ADD = "dev.yehiaseyam.concept.money.ADD"
    }
}

/** Writes every entry to a CSV in the cache and opens the share sheet. */
object CsvExport {
    private val dateFmt = DateTimeFormatter.ISO_LOCAL_DATE
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    private fun esc(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    fun share(context: Context, repo: MoneyRepo) {
        val fmt = repo.settings.format
        val cats = repo.categories(includeArchived = true).associateBy { it.id }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "money-${LocalDate.now()}.csv")
        val zone = ZoneId.systemDefault()
        file.bufferedWriter().use { w ->
            w.write("date,time,type,category,note,amount,currency,source\n")
            repo.allTransactions().forEach { t ->
                val z = t.time.atZone(zone)
                val amount = BigDecimal.valueOf(t.amount).movePointLeft(fmt.decimals).toPlainString()
                w.write(
                    listOf(
                        z.toLocalDate().format(dateFmt),
                        z.toLocalTime().format(timeFmt),
                        if (t.kind == Kind.INCOME) "income" else "spending",
                        t.categoryId?.let { cats[it] }?.name ?: "",
                        t.note,
                        amount,
                        fmt.code,
                        t.source.name.lowercase(),
                    ).joinToString(",") { esc(it) } + "\n",
                )
            }
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Export Money").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
