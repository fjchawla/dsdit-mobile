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

    @Test
    fun deviceLanguageIsTheDefaultAndFollowsTheDevice() {
        val store = InMemoryPreferencesStore()
        val settings = SettingsRepository(store, "en-US")
        assertEquals(LanguagePreference.SYSTEM, settings.languagePreference.value)
        settings.updateDeviceLanguage("ar-AE")
        assertEquals(AppLanguage.AR, settings.deviceLanguage.value)
        assertEquals(AppLanguage.AR, settings.language.value)
        assertEquals(null, store.getString(SettingsRepository.KEY_LOCALE)) // following the device writes nothing
    }

    @Test
    fun explicitChoiceWinsOverTheDeviceUntilDeviceLanguageIsChosenAgain() {
        val store = InMemoryPreferencesStore()
        val settings = SettingsRepository(store, "ar")
        settings.setLanguagePreference(LanguagePreference.EN)
        settings.updateDeviceLanguage("ar-SA")
        assertEquals(AppLanguage.EN, settings.language.value)
        settings.setLanguagePreference(LanguagePreference.SYSTEM)
        assertEquals(AppLanguage.AR, settings.language.value)
        assertEquals("system", store.getString(SettingsRepository.KEY_LOCALE))
        assertEquals(LanguagePreference.SYSTEM, SettingsRepository(store, "en").languagePreference.value)
        assertEquals(AppLanguage.EN, SettingsRepository(store, "en").language.value)
    }

    @Test
    fun shail0007ValuesStillLoadAsExplicitChoices() {
        val store = InMemoryPreferencesStore(mapOf(SettingsRepository.KEY_LOCALE to "ar"))
        val settings = SettingsRepository(store, "en")
        assertEquals(LanguagePreference.AR, settings.languagePreference.value)
        assertEquals(AppLanguage.AR, settings.language.value)
    }
}
