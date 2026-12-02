package dev.yehia.nothing.health

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.HealthConnectClient
import dev.yehia.nothing.design.ConceptScaffold
import dev.yehia.nothing.design.GlassSheet
import dev.yehia.nothing.design.LucentBackdrop
import dev.yehia.nothing.design.NGlyph
import dev.yehia.nothing.design.NavItem
import dev.yehia.nothing.design.NavPill
import dev.yehia.nothing.design.NothingTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

private val navItems = listOf(
    NavItem("Today", NGlyph.Today),
    NavItem("Sleep", NGlyph.Moon),
    NavItem("Heart", NGlyph.Heart),
    NavItem("Trends", NGlyph.Trends),
)

/** What the app knows about Health Connect right now. */
data class HcState(val status: Int, val granted: Set<String>, val checked: Boolean) {
    val available: Boolean get() = status == HealthConnectClient.SDK_AVAILABLE
    fun can(permission: String) = permission in granted
}

@Composable
fun HealthApp(
    settings: HealthSettings,
    gateway: HealthConnectGateway,
    resumeTick: Int,
    request: MutableState<String?>,
    onRequestPermissions: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var v by remember { mutableIntStateOf(0) }
    val accent = remember(v) { settings.accent }
    val sample = remember(v) { settings.sample }
    var hc by remember { mutableStateOf(HcState(gateway.status, emptySet(), checked = false)) }
    var snapshot by remember { mutableStateOf<HealthSnapshot?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    fun changed() {
        v++
        HealthWidget.refreshAll(context)
    }

    // Read on start, on every resume (permissions may have changed in Health Connect), and after writes.
    LaunchedEffect(resumeTick, sample, reload) {
        val now = LocalDateTime.now()
        val status = gateway.status
        val granted = gateway.granted()
        hc = HcState(status, granted, checked = true)
        val snap = when {
            sample -> HealthDemo.snapshot(now, settings.sampleWater(now.toLocalDate()))
            granted.isNotEmpty() -> gateway.snapshot(now, granted, settings)
            else -> null
        }
        snapshot = snap
        settings.cache(snap?.steps, now)
        HealthWidget.refreshAll(context)
    }

    fun logWater(add: Boolean) {
        val ml = settings.glassMl
        snapshot = snapshot?.let { it.copy(waterMl = (it.waterMl + if (add) ml else -ml).coerceAtLeast(0)) }
        scope.launch {
            val today = LocalDate.now()
            when {
                settings.sample -> settings.setSampleWater(today, settings.sampleWater(today) + if (add) ml else -ml)
                add -> gateway.addWater(ml, hc.granted, settings)
                else -> gateway.removeWater(ml, hc.granted, settings)
            }
            if (!settings.sample) reload++
        }
    }

    NothingTheme(accentMode = accent) {
        val snap = snapshot
        when {
            !sample && !hc.checked -> Box(Modifier.fillMaxSize()) { LucentBackdrop() }
            !sample && hc.granted.isEmpty() -> ConnectScreen(
                status = hc.status,
                onConnect = onRequestPermissions,
                onManage = { openHealthConnect(context) },
                onSample = {
                    settings.sample = true
                    changed()
                },
            )
            snap == null -> Box(Modifier.fillMaxSize()) { LucentBackdrop() }
            else -> HealthMain(
                s = snap,
                hc = hc,
                settings = settings,
                v = v,
                request = request,
                canRemoveWater = if (snap.sample) snap.waterMl > 0 else gateway.canRemoveWater(settings),
                onWater = { logWater(it) },
                onChanged = { changed() },
                onRequestPermissions = onRequestPermissions,
            )
        }
    }
}

@Composable
private fun HealthMain(
    s: HealthSnapshot,
    hc: HcState,
    settings: HealthSettings,
    v: Int,
    request: MutableState<String?>,
    canRemoveWater: Boolean,
    onWater: (Boolean) -> Unit,
    onChanged: () -> Unit,
    onRequestPermissions: () -> Unit,
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val stepGoal = remember(v) { settings.stepGoal }
    val waterGoal = remember(v) { settings.waterGoal }
    val glassMl = remember(v) { settings.glassMl }

    // Requests from shortcuts and CI: settings, or a tab number.
    val pending = request.value
    LaunchedEffect(pending) {
        when (pending) {
            null -> Unit
            "settings" -> settingsOpen = true
            "0", "1", "2", "3" -> tab = pending.toInt()
        }
        request.value = null
    }

    // Sample mode shows everything; otherwise each section checks its own permission.
    val access = Access(
        steps = s.sample || hc.can(HealthConnectGateway.READ_STEPS),
        heart = s.sample || hc.can(HealthConnectGateway.READ_HEART) || hc.can(HealthConnectGateway.READ_RESTING),
        sleep = s.sample || hc.can(HealthConnectGateway.READ_SLEEP),
        waterSync = s.sample || hc.can(HealthConnectGateway.WRITE_HYDRATION),
    )

    ConceptScaffold(
        nav = { NavPill(navItems, tab, { tab = it }, Modifier.weight(1f)) },
        overlay = {
            GlassSheet(visible = settingsOpen, onDismiss = { settingsOpen = false }) {
                SettingsSheet(
                    s = s,
                    hc = hc,
                    settings = settings,
                    v = v,
                    onChanged = onChanged,
                    onRequestPermissions = onRequestPermissions,
                    onManage = { openHealthConnect(context) },
                    onPrivacy = { context.startActivity(Intent(context, PrivacyActivity::class.java)) },
                )
            }
        },
    ) {
        Crossfade(targetState = tab, label = "tab") { t ->
            when (t) {
                0 -> TodayScreen(
                    s = s,
                    access = access,
                    stepGoal = stepGoal,
                    waterGoal = waterGoal,
                    glassMl = glassMl,
                    canRemoveWater = canRemoveWater,
                    onWater = onWater,
                    onSettings = { settingsOpen = true },
                    onOpen = { tab = it },
                    onAllow = onRequestPermissions,
                )
                1 -> SleepScreen(s, access, onAllow = onRequestPermissions)
                2 -> HeartScreen(s, access, onAllow = onRequestPermissions)
                else -> TrendsScreen(s, access, stepGoal, onAllow = onRequestPermissions)
            }
        }
    }
}

/** Which sections have permission to show data. */
data class Access(val steps: Boolean, val heart: Boolean, val sleep: Boolean, val waterSync: Boolean)

/** Opens Health's own page in Health Connect where possible, else Health Connect's home. */
fun openHealthConnect(context: Context) {
    val perApp = Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS")
        .putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val home = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = Build.VERSION.SDK_INT >= 34 && runCatching { context.startActivity(perApp) }.isSuccess
    if (!opened) runCatching { context.startActivity(home) }
}
