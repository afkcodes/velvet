package codes.afk.velvet.core.network

import kotlinx.serialization.json.Json

/**
 * The JSON configuration for every add-on and server response. Add-ons add fields over time and send `null` where the
 * spec says to omit, so unknown keys are ignored and a `null` for a field with a default takes the default.
 */
public val velvetJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}
