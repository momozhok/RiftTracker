package fr.rifttracker.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.*

class MatchModelsTest {
    private fun match(duration: Int = 1800, early: Boolean = false): GameMatch = parseGameMatch(Json.parseToJsonElement("""
        {"metadata":{"matchId":"EUW1_test"},"info":{"queueId":420,"gameStartTimestamp":1700000000000,
        "gameDuration":$duration,"gameVersion":"16.23",
        "participants":[
        {"puuid":"self","riotIdGameName":"Nom avec espaces","riotIdTagline":"TAG","championName":"Ahri",
         "teamId":100,"teamPosition":"MIDDLE","win":true,"kills":2,"deaths":0,"assists":3,
         "totalMinionsKilled":150,"neutralMinionsKilled":12,"totalDamageDealtToChampions":0,
         "item0":3089,"item6":3340,"summoner1Id":4,"summoner2Id":12,"gameEndedInEarlySurrender":$early},
        {"puuid":"ally","championName":"Jinx","teamId":100,"win":true,"kills":8,"deaths":1,"assists":0},
        {"puuid":"enemy","championName":"Garen","teamId":200,"win":false,"kills":20,"deaths":3,"assists":0}]
        }}
    """).jsonObject)

    @Test fun `kill participation uses allied kills only and zero deaths stay perfect`() {
        val game = match()
        val self = game.participant("self")!!
        assertEquals(50, game.participation(self))
        assertNull(self.kda)
        assertEquals("PARFAIT", self.kdaText)
        assertEquals("Nom avec espaces#TAG", self.riotId)
        assertEquals(162, self.cs)
        assertEquals("MID", self.role)
        assertEquals("30:00", game.durationText)
    }

    @Test fun `missing optional statistics are not fabricated and empty item slots stay empty`() {
        val self = match().participant("self")!!
        assertNull(self.vision)
        assertEquals(0, self.damage)
        assertEquals(listOf(3089,0,0,0,0,0,3340), self.items)
        assertEquals(listOf(4,12), self.spells)
        assertNull(match().participant("enemy")!!.damage)
    }

    @Test fun `early surrender requires a short game to be a remake`() {
        assertTrue(match(180, true).remake)
        assertFalse(match(1800, true).remake)
        assertFalse(match(180, false).remake)
    }
}
