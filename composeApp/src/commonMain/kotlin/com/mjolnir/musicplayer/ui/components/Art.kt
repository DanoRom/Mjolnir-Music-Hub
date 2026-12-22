package com.mjolnir.musicplayer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Loads covers, keeping recently shown ones in memory. */
class ArtLoader(private val decode: (uri: String, sizePx: Int) -> ImageBitmap?) {
    private val lock = Mutex()
    private val cache = LinkedHashMap<Pair<String, Int>, ImageBitmap>()

    suspend fun load(uri: String, sizePx: Int): ImageBitmap? {
        val key = uri to sizePx
        lock.withLock {
            cache.remove(key)?.let { hit ->
                cache[key] = hit // most recently used goes last
                return hit
            }
        }
        val image = withContext(Dispatchers.Default) { runCatching { decode(uri, sizePx) }.getOrNull() }
            ?: return null
        lock.withLock {
            cache[key] = image
            while (cache.size > MAX_ENTRIES) cache.remove(cache.keys.first())
        }
        return image
    }

    private val colors = HashMap<String, Color>()

    /** The colour a cover is remembered by, dark enough to put white text on. */
    suspend fun color(uri: String): Color? {
        lock.withLock { colors[uri] }?.let { return it }
        val image = load(uri, THUMB) ?: return null
        val color = withContext(Dispatchers.Default) { characteristicColor(image) }
        lock.withLock {
            if (colors.size > 500) colors.clear()
            colors[uri] = color
        }
        return color
    }

    /** Average in which vivid pixels count for more than grey ones. */
    private fun characteristicColor(image: ImageBitmap): Color {
        val pixels = image.toPixelMap()
        var r = 0f; var g = 0f; var b = 0f; var total = 0f
        for (y in 0 until image.height step (image.height / 32).coerceAtLeast(1)) {
            for (x in 0 until image.width step (image.width / 32).coerceAtLeast(1)) {
                val c = pixels[x, y]
                val weight = maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue) + 0.03f
                r += c.red * weight; g += c.green * weight; b += c.blue * weight; total += weight
            }
        }
        val brightest = maxOf(r, g, b) / total
        val scale = (if (brightest > 0.45f) 0.45f / brightest else 1f) / total
        return Color(r * scale, g * scale, b * scale)
    }

    companion object {
        const val THUMB = 192
        const val LARGE = 800
        private const val MAX_ENTRIES = 120
    }
}

/** An album cover, or the hammer on midnight blue when there is none. */
@Composable
fun Art(loader: ArtLoader, uri: String?, modifier: Modifier = Modifier, sizePx: Int = ArtLoader.THUMB) {
    val image by produceState<ImageBitmap?>(null, uri, sizePx) {
        value = uri?.let { loader.load(it, sizePx) }
    }
    Box(
        modifier = modifier.background(
            Brush.verticalGradient(listOf(MjolnirPalette.MidnightBlueLight, MjolnirPalette.MidnightBlue))
        ),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = image
        if (loaded != null) {
            Image(loaded, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            MjolnirMark(Modifier.fillMaxSize(0.6f).alpha(0.55f))
        }
    }
}
