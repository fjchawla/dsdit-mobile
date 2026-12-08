package ae.gov.rta.shail.network

import ae.gov.rta.shail.model.Health
import ae.gov.rta.shail.model.HealthStatus
import ae.gov.rta.shail.model.Me
import ae.gov.rta.shail.model.Preferences
import ae.gov.rta.shail.model.PreferencesUpdate
import ae.gov.rta.shail.model.Problem
import ae.gov.rta.shail.platform.newCorrelationId
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * Client of the S'hail BFF (`openapi-bff.yaml`). Every request carries `X-Correlation-ID`,
 * `Accept-Language`, `X-App-Version`, `X-App-Platform` and, when signed in, the Keycloak access token.
 */
class BffClient(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val appVersion: String,
    private val appPlatform: String,
    private val languageTag: () -> String,
    private val accessToken: suspend () -> String? = { null },
    private val correlationIds: () -> String = ::newCorrelationId,
) : HealthApi, ProfileApi {
    private val json = Json { ignoreUnknownKeys = true }

    /** `GET /api/v1/health` (anonymous). Called at launch and on Retry only, never polled. */
    override suspend fun getHealth(): HealthResult {
        val sentCorrelationId = correlationIds()
        val response: HttpResponse = try {
            httpClient.get("$baseUrl$HEALTH_PATH") { contractHeaders(sentCorrelationId) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Connection refused, DNS failure, no route, TLS failure or HttpRequestTimeoutException.
            return HealthResult.Offline
        }

        val status = response.status.value
        val headerCorrelationId = response.headers[HEADER_CORRELATION_ID] ?: sentCorrelationId
        val retryAfter = response.headers[HttpHeaders.RetryAfter]?.trim()?.toIntOrNull()?.takeIf { it > 0 }
        val text = try {
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ""
        }

        if (response.status.isSuccess()) {
            val health = runCatching { json.decodeFromString(Health.serializer(), text) }.getOrNull()
            return if (health != null && health.status != HealthStatus.DOWN) {
                HealthResult.Available(health)
            } else {
                HealthResult.Unavailable(status.coerceAtLeast(500), "SHAIL-SYS-500", headerCorrelationId, null)
            }
        }

        // 503 carries a Health body (DOWN); 429, 5xx and 4xx carry a Problem.
        val problem = runCatching { json.decodeFromString(Problem.serializer(), text) }.getOrNull()
        return HealthResult.Unavailable(
            httpStatus = status,
            code = problem?.code?.takeIf { it.isNotBlank() } ?: "SHAIL-SYS-$status",
            correlationId = problem?.correlationId?.takeIf { it.isNotBlank() } ?: headerCorrelationId,
            retryAfterSeconds = retryAfter,
        )
    }

    /** `GET /api/v1/me`: identity card and the language reconciliation after sign-in (BFF 1.3.0). */
    override suspend fun getMe(): BffResult<Me> = call(Me.serializer()) { cid ->
        httpClient.get("$baseUrl$ME_PATH") { contractHeaders(cid) }
    }

    /** `GET /api/v1/me/preferences`: "Last saved to your account" on the Language screen. */
    override suspend fun getPreferences(): BffResult<Preferences> = call(Preferences.serializer()) { cid ->
        httpClient.get("$baseUrl$PREFERENCES_PATH") { contractHeaders(cid) }
    }

    /** `PUT /api/v1/me/preferences {locale}`, after the app has already switched language in place. */
    override suspend fun putPreferences(locale: String): BffResult<Preferences> = call(Preferences.serializer()) { cid ->
        httpClient.put("$baseUrl$PREFERENCES_PATH") {
            contractHeaders(cid)
            contentType(ContentType.Application.Json)
            setBody(PreferencesUpdate(locale))
        }
    }

    /** Headers every BFF request carries (PLATFORM.md, "BFF endpoints used"). */
    private suspend fun HttpRequestBuilder.contractHeaders(correlationId: String) {
        header(HEADER_CORRELATION_ID, correlationId)
        header(HttpHeaders.AcceptLanguage, languageTag())
        header(HEADER_APP_VERSION, appVersion)
        header(HEADER_APP_PLATFORM, appPlatform)
        accessToken()?.let { bearerAuth(it) }
    }

    private suspend fun <T> call(serializer: KSerializer<T>, send: suspend (correlationId: String) -> HttpResponse): BffResult<T> {
        val sentCorrelationId = correlationIds()
        val response = try {
            send(sentCorrelationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return BffResult.Offline
        }
        val status = response.status.value
        val headerCorrelationId = response.headers[HEADER_CORRELATION_ID] ?: sentCorrelationId
        val text = try {
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ""
        }
        if (response.status.isSuccess()) {
            runCatching { json.decodeFromString(serializer, text) }.getOrNull()?.let { return BffResult.Success(it) }
            return BffResult.Failure(500, "SHAIL-SYS-500", headerCorrelationId)
        }
        val problem = runCatching { json.decodeFromString(Problem.serializer(), text) }.getOrNull()
        return BffResult.Failure(
            httpStatus = status,
            code = problem?.code?.takeIf { it.isNotBlank() } ?: "SHAIL-SYS-$status",
            correlationId = problem?.correlationId?.takeIf { it.isNotBlank() } ?: headerCorrelationId,
            reference = problem?.reference?.takeIf { it.isNotBlank() },
            retryAfterSeconds = response.headers[HttpHeaders.RetryAfter]?.trim()?.toIntOrNull()?.takeIf { it > 0 },
        )
    }

    companion object {
        const val HEADER_CORRELATION_ID = "X-Correlation-ID"
        const val HEADER_APP_VERSION = "X-App-Version"
        const val HEADER_APP_PLATFORM = "X-App-Platform"
        const val HEALTH_PATH = "/api/v1/health"
        const val ME_PATH = "/api/v1/me"
        const val PREFERENCES_PATH = "/api/v1/me/preferences"
    }
}
