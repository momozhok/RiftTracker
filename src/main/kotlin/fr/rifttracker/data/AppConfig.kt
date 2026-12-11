package fr.rifttracker.data

import java.nio.file.Files
import java.nio.file.Path

object AppConfig {
    /** Process environment takes precedence; .env stays local and is never executed. */
    fun riotKey(directory: Path = Path.of("."), environment: String? = System.getenv("RIOT_API_KEY")): String {
        environment?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val file = directory.resolve(".env")
        if (!Files.isRegularFile(file)) return ""
        return Files.readAllLines(file, Charsets.UTF_8).asSequence().map { it.trim().removePrefix("\uFEFF") }
            .filterNot { it.isBlank() || it.startsWith("#") }.map { it.removePrefix("export ").trim() }
            .firstOrNull { it.substringBefore('=').trim() == "RIOT_API_KEY" }
            ?.substringAfter('=', "")?.trim()?.let { value ->
                if (value.startsWith('"') || value.startsWith('\'')) {
                    val quote = value.first()
                    value.drop(1).substringBefore(quote).trim()
                } else value.substringBefore(" #").trim()
            }.orEmpty()
    }
}
