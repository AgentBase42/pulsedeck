package com.pulsedeck.app.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.pulsedeck.app.R
import java.io.File
import java.io.FileOutputStream

/** What goes on a share card: a title, a date line and up to three big stats. */
data class ShareCardData(
    val workoutName: String,
    val dateLine: String,
    val stats: List<Pair<String, String>>,
    val headline: String = "Workout complete",
)

/**
 * Draws a 1080×1350 (4:5, the size TikTok, Instagram and Pinterest all crop well) summary image and
 * opens the share sheet. Drawn with android.graphics so it needs no on-screen composable.
 */
object ShareCard {

    private const val W = 1080
    private const val H = 1350
    private const val LIME = 0xFFC6F432.toInt()
    private const val INK = 0xFFF2F4F5.toInt()
    private const val INK_SOFT = 0xFFA3A9B0.toInt()
    private const val CANVAS = 0xFF07080A.toInt()
    private const val SURFACE = 0xFF15181C.toInt()

    fun share(context: Context, data: ShareCardData) {
        val file = render(context, data)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "${data.workoutName}: done with PulseDeck by Wise Wallet Wares")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share workout").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun render(context: Context, data: ShareCardData): File {
        val bold = ResourcesCompat.getFont(context, R.font.barlow_condensed_extrabold) ?: Typeface.DEFAULT_BOLD
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        c.drawColor(CANVAS)

        // Lime glow from the top right, like the app's Quick Tabata card.
        val glow = Paint().apply {
            shader = RadialGradient(W * 0.9f, 0f, W * 0.9f, intArrayOf(0x552B3A10, 0x002B3A10), null, Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), glow)

        // A ring motif echoing the Pulse Ring workout screen.
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 34f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(0f, 0f, W.toFloat(), 0f, LIME, 0xFF3D8BFF.toInt(), Shader.TileMode.CLAMP)
        }
        c.drawArc(RectF(W - 420f, 90f, W - 90f, 420f), -90f, 300f, false, ring)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold }
        text.color = LIME
        text.textSize = 52f
        c.drawText(data.headline.uppercase(), 90f, 200f, text)

        text.color = INK
        text.textSize = 120f
        var y = 330f
        wrap(data.workoutName, text, W - 180f - 330f).take(3).forEach { line ->
            c.drawText(line, 90f, y, text)
            y += 120f
        }

        text.typeface = Typeface.DEFAULT
        text.color = INK_SOFT
        text.textSize = 40f
        c.drawText(data.dateLine, 90f, y + 10f, text)

        // Stat tiles.
        val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SURFACE }
        val stats = data.stats.take(3)
        val gap = 24f
        val tileW = (W - 180f - gap * (stats.size - 1).coerceAtLeast(0)) / stats.size.coerceAtLeast(1)
        val top = 820f
        stats.forEachIndexed { i, (label, value) ->
            val left = 90f + i * (tileW + gap)
            c.drawRoundRect(RectF(left, top, left + tileW, top + 260f), 36f, 36f, tile)
            text.typeface = Typeface.DEFAULT
            text.color = INK_SOFT
            text.textSize = 36f
            c.drawText(label, left + 32f, top + 70f, text)
            text.typeface = bold
            text.color = INK
            text.textSize = fitSize(value, text, tileW - 64f, 110f)
            c.drawText(value, left + 32f, top + 200f, text)
        }

        text.typeface = bold
        text.color = LIME
        text.textSize = 56f
        c.drawText("PulseDeck", 90f, H - 110f, text)
        val brandWidth = text.measureText("PulseDeck ")
        text.typeface = Typeface.DEFAULT
        text.color = INK_SOFT
        text.textSize = 36f
        c.drawText("by Wise Wallet Wares", 90f + brandWidth, H - 112f, text)

        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        // One file reused each time keeps the cache from growing.
        val file = File(dir, "pulsedeck-workout.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return file
    }

    private fun fitSize(value: String, paint: Paint, maxWidth: Float, start: Float): Float {
        var size = start
        paint.textSize = size
        while (paint.measureText(value) > maxWidth && size > 40f) {
            size -= 4f
            paint.textSize = size
        }
        return size
    }

    private fun wrap(textValue: String, paint: Paint, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        var current = ""
        textValue.split(' ').forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) current = candidate
            else {
                lines += current
                current = word
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }
}
