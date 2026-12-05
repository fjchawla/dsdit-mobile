package ae.gov.rta.shail.auth

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okio.ByteString.Companion.decodeBase64

/**
 * Reads the claims of a JWT for display only (name, initials). The app never trusts these claims for
 * authorization: the BFF validates the access token (issuer, signature, audience `shail-bff`).
 */
internal object Jwt {
    fun claims(token: String): JsonObject? {
        val payload = token.split('.').getOrNull(1) ?: return null
        val padded = payload.replace('-', '+').replace('_', '/').let { it + "=".repeat((4 - it.length % 4) % 4) }
        val text = padded.decodeBase64()?.utf8() ?: return null
        return runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
    }
}
