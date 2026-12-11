package fr.rifttracker.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

/**
 * Calls are performed on Dispatchers.IO, never on the Compose UI thread.
 * The key is supplied at runtime and is sent only to api.riotgames.com.
 */
class RiotApi(private val database: PlayerDatabase? = null, private val apiKey: () -> String) {
    private val http = riotHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val matchCache = ConcurrentHashMap<String, GameMatch>()
    private val matchSlots = Semaphore(3)
    private val leaderboardCache = mutableMapOf<Region, Pair<Long, List<Player>>>()

    suspend fun championCatalog(): ChampionCatalog = withContext(Dispatchers.IO) {
        val bundledVersion = bundledJson("riot-assets/manifest.json")?.jsonObject?.optionalString("version")
        val version = bundledVersion ?: request("https://ddragon.leagueoflegends.com/api/versions.json", false)
            .jsonArray.firstOrNull()?.jsonPrimitive?.content
            ?: throw RiotApiException("La version de Data Dragon est indisponible.")
        val data = (bundledJson("riot-assets/cdn/$version/data/fr_FR/champion.json")
            ?: request("https://ddragon.leagueoflegends.com/cdn/$version/data/fr_FR/champion.json", false))
            .jsonObject.getValue("data").jsonObject
        val champions = data.values.map { element ->
            val champion = element.jsonObject
            val image = champion.getValue("image").jsonObject.string("full")
            Champion(
                id = champion.string("id"),
                numericId = champion.optionalString("key")?.toIntOrNull(),
                name = champion.string("name"),
                title = champion.string("title"),
                tags = champion["tags"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                imageUrl = "https://ddragon.leagueoflegends.com/cdn/$version/img/champion/$image",
            )
        }.sortedBy { it.name }
        ChampionCatalog(version, champions)
    }

    suspend fun leaderboard(region: Region, forceRefresh: Boolean = false): List<Player> = withContext(Dispatchers.IO) {
        val cached = leaderboardCache[region]
        if (!forceRefresh && cached != null && System.currentTimeMillis() - cached.first < 60_000) {
            return@withContext cached.second
        }
        val league = request(platform(region, "/lol/league/v4/challengerleagues/by-queue/RANKED_SOLO_5x5")).jsonObject
        val entries = league["entries"]?.jsonArray
            ?: throw RiotApiException("Le classement retourné par Riot est incomplet.")
        val topFive = entries.map { it.jsonObject }
            .sortedByDescending { it.int("leaguePoints") }.take(5)
        val players = topFive.map { entry ->
            currentCoroutineContext().ensureActive()
            var puuid = entry.optionalString("puuid")
            if (puuid == null) {
                val summonerId = entry.optionalString("summonerId")
                    ?: throw RiotApiException("Cette entrée du classement ne contient pas d'identifiant joueur.")
                puuid = request(platform(region, "/lol/summoner/v4/summoners/${encode(summonerId)}"))
                    .jsonObject.string("puuid")
            }
            val account = accountByPuuid(region, puuid)
            val summoner = optionalIdentityRequest(platform(region, "/lol/summoner/v4/summoners/by-puuid/${encode(puuid)}"))
            Player(
                puuid, account?.optionalString("gameName"), account?.optionalString("tagLine"),
                entry.int("leaguePoints"), entry.int("wins"), entry.int("losses"),
                summoner?.get("profileIconId")?.jsonPrimitive?.intOrNull, region,
            )
        }
        players.forEach { indexPlayer(it) }
        leaderboardCache[region] = System.currentTimeMillis() to players
        players
    }

    suspend fun findPlayer(riotId: String, region: Region): Player = withContext(Dispatchers.IO) {
        val (name, tag) = parseRiotId(riotId)
        val account = request(regional(region, "/riot/account/v1/accounts/by-riot-id/${encode(name)}/${encode(tag)}")).jsonObject
        val puuid = account.string("puuid")
        val summoner = request(platform(region, "/lol/summoner/v4/summoners/by-puuid/${encode(puuid)}")).jsonObject
        val ranks = request(platform(region, "/lol/league/v4/entries/by-puuid/${encode(puuid)}")).jsonArray
        val solo = ranks.map { it.jsonObject }.firstOrNull { it.optionalString("queueType") == "RANKED_SOLO_5x5" }
        val flex = ranks.map { it.jsonObject }.firstOrNull { it.optionalString("queueType") == "RANKED_FLEX_SR" }
        Player(
            puuid, account.optionalString("gameName"), account.optionalString("tagLine"),
            solo?.int("leaguePoints") ?: 0, solo?.int("wins") ?: 0, solo?.int("losses") ?: 0,
            summoner["profileIconId"]?.jsonPrimitive?.intOrNull, region,
            solo?.optionalString("tier") ?: "NON CLASSÉ", solo?.optionalString("rank").orEmpty(),
            summoner["summonerLevel"]?.jsonPrimitive?.intOrNull,
            flex?.let { QueueRank(it.string("tier"), it.string("rank"), it.int("leaguePoints"), it.int("wins"), it.int("losses")) },
        ).also { indexPlayer(it) }
    }

    suspend fun matchPage(player: Player, start: Int = 0, queue: Int? = null, count: Int = 10): MatchPage = withContext(Dispatchers.IO) {
        require(start >= 0 && count in 1..20)
        val filter = queue?.let { "&queue=$it" }.orEmpty()
        val ids = request(regional(player.region, "/lol/match/v5/matches/by-puuid/${encode(player.puuid)}/ids?start=$start&count=$count$filter"))
            .jsonArray.map { it.jsonPrimitive.content }
        val results = coroutineScope {
            ids.map { id -> async {
                matchSlots.withPermit {
                    try { Result.success(matchCache[id] ?: parseGameMatch(request(regional(player.region, "/lol/match/v5/matches/${encode(id)}")).jsonObject).also { matchCache[id] = it }) }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (error: Exception) { Result.failure<GameMatch>(error) }
                }
            } }.awaitAll()
        }
        MatchPage(results.mapNotNull { it.getOrNull() }, start + ids.size, ids.size == count,
            results.mapNotNull { it.exceptionOrNull()?.message }.distinct())
    }

    suspend fun spellImages(version: String): Map<Int, String> = withContext(Dispatchers.IO) {
        (bundledJson("riot-assets/cdn/$version/data/fr_FR/summoner.json")
            ?: request("https://ddragon.leagueoflegends.com/cdn/$version/data/fr_FR/summoner.json", false))
            .jsonObject.getValue("data").jsonObject.values.mapNotNull { element ->
                val spell = element.jsonObject
                spell.optionalString("key")?.toIntOrNull()?.let { id ->
                    id to "https://ddragon.leagueoflegends.com/cdn/$version/img/spell/${spell.getValue("image").jsonObject.string("full")}"
                }
            }.toMap()
    }

    suspend fun liveGame(player: Player): LiveGame? = withContext(Dispatchers.IO) {
        val game = optionalIdentityRequest(platform(player.region, "/lol/spectator/v5/active-games/by-summoner/${encode(player.puuid)}"))
            ?: return@withContext null
        val participants = game.getValue("participants").jsonArray.map { element ->
            currentCoroutineContext().ensureActive()
            val participant = element.jsonObject
            val account = participant.optionalString("puuid")?.let { accountByPuuid(player.region, it) }
            LiveParticipant(account?.optionalString("gameName") ?: "Identité indisponible", account?.optionalString("tagLine"),
                participant.int("championId"), participant.int("teamId"))
        }
        LiveGame(game.int("gameQueueConfigId"), game["gameLength"]?.jsonPrimitive?.intOrNull ?: 0, participants)
    }

    private suspend fun indexPlayer(player: Player) {
        try { database?.save(player) }
        catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) {
            // A disk failure must not turn a successful Riot response into a network error.
            System.err.println("Index local EUW indisponible ; profil Riot conservé.")
        }
    }

    private fun accountByPuuid(region: Region, puuid: String): JsonObject? =
        optionalIdentityRequest(regional(region, "/riot/account/v1/accounts/by-puuid/${encode(puuid)}"))

    private fun optionalIdentityRequest(url: String): JsonObject? = try {
        request(url).jsonObject
    } catch (error: RiotApiException) {
        // An account may be unavailable although its real ranking remains public.
        // Authentication and rate-limit failures must still be visible.
        if (error.message?.startsWith("404") == true) null else throw error
    }

    private fun request(url: String, authenticated: Boolean = true): JsonElement {
        val builder = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(15)).header("Accept", "application/json").GET()
        if (authenticated) {
            val key = apiKey().trim()
            if (key.isBlank()) throw RiotApiException("Ajoute ta clé Riot pour charger le classement et chercher un joueur.")
            check(URI.create(url).host.endsWith(".api.riotgames.com"))
            builder.header("X-Riot-Token", key)
        }
        val response = try {
            http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw error
        } catch (_: Exception) {
            throw RiotApiException("Connexion impossible. Vérifie ta connexion Internet puis réessaie.")
        }
        when (response.statusCode()) {
            200 -> return try { json.parseToJsonElement(response.body()) } catch (_: Exception) {
                throw RiotApiException("La réponse du serveur n'a pas pu être lue.")
            }
            401, 403 -> throw RiotApiException("Clé Riot refusée ou expirée. Remplace-la dans Clé API.")
            404 -> throw RiotApiException("404 · Aucun joueur trouvé sur cette région avec ce Riot ID.")
            429 -> {
                val seconds = response.headers().firstValue("Retry-After").orElse("quelques")
                throw RiotApiException("Limite de requêtes Riot atteinte. Réessaie dans $seconds secondes.")
            }
            else -> throw RiotApiException("Le service est indisponible (HTTP ${response.statusCode()}). Réessaie plus tard.")
        }
    }

    private fun bundledJson(path: String): JsonElement? = javaClass.classLoader.getResourceAsStream(path)?.use {
        json.parseToJsonElement(it.bufferedReader(Charsets.UTF_8).readText())
    }

    private fun platform(region: Region, path: String) = "https://${region.platform}.api.riotgames.com$path"
    private fun regional(region: Region, path: String) = "https://${region.routing}.api.riotgames.com$path"
    private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")
    private fun JsonObject.string(key: String) = this[key]?.jsonPrimitive?.contentOrNull
        ?: throw RiotApiException("Un champ attendu est absent de la réponse Riot : $key.")
    private fun JsonObject.optionalString(key: String) = this[key]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.int(key: String) = this[key]?.jsonPrimitive?.intOrNull
        ?: throw RiotApiException("Une statistique est absente de la réponse Riot : $key.")
}
