package codes.afk.velvet.core.designsystem.flight

import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.geometry.Rect
import codes.afk.velvet.core.designsystem.motion.Css
import kotlin.math.abs

// The geometry of a cover flight, pure, so it is tested on its own (`FlightMathTest`). Uta's `FlightMath`, with what
// Velvet adds: the picture that flies is a card's, and a page's hero shows it cropped to fill itself.

/**
 * Where a picture [aspect] wide for each unit of height stands when it fills [box] and is cropped to it, aligned by
 * [bias]: what `ContentScale.Crop` with that alignment draws. Pure.
 */
internal fun croppedPicture(box: Rect, aspect: Float, bias: BiasAlignment): Rect {
    if (aspect <= 0f || box.height <= 0f) return box
    val wider = aspect > box.width / box.height
    val width = if (wider) box.height * aspect else box.width
    val height = if (wider) box.height else box.width / aspect
    val left = box.left + (box.width - width) / 2f * (1f + bias.horizontalBias)
    val top = box.top + (box.height - height) / 2f * (1f + bias.verticalBias)
    return Rect(left, top, left + width, top + height)
}

/** What of [picture] shows in [box], in shares of the picture's size: all of it is `0, 0, 1, 1`. Pure. */
internal fun windowOf(box: Rect, picture: Rect): Rect =
    if (picture.width <= 0f || picture.height <= 0f) {
        WHOLE_PICTURE
    } else {
        Rect(
            (box.left - picture.left) / picture.width,
            (box.top - picture.top) / picture.height,
            (box.right - picture.left) / picture.width,
            (box.bottom - picture.top) / picture.height,
        )
    }

/** All of a picture, in shares of its size: an end that shows the whole of it. */
internal val WHOLE_PICTURE = Rect(0f, 0f, 1f, 1f)

/** How far apart two rectangles are, as a flight reckons it: across and down from their corners. Pure. */
internal fun flyerDistance(a: Rect, b: Rect): Float = abs(a.top - b.top) + abs(a.left - b.left)

/** How far along its way a flyer is, 0 where it left and 1 where it rests, from what it has [moved] and has [left]. */
internal fun progressOf(moved: Float, left: Float): Float {
    val whole = moved + left
    return if (whole > 0f) moved / whole else 1f
}

/**
 * How much of a hero's look a flyer shows at [p] of the way, on a straight line, so at either end it is exactly that
 * end's: none at the card and all of it at the hero. Pure.
 *
 * @param from how far along the flyer was when the look was first there to show: 0 for a look baked before it took off;
 *   later, and it grows in over the rest of the way; at the end or past it, it has none on the way.
 * @param toHero it flies to the hero (a card opening its page); else it flies from the hero home to the card, and shows
 *   the look only if it was there as it took off.
 */
internal fun lookShare(p: Float, from: Float, toHero: Boolean): Float {
    val at = p.coerceIn(0f, 1f)
    return when {
        from < 0f -> 0f
        !toHero -> if (from > 0f) 0f else 1f - at
        from >= 1f -> 0f
        else -> ((at - from) / (1f - from)).coerceIn(0f, 1f)
    }
}

/** Leaving a card, what stands on its picture (its shade, its logo) is gone this far along the way. */
private const val OVERLAY_GONE_BY = .35f

/** Coming home to a card, what stands on its picture comes in from this far along the way. */
private const val OVERLAY_BACK_FROM = .65f

/**
 * How much of what stands on a card's picture (its foot shade, its logo or name) a flyer shows at [p] of the way. They
 * are the card's alone, so they go sooner than the picture does: leaving the card ([fromCard]), all of them at first
 * and gone by 35 % of the way, eased (`Css.EaseOut`), so no ghost of the logo follows the picture up; coming home, none
 * until 65 % and all of them as it lands, so the card still takes over in one frame. Pure.
 */
internal fun overlayShare(p: Float, fromCard: Boolean): Float {
    val at = p.coerceIn(0f, 1f)
    return if (fromCard) {
        1f - Css.EaseOut.transform((at / OVERLAY_GONE_BY).coerceAtMost(1f))
    } else {
        Css.EaseOut.transform(((at - OVERLAY_BACK_FROM) / (1f - OVERLAY_BACK_FROM)).coerceAtLeast(0f))
    }
}

/** A corner of [radiusPx] on a box whose shorter side is [shorter]: past half of it, the box is round. Pure. */
internal fun cornerOf(radiusPx: Float, shorter: Float): Float = radiusPx.coerceIn(0f, (shorter / 2f).coerceAtLeast(0f))

/**
 * Whether a rectangle is on the stage, Uta's `inView`: a pop flies back only to what is there.
 *
 * @param marginPx how far in from the top and the foot it has to come.
 */
internal fun inPage(rect: Rect, pageWidth: Float, pageHeight: Float, marginPx: Float): Boolean =
    rect.bottom > marginPx && rect.top < pageHeight - marginPx && rect.right > 0f && rect.left < pageWidth

/** How much of an end's shadow is on the flyer [distancePx] from that end: all of it there, none from [overPx] off. */
internal fun endShadowShare(distancePx: Float, overPx: Float): Float =
    if (overPx <= 0f) 0f else (1f - distancePx / overPx).coerceIn(0f, 1f)

/**
 * How much of an end's shadow to draw beside the other's: on a flight shorter than both their reaches they would come
 * to more than a whole shadow, so they share it. Pure.
 *
 * @param own this end's [endShadowShare].
 * @param other the other's.
 */
internal fun sharedShadowShare(own: Float, other: Float): Float {
    val sum = own + other
    return if (sum > 1f) own / sum else own
}
