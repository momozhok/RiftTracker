package fr.rifttracker

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import fr.rifttracker.ui.HomeScreen
import java.awt.Dimension
import java.nio.file.Files
import java.nio.file.Path

fun main() {
    // Keep extracted native libraries in an application-owned writable folder.
    val nativeDirectory = Path.of("data", "native").toAbsolutePath()
    Files.createDirectories(nativeDirectory)
    if (System.getProperty("skiko.data.path").isNullOrBlank()) {
        System.setProperty("skiko.data.path", nativeDirectory.resolve("skiko").toString())
    }
    if (System.getProperty("org.sqlite.tmpdir").isNullOrBlank()) {
        System.setProperty("org.sqlite.tmpdir", nativeDirectory.toString())
    }
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "RiftTracker",
            state = rememberWindowState(width = 1440.dp, height = 940.dp),
        ) {
            window.minimumSize = Dimension(760, 700)
            HomeScreen()
        }
    }
}
