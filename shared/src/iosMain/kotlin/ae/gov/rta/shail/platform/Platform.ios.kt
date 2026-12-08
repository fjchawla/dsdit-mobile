package ae.gov.rta.shail.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSISO8601DateFormatOptions
import platform.Foundation.NSISO8601DateFormatWithFractionalSeconds
import platform.Foundation.NSISO8601DateFormatWithInternetDateTime
import platform.Foundation.NSISO8601DateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.localTimeZone
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

actual val appPlatform: String = "ios"

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomBytes(size: Int): ByteArray {
    val bytes = ByteArray(size)
    if (size == 0) return bytes
    val status = bytes.usePinned { SecRandomCopyBytes(kSecRandomDefault, size.toULong(), it.addressOf(0)) }
    check(status == errSecSuccess) { "SecRandomCopyBytes failed: $status" }
    return bytes
}

actual fun currentLocalHour(): Int =
    NSCalendar.currentCalendar.component(NSCalendarUnitHour, fromDate = NSDate()).toInt()

actual fun formatDateTime(iso: String, languageTag: String): String? {
    val parser = NSISO8601DateFormatter()
    val date = parser.dateFromString(iso) ?: run {
        val options: NSISO8601DateFormatOptions = NSISO8601DateFormatWithInternetDateTime or NSISO8601DateFormatWithFractionalSeconds
        parser.formatOptions = options
        parser.dateFromString(iso)
    } ?: return null
    val arabic = languageTag.startsWith("ar")
    val formatter = NSDateFormatter()
    // Gregorian calendar with Western digits in Arabic too (UX open questions 3 and 4).
    formatter.locale = NSLocale(localeIdentifier = if (arabic) "ar@numbers=latn;calendar=gregorian" else "en_GB")
    formatter.timeZone = NSTimeZone.localTimeZone
    formatter.dateFormat = if (arabic) "d MMMM yyyy، HH:mm" else "d MMM yyyy, HH:mm"
    return formatter.stringFromDate(date)
}
