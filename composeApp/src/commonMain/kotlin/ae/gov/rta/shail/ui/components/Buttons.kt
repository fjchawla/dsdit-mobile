package ae.gov.rta.shail.ui.components

import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Visible 2 dp focus ring in the accent colour for keyboard, switch and D-pad users (UX §5). */
@Composable
private fun focusBorder(interaction: MutableInteractionSource): BorderStroke? {
    val focused by interaction.collectIsFocusedAsState()
    return if (focused) BorderStroke(ShailDimens.focusRing, ShailTheme.colors.accent) else null
}

/** Filled RTA-red button, 48 dp, white text (screens 01, 06, 07). */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val colors = ShailTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = ShailDimens.buttonHeight)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier),
        shape = ShailShapes.button,
        interactionSource = interaction,
        border = focusBorder(interaction),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (pressed) colors.primaryPressed else colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceTonal,
            disabledContentColor = colors.textMuted,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        ButtonContent(text, icon)
    }
}

/** Tonal (neutral) button, 48 dp (screen 01 "Explore services"). */
@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val colors = ShailTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = ShailDimens.buttonHeight),
        shape = ShailShapes.button,
        interactionSource = interaction,
        border = focusBorder(interaction),
        colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceTonal, contentColor = colors.text),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        ButtonContent(text, icon)
    }
}

/** Text link button in the accent colour, at least 48 dp tall. */
@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = ShailDimens.minTouchTarget),
        colors = ButtonDefaults.textButtonColors(contentColor = ShailTheme.colors.accent),
    ) {
        Text(text, style = ShailTheme.type.label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ButtonContent(text: String, icon: ImageVector?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = ShailTheme.type.label, textAlign = TextAlign.Center)
    }
}

/** Icon-only button with a 48 dp touch target and a mandatory accessibility label. */
@Composable
fun ShailIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ShailTheme.colors.text,
) {
    androidx.compose.material3.IconButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minWidth = ShailDimens.minTouchTarget, minHeight = ShailDimens.minTouchTarget),
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint)
    }
}
