package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.database.VelvetDatabase
import codes.afk.velvet.core.datastore.AddonHealthStore
import codes.afk.velvet.core.datastore.InstalledAddonsStore
import codes.afk.velvet.core.datastore.PlayerChoicesStore
import codes.afk.velvet.core.datastore.PreferencesStore
import codes.afk.velvet.core.datastore.RecentSearchesStore
import codes.afk.velvet.core.datastore.TmdbTokenStore
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.InstalledAddon
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** The encrypted parts of a backup: the add-ons with their links, and the TMDB token. */
internal class BackupSecrets
@Inject
constructor(
    val addons: InstalledAddonsStore,
    val tmdbToken: TmdbTokenStore,
)

/**
 * Where each part of a backup lives on the device: the encrypted add-on list and TMDB token, the plain stores and the
 * database. It reads them all, and writes them all, the database's two tables in one transaction. Every call is
 * main-safe (the stores and Room do their own disk work off the main thread) and throws [java.io.IOException] or
 * [android.database.SQLException] when the device's storage fails.
 */
internal class DeviceBackup
@Inject
constructor(
    private val secrets: BackupSecrets,
    private val preferences: PreferencesStore,
    private val playerChoices: PlayerChoicesStore,
    private val searches: RecentSearchesStore,
    private val health: AddonHealthStore,
    private val database: VelvetDatabase,
) {
    /** What is on the device now. */
    suspend fun read(): BackupData =
        BackupData(
            addons = secrets.addons.addons.first(),
            preferences = preferences.preferences.first(),
            playerChoices = playerChoices.choices.first(),
            recentSearches = searches.queries.first(),
            watchlist = database.library.watchlist(),
            progress = database.library.progress(),
            addonHealth = health.calls.first(),
            tmdb = BackedUpTmdb(secrets.tmdbToken.token.first()),
        )

    /** Puts [data] in place of what is on the device, part by part; the database first, as one transaction. */
    suspend fun write(data: BackupData) {
        database.library.replace(data.watchlist, data.progress)
        secrets.addons.update { data.addons }
        // A backup made before there was a token says nothing about it.
        data.tmdb?.let { secrets.tmdbToken.set(it.token) }
        preferences.update { data.preferences }
        playerChoices.update { data.playerChoices }
        searches.update { data.recentSearches }
        health.update { data.addonHealth }
    }

    /** Drops what was cached from the add-ons of [before] that [after] no longer has, as removing one does. */
    suspend fun forgetDropped(before: List<InstalledAddon>, after: List<InstalledAddon>) {
        val kept = after.map { AddonKey.of(it.url) }.toSet()
        before.map { AddonKey.of(it.url) }.filterNot { it in kept }.forEach { database.forgetAddon(it) }
    }
}
