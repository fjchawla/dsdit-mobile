package ae.gov.rta.shail.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `Status` in openapi-bff.yaml 1.0.0. */
@Serializable
enum class HealthStatus {
    @SerialName("UP") UP,
    @SerialName("DEGRADED") DEGRADED,
    @SerialName("DOWN") DOWN,
}

/** `ComponentHealth` in openapi-bff.yaml. Clients ignore component names they do not know. */
@Serializable
data class ComponentHealth(
    val name: String,
    val status: HealthStatus,
)

/** `Health` in openapi-bff.yaml: the body of `GET /api/v1/health` (200 and 503). */
@Serializable
data class Health(
    val status: HealthStatus,
    val version: String,
    val timestamp: String,
    val components: List<ComponentHealth> = emptyList(),
)

/** RFC 9457 `Problem` with the S'hail extensions `code`, `correlationId`, `requestId` and `reference`. */
@Serializable
data class Problem(
    val type: String? = null,
    val title: String? = null,
    val status: Int? = null,
    val detail: String? = null,
    val instance: String? = null,
    val code: String? = null,
    val correlationId: String? = null,
    val requestId: String? = null,
    val reference: String? = null,
)
