package com.echo.app.domain

data class Mood(val key: String, val label: String, val tags: Set<String>)

object Moods {
    val all = listOf(
        Mood("calm", "Calm", setOf("calm", "patience", "wisdom")),
        Mood("low", "Low", setOf("loss", "hope", "courage")),
        Mood("anxious", "Anxious", setOf("calm", "courage", "patience")),
        Mood("tired", "Tired", setOf("patience", "courage", "hope")),
        Mood("hopeful", "Hopeful", setOf("hope", "courage")),
        Mood("focused", "Focused", setOf("focus", "discipline")),
        Mood("in_love", "In love", setOf("love", "devotion")),
        Mood("grateful", "Grateful", setOf("gratitude", "humility")),
    )

    fun byKey(k: String) = all.firstOrNull { it.key == k }

    private val keywords: Map<String, Set<String>> = mapOf(
        "calm" to setOf("calm", "peace", "peaceful", "relaxed", "still", "quiet", "shaant", "sukoon"),
        "low" to setOf("sad", "down", "low", "lonely", "empty", "hurt", "cry", "crying", "depressed", "grief", "udaas", "dukhi"),
        "anxious" to setOf("anxious", "worried", "worry", "nervous", "scared", "afraid", "stress", "stressed", "panic", "fear", "tension"),
        "tired" to setOf("tired", "exhausted", "drained", "sleepy", "burnt", "burnout", "weary", "thaka", "thak"),
        "hopeful" to setOf("hope", "hopeful", "excited", "optimistic", "better", "new", "umeed"),
        "focused" to setOf("focus", "focused", "study", "work", "exam", "deadline", "discipline", "productive", "goal"),
        "in_love" to setOf("love", "loved", "crush", "romantic", "miss", "missing", "heart", "pyaar", "ishq"),
        "grateful" to setOf("grateful", "thankful", "blessed", "thanks", "gratitude", "shukriya"),
    )

    /** Offline keyword rules: free text -> mood keys. */
    fun fromText(text: String): Set<String> {
        val words = text.lowercase().split(Regex("[^a-z\\u0900-\\u097F]+")).filter { it.isNotEmpty() }.toSet()
        return keywords.filter { (_, ks) -> ks.any { it in words } }.keys
    }

    /** Library tags for a set of mood keys and any extra tags (from AI). */
    fun tagsFor(keys: Collection<String>, extra: Collection<String> = emptyList()): Set<String> =
        keys.flatMap { byKey(it)?.tags ?: emptySet() }.toSet() + extra

    /** Every tag that exists in the library. AI replies are restricted to these. */
    val libraryTags = setOf(
        "hope", "love", "loss", "discipline", "calm", "courage", "gratitude", "focus",
        "patience", "wisdom", "humility", "devotion",
    )
}
