package com.echo.app.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.echo.app.data.EchoDatabase
import com.echo.app.data.FavouriteEntity
import com.echo.app.data.QuoteEntity
import com.echo.app.data.QuoteFilter
import com.echo.app.data.QuoteQueries
import com.echo.app.data.SettingsStore
import com.echo.app.data.toDailyFilter
import com.echo.app.domain.DailyPicker
import com.echo.app.domain.Slots
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class QuoteRepository(
    private val db: EchoDatabase,
    private val settings: SettingsStore,
    private val picker: DailyPicker,
) {
    private val dao get() = db.quotes()

    fun paged(filter: QuoteFilter): Flow<PagingData<QuoteEntity>> =
        Pager(PagingConfig(pageSize = 30, enablePlaceholders = false)) { dao.paging(QuoteQueries.paging(filter)) }.flow

    fun observe(id: Long) = dao.observe(id)
    suspend fun byId(id: Long) = dao.byId(id)
    suspend fun authors() = dao.authors()
    fun isFavourite(id: Long) = db.favourites().isFavourite(id)

    suspend fun toggleFavourite(id: Long): Boolean {
        val f = db.favourites()
        return if (f.isFavouriteNow(id)) { f.remove(id); false } else { f.add(FavouriteEntity(id, System.currentTimeMillis())); true }
    }

    suspend fun save(q: QuoteEntity): Long =
        if (q.id == 0L) dao.insert(q.copy(isUserAdded = true, createdAt = System.currentTimeMillis()))
        else { dao.update(q); q.id }

    suspend fun delete(id: Long) { dao.deleteOwn(id); db.favourites().remove(id) }

    /** Today's global item, honouring the "Next" offset (reset when the day changes). */
    suspend fun today(next: Boolean = false): QuoteEntity? {
        val s = settings.get()
        val day = LocalDate.now().toEpochDay()
        var offset = if (s.globalOffsetDay == day) s.globalOffset else 0
        if (next) {
            offset += 1
            settings.update { it.copy(globalOffset = offset, globalOffsetDay = day) }
        } else if (s.globalOffsetDay != day) {
            settings.update { it.copy(globalOffset = 0, globalOffsetDay = day) }
        }
        val slot = Slots.current(s.intervalHours)
        return picker.pick(s.toDailyFilter(), slot, offset)
    }

    suspend fun forTags(tags: Set<String>, limit: Int = 5, exclude: Long = -1): List<QuoteEntity> {
        val matches = dao.list(QuoteQueries.random(QuoteFilter(tags = tags), limit + 1)).filter { it.id != exclude }.take(limit)
        return matches.ifEmpty { dao.list(QuoteQueries.random(QuoteFilter(), limit)) }
    }

    suspend fun similarTo(q: QuoteEntity, limit: Int = 4): List<QuoteEntity> {
        val tags = q.tags.split(",").filter { it.isNotBlank() }.toSet()
        return forTags(tags, limit, q.id)
    }
}
