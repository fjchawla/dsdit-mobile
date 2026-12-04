package ae.gov.rta.shail.ui.screens

import ae.gov.rta.shail.presentation.HomeUiState
import ae.gov.rta.shail.ui.components.LinkButton
import ae.gov.rta.shail.ui.components.PrimaryButton
import ae.gov.rta.shail.ui.components.SectionHeading
import ae.gov.rta.shail.ui.components.ServiceGridSkeleton
import ae.gov.rta.shail.ui.components.ShailCard
import ae.gov.rta.shail.ui.components.SkeletonBlock
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import ae.gov.rta.shail.ui.theme.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Screen 05: indeterminate red progress bar, static skeleton after 300 ms, spinner and "Getting S'hail ready…". */
@Composable
fun LoadingContent(showSkeleton: Boolean) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    Column(Modifier.fillMaxSize()) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = s.loading },
            color = c.primary,
            trackColor = c.primaryContainer,
        )
        // Announced once by screen readers.
        Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = s.loadingA11y }.size(1.dp))
        ScreenColumn {
            if (showSkeleton) {
                ShailCard {
                    SkeletonBlock(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                    SkeletonBlock(Modifier.fillMaxWidth(0.8f).height(24.dp))
                    SkeletonBlock(Modifier.fillMaxWidth().height(16.dp))
                    SkeletonBlock(Modifier.fillMaxWidth().height(ShailDimens.buttonHeight))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                SectionHeading(s.services)
                if (showSkeleton) ServiceGridSkeleton()
            }
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics { },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(20.dp), color = c.primary, strokeWidth = 2.dp)
                Spacer(Modifier.width(ShailDimens.spaceSm))
                Text(s.gettingReady, style = ShailTheme.type.body, color = c.textMuted)
            }
        }
    }
}

/** Screen 06, error card: 503 DOWN, 429, 5xx. Retry honours Retry-After; the reference copies in full. */
@Composable
fun UnavailableContent(
    state: HomeUiState.Unavailable,
    onRetry: () -> Unit,
    onOpenConnectionSettings: () -> Unit,
    onCopyReference: (String) -> Unit,
) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    ScreenColumn {
        ShailCard(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceMd)) {
                Box(Modifier.size(72.dp).clip(CircleShape).background(c.errorHalo), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = c.error, modifier = Modifier.size(36.dp))
                }
                Text(
                    s.unavailableTitle,
                    style = ShailTheme.type.headline,
                    color = c.text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(s.unavailableBody, style = ShailTheme.type.body, color = c.textMuted, textAlign = TextAlign.Center)
                PrimaryButton(
                    text = if (state.canRetry) s.tryAgain else s.tryAgainIn(state.retryInSeconds),
                    onClick = onRetry,
                    icon = Icons.Outlined.Refresh,
                    enabled = state.canRetry,
                )
                LinkButton(s.checkConnection, onOpenConnectionSettings)
            }
        }
        // Support details (error code and shortened correlation ID, tabular figures).
        Surface(shape = ShailShapes.card, color = c.surfaceTonal, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(start = ShailDimens.spaceMd, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s.errorCode(state.code), style = ShailTheme.type.label.tabular(), color = c.text)
                    state.shortReference?.let {
                        Text(s.reference(it), style = ShailTheme.type.label.tabular(), color = c.textMuted)
                    }
                }
                val full = state.reference
                if (full != null) {
                    TextButton(
                        onClick = { onCopyReference(full) },
                        modifier = Modifier.heightIn(min = ShailDimens.minTouchTarget).semantics { contentDescription = s.copyReference },
                        colors = ButtonDefaults.textButtonColors(contentColor = c.accent),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.copy, style = ShailTheme.type.label)
                    }
                }
            }
        }
    }
}

/** Screen 06, offline card variant: wifi-off icon, info start border. Reloads automatically on reconnect. */
@Composable
fun OfflineContent(onRetry: () -> Unit, onOpenConnectionSettings: () -> Unit) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    ScreenColumn {
        Surface(
            shape = ShailShapes.card,
            color = c.surface,
            shadowElevation = if (c.isDark) 0.dp else 1.dp,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(c.info))
                Column(Modifier.padding(ShailDimens.spaceMd), verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceMd)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.WifiOff, contentDescription = null, tint = c.info, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(ShailDimens.spaceMd))
                        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceXs)) {
                            Text(s.offlineTitle, style = ShailTheme.type.title, color = c.text, modifier = Modifier.semantics { heading() })
                            Text(s.offlineBody, style = ShailTheme.type.body, color = c.textMuted)
                        }
                    }
                    PrimaryButton(s.tryAgain, onRetry, icon = Icons.Outlined.Refresh)
                    LinkButton(s.checkConnection, onOpenConnectionSettings, Modifier.align(Alignment.CenterHorizontally))
                }
            }
        }
    }
}
