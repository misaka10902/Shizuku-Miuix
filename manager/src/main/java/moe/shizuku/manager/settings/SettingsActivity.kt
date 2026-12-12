package moe.shizuku.manager.settings

import android.graphics.Color
import android.os.Bundle
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ui.ShizukuTheme

class SettingsActivity : AppActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        setContentView(
            ComposeView(this).apply {
                setContent {
                    ShizukuTheme {
                        SettingsScreen(activity = this@SettingsActivity, onBack = { finish() })
                    }
                }
            },
        )
    }
}
