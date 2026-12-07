package codes.afk.velvet.feature.detail.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.SeeAllTarget
import codes.afk.velvet.feature.detail.TitleAction
import codes.afk.velvet.feature.detail.TitleLinks
import codes.afk.velvet.feature.detail.ui.phone.DetailPhoneScreen
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen

/** The TV canvas of the standards: 960 x 540 dp, television UI mode. */
@Preview(
    name = "TV",
    widthDp = 960,
    heightDp = 540,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
private annotation class PreviewTv

/** The phone canvas the phone title mock is drawn on: 412 x 915 dp. */
@Preview(name = "Phone", widthDp = 412, heightDp = 915, showBackground = true, backgroundColor = 0xFF000000)
private annotation class PreviewPhone

/** Leads nowhere, as a preview does. */
private object NoTitleLinks : TitleLinks {
    override fun onOpenTitle(title: MetaPreview) = Unit

    override fun onOpenPerson(person: CastMember) = Unit

    override fun onSeeAll(target: SeeAllTarget) = Unit
}

/** Does nothing: a preview shows a page, it does not use it. */
internal object NoDetailActions : DetailActions, TitleLinks by NoTitleLinks {
    override fun onPlay() = Unit

    override fun onPlayEpisode(videoId: String) = Unit

    override fun onChooseSource(key: String) = Unit

    override fun onSourceFilter(filter: SourceFilter) = Unit

    override fun onSourcesOf(videoId: String?) = Unit

    override fun onSeason(number: Int) = Unit

    override fun onAction(action: TitleAction) = Unit

    override fun onRetry() = Unit

    override fun onBack() = Unit
}

@PreviewPhone
@Composable
private fun DetailPhoneMoviePreview() {
    VelvetTheme(FormFactor.Phone, Paper.Ink, Accent.Scarlet) {
        DetailPhoneScreen(DetailSamples.movieResuming, NoDetailActions)
    }
}

@PreviewPhone
@Composable
private fun DetailPhoneMoviePaperPreview() {
    VelvetTheme(FormFactor.Phone, Paper.Paper, Accent.Azure) {
        DetailPhoneScreen(DetailSamples.movieResuming, NoDetailActions)
    }
}

@PreviewPhone
@Composable
private fun DetailPhoneCastPreview() {
    VelvetTheme(FormFactor.Phone, Paper.Charcoal, Accent.Amber) {
        DetailPhoneScreen(CastSamples.series, NoDetailActions)
    }
}

@PreviewPhone
@Composable
private fun DetailPhoneSeriesPreview() {
    VelvetTheme(FormFactor.Phone, Paper.Ink, Accent.Scarlet) {
        DetailPhoneScreen(DetailSamples.series, NoDetailActions)
    }
}

@PreviewTv
@Composable
private fun DetailTvSeriesPreview() {
    VelvetTheme(FormFactor.Tv, Paper.Ink, Accent.Scarlet) { DetailTvScreen(DetailSamples.series, NoDetailActions) }
}

@PreviewTv
@Composable
private fun DetailTvSeriesPaperPreview() {
    VelvetTheme(FormFactor.Tv, Paper.Paper, Accent.Azure) { DetailTvScreen(DetailSamples.series, NoDetailActions) }
}
