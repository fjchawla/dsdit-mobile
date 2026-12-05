package ae.gov.rta.shail.ui.screens

import ae.gov.rta.shail.ui.components.BannerKind
import ae.gov.rta.shail.ui.components.SectionHeading
import ae.gov.rta.shail.ui.components.ServiceGrid
import ae.gov.rta.shail.ui.components.ShailBanner
import ae.gov.rta.shail.ui.components.ShailCard
import ae.gov.rta.shail.ui.components.shailServices
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Journeys tab: "Coming soon" placeholder (not designed in SHAIL-0007; UX open question 5). */
@Composable
fun JourneysScreen() {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    ScreenColumn {
        ShailCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceMd)) {
                Box(Modifier.size(88.dp).clip(CircleShape).background(c.surfaceTonal), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Directions, contentDescription = null, tint = c.info, modifier = Modifier.size(44.dp))
                }
                Text(s.journeysSoonTitle, style = ShailTheme.type.headline, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                Text(s.journeysSoonBody, style = ShailTheme.type.body, color = c.textMuted, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Services tab: the service catalogue, every service "Coming soon" in this release. */
@Composable
fun ServicesScreen() {
    val s = LocalStrings.current
    ScreenColumn {
        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            SectionHeading(s.services)
            ServiceGrid(shailServices())
        }
        ShailBanner(BannerKind.INFO, s.buildingNotice)
    }
}
