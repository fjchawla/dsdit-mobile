package ae.gov.rta.shail.android

import ae.gov.rta.shail.ui.ShailApp
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** Launcher activity. Also receives the OIDC redirect (singleTask + VIEW intent filter on the redirect scheme). */
class MainActivity : ComponentActivity() {
    private val app get() = application as ShailApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        // The top app bar is always dark, so the status bar icons are always light.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        app.authBrowser.attach(this)
        handleRedirect(intent)
        // System back closes a screen pushed over a tab (Account › Language); otherwise it leaves the app as usual.
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!app.container.appViewModel.back()) {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            },
        )
        setContent {
            ShailApp(app.container) {
                runCatching { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRedirect(intent)
    }

    override fun onResume() {
        super.onResume()
        app.authBrowser.attach(this)
        app.authBrowser.onResumed()
        updateDeviceLanguage(resources.configuration)
    }

    /** `locale` is in configChanges, so a device or per-app (Android 13+) language change arrives here, not as a restart. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateDeviceLanguage(newConfig)
    }

    /** "Device language" follows the device in place (SHAIL-0010). */
    private fun updateDeviceLanguage(configuration: Configuration) {
        val locale = configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: return
        app.container.settings.updateDeviceLanguage(locale.toLanguageTag())
    }

    private fun handleRedirect(intent: Intent?) {
        val data = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW) app.authBrowser.onRedirect(data)
    }
}
