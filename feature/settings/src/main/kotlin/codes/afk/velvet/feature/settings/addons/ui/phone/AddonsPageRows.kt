package codes.afk.velvet.feature.settings.addons.ui.phone

import codes.afk.velvet.feature.settings.AddonRow
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.addons.AddonsActions
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.offerLine
import codes.afk.velvet.feature.settings.ui.statusValue

/**
 * The Add-ons page's rows: every add-on in the viewer's order, then "Add an add-on". An add-on's row says what it is
 * for (streams, catalogs, subtitles) and its status ("Connected" in green for each that answered); a tap opens its
 * page, and holding it raises its order and removal ([Choice.Addon]).
 */
internal fun addonsPageRows(addons: List<AddonRow>, actions: AddonsActions, texts: SettingsTexts): List<SettingsRow> =
    addons.map { it.toPageRow(texts, actions) } +
        SettingsRow.Value("add", texts.string(R.string.settings_add_addon), null, "", onClick = actions::onAddAddon)

private fun AddonRow.toPageRow(texts: SettingsTexts, actions: AddonsActions): SettingsRow {
    val (value, status) = statusValue(texts, connectedForAll = true)
    val offered = offers.offerLine(texts)
    return SettingsRow.Value(
        key = "addon/$key",
        title = name,
        detail = if (isAiostreams) texts.string(R.string.settings_offers_home_server, offered) else offered,
        value = value,
        status = status,
        menu = Choice.Addon(key),
        onClick = { actions.onOpenAddon(key) },
    )
}
