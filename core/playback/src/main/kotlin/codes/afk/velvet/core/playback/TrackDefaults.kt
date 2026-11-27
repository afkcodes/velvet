package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.PickedSubtitles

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
     *
     * What the viewer last [picked] by hand in the title comes first: a language is shown whenever the media has it (a
     * full track before SDH, SDH before forced), else the rules above decide; off keeps them off but for rule 1.
     */
    fun subtitle(
        options: List<SubtitleTrackOption>,
        audioLanguage: String?,
        preferredLanguages: List<String>,
        picked: PickedSubtitles? = null,
    ): SubtitleChoice {
        val audio = LanguageCodes.normalize(audioLanguage)
        val forcedForAudio = forcedIn(options, audio)
        val chosen =
            (picked as? PickedSubtitles.InLanguage)?.let { inLanguage(options, it) }
                ?: if (picked == PickedSubtitles.Off) forcedForAudio
                else forcedForAudio ?: byPreference(options, audio, preferredLanguages)
        return chosen?.let { SubtitleChoice.Track(it.id) } ?: SubtitleChoice.Off
    }

    /** Rule 1: the forced track in [language], the one heard. */
    private fun forcedIn(options: List<SubtitleTrackOption>, language: String?): SubtitleTrackOption? =
        language?.let { heard ->
            options.firstOrNull { it.isForced && speaks(it.languageCode, heard) }
        }

    /** The best track in the language [picked], when the media has one. */
    private fun inLanguage(
        options: List<SubtitleTrackOption>,
        picked: PickedSubtitles.InLanguage,
    ): SubtitleTrackOption? = LanguageCodes.normalize(picked.code)?.let { bestIn(options, it) }

    /** Rule 2: the first preferred language with a track, when the audio is in none of them. */
    private fun byPreference(
        options: List<SubtitleTrackOption>,
        audio: String?,
        preferredLanguages: List<String>,
    ): SubtitleTrackOption? {
        val preferred = preferredLanguages.mapNotNull(LanguageCodes::normalize)
        return if (audio in preferred) null else preferred.firstNotNullOfOrNull { bestIn(options, it) }
    }

    private fun bestIn(options: List<SubtitleTrackOption>, language: String): SubtitleTrackOption? =
        options
            .filter { speaks(it.languageCode, language) }
            .minByOrNull { (if (it.isForced) 2 else 0) + (if (it.isSdh) 1 else 0) }

    private fun speaks(trackLanguage: String?, language: String): Boolean =
        trackLanguage != null && LanguageCodes.normalize(trackLanguage) == LanguageCodes.normalize(language)
}
