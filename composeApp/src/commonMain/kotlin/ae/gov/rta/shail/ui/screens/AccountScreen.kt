package ae.gov.rta.shail.ui.screens

import ae.gov.rta.shail.auth.Session
import ae.gov.rta.shail.settings.ThemePreference
import ae.gov.rta.shail.ui.components.BannerKind
import ae.gov.rta.shail.ui.components.PrimaryButton
import ae.gov.rta.shail.ui.components.SectionHeading
import ae.gov.rta.shail.ui.components.SegmentedControl
import ae.gov.rta.shail.ui.components.SettingsCard
import ae.gov.rta.shail.ui.components.SettingsDivider
import ae.gov.rta.shail.ui.components.SettingsRow
import ae.gov.rta.shail.ui.components.ShailBanner
import ae.gov.rta.shail.ui.components.ShailCard
import ae.gov.rta.shail.ui.components.TonalButton
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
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

data class AccountActions(
    val onSignIn: () -> Unit,
    val onSignOut: () -> Unit,
    /** Opens Account › Language (SHAIL-0010). */
    val onOpenLanguage: () -> Unit,
    val onThemeSelected: (ThemePreference) -> Unit,
)

/**
 * Account tab (SHAIL-0007 screen 07; SHAIL-0010 screens 01/02). Signed out shows the empty state; preferences are
 * always available. The Language row comes first and shows the language in use and its source, e.g.
 * "English · Device language" ([languageValue]).
 */
@Composable
fun AccountScreen(
    session: Session?,
    signingIn: Boolean,
    theme: ThemePreference,
    languageValue: String,
    appVersion: String,
    actions: AccountActions,
) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    ScreenColumn {
        Text(s.tabAccount, style = ShailTheme.type.headline, color = c.text, modifier = Modifier.semantics { heading() })
        if (session == null) {
            ShailCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceMd)) {
                    // Decorative person-and-shield illustration.
                    Box(Modifier.size(88.dp).clip(CircleShape).background(c.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = c.primaryText, modifier = Modifier.size(44.dp))
                    }
                    Text(s.signInTitle, style = ShailTheme.type.headline, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                    Text(s.signInBody, style = ShailTheme.type.body, color = c.textMuted, textAlign = TextAlign.Center)
                    PrimaryButton(s.signInUaePass, actions.onSignIn, icon = Icons.Outlined.Fingerprint, enabled = !signingIn)
                    Text(s.signInOnce, style = ShailTheme.type.caption, color = c.textMuted, textAlign = TextAlign.Center)
                }
            }
            if (signingIn) ShailBanner(BannerKind.INFO, s.redirecting, announce = true)
        } else {
            ShailCard {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(c.primary), contentAlignment = Alignment.Center) {
                        Text(session.initials, style = ShailTheme.type.title, color = c.onPrimary)
                    }
                    Spacer(Modifier.width(ShailDimens.spaceMd))
                    Column {
                        Text(session.displayName, style = ShailTheme.type.title, color = c.text)
                        Text(s.signedInWithUaePass, style = ShailTheme.type.caption, color = c.textMuted)
                    }
                }
                TonalButton(s.signOut, actions.onSignOut, icon = Icons.AutoMirrored.Outlined.Logout)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            SectionHeading(s.preferences)
            SettingsCard {
                SettingsRow(
                    icon = Icons.Outlined.Translate,
                    label = s.language,
                    value = languageValue,
                    onClick = actions.onOpenLanguage,
                    accessibilityLabel = "${s.language}, $languageValue",
                )
                SettingsDivider()
                Column(Modifier.padding(bottom = ShailDimens.spaceMd)) {
                    SettingsRow(icon = Icons.Outlined.Contrast, label = s.appearance)
                    SegmentedControl(
                        options = listOf(
                            ThemePreference.LIGHT to s.light,
                            ThemePreference.DARK to s.dark,
                            ThemePreference.SYSTEM to s.system,
                        ),
                        selected = theme,
                        onSelect = actions.onThemeSelected,
                        groupLabel = s.appearance,
                        modifier = Modifier.padding(horizontal = ShailDimens.spaceMd),
                    )
                }
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Outlined.AccessibilityNew,
                    label = s.accessibility,
                    value = s.soon,
                    enabled = false,
                    accessibilityLabel = s.comingSoonA11y(s.accessibility),
                )
                SettingsDivider()
                SettingsRow(icon = Icons.Outlined.Info, label = s.about, value = "v$appVersion", tabularValue = true)
            }
        }
    }
}
