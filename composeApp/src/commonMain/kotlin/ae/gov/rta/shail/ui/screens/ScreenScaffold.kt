package ae.gov.rta.shail.ui.screens

import ae.gov.rta.shail.ui.theme.ShailDimens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Scrollable screen body with the comfortable 16 dp margins and 24 dp section spacing. */
@Composable
fun ScreenColumn(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ShailDimens.margin, vertical = ShailDimens.spaceMd),
        verticalArrangement = Arrangement.spacedBy(ShailDimens.spaceLg),
        content = content,
    )
}
