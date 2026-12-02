package dev.yehia.nothing.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import dev.yehia.nothing.design.AboutNote
import dev.yehia.nothing.design.Chip
import dev.yehia.nothing.design.DotText
import dev.yehia.nothing.design.Fmt
import dev.yehia.nothing.design.Hairline
import dev.yehia.nothing.design.Label
import dev.yehia.nothing.design.LookSettings
import dev.yehia.nothing.design.LucentBackdrop
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NIcon
import dev.yehia.nothing.design.NText
import dev.yehia.nothing.design.NothingTheme
import dev.yehia.nothing.design.PillButton
import dev.yehia.nothing.design.Segmented
import dev.yehia.nothing.design.SettingRow
import dev.yehia.nothing.design.Stepper
import dev.yehia.nothing.design.Toggle
import dev.yehia.nothing.design.pressable

private val glassSizes = listOf(200, 250, 330)

/** Readable names for permissions, in the order they are listed. */
private fun permissionNames(perms: Set<String>): List<String> {
    val g = HealthConnectGateway
    return listOf(
        g.READ_STEPS to "steps",
        g.READ_DISTANCE to "distance",
        g.READ_ACTIVE_ENERGY to "energy",
        g.READ_TOTAL_ENERGY to "energy",
        g.READ_EXERCISE to "exercise",
        g.READ_HEART to "heart rate",
        g.READ_RESTING to "resting heart rate",
        g.READ_SLEEP to "sleep",
        g.READ_HYDRATION to "water",
        g.WRITE_HYDRATION to "logging water",
    ).filter { it.first in perms }.map { it.second }.distinct()
}

private fun joinNames(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
}

@Composable
fun ColumnScope.SettingsSheet(
    s: HealthSnapshot,
    hc: HcState,
    settings: HealthSettings,
    v: Int,
    onChanged: () -> Unit,
    onRequestPermissions: () -> Unit,
    onManage: () -> Unit,
    onPrivacy: () -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    // v changes after every edit, so these plain reads stay current.
    val stepGoal = settings.stepGoal
    val waterGoal = settings.waterGoal
    val glassMl = settings.glassMl
    val sample = settings.sample

    LookSettings("Health", settings.accent) {
        settings.accent = it
        onChanged()
    }
    Hairline()
    Label("Goals")
    SettingRow("Daily steps", subtitle = "Fills the ring and the trend heatmap") {
        Stepper(
            Fmt.int(stepGoal),
            {
                settings.stepGoal = stepGoal - 500
                onChanged()
            },
            {
                settings.stepGoal = stepGoal + 500
                onChanged()
            },
        )
    }
    SettingRow("Water", subtitle = "Glasses a day") {
        Stepper(
            waterGoal.toString(),
            {
                settings.waterGoal = waterGoal - 1
                onChanged()
            },
            {
                settings.waterGoal = waterGoal + 1
                onChanged()
            },
        )
    }
    SettingRow("Glass size", subtitle = "How much one tap logs")
    Segmented(
        glassSizes.map { "$it ml" },
        glassSizes.indexOf(glassMl).coerceAtLeast(0),
        {
            settings.glassMl = glassSizes[it]
            onChanged()
        },
        Modifier.fillMaxWidth(),
    )
    Hairline()
    Label("Health Connect")
    val missing = HealthConnectGateway.ALL - hc.granted
    SettingRow(
        "Access",
        subtitle = when {
            !hc.available -> "Health Connect isn't set up on this phone"
            missing.isEmpty() -> "Everything Health can use is allowed"
            hc.granted.isEmpty() -> "Nothing allowed yet"
            else -> "Not allowed: " + joinNames(permissionNames(missing))
        },
    ) {
        if (hc.available && missing.isNotEmpty()) Chip("Allow", true, onRequestPermissions)
    }
    if (hc.available) {
        SettingRow("Open Health Connect", subtitle = "Change access, sources and stored data", onClick = onManage) {
            NIcon(NGlyph.ChevronRight, size = 20.dp, color = p.text2)
        }
    }
    SettingRow(
        "Sources today",
        subtitle = when {
            s.sample -> "Sample data"
            s.sources.isEmpty() -> "No app has shared activity or sleep with Health Connect today"
            else -> joinNames(s.sources)
        },
    )
    SettingRow("Privacy", subtitle = "What Health reads and why", onClick = onPrivacy) {
        NIcon(NGlyph.ChevronRight, size = 20.dp, color = p.text2)
    }
    Hairline()
    Label("Demo")
    SettingRow(
        "Sample data",
        subtitle = if (sample) "On. Made-up numbers fill every screen" else "Made-up numbers for demos. Health Connect is not touched",
    ) {
        Toggle(sample, {
            settings.sample = it
            onChanged()
        })
    }
    NText(
        "Water you log in sample mode stays in sample mode.",
        t.bodySmall,
        color = p.text3,
    )
    Hairline()
    AboutNote("Health")
}

// ------------------------------------------------------------------ connect

@Composable
fun ConnectScreen(
    status: Int,
    onConnect: () -> Unit,
    onManage: () -> Unit,
    onSample: () -> Unit,
) {
    val p = NothingTheme.palette
    val t = NothingTheme.type
    Box(Modifier.fillMaxSize()) {
        LucentBackdrop()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            DotText("HEALTH", pitch = 7.dp, offColor = p.dotOff.copy(alpha = p.dotOff.alpha * 0.6f))
            NText(
                "Steps, sleep, heart and water from Health Connect, on one calm screen. " +
                    "Health only reads what you allow, and nothing leaves your phone.",
                t.body,
                color = p.text2,
            )
            Hairline()
            Label("What Health reads")
            SettingRow("Activity", subtitle = "Steps, distance, energy and exercise") {
                NIcon(NGlyph.Today, size = 20.dp, color = p.text2)
            }
            SettingRow("Heart", subtitle = "Heart rate and resting heart rate") {
                NIcon(NGlyph.Heart, size = 20.dp, color = p.text2)
            }
            SettingRow("Sleep", subtitle = "Sessions and stages from your watch or sleep app") {
                NIcon(NGlyph.Moon, size = 20.dp, color = p.text2)
            }
            SettingRow("Water", subtitle = "Reads your glasses and logs new ones") {
                NIcon(NGlyph.Drop, size = 20.dp, color = p.text2)
            }
            NText(
                "You can allow some and skip others. Health shows what it has and leaves the rest empty.",
                t.bodySmall,
                color = p.text3,
            )
            when (status) {
                HealthConnectClient.SDK_AVAILABLE -> {
                    PillButton("Connect Health Connect", onConnect, Modifier.fillMaxWidth(), accent = true)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Label("Already declined? Open Health Connect", Modifier.pressable(onClick = onManage).padding(10.dp), color = p.text2)
                    }
                }
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                    NText("Health Connect needs to be installed or updated first.", t.bodySmall, color = p.text2)
                    PillButton("Get Health Connect", onConnect, Modifier.fillMaxWidth(), accent = true)
                }
                else -> NText(
                    "Health Connect isn't available on this phone, so there is nothing to read. Sample data still works.",
                    t.bodySmall,
                    color = p.text2,
                )
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Label("Explore with sample data instead", Modifier.pressable(onClick = onSample).padding(10.dp), color = p.text2)
            }
            AboutNote("Health")
        }
    }
}
