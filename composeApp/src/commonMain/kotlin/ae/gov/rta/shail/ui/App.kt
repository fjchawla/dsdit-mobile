package ae.gov.rta.shail.ui

import ae.gov.rta.shail.di.AppContainer
import ae.gov.rta.shail.presentation.AppTab
import ae.gov.rta.shail.settings.ThemePreference
import ae.gov.rta.shail.ui.components.ShailBottomNav
import ae.gov.rta.shail.ui.components.ShailTopBar
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.i18n.stringsFor
import ae.gov.rta.shail.ui.screens.AccountActions
import ae.gov.rta.shail.ui.screens.AccountScreen
import ae.gov.rta.shail.ui.screens.HomeActions
import ae.gov.rta.shail.ui.screens.HomeScreen
import ae.gov.rta.shail.ui.screens.JourneysScreen
import ae.gov.rta.shail.ui.screens.ServicesScreen
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch

/** Platform services the UI needs that are not part of Compose. */
fun interface PlatformActions {
    /** Opens the device's network settings ("Check your connection settings"). */
    fun openConnectionSettings()
}

/**
 * The S'hail app shell: top bar, bottom navigation and the four tabs. Language (with RTL) and theme
 * switch in place from the [AppContainer] view models.
 */
@Composable
fun ShailApp(container: AppContainer, platformActions: PlatformActions) {
    val appVm = container.appViewModel
    val homeVm = container.homeViewModel
    val app by appVm.state.collectAsState()
    val home by homeVm.state.collectAsState()
    LaunchedEffect(Unit) { homeVm.start() }

    val dark = when (app.theme) {
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val strings = stringsFor(app.language)
    val direction = if (app.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalStrings provides strings, LocalLayoutDirection provides direction) {
        ShailTheme(dark = dark, arabic = app.language.isRtl) {
            val snackbar = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            @Suppress("DEPRECATION")
            val clipboard = LocalClipboardManager.current

            LaunchedEffect(app.signInError) {
                if (app.signInError != null) {
                    snackbar.showSnackbar(strings.signInFailed)
                    appVm.dismissSignInError()
                }
            }

            Scaffold(
                topBar = {
                    ShailTopBar(
                        isDark = dark,
                        initials = app.session?.initials,
                        onToggleLanguage = appVm::toggleLanguage,
                        onToggleTheme = { appVm.toggleTheme(currentlyDark = dark) },
                        onAccount = { appVm.selectTab(AppTab.ACCOUNT) },
                    )
                },
                bottomBar = { ShailBottomNav(app.tab, appVm::selectTab) },
                snackbarHost = { SnackbarHost(snackbar) },
                containerColor = ShailTheme.colors.background,
                contentColor = ShailTheme.colors.text,
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (app.tab) {
                        AppTab.HOME -> HomeScreen(
                            state = home,
                            session = app.session,
                            signingIn = app.signingIn,
                            appVersion = app.appVersion,
                            actions = HomeActions(
                                onSignIn = appVm::signIn,
                                onExploreServices = { appVm.selectTab(AppTab.SERVICES) },
                                onDismissNotice = homeVm::dismissNotice,
                                onRetry = homeVm::retry,
                                onOpenConnectionSettings = platformActions::openConnectionSettings,
                                onCopyReference = { reference ->
                                    clipboard.setText(AnnotatedString(reference))
                                    scope.launch { snackbar.showSnackbar(strings.referenceCopied) }
                                },
                            ),
                        )
                        AppTab.JOURNEYS -> JourneysScreen()
                        AppTab.SERVICES -> ServicesScreen()
                        AppTab.ACCOUNT -> AccountScreen(
                            session = app.session,
                            signingIn = app.signingIn,
                            theme = app.theme,
                            appVersion = app.appVersion,
                            actions = AccountActions(
                                onSignIn = appVm::signIn,
                                onSignOut = appVm::signOut,
                                onToggleLanguage = appVm::toggleLanguage,
                                onThemeSelected = appVm::setTheme,
                            ),
                        )
                    }
                }
            }
        }
    }
}
