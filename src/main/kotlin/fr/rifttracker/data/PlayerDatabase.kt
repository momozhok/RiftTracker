package fr.rifttracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.text.Normalizer
import java.util.Locale

/** An identity from the local index is not a live rank or a player profile. */
data class PlayerIdentity(val puuid: String, val gameName: String, val tagLine: String) {
    val riotId get() = "$gameName#$tagLine"
}

/** Short-lived JDBC connections; every call runs off the Compose thread. EUW only. */
class PlayerDatabase(private val path: Path = Path.of("data", "players-euw.sqlite")) {
    private val lock = Any()

    private fun connection(): Connection {
        Files.createDirectories(path.toAbsolutePath().parent)
        if (!Files.exists(path)) {
            javaClass.classLoader.getResourceAsStream("data/players-euw.sqlite")?.use { seed ->
                Files.copy(seed, path)
            }
        }
        Class.forName("org.sqlite.JDBC")
        return DriverManager.getConnection("jdbc:sqlite:${path.toAbsolutePath()}").also { db ->
            db.createStatement().use { statement ->
                statement.execute("PRAGMA busy_timeout=5000")
                statement.execute("""CREATE TABLE IF NOT EXISTS players (
                    puuid TEXT PRIMARY KEY, game_name TEXT NOT NULL, tag_line TEXT NOT NULL,
                    search_name TEXT NOT NULL, region TEXT NOT NULL CHECK(region='EUW'),
                    updated_at INTEGER NOT NULL, source TEXT NOT NULL)""")
                statement.execute("CREATE INDEX IF NOT EXISTS players_search_prefix ON players(search_name COLLATE NOCASE)")
                statement.execute("""CREATE TABLE IF NOT EXISTS rank_snapshots (
                    puuid TEXT NOT NULL, region TEXT NOT NULL, recorded_at INTEGER NOT NULL,
                    tier TEXT NOT NULL, division TEXT NOT NULL, points INTEGER NOT NULL,
                    PRIMARY KEY(puuid, region, recorded_at))""")
                statement.execute("PRAGMA user_version=1")
            }
        }
    }

    suspend fun search(query: String): List<PlayerIdentity> = withContext(Dispatchers.IO) {
        val term = normalize(query.trim())
        if (term.isBlank()) return@withContext emptyList()
        synchronized(lock) {
            connection().use { db ->
                db.prepareStatement("""SELECT puuid, game_name, tag_line FROM players
                    WHERE region='EUW' AND search_name LIKE ? ESCAPE '\'
                    ORDER BY search_name LIMIT 6""").use { statement ->
                    // Escape wildcard characters so typed % and _ are searched literally.
                    statement.setString(1, term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%")
                    statement.executeQuery().use { rows ->
                        buildList { while (rows.next()) add(PlayerIdentity(rows.getString(1), rows.getString(2), rows.getString(3))) }
                    }
                }
            }
        }
    }

    suspend fun save(player: Player) = withContext(Dispatchers.IO) {
        if (player.region != Region.EUW || player.gameName.isNullOrBlank() || player.tagLine.isNullOrBlank()) return@withContext
        synchronized(lock) {
            connection().use { db ->
                db.prepareStatement("""INSERT INTO players VALUES (?,?,?,?,?,?,?)
                    ON CONFLICT(puuid) DO UPDATE SET game_name=excluded.game_name,
                    tag_line=excluded.tag_line, search_name=excluded.search_name,
                    updated_at=excluded.updated_at, source=excluded.source""").use { statement ->
                    statement.setString(1, player.puuid)
                    statement.setString(2, player.gameName)
                    statement.setString(3, player.tagLine)
                    statement.setString(4, normalize(player.riotId))
                    statement.setString(5, "EUW")
                    statement.setLong(6, System.currentTimeMillis() / 1000)
                    statement.setString(7, "riot-account-v1")
                    statement.executeUpdate()
                }
                if (player.tier != "NON CLASSÉ") {
                    val previous = db.prepareStatement("SELECT tier, division, points, recorded_at FROM rank_snapshots WHERE puuid=? AND region=? ORDER BY recorded_at DESC LIMIT 1").use { query ->
                        query.setString(1, player.puuid); query.setString(2, player.region.name)
                        query.executeQuery().use { rows -> if (rows.next()) RankSnapshot(rows.getLong(4), rows.getString(1), rows.getString(2), rows.getInt(3)) else null }
                    }
                    if (previous == null || Triple(previous.tier, previous.division, previous.points) != Triple(player.tier, player.division, player.leaguePoints)) {
                        db.prepareStatement("INSERT OR REPLACE INTO rank_snapshots VALUES (?,?,?,?,?,?)").use { statement ->
                            statement.setString(1, player.puuid); statement.setString(2, player.region.name)
                            statement.setLong(3, maxOf(System.currentTimeMillis(), (previous?.recordedAt ?: 0) + 1)); statement.setString(4, player.tier)
                            statement.setString(5, player.division); statement.setInt(6, player.leaguePoints)
                            statement.executeUpdate()
                        }
                    }
                }
            }
        }
    }

    suspend fun rankHistory(player: Player): List<RankSnapshot> = withContext(Dispatchers.IO) {
        synchronized(lock) {
            connection().use { db ->
                db.prepareStatement("SELECT recorded_at, tier, division, points FROM rank_snapshots WHERE puuid=? AND region=? ORDER BY recorded_at DESC LIMIT 30").use { statement ->
                    statement.setString(1, player.puuid); statement.setString(2, player.region.name)
                    statement.executeQuery().use { rows ->
                        buildList { while (rows.next()) add(RankSnapshot(rows.getLong(1), rows.getString(2), rows.getString(3), rows.getInt(4))) }.reversed()
                    }
                }
            }
        }
    }

    companion object {
        private fun normalize(value: String): String = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFKD)
            .replace(Regex("\\p{M}+"), "")
    }
}
