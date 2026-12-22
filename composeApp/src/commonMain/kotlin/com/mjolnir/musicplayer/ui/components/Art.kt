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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Loads covers, keeping recently shown ones in memory. */
class ArtLoader(private val decode: (uri: String, sizePx: Int) -> ImageBitmap?) {
    private val lock = Mutex()
    private val cache = LinkedHashMap<Pair<String, Int>, ImageBitmap?>()

    suspend fun load(uri: String, sizePx: Int): ImageBitmap? {
        val key = uri to sizePx
        lock.withLock {
            if (key in cache) {
                val hit = cache.remove(key)
                cache[key] = hit // most recently used goes last
                return hit
            }
        }
        val image = withContext(Dispatchers.Default) { runCatching { decode(uri, sizePx) }.getOrNull() }
        lock.withLock {
            cache[key] = image
            while (cache.size > MAX_ENTRIES) cache.remove(cache.keys.first())
        }
        return image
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
