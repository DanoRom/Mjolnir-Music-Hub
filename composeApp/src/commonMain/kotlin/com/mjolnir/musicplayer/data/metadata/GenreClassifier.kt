package com.mjolnir.musicplayer.data.metadata

/**
 * Normalizes messy, free-form genre tags into a strict, curated set of buckets.
 * Shared logic — the same classification runs on Android and desktop.
 *
 * Real-world tags are a mess: "Hard-Rock", "hardrock", "Rock/Metal",
 * "Alt. Rock", "Rock; Blues". This collapses all of that into one canonical
 * bucket so the library's genre browser stays clean at any scale.
 */
object GenreClassifier {

    const val UNKNOWN = "Unknown"

    /** Curated buckets in browser display order. */
    val CANONICAL_BUCKETS: List<String> = listOf(
        "Rock", "Hard Rock", "Classic Rock", "Metal", "Blues", "Jazz",
        "Pop", "Electronic", "Hip-Hop", "Classical", "Folk", "Country",
        "Reggae", "Soul", UNKNOWN,
    )

    /** Ordered (specific → generic) match rules; first match wins. */
    private val RULES: List<Pair<List<String>, String>> = listOf(
        listOf("classicrock", "70srock", "60srock", "albumrock") to "Classic Rock",
        listOf("hardrock", "arenarock") to "Hard Rock",
        listOf("metal", "metalcore", "thrash", "deathmetal", "blackmetal", "doom", "djent") to "Metal",
        // R&B is soul, not blues, so it has to be matched before "blues".
        listOf("rhythmandblues", "randb", "rnb") to "Soul",
        listOf("blues") to "Blues",
        listOf("jazz", "bebop", "swing", "fusion", "bossanova") to "Jazz",
        listOf("hiphop", "rap", "trap", "grime") to "Hip-Hop",
        listOf("electronic", "techno", "house", "edm", "trance", "dubstep", "drumandbass", "synthwave") to "Electronic",
        listOf("classical", "baroque", "orchestral", "symphony", "opera", "concerto") to "Classical",
        listOf("folk", "acoustic", "singersongwriter", "americana") to "Folk",
        listOf("country", "bluegrass", "honkytonk") to "Country",
        listOf("reggae", "ska", "dub", "dancehall") to "Reggae",
        listOf("soul", "funk", "motown") to "Soul",
        listOf("pop", "synthpop", "dancepop", "electropop") to "Pop",
        // Generic rock last so it never shadows the specific rock buckets above.
        listOf("rock", "punk", "grunge", "indie", "altrock", "alternative") to "Rock",
    )

    private val NON_ALNUM = Regex("[^a-z0-9]")

    fun classify(rawTag: String?): String {
        if (rawTag.isNullOrBlank()) return UNKNOWN
        val primary = rawTag.split('/', ';', ',').first()
        val normalized = primary.lowercase().replace("&", "and").replace(NON_ALNUM, "")
        if (normalized.isEmpty()) return UNKNOWN
        for ((keywords, bucket) in RULES) {
            if (keywords.any { normalized.contains(it) }) return bucket
        }
        return UNKNOWN
    }
}
