package fr.rifttracker.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlin.test.*

class ImageRepositoryTest {
    @TempDir lateinit var directory: Path
    private val url = "https://ddragon.leagueoflegends.com/cache-test.png"
    private fun png() = ByteArrayOutputStream().also { ImageIO.write(BufferedImage(2,2,BufferedImage.TYPE_INT_ARGB), "png", it) }.toByteArray()

    @Test fun `cached images survive repository restart without a network request`() = runBlocking {
        val bytes = png()
        ImageRepository(directory) { bytes }.load(url)
        assertContentEquals(bytes, ImageRepository(directory) { error("Network must not be used") }.load(url))
    }

    @Test fun `concurrent requests share a download and corrupt cache is repaired`() = runBlocking {
        val calls = AtomicInteger()
        val repository = ImageRepository(directory) { calls.incrementAndGet(); png() }
        (1..8).map { async { repository.load(url) } }.awaitAll()
        assertEquals(1, calls.get())
        Files.list(directory).use { files -> Files.write(files.findFirst().get(), byteArrayOf(1,2,3)) }
        assertNotNull(repository.load(url))
        assertEquals(2, calls.get())
    }

    @Test fun `non CDN addresses and invalid payloads are not cached`() = runBlocking<Unit> {
        val repository = ImageRepository(directory) { "not an image".toByteArray() }
        assertFailsWith<IllegalArgumentException> { repository.load("https://example.com/image.png") }
        assertNull(repository.load(url))
        Files.list(directory).use { assertEquals(0L, it.count()) }
    }
}
