package codes.afk.velvet.core.playback

/** The profile, level, tier and bit depth a codec string spells, each null where it doesn't. */
internal data class CodecProfile(
    val profile: String? = null,
    val level: String? = null,
    val tier: String? = null,
    val bitDepth: Int? = null,
)

/**
 * Reads codec strings (RFC 6381 and the codecs' own registrations) into words: `hvc1.2.4.L153.B0` is HEVC Main 10 at
 * level 5.1, `avc1.640029` H.264 High at 4.1, `av01.0.13M.10` AV1 Main at 5.1 in 10 bits, `vp09.02.41.10` VP9 profile 2
 * at 4.1 in 10 bits. Anything else, or a string that doesn't parse, says nothing.
 */
internal object CodecStrings {
    private const val HEX = 16
    private const val HEVC_LEVEL_STEP = 30
    private const val HEVC_MINOR_STEP = 3
    private const val AVC_LEVEL_STEP = 10
    private const val AVC_LEVEL_1B = 9
    private const val AV1_LEVELS_PER_MAJOR = 4
    private const val AV1_FIRST_MAJOR = 2
    private const val VP9_LEVEL_STEP = 10
    private const val MAIN_8_BIT = 8

    private val hevcProfiles =
        mapOf(1 to "Main", 2 to "Main 10", 3 to "Main Still Picture", 4 to "Range Extensions", 9 to "Screen Content")
    private val avcProfiles =
        mapOf(
            66 to "Baseline",
            77 to "Main",
            88 to "Extended",
            100 to "High",
            110 to "High 10",
            122 to "High 4:2:2",
            244 to "High 4:4:4",
        )
    private val av1Profiles = mapOf(0 to "Main", 1 to "High", 2 to "Professional")

    fun parse(codecs: String?): CodecProfile? {
        val codec = codecs?.split(',')?.firstOrNull()?.trim() ?: return null
        val parts = codec.split('.')
        return when (parts.first()) {
            "hvc1",
            "hev1" -> hevc(parts)
            "avc1",
            "avc3" -> avc(parts)
            "av01" -> av1(parts)
            "vp09" -> vp9(parts)
            else -> null
        }
    }

    // hvc1.[A-C]<profile>.<compatibility>.<L|H><level × 30>.<constraints>
    private fun hevc(parts: List<String>): CodecProfile? {
        val profile = parts.getOrNull(1)?.trimStart('A', 'B', 'C')?.toIntOrNull() ?: return null
        val tierAndLevel = parts.getOrNull(FOURTH_PART)
        val levelIdc = tierAndLevel?.drop(1)?.toIntOrNull()
        val level = levelIdc?.let {
            val minor = it % HEVC_LEVEL_STEP / HEVC_MINOR_STEP
            if (minor == 0) "${it / HEVC_LEVEL_STEP}" else "${it / HEVC_LEVEL_STEP}.$minor"
        }
        return CodecProfile(
            profile = hevcProfiles[profile],
            level = level,
            tier = "High".takeIf { tierAndLevel?.startsWith('H') == true },
            bitDepth = MAIN_8_BIT.takeIf { profile == 1 },
        )
    }

    // avc1.<profile><constraints><level>, each a byte in hexadecimal.
    private fun avc(parts: List<String>): CodecProfile? {
        val hex = parts.getOrNull(1)?.takeIf { it.length == AVC_HEX_LENGTH }
        val profile = hex?.substring(0, 2)?.toIntOrNull(HEX) ?: return null
        val levelIdc = hex.substring(AVC_LEVEL_AT).toIntOrNull(HEX)
        val level =
            when (levelIdc) {
                null -> null
                AVC_LEVEL_1B -> "1b"
                else -> decimal(levelIdc, AVC_LEVEL_STEP)
            }
        return CodecProfile(profile = avcProfiles[profile], level = level)
    }

    // av01.<profile>.<level index><M|H>.<bit depth>...
    private fun av1(parts: List<String>): CodecProfile? {
        val profile = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val levelAndTier = parts.getOrNull(2)
        val index = levelAndTier?.dropLast(1)?.toIntOrNull()
        return CodecProfile(
            profile = av1Profiles[profile],
            level = index?.let { "${AV1_FIRST_MAJOR + it / AV1_LEVELS_PER_MAJOR}.${it % AV1_LEVELS_PER_MAJOR}" },
            tier = "High".takeIf { levelAndTier?.endsWith('H') == true },
            bitDepth = parts.getOrNull(FOURTH_PART)?.toIntOrNull(),
        )
    }

    // vp09.<profile>.<level × 10>.<bit depth>...
    private fun vp9(parts: List<String>): CodecProfile? {
        val profile = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val levelIdc = parts.getOrNull(2)?.toIntOrNull()
        return CodecProfile(
            profile = "Profile $profile",
            level = levelIdc?.let { decimal(it, VP9_LEVEL_STEP) },
            bitDepth = parts.getOrNull(FOURTH_PART)?.toIntOrNull(),
        )
    }

    /** A level written as ten times its value: 41 is "4.1", 40 is "4". */
    private fun decimal(idc: Int, step: Int): String =
        if (idc % step == 0) "${idc / step}" else "${idc / step}.${idc % step}"

    private const val AVC_HEX_LENGTH = 6
    private const val AVC_LEVEL_AT = 4

    // hvc1's tier and level, av01's and vp09's bit depth.
    private const val FOURTH_PART = 3
}
