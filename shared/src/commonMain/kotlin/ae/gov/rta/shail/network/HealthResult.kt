package ae.gov.rta.shail.network

import ae.gov.rta.shail.model.Health

/** Outcome of `GET /api/v1/health`, as the app needs it. */
sealed interface HealthResult {
    /** 200 with status UP or DEGRADED. */
    data class Available(val health: Health) : HealthResult

    /**
     * 503 DOWN, 429 or any other HTTP failure.
     * [code] is `Problem.code`, falling back to `SHAIL-SYS-<http status>`.
     * [correlationId] is `Problem.correlationId`, falling back to the `X-Correlation-ID` header.
     */
    data class Unavailable(
        val httpStatus: Int,
        val code: String,
        val correlationId: String?,
        val retryAfterSeconds: Int?,
    ) : HealthResult

    /** No network, DNS failure, connection refused or timeout. */
    data object Offline : HealthResult
}

/** Source of BFF health; implemented by [BffClient], faked in tests. */
fun interface HealthApi {
    suspend fun getHealth(): HealthResult
}
