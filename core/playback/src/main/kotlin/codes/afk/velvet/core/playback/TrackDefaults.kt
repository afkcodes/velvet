package codes.afk.velvet.core.playback

/** What to do with subtitles by default. */
internal sealed interface SubtitleChoice {
    data object Off : SubtitleChoice

    data class Track(val id: TrackId) : SubtitleChoice
}

/** Default track choices from the viewer's preferred languages. Pure rules; the controller applies them. */
internal object TrackDefaults {
    /**
     * The audio track in the first preferred language that has one, never commentary. Null leaves the choice to the
     * engine, which follows the file's own default flag.
     */
    fun audio(options: List<AudioTrackOption>, preferredLanguages: List<String>): TrackId? {
        val candidates = options.filterNot { it.isCommentary }
        return preferredLanguages.firstNotNullOfOrNull { preferred ->
            candidates.firstOrNull { speaks(it.languageCode, preferred) }?.id
        }
    }

    /**
     * Subtitles are for what the viewer can't follow by ear:
     * 1. A forced track in the audio language is always shown (it translates the foreign lines in the film).
     * 2. If the audio isn't in a preferred language, the first preferred language that has a track is shown: a full
     *    track before SDH, SDH before forced.
     * 3. Otherwise subtitles stay off.
     */
    fun subtitle(
        options: List<SubtitleTrackOption>,
        audioLanguage: String?,
        preferredLanguages: List<String>,
    ): SubtitleChoice {
        val audio = LanguageCodes.normalize(audioLanguage)
        val preferred = preferredLanguages.mapNotNull(LanguageCodes::normalize)
        val forcedForAudio = audio?.let { language ->
            options.firstOrNull { it.isForced && speaks(it.languageCode, language) }
        }
        val chosen =
            forcedForAudio ?: if (audio in preferred) null else preferred.firstNotNullOfOrNull { bestIn(options, it) }
        return chosen?.let { SubtitleChoice.Track(it.id) } ?: SubtitleChoice.Off
    }

    private fun bestIn(options: List<SubtitleTrackOption>, language: String): SubtitleTrackOption? =
        options
            .filter { speaks(it.languageCode, language) }
            .minByOrNull { (if (it.isForced) 2 else 0) + (if (it.isSdh) 1 else 0) }

    private fun speaks(trackLanguage: String?, language: String): Boolean =
        trackLanguage != null && LanguageCodes.normalize(trackLanguage) == LanguageCodes.normalize(language)
}
