package ae.gov.rta.shail.platform

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** `X-App-Platform` value: `android` or `ios`. */
expect val appPlatform: String

/** Cryptographically secure random bytes (SecureRandom on Android, SecRandomCopyBytes on iOS). */
expect fun secureRandomBytes(size: Int): ByteArray

/** Local hour of day, 0..23, for the greeting. */
expect fun currentLocalHour(): Int

/** A new random UUID for `X-Correlation-ID`. */
@OptIn(ExperimentalUuidApi::class)
fun newCorrelationId(): String = Uuid.random().toString()
