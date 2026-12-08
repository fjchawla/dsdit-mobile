package ae.gov.rta.shail.ui.components

import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import ae.gov.rta.shail.ui.theme.tabular
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 56 dp settings row: leading icon, label, trailing value and a chevron that mirrors in RTL. */
@Composable
fun SettingsRow(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    tabularValue: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    accessibilityLabel: String? = null,
) {
    val colors = ShailTheme.colors
    Row(
        modifier.fillMaxWidth()
            .heightIn(min = ShailDimens.listRowHeight)
            .then(
                if (onClick != null && enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
            )
            .semantics(mergeDescendants = true) {
                if (accessibilityLabel != null) contentDescription = accessibilityLabel
                if (!enabled) disabled()
            }
            .padding(horizontal = ShailDimens.spaceMd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.textMuted)
        Spacer(Modifier.width(ShailDimens.spaceMd))
        Text(label, style = ShailTheme.type.body, color = colors.text, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = if (tabularValue) ShailTheme.type.body.tabular() else ShailTheme.type.body, color = colors.textMuted)
        }
        if (onClick != null || !enabled) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted)
        }
    }
}

@Composable
fun SettingsDivider() = HorizontalDivider(color = ShailTheme.colors.divider, modifier = Modifier.padding(start = 56.dp))

/**
 * Segmented control (Light / Dark / System). The selected option shows a check icon as well as the
 * accent border, so selection is not shown by colour alone. Each option is a radio button for TalkBack/VoiceOver.
 */
@Composable
fun <T> SegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    groupLabel: String? = null,
) {
    val colors = ShailTheme.colors
    Row(
        modifier.fillMaxWidth()
            .clip(ShailShapes.input)
            .border(BorderStroke(1.dp, colors.controlBorder), ShailShapes.input)
            .selectableGroup()
            .then(if (groupLabel != null) Modifier.semantics { contentDescription = groupLabel } else Modifier),
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier.weight(1f)
                    .heightIn(min = ShailDimens.minTouchTarget)
                    .background(if (isSelected) colors.primaryContainer.copy(alpha = if (colors.isDark) 1f else 0.6f) else colors.surface)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(value) }),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    if (isSelected) {
                        Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.text, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(label, style = ShailTheme.type.label, color = colors.text)
                }
            }
            if (index < options.lastIndex) {
                Box(Modifier.width(1.dp).heightIn(min = ShailDimens.minTouchTarget).background(colors.controlBorder))
            }
        }
    }
}

/** Section heading (title 18/26) marked as a heading for screen readers. */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = ShailTheme.type.title,
        color = ShailTheme.colors.text,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
fun SettingsCard(content: @Composable () -> Unit) {
    androidx.compose.material3.Surface(
        shape = ShailShapes.card,
        color = ShailTheme.colors.surface,
        shadowElevation = if (ShailTheme.colors.isDark) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column { content() }
    }
}

/**
 * Radio option row (UX SHAIL-0010 03-08, 07), at least 64 dp. Selection is shown by the filled radio dot, a 2 dp
 * accent outline and a check icon, never by colour alone; screen readers hear a radio button and its state.
 * [title] is an [AnnotatedString] so endonyms can carry their own language (see `endonymText`).
 */
@Composable
fun RadioOptionRow(
    selected: Boolean,
    onClick: () -> Unit,
    title: AnnotatedString,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    status: (@Composable () -> Unit)? = null,
) {
    val colors = ShailTheme.colors
    Row(
        modifier.fillMaxWidth()
            .heightIn(min = ShailDimens.optionRowHeight)
            .clip(ShailShapes.card)
            .background(colors.surface)
            .border(
                BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.controlBorder),
                ShailShapes.card,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = ShailDimens.spaceMd, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = colors.accent, unselectedColor = colors.controlBorder),
        )
        Spacer(Modifier.width(ShailDimens.spaceMd))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                Text(title, style = ShailTheme.type.titleMedium, color = colors.text, modifier = Modifier.weight(1f, fill = false))
                if (badge != null) Pill(badge)
            }
            if (subtitle != null) Text(subtitle, style = ShailTheme.type.label, color = colors.textMuted)
            status?.invoke()
        }
        if (selected) {
            Spacer(Modifier.width(ShailDimens.spaceSm))
            Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.accent)
        }
    }
}
