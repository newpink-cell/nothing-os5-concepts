package dev.yehia.nothing.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.yehia.nothing.design.AboutNote
import dev.yehia.nothing.design.CardHeader
import dev.yehia.nothing.design.CircleButton
import dev.yehia.nothing.design.LucentBackdrop
import dev.yehia.nothing.design.LucentCardColumn
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NText
import dev.yehia.nothing.design.NothingTheme
import dev.yehia.nothing.design.ScreenColumn
import dev.yehia.nothing.design.ScreenHeader

/**
 * Health Connect opens this when someone taps "Privacy policy" or "Why this app needs access"
 * on Health's permission screens. It is also reachable from Settings in the app.
 */
class PrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settings = HealthSettings(applicationContext)
        setContent {
            NothingTheme(accentMode = settings.accent) {
                Box(Modifier.fillMaxSize()) {
                    LucentBackdrop()
                    PrivacyContent(onClose = { finish() })
                }
            }
        }
    }
}

@Composable
private fun PrivacyContent(onClose: () -> Unit) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    ScreenColumn {
        ScreenHeader("Privacy", "Health", trailing = { CircleButton(NGlyph.Close, onClose) })
        listOf(
            "What it reads" to "Steps, distance, energy, exercise, heart rate, resting heart rate, sleep and water, " +
                "only the types you allow in Health Connect. Health reads today, last night and up to 12 weeks back for trends.",
            "What it writes" to "Water. When you tap a glass, Health adds one entry to Health Connect. " +
                "Taking a glass back deletes only an entry Health wrote that day.",
            "Where it goes" to "Nowhere. Health has no account, no servers and no internet permission. " +
                "Everything is read on this phone and shown on this phone.",
            "What it keeps" to "Your goals, your look settings and today's step count for the home screen widget. " +
                "Uninstalling Health removes them. Data in Health Connect stays there until you delete it.",
            "How to change it" to "Open Health Connect from Settings in the app, or from your phone's settings, " +
                "and turn any data type on or off at any time.",
        ).forEach { (title, body) ->
            LucentCardColumn {
                CardHeader(title)
                NText(body, t.body, color = p.text2)
            }
        }
        AboutNote("Health")
    }
}
