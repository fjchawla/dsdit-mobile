package ae.gov.rta.shail.ui

import ae.gov.rta.shail.di.AppContainer
import ae.gov.rta.shail.presentation.AppScreen
import ae.gov.rta.shail.presentation.AppTab
import ae.gov.rta.shail.settings.LanguagePreference
import ae.gov.rta.shail.settings.ThemePreference
import ae.gov.rta.shail.ui.components.BackTopBar
import ae.gov.rta.shail.ui.components.ShailBottomNav
import ae.gov.rta.shail.ui.components.ShailTopBar
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.i18n.stringsFor
import ae.gov.rta.shail.ui.screens.AccountActions
import ae.gov.rta.shail.ui.screens.AccountScreen
import ae.gov.rta.shail.ui.screens.HomeActions
import ae.gov.rta.shail.ui.screens.HomeScreen
import ae.gov.rta.shail.ui.screens.JourneysScreen
import ae.gov.rta.shail.ui.screens.LanguageActions
import ae.gov.rta.shail.ui.screens.LanguageConflictSheet
import ae.gov.rta.shail.ui.screens.LanguageScreen
import ae.gov.rta.shail.ui.screens.ServicesScreen
import ae.gov.rta.shail.ui.theme.DarkShailColors
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
    val languageVm = container.languageViewModel
    val app by appVm.state.collectAsState()
    val home by homeVm.state.collectAsState()
    val language by languageVm.state.collectAsState()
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

            // "Language changed to {language}" with Undo (UX SHAIL-0010 04). Worded in the new language.
            LaunchedEffect(language.change) {
                val change = language.change ?: return@LaunchedEffect
                val copy = stringsFor(change.language)
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(
                    message = copy.languageChanged(copy.languageName(change.language)),
                    actionLabel = copy.undo,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) languageVm.undo(change) else languageVm.consumeChange(change)
            }

            Scaffold(
                topBar = {
                    if (app.screen == AppScreen.LANGUAGE) {
                        BackTopBar(strings.language, onBack = { appVm.back() })
                    } else {
                        ShailTopBar(
                            isDark = dark,
                            initials = app.session?.initials,
                            // Behaves like choosing that language on the Language screen (apply, then save if signed in).
                            onToggleLanguage = languageVm::toggle,
                            onToggleTheme = { appVm.toggleTheme(currentlyDark = dark) },
                            onAccount = { appVm.selectTab(AppTab.ACCOUNT) },
                        )
                    }
                },
                bottomBar = { ShailBottomNav(app.tab, appVm::selectTab) },
                snackbarHost = {
                    // On the always-dark top-bar surface, so the action uses the dark-palette accent (AA on #1D1D1B).
                    SnackbarHost(snackbar) { data ->
                        Snackbar(
                            data,
                            shape = ShailShapes.small,
                            containerColor = ShailTheme.colors.topBar,
                            contentColor = ShailTheme.colors.onTopBar,
                            actionColor = DarkShailColors.accent,
                        )
                    }
                },
                containerColor = ShailTheme.colors.background,
                contentColor = ShailTheme.colors.text,
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    if (app.screen == AppScreen.LANGUAGE) {
                        LaunchedEffect(Unit) { languageVm.onScreenOpened() }
                        LanguageScreen(
                            state = language,
                            signingIn = app.signingIn,
                            actions = LanguageActions(
                                onChoose = languageVm::choose,
                                onRetry = languageVm::retry,
                                onNotNow = languageVm::dismissError,
                                onSignIn = appVm::signIn,
                            ),
                        )
                    } else when (app.tab) {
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
                            languageValue = strings.languageRowValue(
                                strings.languageName(language.language),
                                language.preference == LanguagePreference.SYSTEM,
                            ),
                            appVersion = app.appVersion,
                            actions = AccountActions(
                                onSignIn = appVm::signIn,
                                onSignOut = appVm::signOut,
                                onOpenLanguage = { appVm.openScreen(AppScreen.LANGUAGE) },
                                onThemeSelected = appVm::setTheme,
                            ),
                        )
                    }
                }
            }

            language.conflict?.let { conflict ->
                LanguageConflictSheet(
                    conflict = conflict,
                    onKeepPhoneLanguage = languageVm::keepPhoneLanguage,
                    onUseAccountLanguage = languageVm::useAccountLanguage,
                    onAskLater = languageVm::askLater,
                )
            }
        }
    }
}
