package com.ironfrog.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ironfrog.tracker.data.Repository
import com.ironfrog.tracker.health.HealthManager
import com.ironfrog.tracker.ui.IronFrogApp
import com.ironfrog.tracker.ui.IronFrogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application
        val repo = (app as? IronFrogApplication)?.repo ?: Repository(applicationContext)
        val health = HealthManager(applicationContext)
        // Health Connect opens the app this way when you tap its privacy policy link.
        val showPrivacy = intent?.action == "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE" ||
            intent?.action == "android.intent.action.VIEW_PERMISSION_USAGE"
        setContent {
            IronFrogTheme {
                IronFrogApp(repo, health, showPrivacy)
            }
        }
    }
}
