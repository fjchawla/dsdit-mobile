package ae.gov.rta.shail.auth

/** The signed-in customer. Held in memory for the app session ("don't ask customers to sign in again"). */
data class Session(
    val displayName: String,
    val givenName: String,
    val initials: String,
    val accessToken: String,
    val idToken: String? = null,
    val refreshToken: String? = null,
)

class AuthCancelledException : Exception("Sign-in was cancelled")
class AuthFailedException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Opens the system browser on the authorization URL and returns the redirect URL it lands on. */
fun interface AuthBrowser {
    /**
     * @return the full redirect URL (`ae.gov.rta.shail:/oauth2redirect?code=…&state=…`).
     * @throws AuthCancelledException when the customer closes the browser.
     */
    suspend fun authorize(authorizationUrl: String, redirectUri: String): String
}

interface AuthService {
    suspend fun signIn(): Session
    suspend fun signOut(session: Session)

    /**
     * Gets fresh tokens with the session's refresh token (a BFF 401 is retried once after this).
     * @throws AuthFailedException when the session cannot be refreshed; the caller then signs out.
     */
    suspend fun refresh(session: Session): Session = throw AuthFailedException("Refresh not supported")
}

internal fun initialsOf(givenName: String?, familyName: String?, fallback: String): String {
    // First letter of the first name and of the last word of the family name ("Ahmed Al Mansoori" -> "AM").
    val words = listOfNotNull(givenName, familyName).joinToString(" ").ifBlank { fallback }
        .split(' ', '.', '_').filter { it.isNotBlank() }
    return when (words.size) {
        0 -> "?"
        1 -> words[0].first().uppercase()
        else -> words.first().first().uppercase() + words.last().first().uppercase()
    }
}
