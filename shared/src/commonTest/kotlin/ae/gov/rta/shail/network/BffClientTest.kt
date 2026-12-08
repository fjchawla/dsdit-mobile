package ae.gov.rta.shail.network

import ae.gov.rta.shail.model.HealthStatus
import ae.gov.rta.shail.model.LocaleSource
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class BffClientTest {
    private fun client(scenario: MockScenario, token: String? = null, lang: String = "en") = BffClient(
        httpClient = createHttpClient(MockBff.engine({ scenario }, latencyMs = 0)),
        baseUrl = "http://localhost:8080",
        appVersion = "0.1.0",
        appPlatform = "android",
        languageTag = { lang },
        accessToken = { token },
        correlationIds = { "11111111-2222-3333-4444-555555555555" },
    )

    @Test
    fun upIsAvailable() = runTest {
        val result = assertIs<HealthResult.Available>(client(MockScenario.UP).getHealth())
        assertEquals(HealthStatus.UP, result.health.status)
        assertEquals("1.0.0", result.health.version)
        assertEquals(3, result.health.components.size)
    }

    @Test
    fun degradedIsAvailableWithStatus() = runTest {
        val result = assertIs<HealthResult.Available>(client(MockScenario.DEGRADED).getHealth())
        assertEquals(HealthStatus.DEGRADED, result.health.status)
    }

    @Test
    fun downIs503WithFallbackCodeRetryAfterAndHeaderCorrelationId() = runTest {
        val result = assertIs<HealthResult.Unavailable>(client(MockScenario.DOWN).getHealth())
        assertEquals(503, result.httpStatus)
        assertEquals("SHAIL-SYS-503", result.code)
        assertEquals(30, result.retryAfterSeconds)
        assertEquals("11111111-2222-3333-4444-555555555555", result.correlationId)
    }

    @Test
    fun rateLimitedUsesProblemCodeAndCorrelationId() = runTest {
        val result = assertIs<HealthResult.Unavailable>(client(MockScenario.RATE_LIMITED).getHealth())
        assertEquals(429, result.httpStatus)
        assertEquals("SHAIL-SYS-429", result.code)
        assertEquals(MockBff.FIXTURE_CORRELATION_ID, result.correlationId)
        assertEquals(10, result.retryAfterSeconds)
    }

    @Test
    fun internalErrorHasNoRetryAfter() = runTest {
        val result = assertIs<HealthResult.Unavailable>(client(MockScenario.ERROR).getHealth())
        assertEquals("SHAIL-SYS-500", result.code)
        assertNull(result.retryAfterSeconds)
    }

    @Test
    fun networkFailureIsOffline() = runTest {
        assertEquals(HealthResult.Offline, client(MockScenario.OFFLINE).getHealth())
    }

    @Test
    fun problemWithoutCodeFallsBackToHttpStatus() = runTest {
        val engine = MockEngine { respond("<html>bad gateway</html>", HttpStatusCode.BadGateway, headersOf(HttpHeaders.ContentType, "text/html")) }
        val bff = BffClient(createHttpClient(engine), "http://x", "0.1.0", "ios", { "en" }, correlationIds = { "abc" })
        val result = assertIs<HealthResult.Unavailable>(bff.getHealth())
        assertEquals("SHAIL-SYS-502", result.code)
        assertEquals("abc", result.correlationId)
    }

    @Test
    fun sendsContractHeadersAndBearerToken() = runTest {
        var seen: HttpRequestData? = null
        val engine = MockEngine { request ->
            seen = request
            respond(MockBff.HEALTH_UP, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val bff = BffClient(createHttpClient(engine), "http://localhost:8080", "0.1.0", "ios", { "ar" }, { "tok" }, { "cid-1" })
        bff.getHealth()
        val request = seen!!
        assertEquals("/api/v1/health", request.url.encodedPath)
        assertEquals("cid-1", request.headers["X-Correlation-ID"])
        assertEquals("ar", request.headers[HttpHeaders.AcceptLanguage])
        assertEquals("0.1.0", request.headers["X-App-Version"])
        assertEquals("ios", request.headers["X-App-Platform"])
        assertEquals("Bearer tok", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun anonymousCallHasNoAuthorizationHeader() = runTest {
        var seen: HttpRequestData? = null
        val engine = MockEngine { request ->
            seen = request
            respond(MockBff.HEALTH_UP, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        BffClient(createHttpClient(engine), "http://localhost:8080", "0.1.0", "ios", { "en" }).getHealth()
        assertNull(seen!!.headers[HttpHeaders.Authorization])
    }

    @Test
    fun mockScenarioKeysParse() {
        assertEquals(MockScenario.RATE_LIMITED, MockScenario.fromKey("rate-limited"))
        assertEquals(MockScenario.DOWN, MockScenario.fromKey(" DOWN "))
        assertEquals(MockScenario.UP, MockScenario.fromKey("nonsense"))
    }

    // --- /api/v1/me and /api/v1/me/preferences (BFF 1.3.0, SHAIL-0010) --------------------------------------------

    private fun profileClient(profile: MockProfile, token: String? = "tok", lang: String = "en", scenario: MockScenario = MockScenario.UP) = BffClient(
        httpClient = createHttpClient(MockBff.engine({ scenario }, latencyMs = 0, profile = { profile }, now = { "2026-12-08T07:24:00Z" })),
        baseUrl = "http://localhost:8080",
        appVersion = "0.1.0",
        appPlatform = "android",
        languageTag = { lang },
        accessToken = { token },
        correlationIds = { "11111111-2222-3333-4444-555555555555" },
    )

    @Test
    fun meExamplesDecode() = runTest {
        val none = assertIs<BffResult.Success<ae.gov.rta.shail.model.Me>>(profileClient(MockProfile.NONE).getMe()).value
        assertEquals(LocaleSource.DEFAULT, none.localeSource)
        assertEquals("en", none.locale)
        assertEquals(LocaleSource.TOKEN, assertIs<BffResult.Success<ae.gov.rta.shail.model.Me>>(profileClient(MockProfile.TOKEN).getMe()).value.localeSource)
        val saved = assertIs<BffResult.Success<ae.gov.rta.shail.model.Me>>(profileClient(MockProfile.SAVED_AR).getMe()).value
        assertEquals(LocaleSource.PROFILE, saved.localeSource)
        assertEquals("ar", saved.locale)
        assertEquals(LocaleSource.FALLBACK, assertIs<BffResult.Success<ae.gov.rta.shail.model.Me>>(profileClient(MockProfile.FALLBACK).getMe()).value.localeSource)
    }

    @Test
    fun putSavesAndMeThenReportsTheProfile() = runTest {
        val bff = profileClient(MockProfile.NONE)
        assertEquals(null, assertIs<BffResult.Success<ae.gov.rta.shail.model.Preferences>>(bff.getPreferences()).value.locale)
        val saved = assertIs<BffResult.Success<ae.gov.rta.shail.model.Preferences>>(bff.putPreferences("ar")).value
        assertEquals("ar", saved.locale)
        assertEquals("2026-12-08T07:24:00Z", saved.updatedAt)
        val me = assertIs<BffResult.Success<ae.gov.rta.shail.model.Me>>(bff.getMe()).value
        assertEquals(LocaleSource.PROFILE, me.localeSource)
        assertEquals("ar", me.locale)
        assertEquals("ar", assertIs<BffResult.Success<ae.gov.rta.shail.model.Preferences>>(bff.getPreferences()).value.locale)
    }

    @Test
    fun putUnavailableIsTheProblemWithCodeReferenceAndRetryAfter() = runTest {
        val failure = assertIs<BffResult.Failure>(profileClient(MockProfile.SAVE_ERROR).putPreferences("en"))
        assertEquals(503, failure.httpStatus)
        assertEquals("SHAIL-SYS-503", failure.code)
        assertEquals("BFF-503-1C2D", failure.reference)
        assertEquals("5c7e9a1b-2d3f-4a5b-8c6d-7e8f9a0b1c2d", failure.correlationId)
        assertEquals(5, failure.retryAfterSeconds)
    }

    @Test
    fun putUnsupportedLocaleIsProfile001() = runTest {
        assertEquals("SHAIL-PROFILE-001", assertIs<BffResult.Failure>(profileClient(MockProfile.NONE).putPreferences("fr")).code)
    }

    @Test
    fun withoutATokenTheProblemIsUnauthorized() = runTest {
        val failure = assertIs<BffResult.Failure>(profileClient(MockProfile.NONE, token = null, lang = "ar").getPreferences())
        assertEquals(401, failure.httpStatus)
        assertEquals("SHAIL-SYS-401", failure.code)
        assertEquals("BFF-401-5A6B", failure.reference)
    }

    @Test
    fun preferencesOfflineAndFallback() = runTest {
        assertEquals(BffResult.Offline, profileClient(MockProfile.NONE, scenario = MockScenario.OFFLINE).putPreferences("ar"))
        assertEquals(503, assertIs<BffResult.Failure>(profileClient(MockProfile.FALLBACK).getPreferences()).httpStatus)
    }

    @Test
    fun putSendsJsonBodyAndContractHeaders() = runTest {
        var seen: HttpRequestData? = null
        var body = ""
        val engine = MockEngine { request ->
            seen = request
            body = request.body.toByteArray().decodeToString()
            respond("""{"locale":"ar","updatedAt":"2026-12-20T08:45:12Z"}""", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val bff = BffClient(createHttpClient(engine), "http://localhost:8080", "0.1.0", "ios", { "ar" }, { "tok" }, { "cid-2" })
        assertIs<BffResult.Success<ae.gov.rta.shail.model.Preferences>>(bff.putPreferences("ar"))
        val request = seen!!
        assertEquals(HttpMethod.Put, request.method)
        assertEquals("/api/v1/me/preferences", request.url.encodedPath)
        assertEquals("""{"locale":"ar"}""", body)
        assertEquals("application/json", request.body.contentType?.withoutParameters()?.toString())
        assertEquals("cid-2", request.headers["X-Correlation-ID"])
        assertEquals("ar", request.headers[HttpHeaders.AcceptLanguage])
        assertEquals("ios", request.headers["X-App-Platform"])
        assertEquals("0.1.0", request.headers["X-App-Version"])
        assertEquals("Bearer tok", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun mockProfileKeysParse() {
        assertEquals(MockProfile.SAVED_EN, MockProfile.fromKey("saved-en"))
        assertEquals(MockProfile.SAVE_ERROR, MockProfile.fromKey(" SAVE-ERROR "))
        assertEquals(MockProfile.NONE, MockProfile.fromKey("nonsense"))
    }
}
