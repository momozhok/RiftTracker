package fr.rifttracker.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PlayerInputTest {
    @Test
    fun `riot ids preserve spaces and accents in player names`() {
        assertEquals("Étoile du soir" to "EUW", parseRiotId("  Étoile du soir#EUW  "))
    }

    @Test
    fun `partial ids are rejected before a network request`() {
        listOf("T12 momozhok", "#T12", "Momozhok#", "a#b#c", "  ").forEach { invalid ->
            assertFailsWith<RiotApiException> { parseRiotId(invalid) }
        }
    }

    @Test
    fun `an unranked player has no fabricated winrate`() {
        val player = Player("id", "Name", "EUW", 0, 0, 0, null, Region.EUW)
        assertNull(player.winRate)
        assertEquals(67, player.copy(wins = 2, losses = 1).winRate)
    }
}
