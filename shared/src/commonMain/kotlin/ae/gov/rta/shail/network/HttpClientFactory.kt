package ae.gov.rta.shail.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** The platform HTTP engine: OkHttp on Android, Darwin (NSURLSession) on iOS. */
expect fun platformHttpEngine(): HttpClientEngine

/** Request timeout for the BFF (UX: the launch request times out into the unreachable variant after 10 s). */
const val BFF_REQUEST_TIMEOUT_MS: Long = 10_000

fun createHttpClient(engine: HttpClientEngine): HttpClient = HttpClient(engine) {
    expectSuccess = false
    install(HttpTimeout) {
        requestTimeoutMillis = BFF_REQUEST_TIMEOUT_MS
        connectTimeoutMillis = BFF_REQUEST_TIMEOUT_MS
        socketTimeoutMillis = BFF_REQUEST_TIMEOUT_MS
    }
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
}
