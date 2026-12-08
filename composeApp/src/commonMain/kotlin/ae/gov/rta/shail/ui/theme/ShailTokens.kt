package ae.gov.rta.shail.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Corners: "Rounded" (charter) -> 12 dp cards, sheets and buttons; 8 dp inputs; full for pills. */
object ShailShapes {
    val card = RoundedCornerShape(12.dp)
    val button = RoundedCornerShape(12.dp)
    val input = RoundedCornerShape(8.dp)
    val small = RoundedCornerShape(8.dp)
    val pill = RoundedCornerShape(percent = 50)
    /** Bottom sheet top corners (UX SHAIL-0010: 16 px sheet top). */
    val sheet = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
}

/** Density: "Comfortable" (charter) -> 16 dp margins, 56 dp rows, 48 dp buttons, 48 dp minimum touch targets. */
object ShailDimens {
    val margin = 16.dp
    val gutter = 12.dp
    val spaceXs = 4.dp
    val spaceSm = 8.dp
    val spaceMd = 16.dp
    val spaceLg = 24.dp
    val topBarHeight = 56.dp
    val buttonHeight = 48.dp
    val listRowHeight = 56.dp
    /** Radio option rows of the language picker and the conflict sheet (UX SHAIL-0010: options 64 pt). */
    val optionRowHeight = 64.dp
    /** Platform accessibility minimum (Android 48 dp; exceeds iOS 44 pt and WCAG 2.5.8). */
    val minTouchTarget = 48.dp
    val iconTile = 40.dp
    val focusRing = 2.dp
}
