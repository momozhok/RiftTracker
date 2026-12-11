package fr.rifttracker.data

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerDatabaseTest {
    @TempDir lateinit var directory: Path

    private fun player(id: String, name: String, region: Region = Region.EUW) =
        Player(id, name, "TAG", 0, 0, 0, null, region)

    @Test fun `identities survive reopening and renames replace old names`() = runBlocking {
        val path = Files.createFile(directory.resolve("identities.sqlite"))
        val database = PlayerDatabase(path)
        database.save(player("one", "Éclair du Midi"))
        assertEquals("Éclair du Midi#TAG", PlayerDatabase(path).search("ECLAIR").single().riotId)
        database.save(player("one", "Nouveau pseudo"))
        assertTrue(database.search("eclair").isEmpty())
        assertEquals("one", database.search("nouveau").single().puuid)
    }

    @Test fun `only EUW is indexed and SQL wildcard characters remain literal`() = runBlocking {
        val database = PlayerDatabase(Files.createFile(directory.resolve("filter.sqlite")))
        database.save(player("euw", "Momo_100%"))
        database.save(player("other", "MomoX100Y"))
        database.save(player("kr", "MomoKR", Region.KR))
        assertEquals(listOf("euw"), database.search("momo_").map { it.puuid })
        assertEquals(listOf("euw"), database.search("momo_100%").map { it.puuid })
        assertEquals(2, database.search("momo").size)
        assertTrue(database.search("' OR 1=1 --").isEmpty())
        assertTrue(database.search(" ").isEmpty())
    }
    @Test fun `LP history records changes once and survives reopening`() = runBlocking {
        val path = Files.createFile(directory.resolve("rank.sqlite"))
        val database = PlayerDatabase(path)
        val original = player("ranked", "Joueur").copy(tier = "GOLD", division = "IV", leaguePoints = 50)
        database.save(original)
        database.save(original)
        database.save(original.copy(leaguePoints = 77))
        val history = PlayerDatabase(path).rankHistory(original)
        assertEquals(listOf(50, 77), history.map { it.points })
        assertTrue(history.last().recordedAt > history.first().recordedAt)
    }
}
