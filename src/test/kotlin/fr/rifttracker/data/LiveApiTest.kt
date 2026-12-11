package fr.rifttracker.data

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import kotlin.test.*

/** Opt-in integration check. No key or player identity is stored in the test. */
class LiveApiTest {
    @Test
    @EnabledIfEnvironmentVariable(named = "RIOT_TEST_ID", matches = ".+")
    fun `real profile and match responses can drive the player pages`() = runBlocking<Unit> {
        val api = RiotApi { System.getenv("RIOT_API_KEY").orEmpty() }
        val player = api.findPlayer(System.getenv("RIOT_TEST_ID"), Region.EUW)
        assertTrue(player.level != null && player.level!! > 0)
        assertNotNull(player.tagLine)
        val page = api.matchPage(player, count = 2)
        assertTrue(page.errors.isEmpty(), page.errors.joinToString())
        assertTrue(page.matches.isNotEmpty(), "Le profil de test doit posséder des parties accessibles.")
        page.matches.forEach { match ->
            assertNotNull(match.participant(player.puuid))
            assertTrue(match.participants.size >= 2)
            assertTrue(match.duration > 0)
            assertTrue(match.participants.mapNotNull { it.damage }.all { it >= 0 })
        }
        val catalog = api.championCatalog()
        assertTrue(catalog.champions.isNotEmpty())
        assertTrue(api.spellImages(catalog.version).isNotEmpty())
        api.liveGame(player) // A successful response or an expected 404 (null).
    }
}
