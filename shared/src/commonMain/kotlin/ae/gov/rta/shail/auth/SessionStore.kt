package ae.gov.rta.shail.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory session for the life of the app process. Tokens are never written to disk. */
class SessionStore {
    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    fun set(session: Session?) {
        _session.value = session
    }

    fun accessToken(): String? = _session.value?.accessToken
}
