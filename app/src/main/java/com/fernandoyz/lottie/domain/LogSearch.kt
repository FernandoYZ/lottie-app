package com.fernandoyz.lottie.domain

import java.text.Normalizer
import java.util.Locale

/** "Buscar" on the log screen (DAILY_LOG §10.1). Matches the visible names, so the screen passes them in. */
object LogSearch {

    /** Results of one card. [wholeCategory]: the text matched the card name, so the whole card is shown. */
    data class Group(val category: LogCategory, val options: List<Any>, val wholeCategory: Boolean)

    private val MARKS = Regex("\\p{Mn}+")

    /** Lower case without accents: "Cólicos" → "colicos". */
    fun normalize(text: String): String =
        MARKS.replace(Normalizer.normalize(text.trim(), Normalizer.Form.NFD), "").lowercase(Locale.ROOT)

    /** Visible cards that match [query], in the chosen order. Blank text finds nothing. */
    fun search(query: String, visible: List<LogCategory>, title: (LogCategory) -> String, label: (Any) -> String): List<Group> {
        val wanted = normalize(query)
        if (wanted.isEmpty()) return emptyList()
        return visible.mapNotNull { category ->
            val options = LogOptions.of(category)
            when {
                wanted in normalize(title(category)) -> Group(category, options, wholeCategory = true)
                else -> options.filter { wanted in normalize(label(it)) }
                    .takeIf { it.isNotEmpty() }
                    ?.let { Group(category, it, wholeCategory = false) }
            }
        }
    }
}
