package fr.rifttracker.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream

private val imageCache = object : LinkedHashMap<String, ImageBitmap>(256, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 300
}
private val images = fr.rifttracker.data.ImageRepository()

/** Bundled official images work offline; other champion/profile icons come from Riot's CDN. */
@Composable
fun OfficialImage(
    description: String,
    modifier: Modifier = Modifier,
    localPath: String? = null,
    url: String? = null,
    fallback: String = "?",
    contentScale: ContentScale = ContentScale.Crop,
    imageScale: Float = 1f,
    backgroundColor: Color = RiftColors.elevated,
) {
    val key = url ?: localPath ?: description
    val cached = synchronized(imageCache) { imageCache[key] }
    val bitmap by produceState(cached, url, localPath) {
        value = synchronized(imageCache) { imageCache[key] }
        if (value == null) {
            val decoded = withContext(Dispatchers.IO) {
                try {
                    images.load(url, localPath)?.let { bytes -> ByteArrayInputStream(bytes).use { loadImageBitmap(it) } }
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { null }
            }
            if (decoded != null) {
                synchronized(imageCache) { imageCache[key] = decoded }
                value = decoded
            }
        }
    }
    Box(modifier.clip(RoundedCornerShape(4.dp)).background(backgroundColor), contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image != null) {
            Image(image, description, Modifier.fillMaxSize().graphicsLayer(scaleX = imageScale, scaleY = imageScale), contentScale = contentScale)
        } else {
            Text(fallback.take(2).uppercase(), color = RiftColors.secondary, fontSize = 11.sp)
        }
    }
}

