package dev.yehia.nothing.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class HealthActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = HealthStore(applicationContext)
        // Extras let CI open a specific screen for screenshots: tab = 0..3, sheet = settings | widget.
        val tab = intent.getIntExtra("tab", 0)
        val sheet = intent.getStringExtra("sheet")
        setContent { HealthApp(store, tab, sheet) }
    }

    override fun onStop() {
        super.onStop()
        HealthWidget.refreshAll(applicationContext)
    }
}
