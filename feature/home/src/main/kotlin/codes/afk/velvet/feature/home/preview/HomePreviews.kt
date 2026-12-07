package codes.afk.velvet.feature.home.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.data.NoCardMenu
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.PhoneScreenControls
import codes.afk.velvet.feature.home.RowUi
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import kotlinx.collections.immutable.persistentListOf

/** The TV canvas of the standards: 960 x 540 dp, television UI mode. */
@Preview(
    name = "TV",
    widthDp = 960,
    heightDp = 540,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
    backgroundColor = 0xFF0C0D0F,
)
private annotation class PreviewTv

/** The POCO, the phone the Home mock is drawn for: 393 x 873 dp. */
@Preview(name = "Phone", widthDp = 393, heightDp = 873, showBackground = true, backgroundColor = 0xFF0C0D0F)
private annotation class PreviewPhone

/** Hears nothing of what is on screen: a preview loads nothing and asks for no art. */
private object NoScreenNotes : PhoneScreenControls {
    override fun onArtShown(title: MetaPreview) = Unit

    override fun onArtHidden(title: MetaPreview) = Unit

    override fun onRowShown(rowKey: String) = Unit

    override fun onRowHidden(rowKey: String) = Unit
}

/** Does nothing: a preview shows a screen, it does not use it. */
internal object NoActions : HomeActions, CardMenuControls by NoCardMenu, PhoneScreenControls by NoScreenNotes {
    override fun onContinueFocused(card: ContinueCardModel) = Unit

    override fun onTitleFocused(row: RowUi, title: MetaPreview) = Unit

    override fun onHeroShown(key: String) = Unit

    override fun onLoadMore(rowKey: String) = Unit

    override fun onOpenTitle(type: ContentType, titleId: String, cover: String?) = Unit

    override fun onPlayTitle(type: ContentType, titleId: String) = Unit

    override fun onResume(type: ContentType, videoId: String) = Unit

    override val onSeeAll: ((RowUi) -> Unit) = {}

    override fun onRetry() = Unit

    override val onToggleWatchlist: ((ContentType, String) -> Unit) = { _, _ -> }

    override fun onAddAddon() = Unit

    override fun onAddCinemeta() = Unit

    override fun onOpenSettings() = Unit
}

@PreviewTv
@Composable
private fun HomeTvPreview() {
    VelvetTheme(FormFactor.Tv) {
        HomeTvScreen(
            HomeSamples.full,
            persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series),
            NoActions,
            {},
            null,
        )
    }
}

@PreviewPhone
@Composable
private fun HomePhonePreview() {
    VelvetTheme(FormFactor.Phone) { HomePhoneScreen(HomeSamples.fullWithTitleHero, NoActions) }
}
