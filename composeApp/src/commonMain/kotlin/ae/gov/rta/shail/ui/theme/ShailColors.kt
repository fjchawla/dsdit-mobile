package ae.gov.rta.shail.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colour tokens by role, from `charter.content.design.palette` and the UX design tokens (DESIGN.md §2).
 * AA substitutions are recorded next to each token; the charter hex is kept where the UX keeps it
 * (fills and decorative use). Dark values are the UX proposal (open question 1).
 */
@Immutable
data class ShailColors(
    val isDark: Boolean,
    /** Primary (RTA red): filled buttons, active tab, progress bar. Only behind white text or as a non-text indicator. */
    val primary: Color,
    val primaryPressed: Color,
    val onPrimary: Color,
    /** Red text and the active tab label/icon (light: Error #C8102E, since #E4002B is ~4.4:1 on the background). */
    val primaryText: Color,
    /** Tinted container behind red pictograms and the active-tab pill. Decorative. */
    val primaryContainer: Color,
    /** Secondary: top app bar and strong text. */
    val topBar: Color,
    val onTopBar: Color,
    /** Accent for text and UI: links, selected state, focus ring (charter #00A3E0 fails AA; substituted). */
    val accent: Color,
    /** Charter accent #00A3E0, decorative and map use only. */
    val accentDecorative: Color,
    val background: Color,
    val surface: Color,
    /** Tonal button and pill fill. */
    val surfaceTonal: Color,
    val text: Color,
    val textMuted: Color,
    /** Decorative divider (charter Border). */
    val divider: Color,
    /** Control and input border (3:1 non-text contrast; substitution for charter Border). */
    val controlBorder: Color,
    val successText: Color,
    val successFill: Color,
    val warningText: Color,
    val warningFill: Color,
    val error: Color,
    val errorHalo: Color,
    val info: Color,
    val skeleton: Color,
    val navBar: Color,
)

val LightShailColors = ShailColors(
    isDark = false,
    primary = Color(0xFFE4002B),
    primaryPressed = Color(0xFFB60020),
    onPrimary = Color(0xFFFFFFFF),
    primaryText = Color(0xFFC8102E),
    primaryContainer = Color(0xFFFCE8EA),
    topBar = Color(0xFF1D1D1B),
    onTopBar = Color(0xFFFFFFFF),
    accent = Color(0xFF0072AD),
    accentDecorative = Color(0xFF00A3E0),
    background = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    surfaceTonal = Color(0xFFECEEF1),
    text = Color(0xFF1D1D1B),
    textMuted = Color(0xFF5F6368),
    divider = Color(0xFFD9DCE1),
    controlBorder = Color(0xFF7D838C),
    successText = Color(0xFF007A38),
    successFill = Color(0xFF00843D),
    warningText = Color(0xFFA35400),
    warningFill = Color(0xFFB35C00),
    error = Color(0xFFC8102E),
    errorHalo = Color(0xFFFCE8EA),
    info = Color(0xFF0060A9),
    skeleton = Color(0xFFE7E8EA),
    navBar = Color(0xFFFFFFFF),
)

val DarkShailColors = ShailColors(
    isDark = true,
    primary = Color(0xFFE4002B),
    primaryPressed = Color(0xFFB60020),
    onPrimary = Color(0xFFFFFFFF),
    primaryText = Color(0xFFFF6B7A),
    primaryContainer = Color(0xFF3A2226),
    topBar = Color(0xFF0B0C0E),
    onTopBar = Color(0xFFFFFFFF),
    accent = Color(0xFF4CC3F0),
    accentDecorative = Color(0xFF00A3E0),
    background = Color(0xFF121417),
    surface = Color(0xFF1D2024),
    surfaceTonal = Color(0xFF2C3036),
    text = Color(0xFFECEDEF),
    textMuted = Color(0xFFA9AEB6),
    divider = Color(0xFF2C3036),
    controlBorder = Color(0xFF6B717A),
    successText = Color(0xFF4CC27A),
    successFill = Color(0xFF4CC27A),
    warningText = Color(0xFFF0A04B),
    warningFill = Color(0xFFF0A04B),
    error = Color(0xFFFF7A85),
    errorHalo = Color(0xFF3A2226),
    info = Color(0xFF6CB4F0),
    skeleton = Color(0xFF2C3036),
    navBar = Color(0xFF1D2024),
)

val LocalShailColors = staticCompositionLocalOf { LightShailColors }
