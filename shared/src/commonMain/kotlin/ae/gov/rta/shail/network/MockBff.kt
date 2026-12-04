package ae.gov.rta.shail.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.io.IOException
import kotlinx.coroutines.delay

/** Responses the mock BFF can play. Selected with `shail.bff.mockScenario` (see PLATFORM.md). */
enum class MockScenario(val key: String) {
    UP("up"),
    DEGRADED("degraded"),
    DOWN("down"),
    RATE_LIMITED("rate-limited"),
    ERROR("error"),
    OFFLINE("offline"),
    ;

    companion object {
        fun fromKey(key: String): MockScenario = entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) } ?: UP
    }
}

/**
 * Mock BFF built from the examples in `openapi-bff.yaml` 1.0.0, so the app runs without the backend.
 * Unknown paths under `/api/` return the contract's 404 problem.
 */
object MockBff {
    const val FIXTURE_CORRELATION_ID = "3f2a6c1e-8b7d-4e2a-9f10-6d5b2c0a9c1d"

    /** `Health` example `up`. */
    val HEALTH_UP = """
        {"status":"UP","version":"1.0.0","timestamp":"2027-01-15T08:30:00Z",
         "components":[{"name":"discovery","status":"UP"},{"name":"config","status":"UP"},{"name":"cache","status":"UP"}]}
    """.trimIndent()

    /** `Health` example `degraded`. */
    val HEALTH_DEGRADED = """
        {"status":"DEGRADED","version":"1.0.0","timestamp":"2027-01-15T08:30:00Z",
         "components":[{"name":"discovery","status":"UP"},{"name":"config","status":"UP"},{"name":"cache","status":"DOWN"}]}
    """.trimIndent()

    /** 503 `Health` example `maintenance`. */
    val HEALTH_DOWN = """
        {"status":"DOWN","version":"1.0.0","timestamp":"2027-01-15T08:30:00Z",
         "components":[{"name":"gateway","status":"DOWN"}]}
    """.trimIndent()

    /** 429 `Problem` example `rateLimited`. */
    val PROBLEM_RATE_LIMITED = """
        {"type":"https://errors.shail.rta.ae/rate-limited","title":"Too many requests","status":429,
         "detail":"Please wait a moment and try again.","instance":"/api/v1/health",
         "code":"SHAIL-SYS-429","correlationId":"$FIXTURE_CORRELATION_ID"}
    """.trimIndent()

    val PROBLEM_INTERNAL = """
        {"type":"about:blank","title":"Something went wrong","status":500,
         "detail":"Please try again in a few minutes.","instance":"/api/v1/health",
         "code":"SHAIL-SYS-500","correlationId":"$FIXTURE_CORRELATION_ID"}
    """.trimIndent()

    val PROBLEM_NOT_FOUND = """
        {"type":"about:blank","title":"Not found","status":404,"code":"SHAIL-SYS-404","correlationId":"$FIXTURE_CORRELATION_ID"}
    """.trimIndent()

    private const val JSON = "application/json"
    private const val PROBLEM_JSON = "application/problem+json"

    /**
     * @param scenario what `GET /api/v1/health` returns.
     * @param latencyMs simulated latency, so the loading state is visible in the app.
     */
    fun engine(scenario: () -> MockScenario, latencyMs: Long = 600): MockEngine = MockEngine { request ->
        if (latencyMs > 0) delay(latencyMs)
        val correlationId = request.headers[BffClient.HEADER_CORRELATION_ID] ?: FIXTURE_CORRELATION_ID
        fun headers(contentType: String, vararg extra: Pair<String, String>) = headersOf(
            HttpHeaders.ContentType to listOf(contentType),
            BffClient.HEADER_CORRELATION_ID to listOf(correlationId),
            HttpHeaders.CacheControl to listOf("no-store"),
            *extra.map { it.first to listOf(it.second) }.toTypedArray(),
        )
        if (request.url.encodedPath != BffClient.HEALTH_PATH) {
            return@MockEngine respond(PROBLEM_NOT_FOUND, HttpStatusCode.NotFound, headers(PROBLEM_JSON))
        }
        when (scenario()) {
            MockScenario.UP -> respond(HEALTH_UP, HttpStatusCode.OK, headers(JSON, HttpHeaders.ContentLanguage to "en"))
            MockScenario.DEGRADED -> respond(HEALTH_DEGRADED, HttpStatusCode.OK, headers(JSON, HttpHeaders.ContentLanguage to "en"))
            MockScenario.DOWN -> respond(
                HEALTH_DOWN,
                HttpStatusCode.ServiceUnavailable,
                headers(JSON, HttpHeaders.RetryAfter to "30"),
            )
            MockScenario.RATE_LIMITED -> respond(
                PROBLEM_RATE_LIMITED,
                HttpStatusCode.TooManyRequests,
                headers(PROBLEM_JSON, HttpHeaders.RetryAfter to "10", "X-RateLimit-Remaining" to "0"),
            )
            MockScenario.ERROR -> respond(PROBLEM_INTERNAL, HttpStatusCode.InternalServerError, headers(PROBLEM_JSON))
            MockScenario.OFFLINE -> throw IOException("Mock BFF: offline")
        }
    }
}
