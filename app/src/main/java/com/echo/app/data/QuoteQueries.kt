package com.echo.app.data

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.serialization.Serializable

/** What a list, widget or daily pick may show. Empty sets mean "no restriction". */
@Serializable
data class QuoteFilter(
    val kinds: Set<String> = emptySet(),
    val languages: Set<String> = emptySet(),
    val author: String? = null,
    val tags: Set<String> = emptySet(),
    val search: String = "",
    val onlyMine: Boolean = false,
    val includeMine: Boolean = true,
    val includeBuiltIn: Boolean = true,
    val favouritesOnly: Boolean = false,
)

object QuoteQueries {
    private fun where(f: QuoteFilter): Pair<String, List<Any>> {
        val c = mutableListOf<String>()
        val a = mutableListOf<Any>()
        if (f.kinds.isNotEmpty()) { c += "kind IN (${f.kinds.joinToString(",") { "?" }})"; a.addAll(f.kinds) }
        if (f.languages.isNotEmpty()) { c += "language IN (${f.languages.joinToString(",") { "?" }})"; a.addAll(f.languages) }
        f.author?.let { c += "author = ?"; a.add(it) }
        if (f.tags.isNotEmpty()) {
            c += f.tags.joinToString(" OR ", "(", ")") { "tags LIKE ?" }
            f.tags.forEach { a.add("%,$it,%") }
        }
        if (f.search.isNotBlank()) {
            val s = "%${f.search.trim().replace("%", "").replace("_", "")}%"
            c += "(text LIKE ? OR author LIKE ? OR transliteration LIKE ? OR meaning LIKE ?)"
            a.addAll(listOf(s, s, s, s))
        }
        when {
            f.onlyMine -> c += "isUserAdded = 1"
            !f.includeMine -> c += "isUserAdded = 0"
            !f.includeBuiltIn -> c += "isUserAdded = 1"
        }
        if (f.favouritesOnly) c += "id IN (SELECT quoteId FROM favourites)"
        return (if (c.isEmpty()) "" else " WHERE " + c.joinToString(" AND ")) to a
    }

    fun paging(f: QuoteFilter): SupportSQLiteQuery {
        val (w, a) = where(f)
        return SimpleSQLiteQuery("SELECT * FROM quotes$w ORDER BY isUserAdded DESC, id", a.toTypedArray())
    }

    fun count(f: QuoteFilter): SupportSQLiteQuery {
        val (w, a) = where(f)
        return SimpleSQLiteQuery("SELECT COUNT(*) FROM quotes$w", a.toTypedArray())
    }

    fun at(f: QuoteFilter, index: Int): SupportSQLiteQuery {
        val (w, a) = where(f)
        return SimpleSQLiteQuery("SELECT * FROM quotes$w ORDER BY id LIMIT 1 OFFSET $index", a.toTypedArray())
    }

    fun random(f: QuoteFilter, limit: Int): SupportSQLiteQuery {
        val (w, a) = where(f)
        return SimpleSQLiteQuery("SELECT * FROM quotes$w ORDER BY RANDOM() LIMIT $limit", a.toTypedArray())
    }
}
