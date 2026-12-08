package ae.gov.rta.shail.ui.components

import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Dark top app bar: logo placeholder, wordmark, language switch, theme switch and profile/avatar
 * (screens 01–07). Mirrors automatically in RTL.
 */
@Composable
fun ShailTopBar(
    isDark: Boolean,
    initials: String?,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    onAccount: () -> Unit,
) {
    val s = LocalStrings.current
    val colors = ShailTheme.colors
    Box(Modifier.fillMaxWidth().background(colors.topBar).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(
            Modifier.fillMaxWidth().height(ShailDimens.topBarHeight).padding(start = ShailDimens.margin, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                // Logo placeholder chip: no mark is drawn until the RTA asset is supplied (UX open question 2).
                Box(
                    Modifier.weight(1f, fill = false)
                        .clip(ShailShapes.small)
                        .background(colors.surface)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clearAndSetSemantics { contentDescription = s.logoA11y },
                ) {
                    Text(s.logoPlaceholder, style = ShailTheme.type.caption, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    s.appName,
                    style = ShailTheme.type.title,
                    color = colors.onTopBar,
                    maxLines = 1,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.heightIn(min = ShailDimens.minTouchTarget).sizeIn(minWidth = ShailDimens.minTouchTarget)
                        .semantics { contentDescription = s.languageSwitchA11y },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onTopBar),
                ) {
                    Text(s.languageSwitch, style = ShailTheme.type.label)
                }
                ShailIconButton(
                    icon = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (isDark) s.switchToLight else s.switchToDark,
                    onClick = onToggleTheme,
                    tint = colors.onTopBar,
                )
                Box(
                    Modifier.size(ShailDimens.minTouchTarget)
                        .clip(CircleShape)
                        .clickable(onClick = onAccount)
                        .semantics {
                            contentDescription = s.accountA11y
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                        if (initials != null) {
                            Text(initials, style = ShailTheme.type.caption, color = colors.onPrimary)
                        } else {
                            Icon(Icons.Outlined.Person, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Top bar of a screen pushed over a tab (Account › Language): back arrow (mirrors in RTL) and the screen title.
 * Same dark surface as [ShailTopBar], so the status bar icons stay light.
 */
@Composable
fun BackTopBar(title: String, onBack: () -> Unit) {
    val s = LocalStrings.current
    val colors = ShailTheme.colors
    Box(Modifier.fillMaxWidth().background(colors.topBar).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(
            Modifier.fillMaxWidth().height(ShailDimens.topBarHeight).padding(start = 4.dp, end = ShailDimens.margin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShailIconButton(Icons.AutoMirrored.Outlined.ArrowBack, s.back, onBack, tint = colors.onTopBar)
            Spacer(Modifier.width(4.dp))
            Text(
                title,
                style = ShailTheme.type.title,
                color = colors.onTopBar,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
}
