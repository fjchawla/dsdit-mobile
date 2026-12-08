package ae.gov.rta.shail.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `Me.localeSource` in openapi-bff.yaml 1.2.0+: where `Me.locale` came from. */
@Serializable
enum class LocaleSource {
    /** The customer's saved preference (profile-service). */
    @SerialName("profile") PROFILE,

    /** No saved preference; the token's `locale` claim. */
    @SerialName("token") TOKEN,

    /** Neither a saved preference nor a claim: `en`. */
    @SerialName("default") DEFAULT,

    /** The profile store could not be reached: the saved preference is unknown. Never overwrite or ask. */
    @SerialName("fallback") FALLBACK,
}

/** `Me` in openapi-bff.yaml: `GET /api/v1/me`, the signed-in customer. Personal data: never logged. */
@Serializable
data class Me(
    val subject: String,
    val displayName: String,
    val initials: String,
    val locale: String,
    val localeSource: LocaleSource? = null,
    val roles: List<String> = emptyList(),
    val demo: Boolean = false,
)

/** `Preferences` in openapi-bff.yaml: `locale` and `updatedAt` are null when nothing is saved. */
@Serializable
data class Preferences(
    val locale: String? = null,
    val updatedAt: String? = null,
)

/** `PreferencesUpdate`: body of `PUT /api/v1/me/preferences` (`en` or `ar`; there is no "device" value). */
@Serializable
data class PreferencesUpdate(val locale: String)
