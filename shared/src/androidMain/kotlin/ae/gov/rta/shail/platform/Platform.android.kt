package ae.gov.rta.shail.platform

import java.security.SecureRandom
import java.util.Calendar

actual val appPlatform: String = "android"

private val secureRandom = SecureRandom()

actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { secureRandom.nextBytes(it) }

actual fun currentLocalHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

actual fun formatDateTime(iso: String, languageTag: String): String? = runCatching {
    val instant = java.time.OffsetDateTime.parse(iso).toInstant()
    val arabic = languageTag.startsWith("ar")
    java.time.format.DateTimeFormatter
        .ofPattern(if (arabic) "d MMMM yyyy، HH:mm" else "d MMM yyyy, HH:mm", java.util.Locale.forLanguageTag(if (arabic) "ar" else "en-GB"))
        .withDecimalStyle(java.time.format.DecimalStyle.STANDARD)
        .withZone(java.time.ZoneId.systemDefault())
        .format(instant)
}.getOrNull()
