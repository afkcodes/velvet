package codes.afk.velvet.feature.settings

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.model.offeredKinds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * The installed add-ons as Settings and the phone's Add-ons page list them: in the viewer's order, each with what it
 * offers and whether it can be used now, from how it last answered. Their links are secrets, so they stay here, by key:
 * a row is moved or removed by its key, and no state ever holds a link.
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a changed add-on list replaces the health it was watching
internal class AddonList(private val addons: AddonRepository) {
    /** The links of the listed add-ons by key, in the viewer's order. */
    @Volatile private var urls: Map<String, AddonUrl> = emptyMap()

    /** How each installed add-on last answered, by key; an add-on never asked is not in it. */
    private val answering: Flow<Map<String, Boolean>> =
        addons.installed.flatMapLatest { installed ->
            if (installed.isEmpty()) flowOf(emptyMap())
            else
                combine(installed.map { addon -> addons.health(addon.key).map { addon.key.value to it.connected } }) {
                    pairs ->
                    pairs.mapNotNull { (key, connected) -> connected?.let { key to it } }.toMap()
                }
        }

    /**
     * The rows, as the add-ons and their answers change. While [noAnswers] is true (every add-on failed the last
     * refresh Settings asked for) none is vouched for.
     */
    fun rows(noAnswers: Flow<Boolean> = flowOf(false)): Flow<ImmutableList<AddonRow>> =
        combine(addons.installed, answering, noAnswers) { installed, answers, none ->
            urls = installed.associate { it.key.value to it.url }
            installed
                .mapIndexed { index, addon -> addon.toRow(index, installed.size, none, answers[addon.key.value]) }
                .toImmutableList()
        }

    /** Removes the add-on [key]; null when no listed add-on has that key. */
    suspend fun remove(key: String): Outcome<Unit>? = urls[key]?.let { addons.remove(it) }

    /**
     * Moves the add-on [key] one place up (toward the first, whose streams are asked first) or down; null when no
     * listed add-on has that key.
     */
    suspend fun move(key: String, up: Boolean): Outcome<Unit>? {
        val listed = urls
        val url = listed[key] ?: return null
        val index = listed.keys.indexOf(key)
        return addons.reorder(url, if (up) index - 1 else index + 1)
    }
}

private fun Addon.toRow(index: Int, count: Int, noAnswers: Boolean, answered: Boolean?) =
    AddonRow(
        key = key.value,
        name = manifest.name,
        offers = manifest.offeredKinds().toImmutableList(),
        status =
            when {
                !isEnabled -> AddonStatus.Off
                noAnswers || answered == false -> AddonStatus.NotAnswering
                manifest.behaviorHints.configurationRequired -> AddonStatus.NeedsSetup
                else -> AddonStatus.Ready
            },
        isAiostreams = isAiostreams,
        canMoveUp = index > 0,
        canMoveDown = index < count - 1,
    )
