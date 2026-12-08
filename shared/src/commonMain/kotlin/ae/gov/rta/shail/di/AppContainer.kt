package ae.gov.rta.shail.di

import ae.gov.rta.shail.auth.AuthBrowser
import ae.gov.rta.shail.auth.AuthService
import ae.gov.rta.shail.auth.MockAuthService
import ae.gov.rta.shail.auth.OidcAuthService
import ae.gov.rta.shail.auth.SessionStore
import ae.gov.rta.shail.config.AppConfig
import ae.gov.rta.shail.network.BffClient
import ae.gov.rta.shail.network.MockBff
import ae.gov.rta.shail.network.createHttpClient
import ae.gov.rta.shail.network.platformHttpEngine
import ae.gov.rta.shail.platform.NetworkMonitor
import ae.gov.rta.shail.platform.appPlatform
import ae.gov.rta.shail.presentation.AppViewModel
import ae.gov.rta.shail.presentation.HomeViewModel
import ae.gov.rta.shail.presentation.LanguageViewModel
import ae.gov.rta.shail.settings.PreferencesStore
import ae.gov.rta.shail.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Wires the app. One instance per process (held by the Android Application / the iOS view controller),
 * so the view models survive configuration changes.
 */
class AppContainer(
    val config: AppConfig = AppConfig.fromBuild(),
    preferences: PreferencesStore,
    authBrowser: AuthBrowser,
    networkMonitor: NetworkMonitor,
    deviceLanguageTag: String,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val settings = SettingsRepository(preferences, deviceLanguageTag)
    val sessionStore = SessionStore()

    private val bffHttpClient = createHttpClient(
        if (config.useMockBff) MockBff.engine({ config.mockScenario }, profile = { config.mockProfile }) else platformHttpEngine(),
    )

    private val authService: AuthService = if (config.useMockBff) {
        MockAuthService()
    } else {
        // ui_locales: Keycloak shows its sign-in pages in the app language (realm i18n en/ar, SHAIL-0004).
        OidcAuthService(config.oidc, createHttpClient(platformHttpEngine()), authBrowser, uiLocales = { settings.language.value.tag })
    }

    val bffClient = BffClient(
        httpClient = bffHttpClient,
        baseUrl = config.bffBaseUrl,
        appVersion = config.appVersion,
        appPlatform = appPlatform,
        languageTag = { settings.language.value.tag },
        accessToken = { sessionStore.accessToken() },
    )

    val appViewModel = AppViewModel(scope, settings, sessionStore, authService, config.appVersion)
    val homeViewModel = HomeViewModel(scope, bffClient, networkMonitor)
    val languageViewModel = LanguageViewModel(
        scope = scope,
        settings = settings,
        sessionStore = sessionStore,
        profile = bffClient,
        networkMonitor = networkMonitor,
        refreshSession = appViewModel::refreshSession,
        signOut = appViewModel::signOut,
    )
}
