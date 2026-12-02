package dev.yehia.nothing.money

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import dev.yehia.nothing.design.DotFont
import dev.yehia.nothing.design.drawDotText
import dev.yehia.nothing.design.resolveAccent
import java.util.Locale
import kotlin.math.roundToInt

/** 2x2 widget: today's spend in dot-matrix, the cycle meter, and a + to log a payment. */
class MoneyWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        MoneyRepo.get(context).postDueRecurring()
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, MoneyWidget::class.java)).forEach { update(context, manager, it) }
        }

        fun currentSummary(context: Context): Pair<CycleSummary, MoneyFormat> {
            val repo = MoneyRepo.get(context)
            val (start, end) = Cycles.range(0, repo.settings.cycleStart)
            val s = summarize(repo.transactions(start, end), repo.categories(), start, end)
            return s to repo.settings.format
        }

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val (s, fmt) = currentSummary(context)
            val views = RemoteViews(context.packageName, R.layout.widget_money)
            views.setImageViewBitmap(R.id.widget_image, render(context, s, fmt))
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MoneyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val add = PendingIntent.getActivity(
                context, 1,
                Intent(context, MoneyActivity::class.java).putExtra("sheet", "add")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            views.setOnClickPendingIntent(R.id.widget_add, add)
            manager.updateAppWidget(id, views)
        }

        fun render(context: Context, s: CycleSummary, fmt: MoneyFormat): Bitmap {
            val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val fg = if (night) Color.WHITE else Color.BLACK
            val accent = resolveAccent(context, MoneyRepo.get(context).settings.accent, night).toArgb()
            val size = 512
            val pad = 44f
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)

            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = ResourcesCompat.getFont(context, dev.yehia.nothing.design.R.font.geist_mono_medium)
                textSize = 27f
                letterSpacing = 0.08f
                color = ColorUtils.setAlphaComponent(fg, 160)
            }
            c.drawText("TODAY", pad, pad + 22f, label)

            // The + in the corner sits over a tappable area in the layout.
            val plus = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
            val cx = size - pad - 22f
            val cy = pad + 14f
            c.drawCircle(cx, cy, 30f, plus)
            val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = 5f; strokeCap = Paint.Cap.ROUND }
            c.drawLine(cx - 11f, cy, cx + 11f, cy, bar)
            c.drawLine(cx, cy - 11f, cx, cy + 11f, bar)

            val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg }
            val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(fg, 26) }
            val dot = fmt.dotWhole(s.todaySpent)
            val hero = if (fmt.symbol.isNotEmpty() && DotFont.supports(dot)) dot else fmt.wholeDigits(s.todaySpent)
            val pitch = minOf(24f, (size - 2 * pad) / DotFont.widthInCells(hero))
            c.drawDotText(hero, pad, 116f, pitch, on, off)

            if (s.hasBudget) {
                val segments = 24
                val width = size - 2 * pad
                val segW = width / (segments + (segments - 1) * 0.6f)
                val gap = segW * 0.6f
                val top = 336f
                val h = 40f
                val lit = (s.progress.coerceIn(0f, 1f) * segments).roundToInt()
                val paceIdx = (s.pace.coerceIn(0f, 1f) * segments).toInt().coerceAtMost(segments - 1)
                val seg = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until segments) {
                    seg.color = when {
                        i == paceIdx -> accent
                        s.progress > 1f -> accent
                        i < lit -> fg
                        else -> ColorUtils.setAlphaComponent(fg, 34)
                    }
                    val x = pad + i * (segW + gap)
                    val t = if (i == paceIdx) top - 10f else top
                    c.drawRoundRect(RectF(x, t, x + segW, top + h), segW / 2f, segW / 2f, seg)
                }
                val left = if (s.left >= 0) "${fmt.whole(s.left)} LEFT  ${s.daysLeft}D" else "${fmt.whole(-s.left)} OVER"
                c.drawText(left.uppercase(Locale.UK), pad, size - pad, label)
            } else {
                c.drawText("${fmt.whole(s.spent)} THIS CYCLE".uppercase(Locale.UK), pad, size - pad, label)
            }
            return bmp
        }
    }
}
