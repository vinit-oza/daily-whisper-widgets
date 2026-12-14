package com.echo.app.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.echo.app.R
import com.echo.app.data.QuoteEntity
import java.io.File

object Sharing {
    fun textOf(q: QuoteEntity, hinglish: Boolean = false): String {
        val body = if (hinglish && q.transliteration != null) q.transliteration else q.text
        val by = if (q.aiWritten) "Written by AI" else q.author
        return "$body\n— $by"
    }

    fun shareText(ctx: Context, q: QuoteEntity) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, textOf(q))
        ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Clean black 1080x1350 card with the quote, the poet and a small app mark. Drawn once, saved, released. */
    fun shareImage(ctx: Context, q: QuoteEntity) {
        val bmp = renderCard(ctx, q, 1080, 1350)
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        val f = File(dir, "echo_${q.id}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Share image").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun typefaceFor(ctx: Context, language: String): Typeface =
        if (language == "hi") ResourcesCompat.getFont(ctx, R.font.noto_sans_devanagari) ?: Typeface.DEFAULT
        else Typeface.create("sans-serif-light", Typeface.NORMAL)

    fun renderCard(ctx: Context, q: QuoteEntity, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)
        val pad = 110f
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; typeface = typefaceFor(ctx, q.language)
            textSize = when { q.text.length > 220 -> 44f; q.text.length > 120 -> 54f; else -> 66f }
        }
        val layout = StaticLayout.Builder.obtain(q.text, 0, q.text.length, tp, (w - 2 * pad).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.25f).build()
        val by = if (q.aiWritten) "Written by AI" else q.author
        val bp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(180, 255, 255, 255); textSize = 36f; typeface = typefaceFor(ctx, q.language) }
        val top = ((h - layout.height - 90f) / 2f).coerceAtLeast(pad)
        c.save(); c.translate(pad, top); layout.draw(c); c.restore()
        c.drawText("— $by", pad, top + layout.height + 80f, bp)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255); style = Paint.Style.STROKE; strokeWidth = 4f }
        val cx = w / 2f; val cy = h - 100f
        c.drawCircle(cx, cy, 10f, mp); c.drawCircle(cx, cy, 24f, mp)
        val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255); textSize = 26f; textAlign = Paint.Align.CENTER }
        c.drawText("Echo", cx, cy + 70f, lp)
        return bmp
    }
}
