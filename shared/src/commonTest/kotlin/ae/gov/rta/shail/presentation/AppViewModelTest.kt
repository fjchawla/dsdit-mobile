package ae.gov.rta.shail.presentation

import ae.gov.rta.shail.auth.AuthCancelledException
import ae.gov.rta.shail.auth.AuthFailedException
import ae.gov.rta.shail.auth.AuthService
import ae.gov.rta.shail.auth.Session
import ae.gov.rta.shail.auth.SessionStore
import ae.gov.rta.shail.settings.AppLanguage
import ae.gov.rta.shail.settings.InMemoryPreferencesStore
import ae.gov.rta.shail.settings.SettingsRepository
import ae.gov.rta.shail.settings.ThemePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    private val ahmed = Session("Ahmed Al Mansoori", "Ahmed", "AM", "token")

    private class FakeAuth(var refreshOutcome: (Session) -> Session = { throw AuthFailedException("expired") }, var outcome: suspend () -> Session) : AuthService {
        var signIns = 0
        var signOuts = 0
        override suspend fun refresh(session: Session): Session = refreshOutcome(session)
        override suspend fun signIn(): Session {
            signIns++
            delay(100)
            return outcome()
        }
        override suspend fun signOut(session: Session) {
            signOuts++
        }
    }

    private val store = InMemoryPreferencesStore()
    private val sessions = SessionStore()

    private fun TestScope.vm(auth: AuthService = FakeAuth { ahmed }, deviceLanguage: String = "en") =
        AppViewModel(CoroutineScope(StandardTestDispatcher(testScheduler)), SettingsRepository(store, deviceLanguage), sessions, auth, "0.1.0")

    @Test
    fun defaultsToHomeTabSystemThemeAndDeviceLanguage() = runTest {
        val vm = vm(deviceLanguage = "ar-AE")
        runCurrent()
        val state = vm.state.value
        assertEquals(AppTab.HOME, state.tab)
        assertEquals(ThemePreference.SYSTEM, state.theme)
        assertEquals(AppLanguage.AR, state.language)
        assertTrue(state.language.isRtl)
        assertEquals("0.1.0", state.appVersion)
        assertFalse(state.signedIn)
    }

    @Test
    fun selectsTabs() = runTest {
        val vm = vm()
        vm.selectTab(AppTab.ACCOUNT)
        runCurrent()
        assertEquals(AppTab.ACCOUNT, vm.state.value.tab)
    }

    @Test
    fun toggleLanguageSwitchesInPlaceAndPersists() = runTest {
        val vm = vm()
        vm.toggleLanguage()
        runCurrent()
        assertEquals(AppLanguage.AR, vm.state.value.language)
        assertEquals("ar", store.getString(SettingsRepository.KEY_LOCALE))
        vm.toggleLanguage()
        runCurrent()
        assertEquals(AppLanguage.EN, vm.state.value.language)
    }

    @Test
    fun persistedPreferencesWinOverDeviceLanguage() = runTest {
        store.putString(SettingsRepository.KEY_LOCALE, "en")
        store.putString(SettingsRepository.KEY_THEME, "dark")
        val vm = vm(deviceLanguage = "ar")
        runCurrent()
        assertEquals(AppLanguage.EN, vm.state.value.language)
        assertEquals(ThemePreference.DARK, vm.state.value.theme)
    }

    @Test
    fun themeToggleAndSegmentedControl() = runTest {
        val vm = vm()
        vm.toggleTheme(currentlyDark = false)
        runCurrent()
        assertEquals(ThemePreference.DARK, vm.state.value.theme)
        vm.toggleTheme(currentlyDark = true)
        runCurrent()
        assertEquals(ThemePreference.LIGHT, vm.state.value.theme)
        vm.setTheme(ThemePreference.SYSTEM)
        runCurrent()
        assertEquals(ThemePreference.SYSTEM, vm.state.value.theme)
        assertEquals("system", store.getString(SettingsRepository.KEY_THEME))
    }

    @Test
    fun signInStoresSessionAndReturnsHome() = runTest {
        val auth = FakeAuth { ahmed }
        val vm = vm(auth)
        vm.selectTab(AppTab.ACCOUNT)
        vm.signIn()
        runCurrent()
        assertTrue(vm.state.value.signingIn)
        vm.signIn() // a second tap while signing in does nothing
        advanceUntilIdle()
        val state = vm.state.value
        assertFalse(state.signingIn)
        assertEquals(ahmed, state.session)
        assertEquals(AppTab.HOME, state.tab)
        assertEquals("token", sessions.accessToken())
        assertEquals(1, auth.signIns)
    }

    @Test
    fun alreadySignedInDoesNotSignInAgain() = runTest {
        val auth = FakeAuth { ahmed }
        val vm = vm(auth)
        vm.signIn()
        advanceUntilIdle()
        vm.signIn()
        advanceUntilIdle()
        assertEquals(1, auth.signIns)
    }

    @Test
    fun cancelledSignInIsSilent() = runTest {
        val vm = vm(FakeAuth { throw AuthCancelledException() })
        vm.signIn()
        advanceUntilIdle()
        assertFalse(vm.state.value.signingIn)
        assertNull(vm.state.value.signInError)
        assertNull(vm.state.value.session)
    }

    @Test
    fun failedSignInShowsErrorUntilDismissed() = runTest {
        val vm = vm(FakeAuth { throw AuthFailedException("token endpoint down") })
        vm.signIn()
        advanceUntilIdle()
        assertEquals(SignInError.FAILED, vm.state.value.signInError)
        vm.dismissSignInError()
        runCurrent()
        assertNull(vm.state.value.signInError)
    }

    @Test
    fun signOutClearsSession() = runTest {
        val auth = FakeAuth { ahmed }
        val vm = vm(auth)
        vm.signIn()
        advanceUntilIdle()
        vm.signOut()
        advanceUntilIdle()
        assertNull(vm.state.value.session)
        assertNull(sessions.accessToken())
        assertEquals(1, auth.signOuts)
    }

    @Test
    fun languageScreenOpensOverAccountAndBackClosesIt() = runTest {
        val vm = vm()
        vm.openScreen(AppScreen.LANGUAGE)
        runCurrent()
        assertEquals(AppScreen.LANGUAGE, vm.state.value.screen)
        assertEquals(AppTab.ACCOUNT, vm.state.value.tab)
        assertTrue(vm.back())
        runCurrent()
        assertNull(vm.state.value.screen)
        assertEquals(AppTab.ACCOUNT, vm.state.value.tab)
        assertFalse(vm.back())
    }

    @Test
    fun choosingATabClosesTheOpenScreen() = runTest {
        val vm = vm()
        vm.openScreen(AppScreen.LANGUAGE)
        vm.selectTab(AppTab.HOME)
        runCurrent()
        assertNull(vm.state.value.screen)
        assertEquals(AppTab.HOME, vm.state.value.tab)
    }

    @Test
    fun signInFromTheLanguageScreenReturnsHome() = runTest {
        val vm = vm()
        vm.openScreen(AppScreen.LANGUAGE)
        vm.signIn()
        advanceUntilIdle()
        assertNull(vm.state.value.screen)
        assertEquals(AppTab.HOME, vm.state.value.tab)
    }

    @Test
    fun refreshSessionReplacesTheTokens() = runTest {
        val vm = vm(FakeAuth(refreshOutcome = { it.copy(accessToken = "fresh") }) { ahmed })
        vm.signIn()
        advanceUntilIdle()
        assertTrue(vm.refreshSession())
        assertEquals("fresh", sessions.accessToken())
    }

    @Test
    fun failedRefreshSignsOut() = runTest {
        val auth = FakeAuth { ahmed }
        val vm = vm(auth)
        vm.signIn()
        advanceUntilIdle()
        assertFalse(vm.refreshSession())
        advanceUntilIdle()
        assertNull(sessions.accessToken())
        assertEquals(1, auth.signOuts)
    }
}
