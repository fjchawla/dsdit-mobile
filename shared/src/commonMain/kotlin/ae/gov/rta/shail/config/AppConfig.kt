package ae.gov.rta.shail.config

import ae.gov.rta.shail.auth.OidcConfig
import ae.gov.rta.shail.network.MockProfile
import ae.gov.rta.shail.network.MockScenario

/**
 * Runtime configuration of the app. The defaults come from the build configuration
 * (`gradle.properties`, `-P` or environment variables; see PLATFORM.md), never from code.
 */
data class AppConfig(
    val appVersion: String,
    val bffBaseUrl: String,
    val useMockBff: Boolean,
    val mockScenario: MockScenario,
    val oidc: OidcConfig,
    val mockProfile: MockProfile = MockProfile.NONE,
) {
    companion object {
        fun fromBuild(): AppConfig = AppConfig(
            appVersion = ShailBuildConfig.APP_VERSION,
            bffBaseUrl = ShailBuildConfig.BFF_BASE_URL.trimEnd('/'),
            useMockBff = ShailBuildConfig.MOCK_BFF,
            mockScenario = MockScenario.fromKey(ShailBuildConfig.MOCK_SCENARIO),
            mockProfile = MockProfile.fromKey(ShailBuildConfig.MOCK_PROFILE),
            oidc = OidcConfig(
                issuer = ShailBuildConfig.OIDC_ISSUER.trimEnd('/'),
                realm = ShailBuildConfig.OIDC_REALM,
                clientId = ShailBuildConfig.OIDC_CLIENT_ID,
                redirectUri = ShailBuildConfig.OIDC_REDIRECT_URI,
            ),
        )
    }
}
