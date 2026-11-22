package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel

/** What the hero is about: a title being resumed, or a title from a catalog row. */
internal sealed interface HeroTarget {
    val type: ContentType
    val id: String

    data class Resume(val card: ContinueCardModel) : HeroTarget {
        override val type: ContentType = card.type
        override val id: String = card.titleId
    }

    /** [eyebrow] says where the title is ("#1 in Popular movies"), for a hero nobody focused. */
    data class Title(val title: MetaPreview, val eyebrow: String? = null) : HeroTarget {
        override val type: ContentType = title.type
        override val id: String = title.id
    }
}
