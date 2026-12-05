package ae.gov.rta.shail.ui.screens

import ae.gov.rta.shail.auth.Session
import ae.gov.rta.shail.model.HealthStatus
import ae.gov.rta.shail.platform.currentLocalHour
import ae.gov.rta.shail.presentation.HomeUiState
import ae.gov.rta.shail.ui.components.BannerKind
import ae.gov.rta.shail.ui.components.Pill
import ae.gov.rta.shail.ui.components.PrimaryButton
import ae.gov.rta.shail.ui.components.SectionHeading
import ae.gov.rta.shail.ui.components.ServiceGrid
import ae.gov.rta.shail.ui.components.ShailBanner
import ae.gov.rta.shail.ui.components.ShailCard
import ae.gov.rta.shail.ui.components.TonalButton
import ae.gov.rta.shail.ui.components.shailServices
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import ae.gov.rta.shail.ui.theme.tabular
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DirectionsSubway
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

data class HomeActions(
    val onSignIn: () -> Unit,
    val onExploreServices: () -> Unit,
    val onDismissNotice: () -> Unit,
    val onRetry: () -> Unit,
    val onOpenConnectionSettings: () -> Unit,
    val onCopyReference: (String) -> Unit,
)

/** Home tab: routes the health state to screens 05 (loading), 01–04 (signed out), 03 (signed in) and 06 (unavailable). */
@Composable
fun HomeScreen(state: HomeUiState, session: Session?, signingIn: Boolean, appVersion: String, actions: HomeActions) {
    when (state) {
        is HomeUiState.Loading -> LoadingContent(state.showSkeleton)
        is HomeUiState.Unavailable -> UnavailableContent(state, actions.onRetry, actions.onOpenConnectionSettings, actions.onCopyReference)
        HomeUiState.Offline -> OfflineContent(actions.onRetry, actions.onOpenConnectionSettings)
        is HomeUiState.Ready ->
            if (session != null) SignedInHome(state, session, appVersion, actions)
            else SignedOutHome(state, signingIn, actions)
    }
}

@Composable
private fun DegradedNotice(state: HomeUiState.Ready, onDismiss: () -> Unit) {
    if (!state.showDegradedNotice) return
    val s = LocalStrings.current
    ShailBanner(BannerKind.INFO, s.degradedBody, title = s.degradedTitle, onDismiss = onDismiss, announce = true)
}

/** Screens 01 (light), 02 (dark) and 04 (Arabic RTL). */
@Composable
private fun SignedOutHome(state: HomeUiState.Ready, signingIn: Boolean, actions: HomeActions) {
    val s = LocalStrings.current
    ScreenColumn {
        DegradedNotice(state, actions.onDismissNotice)
        ShailCard {
            HeroImage()
            Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceXs)) {
                Text(s.heroTitle, style = ShailTheme.type.headline, color = ShailTheme.colors.text, modifier = Modifier.semantics { heading() })
                Text(s.heroBody, style = ShailTheme.type.body, color = ShailTheme.colors.textMuted)
            }
            Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                PrimaryButton(s.signInUaePass, actions.onSignIn, icon = Icons.Outlined.Fingerprint, enabled = !signingIn)
                TonalButton(s.exploreServices, actions.onExploreServices)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            SectionHeading(s.services)
            ServiceGrid(shailServices())
        }
        ShailBanner(BannerKind.INFO, s.buildingNotice)
    }
}

/**
 * Hero visual. The approved mock uses a placeholder photo of a Dubai Metro station that RTA must replace
 * with approved photography (UX open question 8); until it is supplied the app draws a brand panel.
 */
@Composable
private fun HeroImage() {
    val c = ShailTheme.colors
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(ShailShapes.small)
            .background(Brush.linearGradient(listOf(c.topBar, c.primaryPressed, c.primary)))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.DirectionsSubway, contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(72.dp))
    }
}

/** Screen 03: signed in, with the DEGRADED notice when the BFF reports it. */
@Composable
private fun SignedInHome(state: HomeUiState.Ready, session: Session, appVersion: String, actions: HomeActions) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    val hour = remember { currentLocalHour() }
    val name = session.givenName.ifBlank { session.displayName }
    val greeting = when (hour) {
        in 5..11 -> s.greetingMorning(name)
        in 12..16 -> s.greetingAfternoon(name)
        else -> s.greetingEvening(name)
    }
    ScreenColumn {
        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceXs)) {
            Text(greeting, style = ShailTheme.type.headline, color = c.text, modifier = Modifier.semantics { heading() })
            Text(s.whereToday, style = ShailTheme.type.body, color = c.textMuted)
        }
        DegradedNotice(state, actions.onDismissNotice)
        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            SectionHeading(s.planJourney)
            DisabledSearchField(s.whereTo)
            Text(s.journeyHelper, style = ShailTheme.type.caption, color = c.textMuted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            SectionHeading(s.quickAccess)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                QuickChip(Icons.Outlined.Home, s.quickHome)
                QuickChip(Icons.Outlined.Work, s.quickWork)
                QuickChip(Icons.Outlined.BookmarkBorder, s.quickSaved)
                QuickChip(Icons.Outlined.History, s.quickRecent)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            SectionHeading(s.services)
            ServiceGrid(shailServices())
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
            Icon(Icons.Outlined.Info, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(ShailDimens.spaceSm))
            val status = if (state.status == HealthStatus.DEGRADED) s.statusDegraded else s.statusUp
            Text(s.footer(appVersion, status), style = ShailTheme.type.caption.tabular(), color = c.textMuted)
        }
    }
}

/** "Where to?" field, disabled until journey planning lands. */
@Composable
private fun DisabledSearchField(placeholder: String) {
    val c = ShailTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = ShailDimens.buttonHeight)
            .clip(ShailShapes.input)
            .background(c.surface)
            .border(1.dp, c.divider, ShailShapes.input)
            .semantics(mergeDescendants = true) {
                contentDescription = placeholder
                disabled()
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = c.textMuted)
        Spacer(Modifier.width(ShailDimens.spaceSm))
        Text(placeholder, style = ShailTheme.type.body, color = c.textMuted)
    }
}

@Composable
private fun QuickChip(icon: ImageVector, label: String) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    Row(
        Modifier.heightIn(min = ShailDimens.minTouchTarget)
            .clip(ShailShapes.pill)
            .background(c.surface)
            .border(1.dp, c.divider, ShailShapes.pill)
            .clearAndSetSemantics {
                contentDescription = s.comingSoonA11y(label)
                disabled()
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = ShailTheme.type.label, color = c.text)
        Spacer(Modifier.width(6.dp))
        Pill(s.soon)
    }
}
