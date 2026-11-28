package codes.afk.velvet.feature.player.ui.phone

/**
 * How much of the controls' frost is the frame held when a sheet rose (the owner, 2026-11-28: the controls dimmed under
 * a sheet hold their frost; the sheet's own fog stays live). All of it while a sheet is open, whether it rises, stands
 * or gives its place to another (More's Sleep timer); as much as the sheet still stands ([sheetRisen], 1 up and 0 down)
 * once it goes down, so the live film fades back in under the dim from the moment it starts to lower, with no cut; and
 * none once it is down. Pure.
 */
internal fun heldShare(sheetOpen: Boolean, sheetRisen: Float): Float =
    if (sheetOpen) 1f else sheetRisen.coerceIn(0f, 1f)
