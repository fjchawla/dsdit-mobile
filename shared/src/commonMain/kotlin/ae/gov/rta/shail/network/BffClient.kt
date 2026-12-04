package ae.gov.rta.shail.network

import ae.gov.rta.shail.model.Health
import ae.gov.rta.shail.model.HealthStatus
import ae.gov.rta.shail.model.Problem
import ae.gov.rta.shail.platform.newCorrelationId
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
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
) : HealthApi {
    private val json = Json { ignoreUnknownKeys = true }

    /** `GET /api/v1/health` (anonymous). Called at launch and on Retry only, never polled. */
    override suspend fun getHealth(): HealthResult {
        val sentCorrelationId = correlationIds()
        val response: HttpResponse = try {
            httpClient.get("$baseUrl/api/v1/health") {
                header(HEADER_CORRELATION_ID, sentCorrelationId)
                header(HttpHeaders.AcceptLanguage, languageTag())
                header(HEADER_APP_VERSION, appVersion)
                header(HEADER_APP_PLATFORM, appPlatform)
                accessToken()?.let { bearerAuth(it) }
            }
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

    companion object {
        const val HEADER_CORRELATION_ID = "X-Correlation-ID"
        const val HEADER_APP_VERSION = "X-App-Version"
        const val HEADER_APP_PLATFORM = "X-App-Platform"
        const val HEALTH_PATH = "/api/v1/health"
    }
}
