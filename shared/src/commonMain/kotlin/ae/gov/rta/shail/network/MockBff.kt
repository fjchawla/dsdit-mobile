package ae.gov.rta.shail.network

import ae.gov.rta.shail.model.Me
import ae.gov.rta.shail.model.LocaleSource
import ae.gov.rta.shail.model.Preferences
import ae.gov.rta.shail.model.PreferencesUpdate
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.io.IOException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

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
 * The signed-in customer's account in the mock BFF (`shail.bff.mockProfile`, see PLATFORM.md). It sets what
 * `GET /api/v1/me` says at sign-in; afterwards `PUT /api/v1/me/preferences` updates it like profile-service does.
 */
enum class MockProfile(val key: String) {
    /** `noPreference` example: no saved language, no locale claim (`localeSource: default`). */
    NONE("none"),

    /** `fromToken` example: no saved language, `en` from the token claim (`localeSource: token`). */
    TOKEN("token"),

    /** Saved English (`localeSource: profile`): an Arabic phone gets the conflict sheet (07). */
    SAVED_EN("saved-en"),

    /** `savedArabic` example: saved Arabic (`localeSource: profile`). */
    SAVED_AR("saved-ar"),

    /** `profileUnavailable` example: `/me` answers `localeSource: fallback`; preference calls get 503. */
    FALLBACK("fallback"),

    /** As [NONE], but every `PUT /api/v1/me/preferences` gets the 503 problem (screen 06). */
    SAVE_ERROR("save-error"),
    ;

    companion object {
        fun fromKey(key: String): MockProfile = entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) } ?: NONE
    }
}

/**
 * Mock BFF built from the examples in `openapi-bff.yaml` (1.0.0 health, 1.3.0 `/me` and `/me/preferences`), so
 * the app runs without the backend. Unknown paths under `/api/` return the contract's 404 problem.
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

    const val FIXTURE_SUBJECT = "3f6a2d1e-8b7c-4d5e-9f01-23456789abcd"

    /** `PUT /api/v1/me/preferences` 503 example `unavailableEnglish`. */
    val PROBLEM_PREFERENCES_UNAVAILABLE_EN = """
        {"type":"https://errors.shail.rta.ae/service-unavailable","title":"Service unavailable","status":503,
         "detail":"The service is temporarily unavailable. Please try again shortly.","code":"SHAIL-SYS-503",
         "requestId":"5c7e9a1b-2d3f-4a5b-8c6d-7e8f9a0b1c2d","correlationId":"5c7e9a1b-2d3f-4a5b-8c6d-7e8f9a0b1c2d",
         "reference":"BFF-503-1C2D","timestamp":"2026-12-20T08:45:12Z"}
    """.trimIndent()

    /** `ServiceUnavailable` example `unavailableArabic`. */
    val PROBLEM_PREFERENCES_UNAVAILABLE_AR = """
        {"type":"https://errors.shail.rta.ae/service-unavailable","title":"الخدمة غير متاحة","status":503,
         "detail":"الخدمة غير متاحة مؤقتًا. حاول مرة أخرى بعد قليل.","code":"SHAIL-SYS-503",
         "requestId":"2b4d6f80-1a3c-4e5f-9a7b-c8d9e0f1a2b3","correlationId":"2b4d6f80-1a3c-4e5f-9a7b-c8d9e0f1a2b3",
         "reference":"BFF-503-A2B3","timestamp":"2026-12-20T08:45:12Z"}
    """.trimIndent()

    /** `Unauthorized` example `unauthorizedArabic` (and its English equivalent). */
    fun problemUnauthorized(arabic: Boolean) = """
        {"type":"https://errors.shail.rta.ae/unauthorized","title":"${if (arabic) "غير مصرّح" else "Unauthorized"}","status":401,
         "detail":"${if (arabic) "يلزم رمز وصول صالح." else "A valid access token is required."}","code":"SHAIL-SYS-401",
         "requestId":"8e1f2a3b-4c5d-4e6f-9a0b-1c2d3e4f5a6b","correlationId":"8e1f2a3b-4c5d-4e6f-9a0b-1c2d3e4f5a6b",
         "reference":"BFF-401-5A6B","timestamp":"2026-12-20T08:45:12Z"}
    """.trimIndent()

    /** 400 example `unsupportedLocale`. */
    val PROBLEM_UNSUPPORTED_LOCALE = """
        {"type":"https://errors.shail.rta.ae/unsupported-locale","title":"Language not supported","status":400,
         "detail":"Choose English or Arabic.","instance":"/api/v1/me/preferences","code":"SHAIL-PROFILE-001",
         "requestId":"7d0c1f2e-3a4b-4c5d-8e6f-7a8b9c0d1e2f","correlationId":"7d0c1f2e-3a4b-4c5d-8e6f-7a8b9c0d1e2f",
         "reference":"BFF-400-1E2F","timestamp":"2026-12-20T08:45:12Z"}
    """.trimIndent()

    /** Fixture `updatedAt` of a preference saved "from another device" (examples `saved`). */
    const val FIXTURE_UPDATED_AT = "2026-12-02T05:05:00Z"

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = true; encodeDefaults = true }

    private const val JSON = "application/json"
    private const val PROBLEM_JSON = "application/problem+json"

    /**
     * @param scenario what `GET /api/v1/health` returns.
     * @param latencyMs simulated latency, so the loading state is visible in the app.
     * @param profile the signed-in customer's account (`/api/v1/me`, `/api/v1/me/preferences`).
     * @param now the clock for `updatedAt` of saved preferences.
     */
    @OptIn(ExperimentalTime::class)
    fun engine(
        scenario: () -> MockScenario,
        latencyMs: Long = 600,
        profile: () -> MockProfile = { MockProfile.NONE },
        now: () -> String = { Clock.System.now().toString() },
    ): MockEngine {
        // The account's saved preference, as profile-service would hold it. Seeded from [profile] on first use.
        var saved: Preferences? = null
        fun savedPreferences(): Preferences = saved ?: when (profile()) {
            MockProfile.SAVED_EN -> Preferences("en", FIXTURE_UPDATED_AT)
            MockProfile.SAVED_AR -> Preferences("ar", FIXTURE_UPDATED_AT)
            else -> Preferences(null, null)
        }.also { saved = it }

        return MockEngine { request ->
            if (latencyMs > 0) delay(latencyMs)
            val correlationId = request.headers[BffClient.HEADER_CORRELATION_ID] ?: FIXTURE_CORRELATION_ID
            fun headers(contentType: String, vararg extra: Pair<String, String>) = headersOf(
                HttpHeaders.ContentType to listOf(contentType),
                BffClient.HEADER_CORRELATION_ID to listOf(correlationId),
                HttpHeaders.CacheControl to listOf("no-store"),
                *extra.map { it.first to listOf(it.second) }.toTypedArray(),
            )
            val arabic = request.headers[HttpHeaders.AcceptLanguage]?.startsWith("ar") == true
            val contentLanguage = HttpHeaders.ContentLanguage to if (arabic) "ar" else "en"
            val path = request.url.encodedPath
            if (path == BffClient.ME_PATH || path == BffClient.PREFERENCES_PATH) {
                if (scenario() == MockScenario.OFFLINE) throw IOException("Mock BFF: offline")
                if (request.headers[HttpHeaders.Authorization]?.startsWith("Bearer ") != true) {
                    return@MockEngine respond(problemUnauthorized(arabic), HttpStatusCode.Unauthorized, headers(PROBLEM_JSON, contentLanguage))
                }
                val account = profile()
                val unavailable = if (arabic) PROBLEM_PREFERENCES_UNAVAILABLE_AR else PROBLEM_PREFERENCES_UNAVAILABLE_EN
                fun respond503() = respond(unavailable, HttpStatusCode.ServiceUnavailable, headers(PROBLEM_JSON, contentLanguage, HttpHeaders.RetryAfter to "5"))
                return@MockEngine when {
                    path == BffClient.ME_PATH && request.method == HttpMethod.Get -> {
                        val stored = savedPreferences()
                        val me = when {
                            account == MockProfile.FALLBACK -> Me(FIXTURE_SUBJECT, "Ahmed", "AM", "en", LocaleSource.FALLBACK, listOf("customer"))
                            stored.locale != null -> Me(FIXTURE_SUBJECT, "Ahmed", "AM", stored.locale, LocaleSource.PROFILE, listOf("customer"))
                            account == MockProfile.TOKEN -> Me(FIXTURE_SUBJECT, "Ahmed", "AM", "en", LocaleSource.TOKEN, listOf("customer"))
                            else -> Me(FIXTURE_SUBJECT, "Ahmed", "AM", "en", LocaleSource.DEFAULT, listOf("customer"))
                        }
                        respond(json.encodeToString(Me.serializer(), me), HttpStatusCode.OK, headers(JSON, contentLanguage))
                    }
                    account == MockProfile.FALLBACK -> respond503()
                    request.method == HttpMethod.Get ->
                        respond(json.encodeToString(Preferences.serializer(), savedPreferences()), HttpStatusCode.OK, headers(JSON, contentLanguage))
                    request.method == HttpMethod.Put -> {
                        if (account == MockProfile.SAVE_ERROR) return@MockEngine respond503()
                        val body = runCatching { json.decodeFromString(PreferencesUpdate.serializer(), request.body.toByteArray().decodeToString()) }.getOrNull()
                        if (body == null || body.locale !in setOf("en", "ar")) {
                            return@MockEngine respond(PROBLEM_UNSUPPORTED_LOCALE, HttpStatusCode.BadRequest, headers(PROBLEM_JSON, contentLanguage))
                        }
                        val stored = Preferences(body.locale, now()).also { saved = it }
                        respond(json.encodeToString(Preferences.serializer(), stored), HttpStatusCode.OK, headers(JSON, contentLanguage))
                    }
                    else -> respond(PROBLEM_NOT_FOUND, HttpStatusCode.MethodNotAllowed, headers(PROBLEM_JSON))
                }
            }
            if (path != BffClient.HEALTH_PATH) {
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
}
