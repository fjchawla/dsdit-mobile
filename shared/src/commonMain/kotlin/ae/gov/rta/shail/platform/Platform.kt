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

/**
 * Formats an ISO 8601 instant (`Preferences.updatedAt`) in the device time zone as "8 Dec 2026, 11:20" (en) or
 * "8 ديسمبر 2026، 11:20" (ar), Gregorian calendar with Western digits (UX open questions 3 and 4).
 * @return null when [iso] cannot be parsed.
 */
expect fun formatDateTime(iso: String, languageTag: String): String?
