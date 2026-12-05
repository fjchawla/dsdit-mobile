package ae.gov.rta.shail.ui.components

import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.i18n.Strings
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsBoat
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsSubway
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.material.icons.outlined.Tram
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.unit.dp

/** One of the RTA services shown on Home and in the Services tab. Mode colour is always paired with a pictogram and a label. */
data class ServiceItem(val label: String, val icon: ImageVector, val tint: Color, val container: Color)

@Composable
fun shailServices(s: Strings = LocalStrings.current): List<ServiceItem> {
    val c = ShailTheme.colors
    val red = ServiceItem("", Icons.Outlined.DirectionsSubway, c.primaryText, c.primaryContainer)
    val blue = ServiceItem("", Icons.Outlined.Tram, c.info, c.surfaceTonal)
    val neutral = ServiceItem("", Icons.Outlined.LocalTaxi, c.text, c.surfaceTonal)
    return listOf(
        red.copy(label = s.metro, icon = Icons.Outlined.DirectionsSubway),
        blue.copy(label = s.tram, icon = Icons.Outlined.Tram),
        red.copy(label = s.bus, icon = Icons.Outlined.DirectionsBus),
        blue.copy(label = s.marine, icon = Icons.Outlined.DirectionsBoat),
        neutral.copy(label = s.taxi, icon = Icons.Outlined.LocalTaxi),
        blue.copy(label = s.parking, icon = Icons.Outlined.LocalParking),
        neutral.copy(label = s.nol, icon = Icons.Outlined.CreditCard),
        red.copy(label = s.salik, icon = Icons.Outlined.Toll),
    )
}

/** Compact service tile: pictogram, label and "Coming soon" pill. Exposed as disabled: "Metro, coming soon". */
@Composable
fun ServiceTile(item: ServiceItem, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    Surface(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = s.comingSoonA11y(item.label)
            disabled()
        },
        shape = ShailShapes.card,
        color = ShailTheme.colors.surface,
        shadowElevation = if (ShailTheme.colors.isDark) 0.dp else 1.dp,
    ) {
        Column(Modifier.padding(ShailDimens.spaceMd), verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            Box(
                Modifier.size(ShailDimens.iconTile).clip(ShailShapes.small).background(item.container),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                Icon(item.icon, contentDescription = null, tint = item.tint, modifier = Modifier.size(22.dp))
            }
            Text(item.label, style = ShailTheme.type.titleMedium, color = ShailTheme.colors.text)
            Spacer(Modifier.weight(1f, fill = false))
            Pill(s.comingSoon)
        }
    }
}

/** 2-column grid; falls back to 1 column at the largest text sizes (UX §5, dynamic type up to 200 %). */
@Composable
fun ServiceGrid(items: List<ServiceItem>, modifier: Modifier = Modifier) {
    val columns = if (LocalDensity.current.fontScale >= 1.6f) 1 else 2
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                row.forEach { ServiceTile(it, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Skeleton of the 2-column tile grid (screen 05). */
@Composable
fun ServiceGridSkeleton(count: Int = 8) {
    Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
        repeat(count / 2) {
            Row(horizontalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                repeat(2) {
                    Surface(Modifier.weight(1f), shape = ShailShapes.card, color = ShailTheme.colors.surface) {
                        Column(Modifier.padding(ShailDimens.spaceMd), verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                            SkeletonBlock(Modifier.size(ShailDimens.iconTile))
                            SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(16.dp))
                            SkeletonBlock(Modifier.fillMaxWidth(0.5f).height(14.dp))
                        }
                    }
                }
            }
        }
    }
}
