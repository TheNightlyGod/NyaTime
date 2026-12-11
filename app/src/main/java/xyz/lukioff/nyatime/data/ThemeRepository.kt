package xyz.lukioff.nyatime.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.drawable.AnimatedImageDrawable
import android.util.LruCache
import org.json.JSONArray
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class DecodedFrames(
    val frames: List<Bitmap>,
    val frameDelayMs: Int
)

object ThemeRepository {

    private var cachedThemes: List<ThemeInfo>? = null

    private val bitmapCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val animatedCache = object : LruCache<String, DecodedFrames>(12 * 1024) {
        override fun sizeOf(key: String, value: DecodedFrames): Int {
            return value.frames.sumOf { (it.byteCount / 1024).coerceAtLeast(1) }.coerceAtLeast(1)
        }
    }

    fun getThemes(context: Context): List<ThemeInfo> {
        cachedThemes?.let { return it }
        val list = mutableListOf<ThemeInfo>()
        try {
            val json = context.assets.open("themes_manifest.json").bufferedReader().use { it.readText() }
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    ThemeInfo(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        ext = obj.getString("ext"),
                        width = obj.optInt("width", 45),
                        height = obj.optInt("height", 100),
                        frames = obj.optInt("frames", 1),
                        animated = obj.optBoolean("animated", false)
                    )
                )
            }
        } catch (_: Exception) {
            // Fallback empty
        }
        cachedThemes = list
        return list
    }

    fun findTheme(context: Context, id: String): ThemeInfo {
        val all = getThemes(context)
        return all.firstOrNull { it.id == id }
            ?: all.firstOrNull { it.id == "cat-girls-yay" }
            ?: all.first()
    }

    fun loadStaticBitmap(context: Context, theme: ThemeInfo, digit: Int, maxHeightPx: Int): Bitmap {
        val safeDigit = digit.coerceIn(0, 9)
        val key = "${theme.id}_${safeDigit}_$maxHeightPx"
        bitmapCache.get(key)?.let { if (!it.isRecycled) return it }

        val path = theme.digitAssetPath(safeDigit)
        val raw: Bitmap = try {
            context.assets.open(path).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Exception) {
            null
        } ?: createFallbackBitmap(maxHeightPx)

        val scaled = scaleToMaxHeight(raw, maxHeightPx)
        if (scaled !== raw && !raw.isRecycled) {
            raw.recycle()
        }
        bitmapCache.put(key, scaled)
        return scaled
    }

    /**
     * Encodes a Bitmap to compact lossless WebP/PNG bytes for high-res RemoteViews Icon transfer.
     */
    fun bitmapToIconBytes(bitmap: Bitmap): ByteArray {
        val out = java.io.ByteArrayOutputStream(8192)
        bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out)
        return out.toByteArray()
    }

    /**
     * Decodes up to [maxFrames] evenly sampled frames for an animated GIF asset.
     * Falls back to a single frame if the asset is static.
     */
    @Suppress("DEPRECATION")
    fun loadAnimatedGifFrames(
        context: Context,
        theme: ThemeInfo,
        digit: Int,
        maxHeightPx: Int,
        maxFrames: Int = 8
    ): DecodedFrames {
        val safeDigit = digit.coerceIn(0, 9)
        val key = "anim_${theme.id}_${safeDigit}_${maxHeightPx}_$maxFrames"
        animatedCache.get(key)?.let { cached ->
            if (cached.frames.none { it.isRecycled }) return cached
        }

        if (!theme.animated) {
            val single = loadStaticBitmap(context, theme, safeDigit, maxHeightPx)
            return DecodedFrames(listOf(single), 600)
        }

        val path = theme.digitAssetPath(safeDigit)
        val bytes = try {
            context.assets.open(path).use { it.readBytes() }
        } catch (_: Exception) {
            return DecodedFrames(listOf(loadStaticBitmap(context, theme, safeDigit, maxHeightPx)), 600)
        }

        val movie = Movie.decodeByteArray(bytes, 0, bytes.size)
        if (movie == null || movie.width() <= 0 || movie.height() <= 0) {
            return DecodedFrames(listOf(loadStaticBitmap(context, theme, safeDigit, maxHeightPx)), 600)
        }

        val duration = movie.duration().takeIf { it > 0 } ?: 1000
        val count = maxFrames.coerceIn(2, 12)
        val srcW = movie.width()
        val srcH = movie.height()
        val scale = maxHeightPx.toFloat() / max(1, srcH).toFloat()
        val dstW = (srcW * scale).roundToInt().coerceAtLeast(16)
        val dstH = (srcH * scale).roundToInt().coerceAtLeast(16)

        val frames = ArrayList<Bitmap>(count)
        val isPixelArt = srcW <= 64
        for (i in 0 until count) {
            val timeMs = ((i.toFloat() / count) * duration).roundToInt()
            movie.setTime(timeMs)
            // Render at native Movie size first, then upscale crisply (nearest-neighbor for pixel art)
            val nativeBmp = Bitmap.createBitmap(srcW, srcH, Bitmap.Config.ARGB_8888)
            val nativeCanvas = Canvas(nativeBmp)
            movie.draw(nativeCanvas, 0f, 0f)
            val frameBmp = Bitmap.createScaledBitmap(nativeBmp, dstW, dstH, !isPixelArt)
            if (frameBmp !== nativeBmp) nativeBmp.recycle()
            frames.add(frameBmp)
        }

        val frameDelay = (duration / count).coerceIn(90, 350)
        val result = DecodedFrames(frames, frameDelay)
        animatedCache.put(key, result)
        return result
    }

    /**
     * Generates a smooth, cute floating/breathing sequence of frames from a static digit bitmap
     * so even static themes feel genuinely alive inside a ViewFlipper widget.
     */
    fun generateLivingBounceFrames(
        base: Bitmap,
        frameCount: Int = 6,
        phaseIndex: Int = 0
    ): DecodedFrames {
        val w = base.width
        val h = base.height
        val padY = (h * 0.10f).roundToInt().coerceAtLeast(4)
        val outH = h + padY * 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val frames = ArrayList<Bitmap>(frameCount)
        for (i in 0 until frameCount) {
            val angle = ((i.toFloat() / frameCount) + (phaseIndex * 0.18f)) * 2.0 * PI
            val wave = sin(angle).toFloat() // -1..1
            val dy = padY + (wave * padY * 0.72f)
            val scaleX = 1f - (wave * 0.025f)
            val scaleY = 1f + (wave * 0.025f)

            val bmp = Bitmap.createBitmap(w, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.save()
            canvas.translate(w / 2f, dy + h / 2f)
            canvas.scale(scaleX, scaleY)
            canvas.drawBitmap(base, -w / 2f, -h / 2f, paint)
            canvas.restore()
            frames.add(bmp)
        }
        return DecodedFrames(frames, 180)
    }

    /**
     * Loads a native AnimatedImageDrawable for smooth in-app Jetpack Compose preview of GIFs.
     */
    fun loadPreviewDrawable(context: Context, theme: ThemeInfo, digit: Int): AnimatedImageDrawable? {
        if (!theme.animated) return null
        return try {
            val source = ImageDecoder.createSource(context.assets, theme.digitAssetPath(digit.coerceIn(0, 9)))
            val drawable = ImageDecoder.decodeDrawable(source)
            drawable as? AnimatedImageDrawable
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleToMaxHeight(src: Bitmap, maxHeightPx: Int): Bitmap {
        if (src.height <= 0 || src.width <= 0) return src
        val targetH = maxHeightPx.coerceAtLeast(16)
        if (src.height == targetH) return src
        val ratio = targetH.toFloat() / src.height.toFloat()
        val targetW = (src.width * ratio).roundToInt().coerceAtLeast(12)
        // Preserve crisp edges for pixel-art / small sprites, smooth filter for high-res art
        val smoothFilter = src.width > 64 || targetH < src.height
        return Bitmap.createScaledBitmap(src, targetW, targetH, smoothFilter)
    }

    private fun createFallbackBitmap(size: Int): Bitmap {
        val h = size.coerceAtLeast(32)
        val w = (h * 0.5f).roundToInt().coerceAtLeast(16)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    }
}
