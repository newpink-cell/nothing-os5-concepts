package dev.yehia.nothing.money

import android.app.Notification
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import java.security.MessageDigest
import java.time.Instant
import java.util.Locale

data class ParsedPayment(
    val amount: Double,
    val currency: String?,
    val kind: Kind,
    val merchant: String?,
)

/**
 * Reads amounts out of bank, wallet and SMS notifications. Deliberately conservative: it needs
 * a currency next to the number and a debit or credit word, and it ignores one-time codes,
 * balances and limits.
 */
object PaymentParser {
    private val currencyTokens = linkedMapOf(
        "EGP" to "EGP", "LE" to "EGP", "L.E." to "EGP", "L.E" to "EGP", "E£" to "EGP", "ج.م" to "EGP", "جنيه" to "EGP",
        "USD" to "USD", "US$" to "USD", "$" to "USD", "GBP" to "GBP", "£" to "GBP", "EUR" to "EUR", "€" to "EUR",
        "SAR" to "SAR", "AED" to "AED", "KWD" to "KWD", "QAR" to "QAR", "MAD" to "MAD", "TRY" to "TRY", "INR" to "INR",
        "ريال" to "SAR", "درهم" to "AED",
    )

    private val tokenPattern = currencyTokens.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
    private const val NUMBER = "([0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"
    private val before = Regex("(?i)($tokenPattern)\\s?$NUMBER")
    private val after = Regex("(?i)$NUMBER\\s?($tokenPattern)(?![A-Za-z])")

    private val debitWords = listOf(
        "charged", "spent", "purchase", "paid", "payment", "debited", "deducted", "withdrawn", "withdrawal",
        "sent", "transferred", "transfer to", "pos ", "was used", "خصم", "سحب", "شراء", "دفع", "تحويل",
    )
    private val creditWords = listOf(
        "received", "credited", "deposited", "deposit", "refund", "salary", "added to your", "إيداع", "استلام", "تم إضافة",
    )
    private val skipWords = listOf("otp", "one-time", "one time", "verification code", "passcode", "password", "رمز", "كود")
    private val balanceWords = listOf("balance", "bal.", "bal ", "available", "limit", "رصيد", "الحد")

    private val merchantRegex = Regex(
        "(?i)(?:\\bat\\b|\\bto\\b|\\bfrom\\b|@|لدى|في)\\s+([A-Za-z0-9&'.\\- ]{2,40}?)(?=\\s+(?:on|at|using|via|with|for|ref|card|in)\\b|[.,;:\\n(]|$)",
    )

    fun normalizeDigits(s: String): String = buildString {
        s.forEach { ch ->
            append(
                when (ch) {
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    '٫' -> '.'
                    '٬' -> ','
                    else -> ch
                },
            )
        }
    }

    fun parse(raw: String): ParsedPayment? {
        val text = normalizeDigits(raw).replace(' ', ' ')
        val lower = text.lowercase(Locale.ROOT)
        if (skipWords.any { lower.contains(it) }) return null
        val debit = debitWords.any { lower.contains(it) }
        val credit = creditWords.any { lower.contains(it) }
        if (!debit && !credit) return null

        data class Hit(val start: Int, val amount: Double, val currency: String)
        val hits = buildList {
            before.findAll(text).forEach { m ->
                val cur = currencyTokens[m.groupValues[1].uppercase(Locale.ROOT)] ?: currencyTokens[m.groupValues[1]]
                val v = m.groupValues[2].replace(",", "").toDoubleOrNull()
                if (cur != null && v != null) add(Hit(m.range.first, v, cur))
            }
            after.findAll(text).forEach { m ->
                val cur = currencyTokens[m.groupValues[2].uppercase(Locale.ROOT)] ?: currencyTokens[m.groupValues[2]]
                val v = m.groupValues[1].replace(",", "").toDoubleOrNull()
                if (cur != null && v != null) add(Hit(m.range.first, v, cur))
            }
        }.sortedBy { it.start }

        val pick = hits.firstOrNull { h ->
            val window = lower.substring((h.start - 24).coerceAtLeast(0), h.start)
            balanceWords.none { window.contains(it) } && h.amount > 0
        } ?: return null

        val kind = when {
            debit && !credit -> Kind.EXPENSE
            credit && !debit -> Kind.INCOME
            // Both kinds of words: whichever appears first decides.
            else -> {
                val d = debitWords.mapNotNull { w -> lower.indexOf(w).takeIf { it >= 0 } }.minOrNull() ?: Int.MAX_VALUE
                val c = creditWords.mapNotNull { w -> lower.indexOf(w).takeIf { it >= 0 } }.minOrNull() ?: Int.MAX_VALUE
                if (d <= c) Kind.EXPENSE else Kind.INCOME
            }
        }
        val merchant = merchantRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.')
            ?.takeIf { it.length >= 2 && it.any(Char::isLetter) }
        return ParsedPayment(pick.amount, pick.currency, kind, merchant)
    }

    private val categoryHints = listOf(
        "Food" to listOf("carrefour", "spinneys", "talabat", "breadfast", "elmenus", "mcdonald", "kfc", "starbucks", "cafe", "coffee",
            "restaurant", "bakery", "market", "grocery", "hyper", "oscar", "metro market", "seoudi", "kazyon"),
        "Transport" to listOf("uber", "careem", "swvl", "indriver", "didi", "metro", "fuel", "petrol", "total", "shell", "mobil", "parking"),
        "Bills" to listOf("vodafone", "orange", "etisalat", "we ", "telecom", "electric", "water", "gas", "internet", "netflix", "shahid", "rent"),
        "Shopping" to listOf("amazon", "noon", "jumia", "zara", "h&m", "ikea", "mall", "store", "shop"),
        "Leisure" to listOf("cinema", "vox", "spotify", "anghami", "playstation", "steam", "club", "ticket"),
        "Health" to listOf("pharmacy", "seif", "el ezaby", "clinic", "hospital", "lab", "gym"),
    )

    fun guessCategory(merchant: String?, text: String, categories: List<Category>): Long? {
        val hay = ((merchant ?: "") + " " + text).lowercase(Locale.ROOT)
        val name = categoryHints.firstOrNull { (_, words) -> words.any { hay.contains(it) } }?.first
        return categories.firstOrNull { it.name.equals(name, true) }?.id
    }

    fun fingerprint(amountMinor: Long, kind: Kind, merchant: String?): String {
        val key = "$amountMinor|$kind|${merchant?.lowercase(Locale.ROOT)?.filter { it.isLetterOrDigit() } ?: ""}"
        return MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)
    }
}

/** Logs payments from notifications when the user has turned capture on and granted access. */
class PaymentListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val repo = MoneyRepo.get(applicationContext)
        val settings = repo.settings
        if (!settings.captureEnabled || !settings.onboarded) return
        if (sbn.packageName == packageName || sbn.isOngoing) return
        if (sbn.packageName in settings.blockedApps) return

        val extras = sbn.notification.extras
        val parts = listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT),
        ) + (extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.toList() ?: emptyList())
        val text = parts.joinToString(" \n").take(1000)
        if (text.isBlank()) return

        val parsed = PaymentParser.parse(text) ?: return
        val fmt = settings.format
        val foreign = parsed.currency != null && parsed.currency != settings.currency
        val amount = fmt.toMinor(parsed.amount)
        val label = appLabel(sbn.packageName)
        val merchant = parsed.merchant ?: label
        val fp = PaymentParser.fingerprint(amount, parsed.kind, parsed.merchant)
        val now = Instant.ofEpochMilli(sbn.postTime)
        if (repo.isDuplicate(fp, now)) return

        val categoryId = if (parsed.kind == Kind.EXPENSE) {
            PaymentParser.guessCategory(parsed.merchant, text, repo.categories()) ?: repo.otherCategoryId()
        } else {
            null
        }
        val note = if (foreign) "$merchant (${parsed.currency} ${parsed.amount})" else merchant
        repo.addTxn(
            Txn(
                amount = amount, kind = parsed.kind, categoryId = categoryId, note = note, time = now,
                source = Source.NOTIFICATION, review = foreign, fingerprint = fp,
            ),
        )
        settings.seenApps = settings.seenApps.filterNot { it.startsWith(sbn.packageName + "|") }.toSet() +
            "${sbn.packageName}|$label"
    }

    private fun appLabel(pkg: String): String = runCatching {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, PackageManager.GET_META_DATA)).toString()
    }.getOrDefault(pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() })

    companion object {
        fun hasAccess(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
}
