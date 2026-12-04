package ae.gov.rta.shail.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsRepositoryTest {
    @Test
    fun firstRunFollowsArabicDeviceLanguageOtherwiseEnglish() {
        assertEquals(AppLanguage.AR, SettingsRepository(InMemoryPreferencesStore(), "ar-AE").language.value)
        assertEquals(AppLanguage.EN, SettingsRepository(InMemoryPreferencesStore(), "fr-FR").language.value)
        assertEquals(ThemePreference.SYSTEM, SettingsRepository(InMemoryPreferencesStore()).theme.value)
    }

    @Test
    fun valuesPersistAcrossInstances() {
        val store = InMemoryPreferencesStore()
        SettingsRepository(store).apply {
            setLanguage(AppLanguage.AR)
            setTheme(ThemePreference.DARK)
        }
        val reloaded = SettingsRepository(store, "en")
        assertEquals(AppLanguage.AR, reloaded.language.value)
        assertEquals(ThemePreference.DARK, reloaded.theme.value)
    }
}
