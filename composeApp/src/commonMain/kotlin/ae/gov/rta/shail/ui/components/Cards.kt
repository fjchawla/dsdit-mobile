package ae.gov.rta.shail.ui.components

import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Surface card: 12 dp corners, white (dark: #1D2024), soft elevation. */
@Composable
fun ShailCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ShailShapes.card,
        color = ShailTheme.colors.surface,
        contentColor = ShailTheme.colors.text,
        shadowElevation = if (ShailTheme.colors.isDark) 0.dp else 1.dp,
    ) {
        Column(Modifier.padding(ShailDimens.spaceMd), verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceMd), content = content)
    }
}

enum class BannerKind { INFO, WARNING, ERROR, SUCCESS }

/**
 * Banner with a start border, an icon and text (never colour alone). Info, warning, error and success
 * variants (screen 08). The border sits on the start side, so it moves to the right in Arabic.
 */
@Composable
fun ShailBanner(
    kind: BannerKind,
    body: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    onDismiss: (() -> Unit)? = null,
    announce: Boolean = false,
    /** Errors that need attention are announced assertively (`role=alert`); others politely. */
    assertive: Boolean = false,
    /** Optional buttons under the text (UX SHAIL-0010 06: Try again / Not now). */
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = ShailTheme.colors
    val s = LocalStrings.current
    val (accent: Color, icon: ImageVector) = when (kind) {
        BannerKind.INFO -> colors.info to Icons.Outlined.Info
        BannerKind.WARNING -> colors.warningText to Icons.Outlined.WarningAmber
        BannerKind.ERROR -> colors.error to Icons.Outlined.ErrorOutline
        BannerKind.SUCCESS -> colors.successText to Icons.Outlined.CheckCircle
    }
    Surface(
        modifier = modifier.fillMaxWidth()
            .then(
                when {
                    assertive -> Modifier.semantics { liveRegion = LiveRegionMode.Assertive }
                    announce -> Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    else -> Modifier
                },
            ),
        shape = ShailShapes.card,
        color = colors.surface,
        shadowElevation = if (colors.isDark) 0.dp else 1.dp,
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
            Row(
                Modifier.weight(1f).padding(start = ShailDimens.spaceMd, top = 12.dp, bottom = 12.dp, end = if (onDismiss != null) 0.dp else ShailDimens.spaceMd),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(top = 2.dp).size(22.dp))
                Spacer(Modifier.width(ShailDimens.spaceSm))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (title != null) Text(title, style = ShailTheme.type.titleMedium, color = colors.text)
                    Text(body, style = ShailTheme.type.body, color = if (title != null) colors.textMuted else colors.text)
                    if (actions != null) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = ShailDimens.spaceSm),
                            horizontalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm),
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                }
                if (onDismiss != null) {
                    ShailIconButton(Icons.Outlined.Close, s.dismissNotice, onDismiss, tint = colors.textMuted)
                }
            }
        }
    }
}

/** Small rounded pill ("Coming soon", "Soon"). */
@Composable
fun Pill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(ShailShapes.pill).background(ShailTheme.colors.surfaceTonal).padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(text, style = ShailTheme.type.caption, color = ShailTheme.colors.textMuted)
    }
}

/** Static skeleton block (no shimmer, so nothing moves under reduce-motion). Decorative. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier) {
    Box(modifier.clip(ShailShapes.small).background(ShailTheme.colors.skeleton))
}
