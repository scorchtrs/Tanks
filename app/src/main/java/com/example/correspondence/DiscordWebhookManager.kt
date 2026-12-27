package com.example.correspondence

import android.content.Context
import android.util.Log
import com.example.model.MatchMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.math.abs

data class DiscordWebhookConfig(
    val webhookUrl: String = "",
    val enabled: Boolean = false,
    val notifyTurnChanges: Boolean = true,
    val notifyWinners: Boolean = true,
    val includeLocalModes: Boolean = false
)

object DiscordWebhookManager {
    private const val TAG = "DiscordWebhookManager"
    private const val PREFS_NAME = "discord_webhook_prefs"
    private const val KEY_URL = "webhook_url"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_NOTIFY_TURNS = "notify_turns"
    private const val KEY_NOTIFY_WINNERS = "notify_winners"
    private const val KEY_INCLUDE_LOCAL = "include_local_modes"

    private val ALLOWED_HOSTS = setOf(
        "discord.com",
        "discordapp.com",
        "ptb.discord.com",
        "canary.discord.com"
    )
    private val WEBHOOK_PATH_REGEX = Regex("^/api/webhooks/\\d+/[A-Za-z0-9._-]+$")

    fun loadConfig(context: Context): DiscordWebhookConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return DiscordWebhookConfig(
            webhookUrl = prefs.getString(KEY_URL, "") ?: "",
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            notifyTurnChanges = prefs.getBoolean(KEY_NOTIFY_TURNS, true),
            notifyWinners = prefs.getBoolean(KEY_NOTIFY_WINNERS, true),
            includeLocalModes = prefs.getBoolean(KEY_INCLUDE_LOCAL, false)
        )
    }

    fun saveConfig(context: Context, config: DiscordWebhookConfig) {
        val sanitizedUrl = config.webhookUrl.trim()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_URL, sanitizedUrl)
            .putBoolean(KEY_ENABLED, config.enabled && isValidWebhookUrl(sanitizedUrl))
            .putBoolean(KEY_NOTIFY_TURNS, config.notifyTurnChanges)
            .putBoolean(KEY_NOTIFY_WINNERS, config.notifyWinners)
            .putBoolean(KEY_INCLUDE_LOCAL, config.includeLocalModes)
            .apply()
    }

    fun isValidWebhookUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > 300) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            val host = uri.host?.lowercase() ?: return false
            val path = uri.rawPath ?: return false
            scheme == "https" &&
                uri.userInfo == null &&
                (uri.port == -1 || uri.port == 443) &&
                host in ALLOWED_HOSTS &&
                WEBHOOK_PATH_REGEX.matches(path)
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeText(input: String, maxLen: Int = 64): String {
        return input
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
            .take(maxLen)
            .ifBlank { "Unknown" }
    }

    private fun shouldNotifyMode(config: DiscordWebhookConfig, matchMode: MatchMode): Boolean {
        return when (matchMode) {
            MatchMode.PRACTICE -> false
            MatchMode.CORRESPONDENCE -> true
            MatchMode.VS_AI, MatchMode.PASS_AND_PLAY -> config.includeLocalModes
        }
    }

    private fun buildEmbedPayload(
        title: String,
        description: String,
        colorInt: Int,
        fields: List<Triple<String, String, Boolean>> = emptyList(),
        footerText: String = "Scorched Tanks"
    ): JSONObject {
        val embed = JSONObject().apply {
            put("title", title.take(250))
            put("description", description.take(2000))
            put("color", colorInt)
            if (fields.isNotEmpty()) {
                val fieldsArray = JSONArray()
                for ((name, value, inline) in fields) {
                    fieldsArray.put(
                        JSONObject()
                            .put("name", name.take(100))
                            .put("value", value.take(500))
                            .put("inline", inline)
                    )
                }
                put("fields", fieldsArray)
            }
            put("footer", JSONObject().put("text", footerText.take(100)))
        }

        return JSONObject().apply {
            put("username", "Scorched Tanks")
            // Prevent @everyone / @here / user mention abuse from player names
            put("allowed_mentions", JSONObject().put("parse", JSONArray()))
            put("embeds", JSONArray().put(embed))
        }
    }

    private suspend fun postPayload(webhookUrl: String, payload: JSONObject): Result<Unit> =
        withContext(Dispatchers.IO) {
            val trimmed = webhookUrl.trim()
            if (!isValidWebhookUrl(trimmed)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Enter a valid https://discord.com/api/webhooks/... URL.")
                )
            }

            var conn: HttpURLConnection? = null
            try {
                // Use only the validated host/path/scheme URL
                val safeUri = URI(trimmed)
                val targetUrl = URL("https", safeUri.host, safeUri.rawPath)
                conn = (targetUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 6000
                    readTimeout = 6000
                    doOutput = true
                    instanceFollowRedirects = false
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }

                val code = conn.responseCode
                when {
                    code in 200..299 -> Result.success(Unit)
                    code == 429 -> Result.failure(Exception("Discord rate limit reached. Try again shortly."))
                    code == 401 || code == 404 -> Result.failure(Exception("Webhook URL was rejected or deleted (HTTP $code)."))
                    else -> Result.failure(Exception("Discord returned HTTP $code."))
                }
            } catch (e: Exception) {
                Log.w(TAG, "Discord webhook request failed: ${e.javaClass.simpleName}")
                Result.failure(Exception("Could not reach Discord: ${e.message ?: "network error"}"))
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun sendTestNotification(webhookUrl: String): Result<Unit> {
        val payload = buildEmbedPayload(
            title = "Scorched Tanks Connected",
            description = "Turn and winner notifications are now ready for this channel.",
            colorInt = 0x5865F2,
            fields = listOf(
                Triple("Turn Alerts", "Enabled when a turn passes", true),
                Triple("Winner Alerts", "Enabled on round & match win", true)
            )
        )
        return postPayload(webhookUrl, payload)
    }

    suspend fun sendTurnNotification(
        context: Context,
        matchMode: MatchMode,
        matchId: String,
        turnNumber: Int,
        roundNumber: Int,
        nextPlayerName: String,
        previousPlayerName: String?,
        p1Name: String,
        p1Hp: Int,
        p2Name: String,
        p2Hp: Int,
        windSpeed: Float
    ): Result<Unit> {
        val config = loadConfig(context)
        if (!config.enabled || !config.notifyTurnChanges || !shouldNotifyMode(config, matchMode)) {
            return Result.success(Unit)
        }

        val safeNext = sanitizeText(nextPlayerName)
        val safePrev = previousPlayerName?.let { sanitizeText(it) }
        val safeMatch = sanitizeText(matchId, 48)
        val safeP1 = sanitizeText(p1Name, 32)
        val safeP2 = sanitizeText(p2Name, 32)

        val windText = when {
            abs(windSpeed) < 1f -> "Calm"
            windSpeed > 0f -> "${windSpeed.toInt()} E"
            else -> "${abs(windSpeed).toInt()} W"
        }

        val desc = if (safePrev != null) {
            "**$safePrev** finished their turn. It's now **$safeNext's** turn!"
        } else {
            "It's now **$safeNext's** turn!"
        }

        val payload = buildEmbedPayload(
            title = "Next Turn: $safeNext",
            description = desc,
            colorInt = 0x38BDF8,
            fields = listOf(
                Triple("Match", if (matchMode == MatchMode.CORRESPONDENCE) safeMatch else matchMode.displayName, true),
                Triple("Round / Turn", "R$roundNumber • T#$turnNumber", true),
                Triple("Wind", windText, true),
                Triple(safeP1, "${p1Hp.coerceAtLeast(0)} HP", true),
                Triple(safeP2, "${p2Hp.coerceAtLeast(0)} HP", true)
            )
        )
        return postPayload(config.webhookUrl, payload)
    }

    suspend fun sendWinnerNotification(
        context: Context,
        matchMode: MatchMode,
        matchId: String,
        winnerName: String,
        p1Name: String,
        p2Name: String,
        p1Score: Int,
        p2Score: Int,
        isMatchOver: Boolean,
        roundNumber: Int
    ): Result<Unit> {
        val config = loadConfig(context)
        if (!config.enabled || !config.notifyWinners || !shouldNotifyMode(config, matchMode)) {
            return Result.success(Unit)
        }

        val safeWinner = sanitizeText(winnerName)
        val safeMatch = sanitizeText(matchId, 48)
        val safeP1 = sanitizeText(p1Name, 32)
        val safeP2 = sanitizeText(p2Name, 32)

        val title = if (isMatchOver) "Match Winner: $safeWinner!" else "Round $roundNumber Winner: $safeWinner"
        val description = if (isMatchOver) {
            "**$safeWinner** won the match!"
        } else {
            "**$safeWinner** won round $roundNumber!"
        }

        val payload = buildEmbedPayload(
            title = title,
            description = description,
            colorInt = if (isMatchOver) 0x22C55E else 0xF59E0B,
            fields = listOf(
                Triple("Match", if (matchMode == MatchMode.CORRESPONDENCE) safeMatch else matchMode.displayName, true),
                Triple("Score", "$safeP1: $p1Score — $safeP2: $p2Score", true)
            )
        )
        return postPayload(config.webhookUrl, payload)
    }
}
