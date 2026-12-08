package ae.gov.rta.shail.presentation

import ae.gov.rta.shail.auth.SessionStore
import ae.gov.rta.shail.model.LocaleSource
import ae.gov.rta.shail.network.BffResult
import ae.gov.rta.shail.network.ProfileApi
import ae.gov.rta.shail.platform.NetworkMonitor
import ae.gov.rta.shail.settings.AppLanguage
import ae.gov.rta.shail.settings.LanguagePreference
import ae.gov.rta.shail.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The account side of the language (UX SHAIL-0010 screens 03-08). The device side never waits for it. */
enum class AccountSync {
    /** Nothing in flight (03 info note, or signed out 08). */
    IDLE,

    /** `GET /api/v1/me/preferences` in flight: skeleton "Checking your account preferences…" (05). */
    CHECKING,

    /** `PUT /api/v1/me/preferences` in flight: "Saving…" on the selected option (05). */
    SAVING,

    /** Saved: "Saved to your account" (04). */
    SAVED,

    /** Could not save: "We couldn't save this to your account" with Try again / Not now (06). */
    FAILED,
}

/** Why a save failed: the problem [code] (`SHAIL-SYS-503`, `SHAIL-PROFILE-001`…), or [offline]. */
data class SaveError(val code: String?, val offline: Boolean)

/** The language saved to the account and when (`Preferences.updatedAt`, ISO 8601), for the caption. */
data class SavedLanguage(val language: AppLanguage, val updatedAt: String?)

/** Conflict sheet (07): the phone uses [phoneLanguage], the account has [accountLanguage] saved. */
data class LanguageConflict(val phoneLanguage: AppLanguage, val accountLanguage: AppLanguage)

/** A change made on the Language screen: snackbar "Language changed to {language}" with Undo (04). */
data class LanguageChange(val id: Int, val language: AppLanguage, val previous: LanguagePreference)

data class LanguageUiState(
    val preference: LanguagePreference = LanguagePreference.SYSTEM,
    val deviceLanguage: AppLanguage = AppLanguage.EN,
    /** The language in use (explicit choice, else the device language). */
    val language: AppLanguage = AppLanguage.EN,
    val signedIn: Boolean = false,
    val sync: AccountSync = AccountSync.IDLE,
    /** The language being saved, just saved, or that failed to save. */
    val syncLanguage: AppLanguage? = null,
    val error: SaveError? = null,
    val lastSaved: SavedLanguage? = null,
    val conflict: LanguageConflict? = null,
    val change: LanguageChange? = null,
)

/**
 * Account › Language (UX SHAIL-0010) and the language precedence of BFF contract 1.3.0 ("Language precedence
 * (apps)"). A choice applies on the device at once, in place; when signed in, an explicit English/العربية is then
 * saved with `PUT /api/v1/me/preferences`. "Device language" is device-only and never calls the BFF.
 * After each sign-in, `GET /api/v1/me` is read once:
 *
 * | `localeSource` | Device | Action |
 * |---|---|---|
 * | `profile`, same as the app | any | nothing |
 * | `profile`, differs | any | conflict sheet (07) |
 * | `token` / `default` | explicit choice | save it silently |
 * | `token` / `default` | Device language | nothing |
 * | `fallback` | any | nothing; never overwrite |
 */
class LanguageViewModel(
    private val scope: CoroutineScope,
    private val settings: SettingsRepository,
    private val sessionStore: SessionStore,
    private val profile: ProfileApi,
    private val networkMonitor: NetworkMonitor = NetworkMonitor.AlwaysOnline,
    /** Refreshes the tokens after a 401 (signing out if that fails). @return true to retry once. */
    private val refreshSession: suspend () -> Boolean = { false },
    /** Signs out after a second 401. */
    private val signOut: () -> Unit = {},
) {
    private data class Local(
        val sync: AccountSync = AccountSync.IDLE,
        val syncLanguage: AppLanguage? = null,
        val error: SaveError? = null,
        val lastSaved: SavedLanguage? = null,
        val conflict: LanguageConflict? = null,
        val change: LanguageChange? = null,
    )

    private val local = MutableStateFlow(Local())
    private var saveJob: Job? = null
    private var checkJob: Job? = null
    private var reconcileJob: Job? = null
    private var changeIds = 0

    val state: StateFlow<LanguageUiState> = combine(
        settings.languagePreference,
        settings.deviceLanguage,
        settings.language,
        sessionStore.session,
        local,
    ) { preference, device, language, session, l ->
        LanguageUiState(preference, device, language, session != null, l.sync, l.syncLanguage, l.error, l.lastSaved, l.conflict, l.change)
    }.stateIn(
        scope,
        SharingStarted.Eagerly,
        LanguageUiState(
            preference = settings.languagePreference.value,
            deviceLanguage = settings.deviceLanguage.value,
            language = settings.language.value,
            signedIn = sessionStore.session.value != null,
        ),
    )

    init {
        scope.launch {
            var wasSignedIn = false
            sessionStore.session.map { it != null }.distinctUntilChanged().collect { signedIn ->
                if (signedIn && !wasSignedIn) reconcile()
                if (!signedIn && wasSignedIn) resetAccountState()
                wasSignedIn = signedIn
            }
        }
        scope.launch {
            // Offline save failures are retried automatically when the network returns (UX 06).
            var previous: Boolean? = null
            networkMonitor.isOnline().collect { online ->
                val l = local.value
                if (previous == false && online && l.sync == AccountSync.FAILED && l.error?.offline == true) retry()
                previous = online
            }
        }
    }

    /** Language screen option: Device language, English or العربية. Shows the Undo snackbar. */
    fun choose(preference: LanguagePreference) = apply(preference, announce = true)

    /** Top-bar switch: like choosing the other language on the Language screen (apply, then save if signed in). */
    fun toggle() = apply(LanguagePreference.explicit(if (settings.language.value == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN), announce = false)

    /** Snackbar Undo: restores the previous setting and saves it again (another `PUT`, last write wins). */
    fun undo(change: LanguageChange) {
        consumeChange(change)
        if (settings.languagePreference.value == change.previous) return
        settings.setLanguagePreference(change.previous)
        sync(change.previous)
    }

    fun consumeChange(change: LanguageChange) = local.update { if (it.change?.id == change.id) it.copy(change = null) else it }

    /** The Language screen opened: reads the account's saved language in the background for the caption. */
    fun onScreenOpened() {
        if (sessionStore.session.value == null || local.value.sync == AccountSync.SAVING || checkJob?.isActive == true) return
        local.update { it.copy(sync = if (it.sync == AccountSync.FAILED) AccountSync.FAILED else AccountSync.CHECKING) }
        checkJob = scope.launch {
            val saved = (profile.getPreferences() as? BffResult.Success)?.value?.let { p ->
                AppLanguage.fromTag(p.locale)?.let { SavedLanguage(it, p.updatedAt) }
            }
            local.update { it.copy(lastSaved = saved ?: it.lastSaved, sync = if (it.sync == AccountSync.CHECKING) AccountSync.IDLE else it.sync) }
        }
    }

    /** "Try again" (06). */
    fun retry() {
        val l = local.value
        if (l.sync != AccountSync.FAILED) return
        val language = l.syncLanguage ?: settings.languagePreference.value.explicitLanguage ?: return
        save(language)
    }

    /** "Not now" (06): the language stays applied on this phone. */
    fun dismissError() = local.update { if (it.sync == AccountSync.FAILED) it.copy(sync = AccountSync.IDLE, error = null) else it }

    /** Conflict sheet, "use it here and save it to my account". */
    fun keepPhoneLanguage() {
        val conflict = local.value.conflict ?: return
        local.update { it.copy(conflict = null) }
        save(conflict.phoneLanguage)
    }

    /** Conflict sheet, "use my account's language": applied as an explicit choice on the device, no call. */
    fun useAccountLanguage() {
        val conflict = local.value.conflict ?: return
        local.update { it.copy(conflict = null) }
        settings.setLanguagePreference(LanguagePreference.explicit(conflict.accountLanguage))
    }

    /** Conflict sheet, "Ask me later" (or dismissed): nothing changes, nothing is saved. */
    fun askLater() = local.update { it.copy(conflict = null) }

    private fun apply(preference: LanguagePreference, announce: Boolean) {
        val previous = settings.languagePreference.value
        if (preference == previous) return
        settings.setLanguagePreference(preference)
        if (announce) local.update { it.copy(change = LanguageChange(++changeIds, settings.language.value, previous)) }
        sync(preference)
    }

    private fun sync(preference: LanguagePreference) {
        val language = preference.explicitLanguage
        if (language == null) {
            // Device language is a device-only setting: the account keeps the last explicit choice.
            saveJob?.cancel()
            local.update { it.copy(sync = if (it.sync == AccountSync.CHECKING) it.sync else AccountSync.IDLE, syncLanguage = null, error = null) }
            return
        }
        save(language)
    }

    private fun save(language: AppLanguage) {
        if (sessionStore.session.value == null) return
        checkJob?.cancel()
        saveJob?.cancel()
        local.update { it.copy(sync = AccountSync.SAVING, syncLanguage = language, error = null) }
        saveJob = scope.launch {
            var refreshed = false
            var waitedForRateLimit = false
            while (true) {
                when (val result = profile.putPreferences(language.tag)) {
                    is BffResult.Success -> {
                        val saved = SavedLanguage(AppLanguage.fromTag(result.value.locale) ?: language, result.value.updatedAt)
                        local.update { it.copy(sync = AccountSync.SAVED, error = null, lastSaved = saved) }
                        return@launch
                    }
                    BffResult.Offline -> {
                        fail(SaveError(code = null, offline = true))
                        return@launch
                    }
                    is BffResult.Failure -> when {
                        result.httpStatus == 401 && !refreshed -> {
                            refreshed = true
                            if (!refreshSession()) return@launch // signed out: the session observer resets the state
                        }
                        result.httpStatus == 401 -> {
                            signOut()
                            return@launch
                        }
                        result.httpStatus == 429 && !waitedForRateLimit -> {
                            waitedForRateLimit = true
                            delay((result.retryAfterSeconds ?: DEFAULT_RETRY_AFTER_S).coerceIn(1, MAX_RETRY_AFTER_S) * 1_000L)
                        }
                        else -> {
                            fail(SaveError(code = result.code, offline = false))
                            return@launch
                        }
                    }
                }
            }
        }
    }

    private fun fail(error: SaveError) = local.update { it.copy(sync = AccountSync.FAILED, error = error) }

    private fun reconcile() {
        reconcileJob?.cancel()
        reconcileJob = scope.launch {
            val me = (profile.getMe() as? BffResult.Success)?.value ?: return@launch
            val inUse = settings.language.value
            when (me.localeSource) {
                LocaleSource.PROFILE -> {
                    val account = AppLanguage.fromTag(me.locale) ?: return@launch
                    if (account != inUse) local.update { it.copy(conflict = LanguageConflict(inUse, account)) }
                }
                LocaleSource.TOKEN, LocaleSource.DEFAULT -> settings.languagePreference.value.explicitLanguage?.let { save(it) }
                LocaleSource.FALLBACK, null -> Unit
            }
        }
    }

    private fun resetAccountState() {
        saveJob?.cancel()
        checkJob?.cancel()
        reconcileJob?.cancel()
        local.update { Local(change = it.change) }
    }

    companion object {
        const val DEFAULT_RETRY_AFTER_S = 5
        const val MAX_RETRY_AFTER_S = 60
    }
}
