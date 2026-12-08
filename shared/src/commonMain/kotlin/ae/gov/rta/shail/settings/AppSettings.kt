package ae.gov.rta.shail.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(val tag: String, val isRtl: Boolean) {
    EN("en", false),
    AR("ar", true),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag?.lowercase()?.substringBefore('-') }
    }
}

/**
 * The customer's language setting (UX SHAIL-0010, Account › Language): follow the device (the default), or an
 * explicit English / العربية. Persisted under `locale` as `system`, `en` or `ar`; a missing value means [SYSTEM],
 * which is how SHAIL-0007 installs (which never wrote `locale` until the customer switched) keep working.
 */
enum class LanguagePreference(val key: String, val explicitLanguage: AppLanguage?) {
    SYSTEM("system", null),
    EN("en", AppLanguage.EN),
    AR("ar", AppLanguage.AR),
    ;

    val isExplicit: Boolean get() = explicitLanguage != null

    companion object {
        fun fromKey(key: String?): LanguagePreference? = entries.firstOrNull { it.key == key?.lowercase() }
        fun explicit(language: AppLanguage): LanguagePreference = if (language == AppLanguage.AR) AR else EN
    }
}

enum class ThemePreference(val key: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system"),
    ;

    companion object {
        fun fromKey(key: String?): ThemePreference? = entries.firstOrNull { it.key == key }
    }
}

/** Key-value persistence: SharedPreferences on Android, NSUserDefaults on iOS. */
interface PreferencesStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

class InMemoryPreferencesStore(initial: Map<String, String> = emptyMap()) : PreferencesStore {
    private val values = initial.toMutableMap()
    override fun getString(key: String): String? = values[key]
    override fun putString(key: String, value: String) {
        values[key] = value
    }
}

/**
 * Persisted app preferences: `locale` (system/en/ar) and `theme` (light/dark/system).
 * With the `system` language (the default) the app follows the device: Arabic when the device language is Arabic,
 * otherwise English. [language] is the language in use; [updateDeviceLanguage] is called by the platform when the
 * device (or Android/iOS per-app) language changes, so "Device language" follows it in place.
 */
class SettingsRepository(
    private val store: PreferencesStore,
    deviceLanguageTag: String = "en",
) {
    private val _languagePreference = MutableStateFlow(LanguagePreference.fromKey(store.getString(KEY_LOCALE)) ?: LanguagePreference.SYSTEM)
    val languagePreference: StateFlow<LanguagePreference> = _languagePreference.asStateFlow()

    private val _deviceLanguage = MutableStateFlow(deviceLanguageOf(deviceLanguageTag))
    /** The device's language as the app supports it (Arabic, otherwise English). */
    val deviceLanguage: StateFlow<AppLanguage> = _deviceLanguage.asStateFlow()

    private val _language = MutableStateFlow(resolve())
    /** The language in use: the explicit choice, else the device language. */
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _theme = MutableStateFlow(ThemePreference.fromKey(store.getString(KEY_THEME)) ?: ThemePreference.SYSTEM)
    val theme: StateFlow<ThemePreference> = _theme.asStateFlow()

    /** Explicit English or Arabic (top-bar switch, Language screen). */
    fun setLanguage(language: AppLanguage) = setLanguagePreference(LanguagePreference.explicit(language))

    fun setLanguagePreference(preference: LanguagePreference) {
        store.putString(KEY_LOCALE, preference.key)
        _languagePreference.value = preference
        _language.value = resolve()
    }

    fun updateDeviceLanguage(tag: String) {
        _deviceLanguage.value = deviceLanguageOf(tag)
        _language.value = resolve()
    }

    fun setTheme(theme: ThemePreference) {
        store.putString(KEY_THEME, theme.key)
        _theme.value = theme
    }

    private fun resolve(): AppLanguage = _languagePreference.value.explicitLanguage ?: _deviceLanguage.value

    companion object {
        const val KEY_LOCALE = "locale"
        const val KEY_THEME = "theme"

        fun deviceLanguageOf(tag: String?): AppLanguage = AppLanguage.fromTag(tag) ?: AppLanguage.EN
    }
}
