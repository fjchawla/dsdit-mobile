package ae.gov.rta.shail.ui

import ae.gov.rta.shail.di.AppContainer
import ae.gov.rta.shail.platform.IosNetworkMonitor
import ae.gov.rta.shail.platform.UserDefaultsStore
import ae.gov.rta.shail.platform.iosDeviceLanguageTag
import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIViewController

private val container: AppContainer by lazy {
    AppContainer(
        preferences = UserDefaultsStore(),
        authBrowser = IosAuthBrowser(),
        networkMonitor = IosNetworkMonitor(),
        deviceLanguageTag = iosDeviceLanguageTag(),
    )
}

/** Entry point used by iosApp/iosApp/ContentView.swift. */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController {
    // iOS restarts the app when the device or per-app language changes; re-read it whenever the view is created.
    container.settings.updateDeviceLanguage(iosDeviceLanguageTag())
    return ComposeUIViewController {
        ShailApp(container) {
            NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let {
                UIApplication.sharedApplication.openURL(it, options = emptyMap<Any?, Any>(), completionHandler = null)
            }
        }
    }
}
