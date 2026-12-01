package dev.yehia.nothing.health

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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 2x2 home screen widget: a Glyph-style ring of dots around today's step count. */
class HealthWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, HealthWidget::class.java)).forEach {
                update(context, manager, it)
            }
        }

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val s = HealthDemo.summary(LocalDateTime.now())
            val views = RemoteViews(context.packageName, R.layout.widget_health)
            views.setImageViewBitmap(R.id.widget_image, render(context, s.steps, s.goal))
            val intent = Intent(context, HealthActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pi = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pi)
            manager.updateAppWidget(id, views)
        }

        fun render(context: Context, steps: Int, goal: Int): Bitmap {
            val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val fg = if (night) Color.WHITE else Color.BLACK
            val accent = resolveAccent(context, HealthStore(context).accent, night).toArgb()
            val size = 512
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)

            val dots = 48
            val dotR = 8f
            val radius = size / 2f - 52f
            val lit = ((steps.toFloat() / goal).coerceIn(0f, 1f) * dots).roundToInt()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0 until dots) {
                val a = (-90.0 + 360.0 * i / dots) * PI / 180.0
                paint.color = when {
                    steps >= goal -> fg
                    i == lit - 1 -> accent
                    i < lit -> fg
                    else -> ColorUtils.setAlphaComponent(fg, 34)
                }
                c.drawCircle(size / 2f + radius * cos(a).toFloat(), size / 2f + radius * sin(a).toFloat(), dotR, paint)
            }

            val text = Fmt.int(steps)
            val pitch = minOf(12f, 260f / DotFont.widthInCells(text))
            val w = DotFont.widthInCells(text) * pitch
            val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fg }
            c.drawDotText(text, (size - w) / 2f, size / 2f - pitch * 3.5f - 14f, pitch, on)

            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = ResourcesCompat.getFont(context, dev.yehia.nothing.design.R.font.geist_mono_medium)
                textSize = 25f
                letterSpacing = 0.08f
                textAlign = Paint.Align.CENTER
                color = ColorUtils.setAlphaComponent(fg, 150)
            }
            c.drawText("STEPS", size / 2f, size / 2f + pitch * 3.5f + 34f, label)
            return bmp
        }
    }
}
