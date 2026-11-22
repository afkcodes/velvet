package codes.afk.velvet.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** Search on the phone. */
@Composable
public fun SearchPhoneRoute(navigation: SearchNavigation, modifier: Modifier = Modifier) {
    SearchScreenHost(navigation, modifier)
}

/** Search on TV. */
@Composable
public fun SearchTvRoute(navigation: SearchNavigation, modifier: Modifier = Modifier) {
    SearchScreenHost(navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of this.
/** A plain field and list, so search can be used on a device before the Marquee screens (MQ4 phase 2) replace it. */
@Composable
internal fun SearchScreenHost(
    navigation: SearchNavigation,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    Column(modifier.fillMaxSize().background(VelvetColors.ground).padding(24.dp)) {
        BasicText(stringResource(R.string.search_title), color = { VelvetColors.fg })
        val field = rememberTextFieldState()
        LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(viewModel::onQueryChange) }
        BasicTextField(
            state = field,
            modifier = Modifier.padding(vertical = 12.dp).testTag("search:field"),
            textStyle = TextStyle(color = VelvetColors.fg),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(VelvetColors.fg),
        )
        val content = state.content
        if (content is SearchContent.Found) {
            LazyColumn {
                items(content.movies + content.series, key = { it.type.value + it.id }) { title ->
                    BasicText(
                        title.name,
                        Modifier.padding(vertical = 8.dp).clickable {
                            viewModel.onOpenResult()
                            navigation.onOpenTitle(title.type, title.id)
                        },
                        color = { VelvetColors.fg },
                    )
                }
            }
        }
    }
}
