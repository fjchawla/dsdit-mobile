package ae.gov.rta.shail.presentation

import ae.gov.rta.shail.model.Health
import ae.gov.rta.shail.model.HealthStatus
import ae.gov.rta.shail.network.HealthApi
import ae.gov.rta.shail.network.HealthResult
import ae.gov.rta.shail.platform.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private class FakeHealthApi(var latencyMs: Long = 1_000, var next: () -> HealthResult) : HealthApi {
        var calls = 0
        override suspend fun getHealth(): HealthResult {
            calls++
            delay(latencyMs)
            return next()
        }
    }

    private fun health(status: HealthStatus) = HealthResult.Available(Health(status, "1.0.0", "2027-01-15T08:30:00Z"))

    private fun TestScope.vm(api: HealthApi, monitor: NetworkMonitor = NetworkMonitor.AlwaysOnline) =
        HomeViewModel(CoroutineScope(StandardTestDispatcher(testScheduler)), api, monitor)

    @Test
    fun startsLoadingThenShowsSkeletonAfterDelayThenReady() = runTest {
        val api = FakeHealthApi { health(HealthStatus.UP) }
        val vm = vm(api)
        vm.start()
        runCurrent()
        assertEquals(HomeUiState.Loading(showSkeleton = false), vm.state.value)
        advanceTimeBy(SKELETON_DELAY_MS + 1)
        assertEquals(HomeUiState.Loading(showSkeleton = true), vm.state.value)
        advanceUntilIdle()
        val ready = assertIs<HomeUiState.Ready>(vm.state.value)
        assertEquals(HealthStatus.UP, ready.status)
        assertFalse(ready.showDegradedNotice)
    }

    @Test
    fun fastResponseNeverShowsSkeleton() = runTest {
        val api = FakeHealthApi(latencyMs = 100) { health(HealthStatus.UP) }
        val vm = vm(api)
        val seen = mutableListOf<HomeUiState>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect { seen += it } }
        vm.start()
        advanceUntilIdle()
        assertFalse(seen.any { it is HomeUiState.Loading && it.showSkeleton })
    }

    @Test
    fun healthIsCheckedOnceAtLaunchNotPolled() = runTest {
        val api = FakeHealthApi { health(HealthStatus.UP) }
        val vm = vm(api)
        vm.start()
        vm.start()
        advanceTimeBy(10 * 60_000)
        assertEquals(1, api.calls)
    }

    @Test
    fun degradedShowsNoticeAndDismissLastsForTheSession() = runTest {
        val api = FakeHealthApi { health(HealthStatus.DEGRADED) }
        val vm = vm(api)
        vm.start()
        advanceUntilIdle()
        assertTrue(assertIs<HomeUiState.Ready>(vm.state.value).showDegradedNotice)
        vm.dismissNotice()
        assertFalse(assertIs<HomeUiState.Ready>(vm.state.value).showDegradedNotice)
        vm.retry()
        advanceUntilIdle()
        assertFalse(assertIs<HomeUiState.Ready>(vm.state.value).showDegradedNotice)
    }

    @Test
    fun unavailableHonoursRetryAfterCountdown() = runTest {
        val api = FakeHealthApi { HealthResult.Unavailable(503, "SHAIL-SYS-503", "3f2a6c1e-8b7d-4e2a-9f10-6d5b2c0a9c1d", 3) }
        val vm = vm(api)
        vm.start()
        advanceTimeBy(1_001)
        val first = assertIs<HomeUiState.Unavailable>(vm.state.value)
        assertEquals("SHAIL-SYS-503", first.code)
        assertEquals("3f2a…9c1d", first.shortReference)
        assertEquals(3, first.retryInSeconds)
        assertFalse(first.canRetry)

        vm.retry() // ignored while counting down
        assertEquals(1, api.calls)

        advanceTimeBy(1_000)
        assertEquals(2, assertIs<HomeUiState.Unavailable>(vm.state.value).retryInSeconds)
        advanceTimeBy(2_000)
        assertTrue(assertIs<HomeUiState.Unavailable>(vm.state.value).canRetry)

        api.next = { health(HealthStatus.UP) }
        vm.retry()
        assertIs<HomeUiState.Loading>(vm.state.value)
        advanceUntilIdle()
        assertIs<HomeUiState.Ready>(vm.state.value)
        assertEquals(2, api.calls)
    }

    @Test
    fun unavailableWithoutRetryAfterCanRetryImmediately() = runTest {
        val api = FakeHealthApi { HealthResult.Unavailable(500, "SHAIL-SYS-500", null, null) }
        val vm = vm(api)
        vm.start()
        advanceUntilIdle()
        val state = assertIs<HomeUiState.Unavailable>(vm.state.value)
        assertTrue(state.canRetry)
        assertEquals(null, state.shortReference)
    }

    @Test
    fun offlineReloadsWhenTheDeviceComesBackOnline() = runTest {
        val online = MutableStateFlow(false)
        val api = FakeHealthApi { HealthResult.Offline }
        val vm = vm(api) { online }
        vm.start()
        advanceUntilIdle()
        assertEquals(HomeUiState.Offline, vm.state.value)
        api.next = { health(HealthStatus.UP) }
        online.value = true
        advanceUntilIdle()
        assertIs<HomeUiState.Ready>(vm.state.value)
        assertEquals(2, api.calls)
    }

    @Test
    fun retryWhileLoadingIsIgnored() = runTest {
        val api = FakeHealthApi { health(HealthStatus.UP) }
        val vm = vm(api)
        vm.start()
        runCurrent()
        vm.retry()
        advanceUntilIdle()
        assertEquals(1, api.calls)
    }

    @Test
    fun shortenReferenceKeepsShortValues() {
        assertEquals("abc", shortenReference("abc"))
        assertEquals("3f2a…9c1d", shortenReference("3f2a6c1e-8b7d-4e2a-9f10-6d5b2c0a9c1d"))
    }
}

