package codes.afk.velvet.core.addons

// Made-up texts shaped to make a regular expression work hard: long lists of languages in several scripts, emoji runs
// with variation selectors and joiners, repeated separators, runs of spaces and newlines, brackets nested and left
// open, and near misses of every pattern a stream's reading uses (text that almost matches, which makes a pattern try
// and back off at every place). Nothing here comes from an add-on's answer.

/** Each family of hard text, by name, as a unit repeated to any length. */
internal val AdversarialUnits: Map<String, String> =
    mapOf(
        "languages in many scripts" to
            "Hindi हिन्दी Tamil தமிழ் Telugu తెలుగు Bengali বাংলা Malayalam മലയാളം Kannada ಕನ್ನಡ " +
                "Arabic العربية Russian Русский English Italiano Español Français Deutsch 日本語 한국어 中文 | ",
        "emoji runs" to "👤💾⚙️🔊🇮🇳🇬🇧👨‍👩‍👧‍👦⚡️⏳⬇️🎫🎟️❌☁️✨🧲📦🔎🌎 ",
        "separators" to " | • - . / \\ _ ~ : ; , ",
        "spaces and newlines" to "      \n\n\t  \r\n   ",
        "brackets" to "[[[(((( [RD [TB [ (Instant (TB [EN] ]]] ))) [ ( [x] (y) ",
        "sign runs, no tag" to "⚡ ⚡ ⚡ ready Ready READY cached instant download not ready not cached ⏳ ⬇ 🎫 ",
        "near misses" to
            "2160 108 720P4 4kk uhdd 8kb Dolby Visio DoV DVD HDR1 HDR10Plu Atmo 5.11 7. 1 DDP5 2 6C 8 C AV2 x26 H.26 " +
                "HEV AVCC Director Cu Extende IMA Unrate Mult Dua 58.4 G 1.2 Tb Real-Debri TorBo Offclou Easynew " +
                "[R (T R+ TB+ TB ⚡x ",
        "many matches" to
            "🇮🇳 5.1 7.1 [RD+] (TB) ⚡ Hindi hin 1080p 2160p DV HDR10 Atmos x265 TorBox 4.2 GB IMAX MULTi ",
        "digits and dots" to "1.2.3.4.5.6.7.8.9.0,1,2,3,4,5 123456789012345678901234567890 5.1.5.1.7.1.7.1 ",
        "Devanagari film words" to "फ़िल्म हिंदी में पूरी मूवी डाउनलोड एचडी गुणवत्ता ४के डॉल्बी साउंड ५.१ ",
    )

/** [unit] repeated to [length] characters, cut there. */
internal fun repeatedTo(unit: String, length: Int): String =
    buildString(length + unit.length) {
            while (this.length < length) append(unit)
        }
        .take(length)

/** Every family of hard text, all of them mixed, at [length] characters each. */
internal fun adversarialTexts(length: Int): Map<String, String> =
    AdversarialUnits.mapValues { (_, unit) -> repeatedTo(unit, length) } +
        ("all mixed" to repeatedTo(AdversarialUnits.values.joinToString(""), length))
