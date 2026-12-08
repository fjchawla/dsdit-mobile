package ae.gov.rta.shail.network

import ae.gov.rta.shail.model.Me
import ae.gov.rta.shail.model.Preferences

/** Outcome of a token-protected BFF call (`/api/v1/me`, `/api/v1/me/preferences`). */
sealed interface BffResult<out T> {
    data class Success<T>(val value: T) : BffResult<T>

    /**
     * Any HTTP failure. [code] is `Problem.code`, falling back to `SHAIL-SYS-<http status>`;
     * [correlationId] is `Problem.correlationId`, falling back to the `X-Correlation-ID` header.
     */
    data class Failure(
        val httpStatus: Int,
        val code: String,
        val correlationId: String? = null,
        val reference: String? = null,
        val retryAfterSeconds: Int? = null,
    ) : BffResult<Nothing>

    /** No network, DNS failure, connection refused or timeout. */
    data object Offline : BffResult<Nothing>
}

/** The customer's identity and saved language (BFF 1.3.0); implemented by [BffClient], faked in tests. */
interface ProfileApi {
    /** `GET /api/v1/me`. */
    suspend fun getMe(): BffResult<Me>

    /** `GET /api/v1/me/preferences`. */
    suspend fun getPreferences(): BffResult<Preferences>

    /** `PUT /api/v1/me/preferences {locale}` with `en` or `ar`. Idempotent, last write wins. */
    suspend fun putPreferences(locale: String): BffResult<Preferences>
}
