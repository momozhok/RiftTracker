package fr.rifttracker.data

/** Riot uses a platform for League endpoints and a continent for account endpoints. */
enum class Region(val platform: String, val routing: String) {
    EUW("euw1", "europe"),
    KR("kr", "asia"),
    NA("na1", "americas"),
}

data class Champion(
    val id: String,
    val name: String,
    val title: String,
    val tags: List<String>,
    val imageUrl: String,
    val numericId: Int? = null,
) {
    val localImage: String get() = "images/champion-$id.png"
}

data class Player(
    val puuid: String,
    val gameName: String?,
    val tagLine: String?,
    val leaguePoints: Int,
    val wins: Int,
    val losses: Int,
    val profileIconId: Int?,
    val region: Region,
    val tier: String = "CHALLENGER",
    val division: String = "",
    val level: Int? = null,
    val flexRank: QueueRank? = null,
) {
    val displayName: String get() = gameName ?: "Identité indisponible"
    val riotId: String get() = if (tagLine.isNullOrBlank()) displayName else "$displayName#$tagLine"
    val winRate: Int? get() = if (wins + losses == 0) null else
        kotlin.math.round(100.0 * wins / (wins + losses)).toInt()
}

data class ChampionCatalog(val version: String, val champions: List<Champion>)

/** A validation error is shown to the user, never silently replaced by sample data. */
class RiotApiException(message: String) : Exception(message)

fun parseRiotId(query: String): Pair<String, String> {
    val parts = query.trim().split('#')
    if (parts.size != 2 || parts.any { it.isBlank() }) {
        throw RiotApiException("Saisis un Riot ID complet, par exemple Momozhok#EUW.")
    }
    return parts[0].trim() to parts[1].trim()
}
