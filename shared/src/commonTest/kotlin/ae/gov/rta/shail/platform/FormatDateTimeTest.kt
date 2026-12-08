package ae.gov.rta.shail.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FormatDateTimeTest {
    @Test
    fun formatsUpdatedAtWithGregorianMonthAndWesternDigits() {
        // Mid-month, so the date is the same in every time zone.
        val en = assertNotNull(formatDateTime("2026-12-15T12:00:00Z", "en"))
        assertTrue(en.startsWith("15 Dec 2026, "), en)
        val ar = assertNotNull(formatDateTime("2026-12-15T12:00:00Z", "ar"))
        assertTrue(ar.startsWith("15 ديسمبر 2026"), ar)
        assertTrue(ar.none { it in '٠'..'٩' }, ar)
        assertNotNull(formatDateTime("2026-12-15T12:00:00.123Z", "en"))
    }

    @Test
    fun unparseableIsNull() {
        assertNull(formatDateTime("yesterday", "en"))
        assertEquals(null, formatDateTime("", "ar"))
    }
}
