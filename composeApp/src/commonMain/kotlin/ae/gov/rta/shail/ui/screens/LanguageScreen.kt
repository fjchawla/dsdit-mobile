package ae.gov.rta.shail.ui.screens

import ae.gov.rta.shail.platform.formatDateTime
import ae.gov.rta.shail.presentation.AccountSync
import ae.gov.rta.shail.presentation.LanguageConflict
import ae.gov.rta.shail.presentation.LanguageUiState
import ae.gov.rta.shail.settings.AppLanguage
import ae.gov.rta.shail.settings.LanguagePreference
import ae.gov.rta.shail.ui.components.BannerKind
import ae.gov.rta.shail.ui.components.LinkButton
import ae.gov.rta.shail.ui.components.PrimaryButton
import ae.gov.rta.shail.ui.components.RadioOptionRow
import ae.gov.rta.shail.ui.components.ShailBanner
import ae.gov.rta.shail.ui.components.ShailCard
import ae.gov.rta.shail.ui.components.SkeletonBlock
import ae.gov.rta.shail.ui.i18n.LocalStrings
import ae.gov.rta.shail.ui.i18n.endonym
import ae.gov.rta.shail.ui.i18n.ltr
import ae.gov.rta.shail.ui.theme.ShailDimens
import ae.gov.rta.shail.ui.theme.ShailShapes
import ae.gov.rta.shail.ui.theme.ShailTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

data class LanguageActions(
    val onChoose: (LanguagePreference) -> Unit,
    val onRetry: () -> Unit,
    val onNotNow: () -> Unit,
    val onSignIn: () -> Unit,
)

/**
 * An endonym tagged with its own language, so TalkBack and VoiceOver pronounce "English" and "العربية" correctly
 * whatever the UI language is (WCAG 3.1.2).
 */
fun endonymText(language: AppLanguage): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(localeList = LocaleList(language.tag))) { append(endonym(language)) }
}

/**
 * Account › Language (UX SHAIL-0010 03-06, 08). The options render at once from the device and never wait for the
 * network; a choice applies in place (Arabic flips the app to RTL) with no Save button. The account card below
 * shows the sync state for signed-in customers, or the device-only empty state when signed out.
 */
@Composable
fun LanguageScreen(state: LanguageUiState, signingIn: Boolean, actions: LanguageActions) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    ScreenColumn {
        Text(s.languageIntro, style = ShailTheme.type.body, color = c.textMuted)

        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
            val status: (LanguagePreference) -> (@Composable () -> Unit)? = { option ->
                when {
                    state.preference != option -> null
                    state.sync == AccountSync.SAVING -> { { SavingStatus() } }
                    state.sync == AccountSync.FAILED && option.isExplicit -> { { Text(s.onThisPhone, style = ShailTheme.type.caption, color = c.textMuted) } }
                    else -> null
                }
            }
            RadioOptionRow(
                selected = state.preference == LanguagePreference.SYSTEM,
                onClick = { actions.onChoose(LanguagePreference.SYSTEM) },
                title = AnnotatedString(s.languageDevice),
                subtitle = s.languageDeviceSub(s.languageName(state.deviceLanguage)),
                badge = s.recommended,
                status = status(LanguagePreference.SYSTEM),
            )
            AppLanguage.entries.forEach { language ->
                val option = LanguagePreference.explicit(language)
                RadioOptionRow(
                    selected = state.preference == option,
                    onClick = { actions.onChoose(option) },
                    title = endonymText(language),
                    subtitle = s.languageName(language),
                    status = status(option),
                )
            }
        }

        AccountLanguageCard(state, signingIn, actions)

        val saved = state.lastSaved
        val savedAt = saved?.updatedAt?.let { formatDateTime(it, state.language.tag) }
        if (state.signedIn && saved != null && savedAt != null && state.sync != AccountSync.CHECKING) {
            Text(
                // No LTR isolate: the date is formatted in the UI language (Arabic month names read right to left).
                if (state.sync == AccountSync.FAILED) s.lastSavedWithLanguage(savedAt, s.languageName(saved.language)) else s.lastSaved(savedAt),
                style = ShailTheme.type.caption,
                color = c.textMuted,
            )
        }
    }
}

@Composable
private fun AccountLanguageCard(state: LanguageUiState, signingIn: Boolean, actions: LanguageActions) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    when {
        // 08: signed out, saved on this phone only.
        !state.signedIn -> ShailCard {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(ShailDimens.spaceSm))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s.deviceOnlyTitle, style = ShailTheme.type.titleMedium, color = c.text)
                    Text(s.deviceOnlyBody, style = ShailTheme.type.body, color = c.textMuted)
                }
            }
            PrimaryButton(s.signInUaePass, actions.onSignIn, icon = Icons.Outlined.Fingerprint, enabled = !signingIn)
        }
        // 05: reading the account preference; nothing blocks the screen.
        state.sync == AccountSync.CHECKING -> ShailCard(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(s.checkingAccount, style = ShailTheme.type.label, color = c.textMuted)
            SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(14.dp))
            SkeletonBlock(Modifier.fillMaxWidth(0.45f).height(14.dp))
        }
        // 04: saved.
        state.sync == AccountSync.SAVED -> ShailBanner(
            kind = BannerKind.SUCCESS,
            title = s.savedTitle,
            body = s.savedBody(s.languageName(state.syncLanguage ?: state.lastSaved?.language ?: state.language)),
            announce = true,
        )
        // 06: couldn't save. The language stays applied on this phone.
        state.sync == AccountSync.FAILED -> {
            val error = state.error
            val body = if (error?.offline == true) {
                s.saveOfflineBody
            } else {
                s.saveErrorBody(s.languageName(state.syncLanguage ?: state.language)) +
                    (error?.code?.let { "\n" + s.errorCode(ltr(it)) } ?: "")
            }
            ShailBanner(
                kind = BannerKind.ERROR,
                title = s.saveErrorTitle,
                body = body,
                assertive = true,
                actions = {
                    PrimaryButton(s.tryAgain, actions.onRetry, modifier = Modifier.weight(1f))
                    LinkButton(s.notNow, actions.onNotNow)
                },
            )
        }
        // 03: signed in, idle or saving (the status is on the selected option).
        else -> ShailBanner(kind = BannerKind.INFO, body = s.syncInfo)
    }
}

/** "Saving…" with static dots: nothing spins, so it is safe under reduced motion (UX 05). */
@Composable
private fun SavingStatus() {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("•••", style = ShailTheme.type.caption, color = c.accent)
        Text(s.saving, style = ShailTheme.type.caption, color = c.textMuted)
    }
}

/**
 * Conflict sheet after sign-in (UX SHAIL-0010 07; BFF 1.3.0 precedence): the phone's language and the account's
 * saved language differ. The phone's language is preselected. Continue applies the selection (and saves it when
 * it is the phone's); Ask me later, or dismissing the sheet, changes nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageConflictSheet(
    conflict: LanguageConflict,
    onKeepPhoneLanguage: () -> Unit,
    onUseAccountLanguage: () -> Unit,
    onAskLater: () -> Unit,
) {
    val s = LocalStrings.current
    val c = ShailTheme.colors
    var keepPhone by remember(conflict) { mutableStateOf(true) }
    ModalBottomSheet(
        onDismissRequest = onAskLater,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = ShailShapes.sheet,
        containerColor = c.surface,
        contentColor = c.text,
    ) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShailDimens.margin)
                .padding(bottom = ShailDimens.spaceLg)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceMd),
        ) {
            Icon(Icons.Outlined.Translate, contentDescription = null, tint = c.accent)
            Text(s.conflictTitle, style = ShailTheme.type.headline, color = c.text, modifier = Modifier.semantics { heading() })
            Text(
                s.conflictBody(s.languageName(conflict.phoneLanguage), s.languageName(conflict.accountLanguage)),
                style = ShailTheme.type.body,
                color = c.textMuted,
            )
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceSm)) {
                RadioOptionRow(
                    selected = keepPhone,
                    onClick = { keepPhone = true },
                    title = endonymText(conflict.phoneLanguage),
                    subtitle = s.conflictUseHere,
                )
                RadioOptionRow(
                    selected = !keepPhone,
                    onClick = { keepPhone = false },
                    title = endonymText(conflict.accountLanguage),
                    subtitle = s.conflictUseAccount,
                )
            }
            PrimaryButton(s.continueLabel, { if (keepPhone) onKeepPhoneLanguage() else onUseAccountLanguage() })
            LinkButton(s.askLater, onAskLater, Modifier.fillMaxWidth())
            Text(s.conflictCaption, style = ShailTheme.type.caption, color = c.textMuted)
        }
    }
}
