package dev.yehia.nothing.health

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController

class HealthActivity : ComponentActivity() {
    private val request = mutableStateOf<String?>(null)
    private val resumeTick = mutableIntStateOf(0)
    private lateinit var gateway: HealthConnectGateway
    private lateinit var permissions: ActivityResultLauncher<Set<String>>

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settings = HealthSettings(applicationContext)
        gateway = HealthConnectGateway(applicationContext)
        permissions = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
            resumeTick.intValue++
        }
        // CI screenshots run on an emulator without Health Connect data, so they ask for sample mode.
        if (intent.getBooleanExtra("sample", false)) settings.sample = true
        request.value = requestFrom(intent)
        setContent {
            HealthApp(
                settings = settings,
                gateway = gateway,
                resumeTick = resumeTick.intValue,
                request = request,
                onRequestPermissions = { askHealthConnect() },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("sample", false)) HealthSettings(applicationContext).sample = true
        request.value = requestFrom(intent)
        resumeTick.intValue++
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }

    override fun onStop() {
        super.onStop()
        HealthWidget.refreshAll(applicationContext)
    }

    private fun askHealthConnect() {
        when (gateway.status) {
            HealthConnectClient.SDK_AVAILABLE -> runCatching { permissions.launch(HealthConnectGateway.ALL) }
                .onFailure { openHealthConnect(this) }
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> openStore()
            else -> Unit
        }
    }

    private fun openStore() {
        val pkg = "com.google.android.apps.healthdata"
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg&url=healthconnect%3A%2F%2Fonboarding"))
            .setPackage("com.android.vending")
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
        if (runCatching { startActivity(market) }.isFailure) runCatching { startActivity(web) }
    }

    /** Extras: sheet = settings, or tab = 0..3 (used by shortcuts and CI screenshots). */
    private fun requestFrom(intent: Intent?): String? {
        if (intent == null) return null
        intent.getStringExtra("sheet")?.let { return it }
        if (intent.hasExtra("tab")) return intent.getIntExtra("tab", 0).toString()
        return null
    }
}
