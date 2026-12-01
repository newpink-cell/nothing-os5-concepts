package dev.yehia.nothing.money

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MoneyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = MoneyStore(applicationContext)
        // Extras let CI open a specific screen for screenshots: tab = 0..2, sheet = add | settings | widget.
        val tab = intent.getIntExtra("tab", 0)
        val sheet = intent.getStringExtra("sheet")
        setContent { MoneyApp(store, tab, sheet) }
    }

    override fun onStop() {
        super.onStop()
        MoneyWidget.refreshAll(applicationContext)
    }
}
