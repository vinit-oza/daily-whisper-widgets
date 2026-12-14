package com.echo.app.domain

import com.echo.app.data.QuoteDao
import com.echo.app.data.QuoteEntity
import com.echo.app.data.QuoteFilter
import com.echo.app.data.QuoteQueries

/**
 * One function decides "today's item" so widgets, wallpaper, lock notification and quote of the day
 * all agree. Same filter + same day + same offset always gives the same item.
 */
class DailyPicker(private val dao: QuoteDao) {
    suspend fun pick(filter: QuoteFilter, epochDay: Long, offset: Int): QuoteEntity? {
        val n = dao.count(QuoteQueries.count(filter))
        if (n == 0) return null
        val index = indexFor(n, epochDay, offset)
        return dao.list(QuoteQueries.at(filter, index)).firstOrNull()
    }

    companion object {
        private val steps = intArrayOf(7919, 7927, 7933, 7937, 7949, 7951, 7963, 7993)

        /** A step coprime with n walks every item once before repeating, in a scattered order. */
        fun indexFor(n: Int, epochDay: Long, offset: Int): Int {
            val step = steps.first { gcd(it, n) == 1 }
            val pos = Math.floorMod(epochDay + offset, n.toLong())
            return ((pos * step) % n).toInt()
        }

        private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
    }
}

/** A "slot" is the unit between changes: a whole day, or a block of N hours. */
object Slots {
    fun current(intervalHours: Int, now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Long {
        val day = now.toLocalDate().toEpochDay()
        if (intervalHours <= 0 || intervalHours >= 24) return day
        val perDay = 24 / intervalHours
        return day * perDay + now.hour / intervalHours
    }
}
