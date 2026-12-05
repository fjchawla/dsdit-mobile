package ae.gov.rta.shail.platform

import java.security.SecureRandom
import java.util.Calendar

actual val appPlatform: String = "android"

private val secureRandom = SecureRandom()

actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { secureRandom.nextBytes(it) }

actual fun currentLocalHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
