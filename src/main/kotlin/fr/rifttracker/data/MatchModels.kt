package fr.rifttracker.data

import kotlinx.serialization.json.*
import java.util.Locale

data class QueueRank(val tier: String, val division: String, val points: Int, val wins: Int, val losses: Int)
data class RankSnapshot(val recordedAt: Long, val tier: String, val division: String, val points: Int)

data class GameParticipant(
    val puuid: String, val name: String, val tag: String?, val champion: String,
    val teamId: Int, val role: String, val win: Boolean,
    val kills: Int, val deaths: Int, val assists: Int, val cs: Int,
    val vision: Int?, val damage: Int?, val gold: Int?, val items: List<Int>,
    val spells: List<Int>, val profileIcon: Int?, val pings: Map<String, Int>,
) {
    val riotId get() = if (tag.isNullOrBlank()) name else "$name#$tag"
    val kda: Double? get() = if (deaths == 0) null else (kills + assists).toDouble() / deaths
    val kdaText get() = kda?.let { decimal(it, 2) } ?: "PARFAIT"
}

data class GameMatch(
    val id: String, val queueId: Int, val startedAt: Long, val duration: Int,
    val version: String, val participants: List<GameParticipant>, val remake: Boolean,
) {
    fun participant(puuid: String) = participants.firstOrNull { it.puuid == puuid }
    fun participation(player: GameParticipant): Int? {
        val kills = participants.filter { it.teamId == player.teamId }.sumOf { it.kills }
        return if (kills == 0) null else ((player.kills + player.assists) * 100.0 / kills).toInt().coerceIn(0, 100)
    }
    val queueName get() = when (queueId) {
        420 -> "Solo/Duo"; 440 -> "Flex"; 450 -> "ARAM"; 400 -> "Normal · Draft"
        430 -> "Normal"; 490 -> "Partie rapide"; 1700, 1710 -> "Arena"
        else -> "File $queueId"
    }
    val durationText get() = "%d:%02d".format(duration / 60, duration % 60)
}

data class MatchPage(val matches: List<GameMatch>, val nextStart: Int, val hasMore: Boolean, val errors: List<String>)

/** Keep parsing independent of HTTP so missing values and mode variations can be tested. */
fun parseGameMatch(root: JsonObject): GameMatch {
    val info = root.getValue("info").jsonObject
    fun JsonObject.int(key: String) = this[key]?.jsonPrimitive?.intOrNull
    fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull
    val duration = info.int("gameDuration") ?: error("Durée de partie absente.")
    val participants = info.getValue("participants").jsonArray.map { element ->
        val p = element.jsonObject
        GameParticipant(
            puuid = p.getValue("puuid").jsonPrimitive.content,
            name = p.text("riotIdGameName")?.takeIf { it.isNotBlank() } ?: "Identité indisponible",
            tag = p.text("riotIdTagline")?.takeIf { it.isNotBlank() },
            champion = p.text("championName") ?: "Inconnu", teamId = p.int("teamId") ?: 0,
            role = when (p.text("teamPosition")) { "JUNGLE" -> "JGL"; "MIDDLE" -> "MID"; "BOTTOM" -> "ADC"; "UTILITY" -> "SUP"; "TOP" -> "TOP"; else -> "—" },
            win = p["win"]?.jsonPrimitive?.booleanOrNull ?: error("Résultat absent."),
            kills = p.int("kills") ?: error("Kills absents."), deaths = p.int("deaths") ?: error("Morts absentes."),
            assists = p.int("assists") ?: error("Assistances absentes."),
            cs = (p.int("totalMinionsKilled") ?: 0) + (p.int("neutralMinionsKilled") ?: 0),
            vision = p.int("visionScore"), damage = p.int("totalDamageDealtToChampions"), gold = p.int("goldEarned"),
            items = (0..6).map { p.int("item$it") ?: 0 }, spells = listOfNotNull(p.int("summoner1Id"), p.int("summoner2Id")),
            profileIcon = p.int("profileIcon"),
            pings = listOf("allInPings", "assistMePings", "enemyMissingPings", "enemyVisionPings", "needVisionPings", "pushPings")
                .mapNotNull { key -> p.int(key)?.let { key to it } }.toMap(),
        )
    }
    return GameMatch(root.getValue("metadata").jsonObject.getValue("matchId").jsonPrimitive.content,
        info.int("queueId") ?: 0, info["gameStartTimestamp"]?.jsonPrimitive?.longOrNull
            ?: info.getValue("gameCreation").jsonPrimitive.long,
        duration, info.text("gameVersion").orEmpty(), participants,
        duration < 300 && info.getValue("participants").jsonArray.any {
            it.jsonObject["gameEndedInEarlySurrender"]?.jsonPrimitive?.booleanOrNull == true
        })
}

fun decimal(value: Double, digits: Int = 1) = String.format(Locale.FRANCE, "%.${digits}f", value)
fun rankName(tier: String) = when (tier) {
    "IRON" -> "Fer"; "BRONZE" -> "Bronze"; "SILVER" -> "Argent"; "GOLD" -> "Or"
    "PLATINUM" -> "Platine"; "EMERALD" -> "Émeraude"; "DIAMOND" -> "Diamant"
    "MASTER" -> "Maître"; "GRANDMASTER" -> "Grand maître"; "CHALLENGER" -> "Challenger"
    else -> "Non classé"
}

data class LiveParticipant(val name: String, val tag: String?, val championId: Int, val teamId: Int)
data class LiveGame(val queueId: Int, val elapsedSeconds: Int, val participants: List<LiveParticipant>)
