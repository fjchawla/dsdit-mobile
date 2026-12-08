package ae.gov.rta.shail.auth

import ae.gov.rta.shail.network.createHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.parseQueryString
import kotlinx.coroutines.test.runTest
import okio.ByteString.Companion.encodeUtf8
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OidcAuthServiceTest {
    private val config = OidcConfig(
        issuer = "http://localhost:8180/realms/app",
        realm = "app",
        clientId = "app-mobile",
        redirectUri = "ae.gov.rta.shail:/oauth2redirect",
    )
    private val pkce = Pkce("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk", "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")

    private fun jwt(payload: String) = "eyJhbGciOiJub25lIn0." + payload.encodeUtf8().base64Url().trimEnd('=') + ".sig"

    private val idToken = jwt("""{"sub":"1","name":"Ahmed Al Mansoori","given_name":"Ahmed","family_name":"Al Mansoori"}""")
    var tokenForm: String? = null

    private val engine = MockEngine { request ->
        val json = headersOf(HttpHeaders.ContentType, "application/json")
        when (request.url.encodedPath) {
            "/realms/app/.well-known/openid-configuration" -> respond(
                """{"issuer":"http://localhost:8180/realms/app",
                   "authorization_endpoint":"http://localhost:8180/realms/app/protocol/openid-connect/auth",
                   "token_endpoint":"http://localhost:8180/realms/app/protocol/openid-connect/token",
                   "end_session_endpoint":"http://localhost:8180/realms/app/protocol/openid-connect/logout"}""",
                HttpStatusCode.OK, json,
            )
            "/realms/app/protocol/openid-connect/token" -> {
                tokenForm = request.body.toByteArray().decodeToString()
                respond("""{"access_token":"AT","id_token":"$idToken","refresh_token":"RT","expires_in":300,"token_type":"Bearer"}""", HttpStatusCode.OK, json)
            }
            else -> respond("", HttpStatusCode.NotFound)
        }
    }

    private fun service(browser: AuthBrowser) =
        OidcAuthService(config, createHttpClient(engine), browser, pkceFactory = { pkce }, stateFactory = { "st4te" })

    @Test
    fun authorizationUrlCarriesPkceS256AndPublicClient() {
        val url = service { _, _ -> "" }.authorizationUrl("http://localhost:8180/realms/app/protocol/openid-connect/auth", pkce, "st4te")
        assertTrue(url.startsWith("http://localhost:8180/realms/app/protocol/openid-connect/auth?"))
        val q = parseQueryString(url.substringAfter('?'))
        assertEquals("code", q["response_type"])
        assertEquals("app-mobile", q["client_id"])
        assertEquals("ae.gov.rta.shail:/oauth2redirect", q["redirect_uri"])
        assertEquals("openid profile", q["scope"])
        assertEquals("st4te", q["state"])
        assertEquals(pkce.challenge, q["code_challenge"])
        assertEquals("S256", q["code_challenge_method"])
        assertTrue("client_secret" !in url)
    }

    @Test
    fun fullFlowExchangesCodeWithVerifierAndReadsNames() = runTest {
        var openedUrl = ""
        val session = service { url, redirect ->
            openedUrl = url
            "$redirect?state=st4te&session_state=x&code=c0de"
        }.signIn()
        assertTrue(openedUrl.contains("code_challenge=${pkce.challenge}"))
        val form = parseQueryString(tokenForm!!)
        assertEquals("authorization_code", form["grant_type"])
        assertEquals("c0de", form["code"])
        assertEquals(pkce.verifier, form["code_verifier"])
        assertEquals("app-mobile", form["client_id"])
        assertEquals(null, form["client_secret"])
        assertEquals("AT", session.accessToken)
        assertEquals("Ahmed Al Mansoori", session.displayName)
        assertEquals("Ahmed", session.givenName)
        assertEquals("AM", session.initials)
    }

    @Test
    fun stateMismatchIsRejected() = runTest {
        assertFailsWith<AuthFailedException> {
            service { _, redirect -> "$redirect?state=evil&code=c0de" }.signIn()
        }
    }

    @Test
    fun accessDeniedIsTreatedAsCancel() = runTest {
        assertFailsWith<AuthCancelledException> {
            service { _, redirect -> "$redirect?error=access_denied&state=st4te" }.signIn()
        }
    }

    @Test
    fun queryParametersAreDecoded() {
        val params = OidcAuthService.queryParameters("ae.gov.rta.shail:/oauth2redirect?code=a%2Bb&state=s+t")
        assertEquals("a+b", params["code"])
        assertEquals("s t", params["state"])
    }

    @Test
    fun initialsFallBackToDisplayName() {
        assertEquals("SC", initialsOf(null, null, "sit.customer"))
        assertEquals("?", initialsOf(null, null, ""))
    }

    @Test
    fun authorizationUrlCarriesUiLocalesForArabicLoginPages() {
        val service = OidcAuthService(config, createHttpClient(engine), { _, _ -> "" }, pkceFactory = { pkce }, stateFactory = { "st4te" }, uiLocales = { "ar" })
        val url = service.authorizationUrl("http://localhost:8180/realms/app/protocol/openid-connect/auth", pkce, "st4te")
        assertEquals("ar", parseQueryString(url.substringAfter('?'))["ui_locales"])
        val withoutLocale = service { _, _ -> "" }.authorizationUrl("http://localhost:8180/realms/app/protocol/openid-connect/auth", pkce, "st4te")
        assertEquals(null, parseQueryString(withoutLocale.substringAfter('?'))["ui_locales"])
    }

    @Test
    fun refreshUsesTheRefreshTokenGrantWithoutASecret() = runTest {
        val service = service { _, _ -> "" }
        val refreshed = service.refresh(Session("Ahmed", "Ahmed", "AM", "OLD", refreshToken = "RT0"))
        assertEquals("AT", refreshed.accessToken)
        val form = parseQueryString(tokenForm!!)
        assertEquals("refresh_token", form["grant_type"])
        assertEquals("RT0", form["refresh_token"])
        assertEquals("app-mobile", form["client_id"])
        assertEquals(null, form["client_secret"])
    }

    @Test
    fun refreshWithoutRefreshTokenFails() = runTest {
        assertFailsWith<AuthFailedException> { service { _, _ -> "" }.refresh(Session("A", "A", "A", "AT")) }
    }
}
