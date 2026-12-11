package fr.rifttracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

/** Data-layer image cache: bundled assets, then disk, then the official CDN. */
class ImageRepository(
    private val directory: Path = Path.of("data", "image-cache"),
    private val download: (String) -> ByteArray? = ::downloadOfficialImage,
) {
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val slots = Semaphore(6)

    suspend fun load(url: String?, localPath: String? = null): ByteArray? = withContext(Dispatchers.IO) {
        val uri = url?.let { URI.create(it) }
        if (uri != null) require(uri.scheme == "https" && uri.host == "ddragon.leagueoflegends.com" && uri.query == null)
        val bundled = uri?.let { "riot-assets${it.path}" }
        for (path in listOfNotNull(bundled, localPath)) {
            javaClass.classLoader.getResourceAsStream(path)?.use { return@withContext it.readBytes() }
        }
        if (url == null) return@withContext null
        locks.computeIfAbsent(url) { Mutex() }.withLock {
            Files.createDirectories(directory)
            val key = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
            val target = directory.resolve("$key.png")
            if (Files.exists(target)) {
                val bytes = runCatching { Files.readAllBytes(target) }.getOrNull()
                if (bytes != null && validPng(bytes)) return@withLock bytes
                Files.deleteIfExists(target)
            }
            val bytes = slots.withPermit { download(url) } ?: return@withLock null
            if (!validPng(bytes)) return@withLock null
            val temporary = Files.createTempFile(directory, key, ".tmp")
            try {
                Files.write(temporary, bytes)
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            } finally { Files.deleteIfExists(temporary) }
            bytes
        }
    }

    companion object {
        internal fun validPng(bytes: ByteArray): Boolean = bytes.size <= 2_000_000 && bytes.size >= 8 &&
            bytes.take(8) == listOf(137,80,78,71,13,10,26,10).map { it.toByte() } &&
            runCatching { ImageIO.read(ByteArrayInputStream(bytes)) != null }.getOrDefault(false)
    }
}

private val assetClient by lazy { riotHttpClient() }
private fun downloadOfficialImage(url: String): ByteArray? {
    val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12)).GET().build()
    val response = assetClient.send(request, HttpResponse.BodyHandlers.ofInputStream())
    return response.body().use { if (response.statusCode() == 200) it.readNBytes(2_000_001) else null }
}
