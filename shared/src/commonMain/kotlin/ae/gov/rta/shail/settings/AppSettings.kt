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
 * Persisted app preferences: `locale` (en/ar) and `theme` (light/dark/system).
 * The first-run language follows the device language when it is Arabic, otherwise English.
 */
class SettingsRepository(
    private val store: PreferencesStore,
    deviceLanguageTag: String = "en",
) {
    private val _language = MutableStateFlow(
        AppLanguage.fromTag(store.getString(KEY_LOCALE)) ?: AppLanguage.fromTag(deviceLanguageTag) ?: AppLanguage.EN,
    )
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _theme = MutableStateFlow(ThemePreference.fromKey(store.getString(KEY_THEME)) ?: ThemePreference.SYSTEM)
    val theme: StateFlow<ThemePreference> = _theme.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        store.putString(KEY_LOCALE, language.tag)
        _language.value = language
    }

    fun setTheme(theme: ThemePreference) {
        store.putString(KEY_THEME, theme.key)
        _theme.value = theme
    }

    companion object {
        const val KEY_LOCALE = "locale"
        const val KEY_THEME = "theme"
    }
}
