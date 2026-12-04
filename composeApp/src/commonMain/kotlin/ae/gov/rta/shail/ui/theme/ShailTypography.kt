package ae.gov.rta.shail.ui.theme

import ae.gov.rta.shail.ui.resources.Res
import ae.gov.rta.shail.ui.resources.ibm_plex_sans_arabic_bold
import ae.gov.rta.shail.ui.resources.ibm_plex_sans_arabic_medium
import ae.gov.rta.shail.ui.resources.ibm_plex_sans_arabic_regular
import ae.gov.rta.shail.ui.resources.ibm_plex_sans_arabic_semibold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.Font

/**
 * Typeface tokens. The charter specifies Dubai Font for headings, body and Arabic. Its mobile licence and
 * files are not supplied yet (UX open question 2), so the brand family uses IBM Plex Sans Arabic (OFL),
 * the stand-in the approved mock-ups use; it covers Latin and Arabic in one family, as Dubai Font does.
 * To adopt Dubai Font, put its TTFs in composeResources/font and change [brandFontFamily] only.
 */
@Composable
fun brandFontFamily(): FontFamily = FontFamily(
    Font(Res.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
    Font(Res.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
    Font(Res.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
    Font(Res.font.ibm_plex_sans_arabic_bold, FontWeight.Bold),
)

/** Type scale (base 16): headline 24/32, title 18/26, title-md 16/24, body 16/24, label 14/20, caption 12/16. Arabic line height 1.6. */
@Immutable
data class ShailTypography(
    val headline: TextStyle,
    val title: TextStyle,
    val titleMedium: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
)

fun shailTypography(family: FontFamily, arabic: Boolean): ShailTypography {
    fun style(size: Int, line: Int, weight: FontWeight): TextStyle {
        val lineHeight: TextUnit = if (arabic) (size * 1.6f).sp else line.sp
        return TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = lineHeight, fontWeight = weight)
    }
    return ShailTypography(
        headline = style(24, 32, FontWeight.SemiBold),
        title = style(18, 26, FontWeight.SemiBold),
        titleMedium = style(16, 24, FontWeight.Medium),
        body = style(16, 24, FontWeight.Normal),
        label = style(14, 20, FontWeight.Medium),
        caption = style(12, 16, FontWeight.Normal),
    )
}

/** Tabular figures for times, fares, balances, versions and error codes (charter dos). */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val LocalShailTypography = staticCompositionLocalOf { shailTypography(FontFamily.Default, arabic = false) }
