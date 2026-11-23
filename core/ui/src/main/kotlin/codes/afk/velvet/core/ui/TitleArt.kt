package codes.afk.velvet.core.ui

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.MetaPreview

/**
 * What a tile of a title shows (the owner's tiles, 2026-11-23): its backdrop, cut to the tile at the place its title
 * page's hero anchors it ([HeroArtAlignment]), so the tile is the hero's picture in small, with its logo at the foot. A
 * title with no backdrop shows its [poster], cut the same way, with its [name] in words.
 */
@Immutable
public data class TitleArt(val name: String, val background: String?, val logo: String?, val poster: String?) {
    /** What the tile shows and hands its title page: the backdrop, else the poster. */
    val cover: String?
        get() = background ?: poster
}

/** This title's art, as its tile shows it. */
public val MetaPreview.art: TitleArt
    get() = TitleArt(name, background, logo, poster)
