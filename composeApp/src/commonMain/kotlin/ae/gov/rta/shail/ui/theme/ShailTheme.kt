package ae.gov.rta.shail.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember

/** Access to the S'hail tokens: `ShailTheme.colors`, `ShailTheme.type`. */
object ShailTheme {
    val colors: ShailColors @Composable get() = LocalShailColors.current
    val type: ShailTypography @Composable get() = LocalShailTypography.current
}

private fun ShailColors.toMaterial(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = primaryText,
        secondary = topBar,
        tertiary = accent,
        background = background,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surfaceTonal,
        onSurfaceVariant = textMuted,
        surfaceContainer = navBar,
        outline = controlBorder,
        outlineVariant = divider,
        error = error,
    )
}

@Composable
fun ShailTheme(dark: Boolean, arabic: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) DarkShailColors else LightShailColors
    val family = brandFontFamily()
    val type = remember(family, arabic) { shailTypography(family, arabic) }
    val material = Typography(
        headlineSmall = type.headline,
        titleLarge = type.title,
        titleMedium = type.titleMedium,
        bodyLarge = type.body,
        bodyMedium = type.body,
        labelLarge = type.label,
        labelMedium = type.caption,
        labelSmall = type.caption,
    )
    CompositionLocalProvider(LocalShailColors provides colors, LocalShailTypography provides type) {
        MaterialTheme(colorScheme = colors.toMaterial(), typography = material, content = content)
    }
}
