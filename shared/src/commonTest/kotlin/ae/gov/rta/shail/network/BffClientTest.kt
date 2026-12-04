package ae.gov.rta.shail.network

import ae.gov.rta.shail.model.HealthStatus
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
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
}
