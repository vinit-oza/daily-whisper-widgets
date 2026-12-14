package com.echo.app.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.data.QuoteEntity
import com.echo.app.share.Sharing
import java.io.File

/** Lock screen wallpaper only (WallpaperManager.FLAG_LOCK). The home wallpaper is never touched. */
object WallpaperApplier {
    sealed class Result {
        object Ok : Result()
        data class Failed(val message: String) : Result()
    }

    private fun originalFile(ctx: Context) = File(ctx.filesDir, "original_lock_wallpaper.png")

    /** Keep the user's own lock wallpaper once, so Restore can bring it back. */
    private suspend fun saveOriginalOnce(ctx: Context, wm: WallpaperManager) {
        val c = ctx.container
        if (c.settings.get().originalLockSaved) return
        runCatching {
            wm.getWallpaperFile(WallpaperManager.FLAG_LOCK)?.use { pfd ->
                BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor)?.let { b ->
                    originalFile(ctx).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    b.recycle()
                }
            }
        }
        c.settings.update { it.copy(originalLockSaved = true) }
    }

    fun render(ctx: Context, q: QuoteEntity, s: AppSettings): Bitmap {
        val dm = ctx.resources.displayMetrics
        val w = dm.widthPixels; val h = dm.heightPixels
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val base = when (s.wallpaperSize) { 0 -> 0.040f; 2 -> 0.062f; else -> 0.050f } * w
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Sharing.typefaceFor(ctx, q.language); textSize = base }
        val pad = w * 0.12f
        val layout = StaticLayout.Builder.obtain(q.text, 0, q.text.length, tp, (w - 2 * pad).toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.2f).build()
        val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 255, 255, 255); textSize = base * 0.62f; typeface = tp.typeface; textAlign = Paint.Align.CENTER
        }
        val by = if (q.aiWritten) "Written by AI" else q.author
        val total = layout.height + bp.textSize * 2.2f
        val top = when (s.wallpaperPos) {
            0 -> h * 0.32f            // below the clock
            2 -> h * 0.72f - total / 2 // lower third
            else -> (h - total) / 2f
        }.coerceIn(h * 0.12f, h - total - h * 0.08f)
        c.save(); c.translate(pad, top); layout.draw(c); c.restore()
        c.drawText("— $by", w / 2f, top + layout.height + bp.textSize * 1.6f, bp)
        return bmp
    }

    suspend fun applyQuote(ctx: Context, q: QuoteEntity, s: AppSettings): Result {
        val wm = WallpaperManager.getInstance(ctx)
        if (!wm.isWallpaperSupported || !wm.isSetWallpaperAllowed) {
            return Result.Failed("This phone does not allow apps to change the wallpaper.")
        }
        saveOriginalOnce(ctx, wm)
        val bmp = render(ctx, q, s)
        return try {
            wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK)
            Result.Ok
        } catch (e: Exception) {
            Result.Failed("Your phone blocked the change (some Xiaomi, Oppo and Vivo phones do this). Use the quote notification instead.")
        } finally {
            bmp.recycle()
        }
    }

    suspend fun restore(ctx: Context): Result {
        val wm = WallpaperManager.getInstance(ctx)
        return try {
            val f = originalFile(ctx)
            if (f.exists()) {
                f.inputStream().use { wm.setStream(it, null, true, WallpaperManager.FLAG_LOCK) }
            } else {
                wm.clear(WallpaperManager.FLAG_LOCK)
            }
            Result.Ok
        } catch (e: Exception) {
            Result.Failed("Could not restore: ${e.message ?: "blocked by the phone"}")
        }
    }
}
