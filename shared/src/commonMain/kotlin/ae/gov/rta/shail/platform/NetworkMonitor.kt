package ae.gov.rta.shail.platform

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Reports connectivity, so the offline card can reload S'hail when the device comes back online.
 * It is an event source only: the health check still runs only at launch, on Retry and on reconnect.
 */
fun interface NetworkMonitor {
    fun isOnline(): Flow<Boolean>

    companion object {
        val AlwaysOnline = NetworkMonitor { flowOf(true) }
    }
}
