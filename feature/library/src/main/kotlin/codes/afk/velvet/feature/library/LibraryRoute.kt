package codes.afk.velvet.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** The Library on the phone. */
@Composable
public fun LibraryPhoneRoute(navigation: LibraryNavigation, modifier: Modifier = Modifier) {
    LibraryScreenHost(navigation, modifier)
}

/** The Library on TV. */
@Composable
public fun LibraryTvRoute(navigation: LibraryNavigation, modifier: Modifier = Modifier) {
    LibraryScreenHost(navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of this.
/**
 * Plain rows of the Library's lists and titles, so the data can be used on a device before the Marquee screens (phase 2
 * of MQ4) replace them.
 */
@Composable
internal fun LibraryScreenHost(
    navigation: LibraryNavigation,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    Column(modifier.fillMaxSize().background(VelvetColors.ground).padding(24.dp)) {
        BasicText(stringResource(R.string.library_title), color = { VelvetColors.fg })
        LibraryList.entries.forEach { list ->
            BasicText(
                "${list.name} ${state.counts.of(list)}",
                Modifier.padding(vertical = 8.dp).testTag("library:${list.name}").clickable {
                    viewModel.onSelectList(list)
                },
                color = { VelvetColors.fg },
            )
        }
        val content = state.content
        if (content is LibraryContent.Loaded) {
            LazyColumn {
                items(content.posters, key = { it.key }) { poster ->
                    BasicText(
                        poster.name,
                        Modifier.padding(vertical = 8.dp).clickable { navigation.onOpenTitle(poster.type, poster.id) },
                        color = { VelvetColors.fg },
                    )
                }
            }
        }
    }
}

private fun LibraryCounts.of(list: LibraryList): Int =
    when (list) {
        LibraryList.Watchlist -> watchlist
        LibraryList.Continue -> continueWatching
        LibraryList.Watched -> watched
    }
