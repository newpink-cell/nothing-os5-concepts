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
import dev.yehia.nothing.design.Fmt
import dev.yehia.nothing.design.drawDotText
import dev.yehia.nothing.design.resolveAccent
import java.time.LocalDateTime
import kotlin.math.roundToInt

/** 2x2 home screen widget: today's spend in dot-matrix plus the cycle meter. */
class MoneyWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, MoneyWidget::class.java)).forEach {
                update(context, manager, it)
            }
        }

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val store = MoneyStore(context)
            val now = LocalDateTime.now()
            val summary = summarize(store.all(now), now.toLocalDate())
            val views = RemoteViews(context.packageName, R.layout.widget_money)
            views.setImageViewBitmap(R.id.widget_image, render(context, summary))
            val intent = Intent(context, MoneyActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pi = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(id, views)
        }

        fun render(context: Context, s: MoneySummary): Bitmap {
            val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val fg = if (night) Color.WHITE else Color.BLACK
            val accent = resolveAccent(context, MoneyStore(context).accent, night).toArgb()
            val size = 512
            val pad = 44f
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)

            val mono = ResourcesCompat.getFont(context, dev.yehia.nothing.design.R.font.geist_mono_medium)
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = mono
                textSize = 27f
                letterSpacing = 0.08f
                color = ColorUtils.setAlphaComponent(fg, 160)
            }
            c.drawText("TODAY", pad, pad + 22f, label)
            c.drawCircle(size - pad - 8f, pad + 12f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

            val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg }
            val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ColorUtils.setAlphaComponent(fg, 26) }
            val hero = "£" + Fmt.int(s.todaySpent.roundToInt())
            val pitch = minOf(24f, (size - 2 * pad) / DotFont.widthInCells(hero))
            c.drawDotText(hero, pad, 116f, pitch, on, off)

            // Cycle meter with a pace marker.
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
            c.drawText("${Fmt.pounds(s.left)} LEFT  ${s.daysLeft}D", pad, size - pad, label)
            return bmp
        }
    }
}
