package com.example.musicpi

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.decodeToImageBitmap

/**
 * A station's logo from TuneIn, as the Pi's playback page shows it, or a tile with the station's initials when there
 * is none (stations that are not from TuneIn, no internet, or TuneIn has no logo for it).
 */
@Composable
fun StationLogo(stationId: String?, name: String, size: Dp, modifier: Modifier = Modifier) {
    val id = tuneInLogoId(stationId)
    val logo by produceState(StationLogos.cached(id), id) {
        // Another station now: never keep showing the previous one's logo while this one loads.
        value = StationLogos.cached(id)
        if (id != null && value == null) value = StationLogos.load(id)
    }
    val shape = RoundedCornerShape(size * 0.22f)
    val image = logo
    if (image != null) {
        Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.size(size).clip(shape).background(Color.White))
    } else {
        Box(
            modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(Color(0xFF1C3F66), Color(0xFF10233A)))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initials(name),
                style = TextStyle(color = Color(0xFF8FD3FF), fontWeight = FontWeight.Bold, fontSize = (size.value * 0.34f).sp),
            )
        }
    }
}

/** Up to two letters: the first of the first two words, such as "OH" for "ORF Hitradio Ö3". */
internal fun initials(name: String): String =
    name.split(' ', '-', '.').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "♪" }

/** Loads logos once per app start; the phone's own certificate trust applies, nothing of the Pi's. */
private object StationLogos {
    private val client by lazy {
        createHttpClient(Trust.System) { install(HttpTimeout) { requestTimeoutMillis = 8_000 } }
    }
    private val mutex = Mutex()
    private val found = mutableMapOf<String, ImageBitmap>()
    private val missing = mutableSetOf<String>()

    fun cached(id: String?): ImageBitmap? = id?.let { found[it] }

    suspend fun load(id: String): ImageBitmap? {
        mutex.withLock {
            found[id]?.let { return it }
            if (id in missing) return null
        }
        // TuneIn keeps each logo under one of these addresses; which one varies per station.
        val image = candidates(id).firstNotNullOfOrNull { url -> fetch(url) }
        mutex.withLock { if (image != null) found[id] = image else missing += id }
        return image
    }

    private suspend fun fetch(url: String): ImageBitmap? = try {
        val response = client.get(url)
        if (response.status.isSuccess()) response.readRawBytes().decodeToImageBitmap() else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private fun candidates(id: String) = listOf(
        "https://cdn-profiles.tunein.com/$id/images/logoq.png",
        "https://cdn-profiles.tunein.com/$id/images/logoq.jpg",
        "https://cdn-radiotime-logos.tunein.com/${id}q.png",
    )
}
