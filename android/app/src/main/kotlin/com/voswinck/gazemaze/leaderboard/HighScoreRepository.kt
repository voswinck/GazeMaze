package com.voswinck.gazemaze.leaderboard

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class HighScore(val name: String, val elapsedTenths: Int)

interface LeaderboardRepository {
    suspend fun scores(): List<HighScore>
    suspend fun submit(name: String, elapsedTenths: Int): List<HighScore>
}

class HighScoreRepository(
    private val highScoreId: String =
        "a8a5e6ad-d152-49fe-a172-7c361792023c",
    private val baseUrl: String = "https://highscore.sasagu.com/api/v1"
) : LeaderboardRepository {
    override suspend fun scores(): List<HighScore> = request(
        "$baseUrl/scores/$highScoreId"
    ) {
        requestMethod = "GET"
    }

    override suspend fun submit(name: String, elapsedTenths: Int): List<HighScore> = request(
        "$baseUrl/add-score"
    ) {
        requestMethod = "POST"
        setRequestProperty("Content-Type", "application/json")
        doOutput = true
        outputStream.bufferedWriter().use { writer ->
            writer.write(
                JSONObject()
                    .put("highscore_id", highScoreId)
                    .put("name", name)
                    .put("score", -elapsedTenths)
                    .toString()
            )
        }
    }

    private suspend fun request(
        url: String,
        configure: HttpURLConnection.() -> Unit
    ): List<HighScore> =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = URL(url).openConnection() as HttpURLConnection
                connection.apply {
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    useCaches = false
                    configure()
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { reader -> reader.readText() }.orEmpty()
                if (status !in 200..299) {
                    error("Leaderboard service returned HTTP $status.")
                }
                parseScores(body)
            } finally {
                connection?.disconnect()
            }
        }

    private fun parseScores(body: String): List<HighScore> {
        val response = JSONObject(body)
        if (!response.optBoolean("success")) {
            error(response.optJSONArray("errors")?.join("; ") ?: "Leaderboard request failed.")
        }
        return response.getJSONArray("scores").toHighScores()
    }

    private fun JSONArray.toHighScores(): List<HighScore> = buildList {
        for (index in 0 until length()) {
            val entry = getJSONObject(index)
            add(
                HighScore(
                    name = entry.getString("name").take(24),
                    elapsedTenths = -entry.getInt("score").coerceAtMost(0)
                )
            )
        }
    }
}
