package com.echo.app.repo

import com.echo.app.data.EchoDatabase
import com.echo.app.data.MoodEntryEntity
import java.time.LocalDate

class MoodRepository(private val db: EchoDatabase) {
    private val dao get() = db.moods()
    fun last30() = dao.since(LocalDate.now().toEpochDay() - 29)
    suspend fun add(mood: String, note: String?) {
        dao.insert(MoodEntryEntity(epochDay = LocalDate.now().toEpochDay(), mood = mood, note = note?.takeIf { it.isNotBlank() }, createdAt = System.currentTimeMillis()))
    }
    suspend fun clear() = dao.clear()
}
