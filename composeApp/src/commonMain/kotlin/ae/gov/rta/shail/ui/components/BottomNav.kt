package ae.gov.rta.shail.ui.components

import ae.gov.rta.shail.presentation.AppTab
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Bottom navigation: Home · Journeys · Services · Account, with an active pill and label
 * (selection is not shown by colour alone). Items expose the tab role and selected state.
 */
@Composable
fun ShailBottomNav(selected: AppTab, onSelect: (AppTab) -> Unit) {
    val s = LocalStrings.current
    val colors = ShailTheme.colors
    data class Item(val tab: AppTab, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)
    val items = listOf(
        Item(AppTab.HOME, s.tabHome, Icons.Outlined.Home, Icons.Filled.Home),
        Item(AppTab.JOURNEYS, s.tabJourneys, Icons.Outlined.Directions, Icons.Filled.Directions),
        Item(AppTab.SERVICES, s.tabServices, Icons.Outlined.Apps, Icons.Filled.Apps),
        Item(AppTab.ACCOUNT, s.tabAccount, Icons.Outlined.Person, Icons.Filled.Person),
    )
    NavigationBar(containerColor = colors.navBar, contentColor = colors.text) {
        items.forEach { item ->
            val isSelected = item.tab == selected
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelect(item.tab) },
                icon = { Icon(if (isSelected) item.selectedIcon else item.icon, contentDescription = null) },
                label = { Text(item.label, style = ShailTheme.type.caption, maxLines = 1) },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.primaryText,
                    selectedTextColor = colors.primaryText,
                    indicatorColor = colors.primaryContainer,
                    unselectedIconColor = colors.textMuted,
                    unselectedTextColor = colors.textMuted,
                ),
            )
        }
    }
}
