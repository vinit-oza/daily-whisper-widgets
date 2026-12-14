package com.echo.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("echo_settings")

/** Everything the user can change in Settings. Defaults follow the agreed plan. */
data class AppSettings(
    val quoteTimeMin: Int = 7 * 60,
    val intervalHours: Int = 0, // 0 = once a day at quoteTimeMin
    val defaultSnooze: Int = 10,
    val mixMotivation: Boolean = true,
    val mixShayari: Boolean = true,
    val mixPoems: Boolean = true,
    val mixDohe: Boolean = true,
    val mixMine: Boolean = true,
    val langEn: Boolean = true,
    val langHi: Boolean = true,
    val showHinglish: Boolean = false,
    val wallpaperOn: Boolean = false,
    val wallpaperPos: Int = 1, // 0 top, 1 middle, 2 bottom
    val wallpaperSize: Int = 1, // 0 small, 1 medium, 2 large
    val lockNotifOn: Boolean = false,
    val qotdOn: Boolean = false,
    val nudgeOn: Boolean = false,
    val nudgeTimeMin: Int = 20 * 60,
    val tint: Int = 0, // 0 none, 1 warm, 2 cool, 3 rose
    val vibrateDefault: Boolean = true,
    val firstRunDone: Boolean = false,
    val reliableShown: Boolean = false,
    val originalLockSaved: Boolean = false,
    val globalOffset: Int = 0,
    val globalOffsetDay: Long = -1,
    val aiOn: Boolean = false,
    val aiModel: String = "meta/muse-ember-1.1:free",
    val aiFallback: String = "openrouter/free",
)

class SettingsStore(private val context: Context) {
    private object K {
        val quoteTime = intPreferencesKey("quote_time")
        val interval = intPreferencesKey("interval")
        val snooze = intPreferencesKey("snooze")
        val mixMotivation = booleanPreferencesKey("mix_motivation")
        val mixShayari = booleanPreferencesKey("mix_shayari")
        val mixPoems = booleanPreferencesKey("mix_poems")
        val mixDohe = booleanPreferencesKey("mix_dohe")
        val mixMine = booleanPreferencesKey("mix_mine")
        val langEn = booleanPreferencesKey("lang_en")
        val langHi = booleanPreferencesKey("lang_hi")
        val hinglish = booleanPreferencesKey("hinglish")
        val wallpaperOn = booleanPreferencesKey("wallpaper_on")
        val wallpaperPos = intPreferencesKey("wallpaper_pos")
        val wallpaperSize = intPreferencesKey("wallpaper_size")
        val lockNotif = booleanPreferencesKey("lock_notif")
        val qotd = booleanPreferencesKey("qotd")
        val nudge = booleanPreferencesKey("nudge")
        val nudgeTime = intPreferencesKey("nudge_time")
        val tint = intPreferencesKey("tint")
        val vibrate = booleanPreferencesKey("vibrate_default")
        val firstRun = booleanPreferencesKey("first_run_done")
        val reliable = booleanPreferencesKey("reliable_shown")
        val origLock = booleanPreferencesKey("orig_lock_saved")
        val gOffset = intPreferencesKey("g_offset")
        val gOffsetDay = longPreferencesKey("g_offset_day")
        val aiOn = booleanPreferencesKey("ai_on")
        val aiModel = stringPreferencesKey("ai_model")
        val aiFallback = stringPreferencesKey("ai_fallback")
        val aiKey = stringPreferencesKey("ai_key_enc")
    }

    private fun Preferences.toSettings() = AppSettings().let { d ->
        AppSettings(
            quoteTimeMin = this[K.quoteTime] ?: d.quoteTimeMin,
            intervalHours = this[K.interval] ?: d.intervalHours,
            defaultSnooze = this[K.snooze] ?: d.defaultSnooze,
            mixMotivation = this[K.mixMotivation] ?: d.mixMotivation,
            mixShayari = this[K.mixShayari] ?: d.mixShayari,
            mixPoems = this[K.mixPoems] ?: d.mixPoems,
            mixDohe = this[K.mixDohe] ?: d.mixDohe,
            mixMine = this[K.mixMine] ?: d.mixMine,
            langEn = this[K.langEn] ?: d.langEn,
            langHi = this[K.langHi] ?: d.langHi,
            showHinglish = this[K.hinglish] ?: d.showHinglish,
            wallpaperOn = this[K.wallpaperOn] ?: d.wallpaperOn,
            wallpaperPos = this[K.wallpaperPos] ?: d.wallpaperPos,
            wallpaperSize = this[K.wallpaperSize] ?: d.wallpaperSize,
            lockNotifOn = this[K.lockNotif] ?: d.lockNotifOn,
            qotdOn = this[K.qotd] ?: d.qotdOn,
            nudgeOn = this[K.nudge] ?: d.nudgeOn,
            nudgeTimeMin = this[K.nudgeTime] ?: d.nudgeTimeMin,
            tint = this[K.tint] ?: d.tint,
            vibrateDefault = this[K.vibrate] ?: d.vibrateDefault,
            firstRunDone = this[K.firstRun] ?: d.firstRunDone,
            reliableShown = this[K.reliable] ?: d.reliableShown,
            originalLockSaved = this[K.origLock] ?: d.originalLockSaved,
            globalOffset = this[K.gOffset] ?: d.globalOffset,
            globalOffsetDay = this[K.gOffsetDay] ?: d.globalOffsetDay,
            aiOn = this[K.aiOn] ?: d.aiOn,
            aiModel = this[K.aiModel] ?: d.aiModel,
            aiFallback = this[K.aiFallback] ?: d.aiFallback,
        )
    }

    val flow: Flow<AppSettings> = context.store.data.map { it.toSettings() }
    suspend fun get(): AppSettings = flow.first()

    suspend fun update(block: (AppSettings) -> AppSettings) {
        context.store.edit { p ->
            val n = block(p.toSettings())
            p[K.quoteTime] = n.quoteTimeMin; p[K.interval] = n.intervalHours; p[K.snooze] = n.defaultSnooze
            p[K.mixMotivation] = n.mixMotivation; p[K.mixShayari] = n.mixShayari; p[K.mixPoems] = n.mixPoems
            p[K.mixDohe] = n.mixDohe; p[K.mixMine] = n.mixMine; p[K.langEn] = n.langEn; p[K.langHi] = n.langHi
            p[K.hinglish] = n.showHinglish; p[K.wallpaperOn] = n.wallpaperOn; p[K.wallpaperPos] = n.wallpaperPos
            p[K.wallpaperSize] = n.wallpaperSize; p[K.lockNotif] = n.lockNotifOn; p[K.qotd] = n.qotdOn
            p[K.nudge] = n.nudgeOn; p[K.nudgeTime] = n.nudgeTimeMin; p[K.tint] = n.tint
            p[K.vibrate] = n.vibrateDefault; p[K.firstRun] = n.firstRunDone; p[K.reliable] = n.reliableShown
            p[K.origLock] = n.originalLockSaved; p[K.gOffset] = n.globalOffset; p[K.gOffsetDay] = n.globalOffsetDay
            p[K.aiOn] = n.aiOn; p[K.aiModel] = n.aiModel; p[K.aiFallback] = n.aiFallback
        }
    }

    /** The encrypted key text (see SecretStore). Empty when no key is saved. */
    suspend fun encryptedKey(): String = context.store.data.first()[K.aiKey] ?: ""
    suspend fun setEncryptedKey(v: String) { context.store.edit { it[K.aiKey] = v } }
}

/** Which quotes the daily surfaces (widgets by default, wallpaper, notifications) draw from. */
fun AppSettings.toDailyFilter(): QuoteFilter = QuoteFilter(
    kinds = emptySet(),
    languages = emptySet(),
    includeMine = mixMine,
    includeBuiltIn = mixMotivation,
)
