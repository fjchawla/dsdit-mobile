package ae.gov.rta.shail.presentation

import ae.gov.rta.shail.auth.AuthCancelledException
import ae.gov.rta.shail.auth.AuthService
import ae.gov.rta.shail.auth.Session
import ae.gov.rta.shail.auth.SessionStore
import ae.gov.rta.shail.settings.AppLanguage
import ae.gov.rta.shail.settings.SettingsRepository
import ae.gov.rta.shail.settings.ThemePreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Bottom navigation destinations (UX: Home · Journeys · Services · Account). */
enum class AppTab { HOME, JOURNEYS, SERVICES, ACCOUNT }

/** Screens pushed over a tab (SHAIL-0010: Account › Language). Back, or choosing a tab, closes them. */
enum class AppScreen(val parentTab: AppTab) { LANGUAGE(AppTab.ACCOUNT) }

enum class SignInError { FAILED }

data class AppUiState(
    val appVersion: String,
    val language: AppLanguage = AppLanguage.EN,
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val tab: AppTab = AppTab.HOME,
    val screen: AppScreen? = null,
    val session: Session? = null,
    val signingIn: Boolean = false,
    val signInError: SignInError? = null,
) {
    val signedIn: Boolean get() = session != null
}

/**
 * App shell state: navigation tab, language (en/ar, RTL), theme (light/dark/system) and the session.
 * The language and theme switch in place, without restarting the app.
 */
class AppViewModel(
    private val scope: CoroutineScope,
    private val settings: SettingsRepository,
    private val sessionStore: SessionStore,
    private val auth: AuthService,
    appVersion: String,
) {
    private val local = MutableStateFlow(LocalState())

    private data class LocalState(
        val tab: AppTab = AppTab.HOME,
        val screen: AppScreen? = null,
        val signingIn: Boolean = false,
        val signInError: SignInError? = null,
    )

    val state: StateFlow<AppUiState> = combine(settings.language, settings.theme, sessionStore.session, local) { lang, theme, session, l ->
        AppUiState(
            appVersion = appVersion,
            language = lang,
            theme = theme,
            tab = l.tab,
            screen = l.screen,
            session = session,
            signingIn = l.signingIn,
            signInError = l.signInError,
        )
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        AppUiState(appVersion, settings.language.value, settings.theme.value, session = sessionStore.session.value),
    )

    fun selectTab(tab: AppTab) = local.update { it.copy(tab = tab, screen = null) }

    /** Opens a screen over its tab (Account › Language). */
    fun openScreen(screen: AppScreen) = local.update { it.copy(tab = screen.parentTab, screen = screen) }

    /** Back arrow or the system back: closes the open screen. @return false when there was none (leave the app). */
    fun back(): Boolean {
        if (local.value.screen == null) return false
        local.update { it.copy(screen = null) }
        return true
    }

    fun setLanguage(language: AppLanguage) = settings.setLanguage(language)

    fun toggleLanguage() = setLanguage(if (settings.language.value == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN)

    fun setTheme(theme: ThemePreference) = settings.setTheme(theme)

    /** Top-bar moon/sun button: switches to the opposite of what is on screen and pins it (not System). */
    fun toggleTheme(currentlyDark: Boolean) = setTheme(if (currentlyDark) ThemePreference.LIGHT else ThemePreference.DARK)

    fun signIn() {
        if (local.value.signingIn || sessionStore.session.value != null) return
        local.update { it.copy(signingIn = true, signInError = null) }
        scope.launch {
            try {
                val session = auth.signIn()
                sessionStore.set(session)
                local.update { it.copy(signingIn = false, tab = AppTab.HOME, screen = null) }
            } catch (e: AuthCancelledException) {
                local.update { it.copy(signingIn = false) }
            } catch (e: CancellationException) {
                local.update { it.copy(signingIn = false) }
                throw e
            } catch (e: Exception) {
                local.update { it.copy(signingIn = false, signInError = SignInError.FAILED) }
            }
        }
    }

    fun dismissSignInError() = local.update { it.copy(signInError = null) }

    fun signOut() {
        val session = sessionStore.session.value ?: return
        sessionStore.set(null)
        scope.launch { runCatching { auth.signOut(session) } }
    }

    /**
     * Called when the BFF answers 401: refreshes the tokens once. If that fails the customer is signed out.
     * @return true when the request can be retried with the new access token.
     */
    suspend fun refreshSession(): Boolean {
        val session = sessionStore.session.value ?: return false
        return try {
            sessionStore.set(auth.refresh(session))
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            signOut()
            false
        }
    }
}
