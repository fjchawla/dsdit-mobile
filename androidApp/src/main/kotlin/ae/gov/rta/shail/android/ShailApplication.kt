package ae.gov.rta.shail.android

import ae.gov.rta.shail.di.AppContainer
import ae.gov.rta.shail.platform.AndroidNetworkMonitor
import ae.gov.rta.shail.platform.SharedPreferencesStore
import android.app.Application
import java.util.Locale

/** Holds the single [AppContainer], so view models and the session survive activity recreation. */
class ShailApplication : Application() {
    val authBrowser by lazy { AndroidAuthBrowser() }

    val container: AppContainer by lazy {
        AppContainer(
            preferences = SharedPreferencesStore(this),
            authBrowser = authBrowser,
            networkMonitor = AndroidNetworkMonitor(this),
            deviceLanguageTag = Locale.getDefault().toLanguageTag(),
        )
    }
}
