package ae.gov.rta.shail.presentation

import ae.gov.rta.shail.auth.Session
import ae.gov.rta.shail.auth.SessionStore
import ae.gov.rta.shail.model.LocaleSource
import ae.gov.rta.shail.model.Me
import ae.gov.rta.shail.model.Preferences
import ae.gov.rta.shail.network.BffResult
import ae.gov.rta.shail.network.ProfileApi
import ae.gov.rta.shail.platform.NetworkMonitor
import ae.gov.rta.shail.settings.AppLanguage
import ae.gov.rta.shail.settings.InMemoryPreferencesStore
import ae.gov.rta.shail.settings.LanguagePreference
import ae.gov.rta.shail.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LanguageViewModelTest {
    private val ahmed = Session("Ahmed Al Mansoori", "Ahmed", "AM", "token")

    private class FakeProfile : ProfileApi {
        var me: BffResult<Me> = me("en", LocaleSource.DEFAULT)
        var preferences: BffResult<Preferences> = BffResult.Success(Preferences("en", "2026-12-08T07:20:00Z"))
        val putResults = ArrayDeque<BffResult<Preferences>>()
        val puts = mutableListOf<String>()
        var meCalls = 0
        var preferencesCalls = 0

        override suspend fun getMe(): BffResult<Me> {
            meCalls++
            delay(50)
            return me
        }

        override suspend fun getPreferences(): BffResult<Preferences> {
            preferencesCalls++
            delay(50)
            return preferences
        }

        override suspend fun putPreferences(locale: String): BffResult<Preferences> {
            puts += locale
            delay(100)
            return putResults.removeFirstOrNull() ?: BffResult.Success(Preferences(locale, "2026-12-08T07:24:00Z"))
        }

        companion object {
            fun me(locale: String, source: LocaleSource?) =
                BffResult.Success(Me("sub", "Ahmed", "AM", locale, source, listOf("customer")))
        }
    }

    private val store = InMemoryPreferencesStore()
    private val sessions = SessionStore()
    private val profile = FakeProfile()
    private val online = MutableStateFlow(true)
    private var refreshes = 0
    private var refreshSucceeds = true
    private var signOuts = 0

    private fun TestScope.vm(deviceLanguage: String = "en"): Pair<LanguageViewModel, SettingsRepository> {
        val settings = SettingsRepository(store, deviceLanguage)
        val vm = LanguageViewModel(
            scope = CoroutineScope(StandardTestDispatcher(testScheduler)),
            settings = settings,
            sessionStore = sessions,
            profile = profile,
            networkMonitor = NetworkMonitor { online },
            refreshSession = {
                refreshes++
                if (refreshSucceeds) sessions.set(ahmed.copy(accessToken = "fresh")) else sessions.set(null)
                refreshSucceeds
            },
            signOut = {
                signOuts++
                sessions.set(null)
            },
        )
        return vm to settings
    }

    // --- Device first (01-03, 08) -------------------------------------------------------------------------------

    @Test
    fun defaultsToDeviceLanguageAndFollowsIt() = runTest {
        val (vm, settings) = vm(deviceLanguage = "ar-AE")
        runCurrent()
        assertEquals(LanguagePreference.SYSTEM, vm.state.value.preference)
        assertEquals(AppLanguage.AR, vm.state.value.language)
        settings.updateDeviceLanguage("en-GB")
        runCurrent()
        assertEquals(AppLanguage.EN, vm.state.value.deviceLanguage)
        assertEquals(AppLanguage.EN, vm.state.value.language)
    }

    @Test
    fun signedOutChoiceAppliesAtOnceOnTheDeviceOnly() = runTest {
        val (vm, _) = vm()
        vm.choose(LanguagePreference.AR)
        runCurrent()
        val state = vm.state.value
        assertEquals(AppLanguage.AR, state.language)
        assertEquals(LanguagePreference.AR, state.preference)
        assertEquals("ar", store.getString(SettingsRepository.KEY_LOCALE))
        assertFalse(state.signedIn)
        assertEquals(AccountSync.IDLE, state.sync)
        assertEquals(AppLanguage.AR, state.change?.language)
        advanceUntilIdle()
        assertTrue(profile.puts.isEmpty())
        assertEquals(0, profile.meCalls)
    }

    @Test
    fun choosingTheCurrentSettingDoesNothing() = runTest {
        val (vm, _) = vm()
        vm.choose(LanguagePreference.SYSTEM)
        runCurrent()
        assertNull(vm.state.value.change)
    }

    @Test
    fun undoRestoresThePreviousSetting() = runTest {
        val (vm, _) = vm()
        vm.choose(LanguagePreference.AR)
        runCurrent()
        vm.undo(vm.state.value.change!!)
        runCurrent()
        assertEquals(LanguagePreference.SYSTEM, vm.state.value.preference)
        assertEquals(AppLanguage.EN, vm.state.value.language)
        assertNull(vm.state.value.change)
        assertEquals("system", store.getString(SettingsRepository.KEY_LOCALE))
    }

    @Test
    fun topBarToggleSwitchesWithoutSnackbar() = runTest {
        val (vm, _) = vm()
        vm.toggle()
        runCurrent()
        assertEquals(LanguagePreference.AR, vm.state.value.preference)
        assertNull(vm.state.value.change)
        vm.toggle()
        runCurrent()
        assertEquals(LanguagePreference.EN, vm.state.value.preference)
    }

    // --- Saving to the account (03-06) --------------------------------------------------------------------------

    private fun TestScope.signedIn(deviceLanguage: String = "en", me: BffResult<Me> = FakeProfile.me("en", LocaleSource.FALLBACK)): Pair<LanguageViewModel, SettingsRepository> {
        profile.me = me
        val pair = vm(deviceLanguage)
        sessions.set(ahmed)
        advanceUntilIdle()
        return pair
    }

    @Test
    fun signedInChoiceIsSavedAfterItApplies() = runTest {
        val (vm, _) = signedIn()
        vm.choose(LanguagePreference.AR)
        runCurrent()
        assertEquals(AppLanguage.AR, vm.state.value.language) // applied before the network answers
        assertEquals(AccountSync.SAVING, vm.state.value.sync)
        assertEquals(AppLanguage.AR, vm.state.value.syncLanguage)
        advanceUntilIdle()
        assertEquals(listOf("ar"), profile.puts)
        assertEquals(AccountSync.SAVED, vm.state.value.sync)
        assertEquals(SavedLanguage(AppLanguage.AR, "2026-12-08T07:24:00Z"), vm.state.value.lastSaved)
    }

    @Test
    fun undoSavesThePreviousLanguageAgain() = runTest {
        val (vm, _) = signedIn()
        vm.choose(LanguagePreference.EN)
        advanceUntilIdle()
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        vm.undo(vm.state.value.change!!)
        advanceUntilIdle()
        assertEquals(listOf("en", "ar", "en"), profile.puts)
        assertEquals(AppLanguage.EN, vm.state.value.lastSaved?.language)
    }

    @Test
    fun deviceLanguageNeverCallsTheBff() = runTest {
        val (vm, _) = signedIn()
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        vm.choose(LanguagePreference.SYSTEM)
        advanceUntilIdle()
        assertEquals(listOf("ar"), profile.puts)
        assertEquals(AccountSync.IDLE, vm.state.value.sync)
        assertEquals(AppLanguage.EN, vm.state.value.language)
    }

    @Test
    fun topBarToggleSavesWhenSignedIn() = runTest {
        val (vm, _) = signedIn()
        vm.toggle()
        advanceUntilIdle()
        assertEquals(listOf("ar"), profile.puts)
    }

    @Test
    fun saveFailureKeepsTheLanguageAndOffersTryAgain() = runTest {
        val (vm, _) = signedIn()
        profile.putResults += BffResult.Failure(503, "SHAIL-SYS-503", "cid", "BFF-503-1C2D", 5)
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        val failed = vm.state.value
        assertEquals(AccountSync.FAILED, failed.sync)
        assertEquals(SaveError("SHAIL-SYS-503", offline = false), failed.error)
        assertEquals(AppLanguage.AR, failed.language) // not reverted
        vm.retry()
        runCurrent()
        assertEquals(AccountSync.SAVING, vm.state.value.sync)
        advanceUntilIdle()
        assertEquals(AccountSync.SAVED, vm.state.value.sync)
        assertEquals(listOf("ar", "ar"), profile.puts)
    }

    @Test
    fun notNowDismissesTheErrorAndKeepsTheLanguage() = runTest {
        val (vm, _) = signedIn()
        profile.putResults += BffResult.Failure(400, "SHAIL-PROFILE-001")
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        vm.dismissError()
        runCurrent()
        assertEquals(AccountSync.IDLE, vm.state.value.sync)
        assertNull(vm.state.value.error)
        assertEquals(AppLanguage.AR, vm.state.value.language)
    }

    @Test
    fun offlineSaveIsRetriedWhenTheNetworkReturns() = runTest {
        val (vm, _) = signedIn()
        profile.putResults += BffResult.Offline
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        assertEquals(SaveError(null, offline = true), vm.state.value.error)
        online.value = false
        runCurrent()
        online.value = true
        advanceUntilIdle()
        assertEquals(AccountSync.SAVED, vm.state.value.sync)
        assertEquals(listOf("ar", "ar"), profile.puts)
    }

    @Test
    fun rateLimitedSaveWaitsForRetryAfterThenRetries() = runTest {
        val (vm, _) = signedIn()
        profile.putResults += BffResult.Failure(429, "SHAIL-SYS-429", retryAfterSeconds = 3)
        vm.choose(LanguagePreference.AR)
        advanceTimeBy(2_000)
        assertEquals(listOf("ar"), profile.puts)
        assertEquals(AccountSync.SAVING, vm.state.value.sync)
        advanceUntilIdle()
        assertEquals(listOf("ar", "ar"), profile.puts)
        assertEquals(AccountSync.SAVED, vm.state.value.sync)
    }

    @Test
    fun unauthorizedRefreshesOnceAndRetries() = runTest {
        val (vm, _) = signedIn()
        profile.putResults += BffResult.Failure(401, "SHAIL-SYS-401")
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        assertEquals(1, refreshes)
        assertEquals(AccountSync.SAVED, vm.state.value.sync)
        assertEquals(listOf("ar", "ar"), profile.puts)
    }

    @Test
    fun unauthorizedTwiceSignsOut() = runTest {
        val (vm, _) = signedIn()
        profile.putResults += BffResult.Failure(401, "SHAIL-SYS-401")
        profile.putResults += BffResult.Failure(401, "SHAIL-SYS-401")
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        assertEquals(1, signOuts)
        assertFalse(vm.state.value.signedIn)
        assertEquals(AccountSync.IDLE, vm.state.value.sync)
        assertEquals(AppLanguage.AR, vm.state.value.language) // the device keeps the choice
    }

    @Test
    fun failedRefreshSignsOutAndResets() = runTest {
        refreshSucceeds = false
        val (vm, _) = signedIn()
        profile.putResults += BffResult.Failure(401, "SHAIL-SYS-401")
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        assertFalse(vm.state.value.signedIn)
        assertEquals(AccountSync.IDLE, vm.state.value.sync)
        assertEquals(listOf("ar"), profile.puts)
    }

    @Test
    fun openingTheScreenReadsTheLastSavedLanguage() = runTest {
        val (vm, _) = signedIn()
        vm.onScreenOpened()
        runCurrent()
        assertEquals(AccountSync.CHECKING, vm.state.value.sync)
        advanceUntilIdle()
        assertEquals(AccountSync.IDLE, vm.state.value.sync)
        assertEquals(SavedLanguage(AppLanguage.EN, "2026-12-08T07:20:00Z"), vm.state.value.lastSaved)
    }

    @Test
    fun openingTheScreenWithNothingSavedOrAnErrorShowsNoCaption() = runTest {
        val (vm, _) = signedIn()
        profile.preferences = BffResult.Success(Preferences(null, null))
        vm.onScreenOpened()
        advanceUntilIdle()
        assertNull(vm.state.value.lastSaved)
        profile.preferences = BffResult.Failure(503, "SHAIL-SYS-503")
        vm.onScreenOpened()
        advanceUntilIdle()
        assertEquals(AccountSync.IDLE, vm.state.value.sync)
        assertNull(vm.state.value.lastSaved)
    }

    @Test
    fun openingTheScreenSignedOutCallsNothing() = runTest {
        val (vm, _) = vm()
        vm.onScreenOpened()
        advanceUntilIdle()
        assertEquals(0, profile.preferencesCalls)
        assertEquals(AccountSync.IDLE, vm.state.value.sync)
    }

    @Test
    fun choosingWhileCheckingCancelsTheCheckAndSaves() = runTest {
        val (vm, _) = signedIn()
        vm.onScreenOpened()
        runCurrent()
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        assertEquals(AccountSync.SAVED, vm.state.value.sync)
        assertEquals(AppLanguage.AR, vm.state.value.lastSaved?.language)
    }

    @Test
    fun signOutResetsTheAccountState() = runTest {
        val (vm, _) = signedIn()
        vm.choose(LanguagePreference.AR)
        advanceUntilIdle()
        sessions.set(null)
        advanceUntilIdle()
        val state = vm.state.value
        assertFalse(state.signedIn)
        assertEquals(AccountSync.IDLE, state.sync)
        assertNull(state.lastSaved)
        assertEquals(AppLanguage.AR, state.language)
    }

    // --- Precedence after sign-in (BFF 1.3.0) and the conflict sheet (07) ---------------------------------------

    @Test
    fun profileDifferentFromThePhoneShowsTheConflictSheetOnce() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("en", LocaleSource.PROFILE))
        assertEquals(LanguageConflict(phoneLanguage = AppLanguage.AR, accountLanguage = AppLanguage.EN), vm.state.value.conflict)
        assertEquals(AppLanguage.AR, vm.state.value.language) // nothing switches by itself
        assertEquals(1, profile.meCalls)
        assertTrue(profile.puts.isEmpty())
    }

    @Test
    fun profileDifferentFromAnExplicitChoiceAlsoAsks() = runTest {
        store.putString(SettingsRepository.KEY_LOCALE, "en")
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("ar", LocaleSource.PROFILE))
        assertEquals(LanguageConflict(AppLanguage.EN, AppLanguage.AR), vm.state.value.conflict)
    }

    @Test
    fun profileSameAsThePhoneDoesNothing() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("ar", LocaleSource.PROFILE))
        assertNull(vm.state.value.conflict)
        assertTrue(profile.puts.isEmpty())
    }

    @Test
    fun conflictKeepPhoneLanguageSavesIt() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("en", LocaleSource.PROFILE))
        vm.keepPhoneLanguage()
        advanceUntilIdle()
        assertNull(vm.state.value.conflict)
        assertEquals(listOf("ar"), profile.puts)
        assertEquals(AppLanguage.AR, vm.state.value.language)
        assertEquals(LanguagePreference.SYSTEM, vm.state.value.preference)
        assertEquals(AccountSync.SAVED, vm.state.value.sync)
    }

    @Test
    fun conflictUseAccountLanguageAppliesItLocallyWithoutACall() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("en", LocaleSource.PROFILE))
        vm.useAccountLanguage()
        advanceUntilIdle()
        assertNull(vm.state.value.conflict)
        assertEquals(AppLanguage.EN, vm.state.value.language)
        assertEquals(LanguagePreference.EN, vm.state.value.preference)
        assertTrue(profile.puts.isEmpty())
    }

    @Test
    fun conflictAskLaterChangesNothing() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("en", LocaleSource.PROFILE))
        vm.askLater()
        advanceUntilIdle()
        assertNull(vm.state.value.conflict)
        assertEquals(AppLanguage.AR, vm.state.value.language)
        assertEquals(LanguagePreference.SYSTEM, vm.state.value.preference)
        assertTrue(profile.puts.isEmpty())
    }

    @Test
    fun conflictIsAskedAgainOnTheNextSignIn() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("en", LocaleSource.PROFILE))
        vm.askLater()
        sessions.set(null)
        advanceUntilIdle()
        sessions.set(ahmed)
        advanceUntilIdle()
        assertNotNull(vm.state.value.conflict)
        assertEquals(2, profile.meCalls)
    }

    @Test
    fun tokenOrDefaultWithAnExplicitChoiceSavesItSilently() = runTest {
        store.putString(SettingsRepository.KEY_LOCALE, "ar")
        val (vm, _) = signedIn(me = FakeProfile.me("en", LocaleSource.TOKEN))
        assertEquals(listOf("ar"), profile.puts)
        assertNull(vm.state.value.conflict)
        assertEquals(AppLanguage.AR, vm.state.value.language)
    }

    @Test
    fun tokenOrDefaultWithDeviceLanguageKeepsFollowingTheDevice() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = FakeProfile.me("en", LocaleSource.DEFAULT))
        assertTrue(profile.puts.isEmpty())
        assertNull(vm.state.value.conflict)
        assertEquals(AppLanguage.AR, vm.state.value.language)
    }

    @Test
    fun fallbackNeverAsksOrOverwrites() = runTest {
        store.putString(SettingsRepository.KEY_LOCALE, "ar")
        val (vm, _) = signedIn(me = FakeProfile.me("en", LocaleSource.FALLBACK))
        assertTrue(profile.puts.isEmpty())
        assertNull(vm.state.value.conflict)
        assertEquals(AppLanguage.AR, vm.state.value.language)
    }

    @Test
    fun meFailureChangesNothing() = runTest {
        val (vm, _) = signedIn(deviceLanguage = "ar", me = BffResult.Offline)
        assertNull(vm.state.value.conflict)
        assertTrue(profile.puts.isEmpty())
    }
}
