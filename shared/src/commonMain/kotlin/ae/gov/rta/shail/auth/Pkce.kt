package ae.gov.rta.shail.auth

import ae.gov.rta.shail.platform.secureRandomBytes
import okio.ByteString.Companion.encodeUtf8
import okio.ByteString.Companion.toByteString

/** RFC 7636 proof key. Only the S256 method is used. */
data class Pkce(val verifier: String, val challenge: String) {
    val method: String get() = "S256"

    companion object {
        fun generate(randomBytes: (Int) -> ByteArray = ::secureRandomBytes): Pkce {
            // 32 random bytes -> 43-character base64url verifier (RFC 7636 §4.1: 43..128 characters).
            val verifier = base64Url(randomBytes(32))
            return Pkce(verifier, challengeFor(verifier))
        }

        /** BASE64URL(SHA256(ASCII(verifier))) without padding. */
        fun challengeFor(verifier: String): String = verifier.encodeUtf8().sha256().base64Url().trimEnd('=')

        internal fun base64Url(bytes: ByteArray): String = bytes.toByteString().base64Url().trimEnd('=')
    }
}
