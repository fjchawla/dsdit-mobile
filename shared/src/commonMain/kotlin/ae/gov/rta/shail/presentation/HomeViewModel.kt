package ae.gov.rta.shail.presentation

import ae.gov.rta.shail.model.HealthStatus
import ae.gov.rta.shail.network.HealthApi
import ae.gov.rta.shail.network.HealthResult
import ae.gov.rta.shail.platform.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Home states from the UX flow (screens 05, 01–04, 03 degraded, 06). */
sealed interface HomeUiState {
    /** Screen 05. The skeleton appears only after [SKELETON_DELAY_MS], to avoid a flash. */
    data class Loading(val showSkeleton: Boolean = false) : HomeUiState

    /** Screens 01–04 (UP) and 03 with the degraded notice (DEGRADED). */
    data class Ready(val status: HealthStatus, val noticeDismissed: Boolean = false) : HomeUiState {
        val showDegradedNotice: Boolean get() = status == HealthStatus.DEGRADED && !noticeDismissed
    }

    /** Screen 06, error card: 503 DOWN, 429 or another HTTP failure. */
    data class Unavailable(
        val code: String,
        val reference: String?,
        val retryInSeconds: Int = 0,
    ) : HomeUiState {
        val canRetry: Boolean get() = retryInSeconds <= 0

        /** First 4…last 4 of the correlation ID (UX 06); Copy places the full [reference] on the clipboard. */
        val shortReference: String? get() = reference?.let { shortenReference(it) }
    }

    /** Screen 06, offline card: no network, or the request timed out. */
    data object Offline : HomeUiState
}

const val SKELETON_DELAY_MS = 300L

fun shortenReference(reference: String): String {
    val compact = reference.replace("-", "")
    return if (compact.length <= 8) reference else compact.take(4) + "…" + compact.takeLast(4)
}

/**
 * Drives the home screen from `GET /api/v1/health`. The check runs at launch, when the customer taps
 * Retry, and when the device comes back online from the offline card: never in a polling loop.
 */
class HomeViewModel(
    private val scope: CoroutineScope,
    private val bff: HealthApi,
    private val networkMonitor: NetworkMonitor = NetworkMonitor.AlwaysOnline,
) {
    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var started = false
    private var noticeDismissed = false
    private var loadJob: Job? = null
    private var countdownJob: Job? = null

    /** Called once when the app starts; later calls do nothing. */
    fun start() {
        if (started) return
        started = true
        load()
        scope.launch {
            var previous: Boolean? = null
            networkMonitor.isOnline().collect { online ->
                if (previous == false && online && _state.value is HomeUiState.Offline) load()
                previous = online
            }
        }
    }

    fun retry() {
        val current = _state.value
        if (current is HomeUiState.Loading) return
        if (current is HomeUiState.Unavailable && !current.canRetry) return
        load()
    }

    /** Hides the degraded notice for the rest of the session. */
    fun dismissNotice() {
        noticeDismissed = true
        val current = _state.value
        if (current is HomeUiState.Ready) _state.value = current.copy(noticeDismissed = true)
    }

    private fun load() {
        loadJob?.cancel()
        countdownJob?.cancel()
        _state.value = HomeUiState.Loading(showSkeleton = false)
        loadJob = scope.launch {
            val skeleton = launch {
                delay(SKELETON_DELAY_MS)
                if (_state.value is HomeUiState.Loading) _state.value = HomeUiState.Loading(showSkeleton = true)
            }
            val result = bff.getHealth()
            skeleton.cancel()
            _state.value = when (result) {
                is HealthResult.Available -> HomeUiState.Ready(result.health.status, noticeDismissed)
                is HealthResult.Unavailable -> HomeUiState.Unavailable(
                    code = result.code,
                    reference = result.correlationId,
                    retryInSeconds = result.retryAfterSeconds ?: 0,
                )
                HealthResult.Offline -> HomeUiState.Offline
            }
            (result as? HealthResult.Unavailable)?.retryAfterSeconds?.let { startCountdown(it) }
        }
    }

    /** Honours `Retry-After`: Retry stays disabled, showing "Try again in N s", until it passes. */
    private fun startCountdown(seconds: Int) {
        countdownJob = scope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1_000)
                remaining--
                val current = _state.value as? HomeUiState.Unavailable ?: return@launch
                _state.value = current.copy(retryInSeconds = remaining)
            }
        }
    }
}
