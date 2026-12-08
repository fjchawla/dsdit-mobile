package ae.gov.rta.shail.auth

import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.URLBuilder
import io.ktor.http.decodeURLQueryComponent
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
internal data class OidcDiscovery(
    @SerialName("authorization_endpoint") val authorizationEndpoint: String,
    @SerialName("token_endpoint") val tokenEndpoint: String,
    @SerialName("end_session_endpoint") val endSessionEndpoint: String? = null,
)

@Serializable
internal data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("id_token") val idToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("token_type") val tokenType: String? = null,
)

/**
 * OpenID Connect authorization code flow with PKCE (S256) against the platform Keycloak, application realm,
 * public client `app-mobile`. The browser step is platform specific ([AuthBrowser]); everything else is shared.
 */
class OidcAuthService(
    private val config: OidcConfig,
    private val httpClient: HttpClient,
    private val browser: AuthBrowser,
    private val pkceFactory: () -> Pkce = { Pkce.generate() },
    private val stateFactory: () -> String = { Pkce.base64Url(ae.gov.rta.shail.platform.secureRandomBytes(16)) },
    /** The app language (`en`/`ar`), sent as `ui_locales` so Keycloak shows its pages in it (SHAIL-0010). */
    private val uiLocales: () -> String? = { null },
) : AuthService {
    private val json = Json { ignoreUnknownKeys = true }
    private var discovery: OidcDiscovery? = null

    internal suspend fun discover(): OidcDiscovery = discovery ?: run {
        val response = try {
            httpClient.get(config.discoveryUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AuthFailedException("Sign-in service unreachable", e)
        }
        if (!response.status.isSuccess()) throw AuthFailedException("Discovery failed: HTTP ${response.status.value}")
        json.decodeFromString(OidcDiscovery.serializer(), response.bodyAsText()).also { discovery = it }
    }

    fun authorizationUrl(authorizationEndpoint: String, pkce: Pkce, state: String): String =
        URLBuilder(authorizationEndpoint).apply {
            parameters.append("response_type", "code")
            parameters.append("client_id", config.clientId)
            parameters.append("redirect_uri", config.redirectUri)
            parameters.append("scope", config.scopes.joinToString(" "))
            parameters.append("state", state)
            parameters.append("code_challenge", pkce.challenge)
            parameters.append("code_challenge_method", pkce.method)
            uiLocales()?.takeIf { it.isNotBlank() }?.let { parameters.append("ui_locales", it) }
        }.buildString()

    override suspend fun signIn(): Session {
        val endpoints = discover()
        val pkce = pkceFactory()
        val state = stateFactory()
        val callback = browser.authorize(authorizationUrl(endpoints.authorizationEndpoint, pkce, state), config.redirectUri)
        val params = queryParameters(callback)
        params["error"]?.let { error ->
            if (error == "access_denied") throw AuthCancelledException()
            throw AuthFailedException("Authorization error: $error")
        }
        if (params["state"] != state) throw AuthFailedException("State mismatch")
        val code = params["code"] ?: throw AuthFailedException("No authorization code")

        val response = try {
            httpClient.submitForm(
                url = endpoints.tokenEndpoint,
                formParameters = parameters {
                    append("grant_type", "authorization_code")
                    append("code", code)
                    append("redirect_uri", config.redirectUri)
                    append("client_id", config.clientId)
                    append("code_verifier", pkce.verifier)
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AuthFailedException("Token request failed", e)
        }
        if (!response.status.isSuccess()) throw AuthFailedException("Token request failed: HTTP ${response.status.value}")
        val tokens = json.decodeFromString(TokenResponse.serializer(), response.bodyAsText())
        return sessionFrom(tokens)
    }

    /** Refresh token grant (public client, no secret). Keeps the old refresh token if Keycloak does not rotate it. */
    override suspend fun refresh(session: Session): Session {
        val refresh = session.refreshToken ?: throw AuthFailedException("No refresh token")
        val endpoints = discover()
        val response = try {
            httpClient.submitForm(
                url = endpoints.tokenEndpoint,
                formParameters = parameters {
                    append("grant_type", "refresh_token")
                    append("refresh_token", refresh)
                    append("client_id", config.clientId)
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw AuthFailedException("Refresh failed", e)
        }
        if (!response.status.isSuccess()) throw AuthFailedException("Refresh failed: HTTP ${response.status.value}")
        val tokens = json.decodeFromString(TokenResponse.serializer(), response.bodyAsText())
        return sessionFrom(tokens).let { if (it.refreshToken == null) it.copy(refreshToken = refresh) else it }
    }

    override suspend fun signOut(session: Session) {
        // Ends the Keycloak SSO session too, so the next sign-in asks for credentials again.
        val endSession = discovery?.endSessionEndpoint ?: return
        val refresh = session.refreshToken ?: return
        runCatching {
            httpClient.submitForm(
                url = endSession,
                formParameters = parameters {
                    append("client_id", config.clientId)
                    append("refresh_token", refresh)
                },
            )
        }
    }

    internal fun sessionFrom(tokens: TokenResponse): Session {
        val claims = tokens.idToken?.let { Jwt.claims(it) } ?: Jwt.claims(tokens.accessToken)
        fun claim(name: String) = (claims?.get(name) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val given = claim("given_name")
        val family = claim("family_name")
        val display = claim("name") ?: listOfNotNull(given, family).joinToString(" ").ifBlank { null }
            ?: claim("preferred_username") ?: ""
        return Session(
            displayName = display,
            givenName = given ?: display.substringBefore(' '),
            initials = initialsOf(given, family, display),
            accessToken = tokens.accessToken,
            idToken = tokens.idToken,
            refreshToken = tokens.refreshToken,
        )
    }

    companion object {
        internal fun queryParameters(url: String): Map<String, String> {
            val query = url.substringAfter('?', "").substringBefore('#')
            val fragment = url.substringAfter('#', "")
            return (query.split('&') + fragment.split('&'))
                .filter { it.contains('=') }
                .associate { it.substringBefore('=').decodeURLQueryComponent() to it.substringAfter('=').decodeURLQueryComponent(plusIsSpace = true) }
        }
    }
}

/**
 * Sign-in used with the mock BFF: no browser and no Keycloak. Returns the stub customer of the UX
 * (screen 03: "Good morning, Ahmed", avatar "AM").
 */
class MockAuthService(private val latencyMs: Long = 400) : AuthService {
    override suspend fun signIn(): Session {
        if (latencyMs > 0) kotlinx.coroutines.delay(latencyMs)
        return Session(
            displayName = "Ahmed Al Mansoori",
            givenName = "Ahmed",
            initials = "AM",
            accessToken = "mock-access-token",
        )
    }

    override suspend fun signOut(session: Session) = Unit

    override suspend fun refresh(session: Session): Session = session
}
