package ae.gov.rta.shail.auth

/**
 * Keycloak (application realm) settings. Public client: there is never a client secret in the app.
 * Values come from the build configuration (`shail.oidc.*` / `APP_OIDC_ISSUER`, `APP_KC_REALM`).
 */
data class OidcConfig(
    val issuer: String,
    val realm: String,
    val clientId: String,
    val redirectUri: String,
    val scopes: List<String> = listOf("openid", "profile"),
) {
    /** Custom URI scheme of [redirectUri], e.g. `ae.gov.rta.shail`. */
    val redirectScheme: String get() = redirectUri.substringBefore(':')
    val discoveryUrl: String get() = "${issuer.trimEnd('/')}/.well-known/openid-configuration"
}
