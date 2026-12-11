package fr.rifttracker.data

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.*

class AppConfigTest {
    @TempDir lateinit var directory: Path
    @Test fun `missing file is optional and process environment takes precedence`() {
        assertEquals("", AppConfig.riotKey(directory, null))
        Files.writeString(directory.resolve(".env"), "RIOT_API_KEY=file-value")
        assertEquals("process-value", AppConfig.riotKey(directory, "process-value"))
    }
    @Test fun `quoted values comments and export are supported without execution`() {
        Files.writeString(directory.resolve(".env"), "# Comment\nOTHER=value\nexport RIOT_API_KEY = 'local-value' # note\n")
        assertEquals("local-value", AppConfig.riotKey(directory, ""))
        Files.writeString(directory.resolve(".env"), "RIOT_API_KEY=local-value # note")
        assertEquals("local-value", AppConfig.riotKey(directory, null))
    }
}
