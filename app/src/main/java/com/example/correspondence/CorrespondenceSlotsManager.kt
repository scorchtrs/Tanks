package com.example.correspondence

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class CorrespondenceSlotState(
    val slotNumber: Int, // 1..5
    val matchId: String,
    val title: String,
    val turnNumber: Int = 0,
    val roundNumber: Int = 1,
    val activeTankIndex: Int = 0,
    val p1Name: String = "Player 1",
    val p2Name: String = "Player 2",
    val isGameOver: Boolean = false,
    val winnerName: String = "",
    val lastUpdated: String = "",
    val existsOnServer: Boolean = false,
    val isLoading: Boolean = false
)

object CorrespondenceSlotsManager {
    private const val PREFS_NAME = "scorched_slots_prefs"
    private const val KEY_SLOT_PREFIX = "slot_match_id_"
    private const val KEY_P1_PREFIX = "slot_p1_name_"
    private const val KEY_P2_PREFIX = "slot_p2_name_"
    private const val KEY_USED_IDS = "used_match_ids"
    private const val UNIQUE_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val TOTAL_SLOTS = 5

    private val _slotsState = MutableStateFlow<List<CorrespondenceSlotState>>(
        (1..TOTAL_SLOTS).map { slot ->
            CorrespondenceSlotState(
                slotNumber = slot,
                matchId = "EARTH-GAME-$slot",
                title = "Game $slot"
            )
        }
    )
    val slotsState: StateFlow<List<CorrespondenceSlotState>> = _slotsState.asStateFlow()

    fun getSlotMatchId(context: Context, slotNumber: Int): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("$KEY_SLOT_PREFIX$slotNumber", "EARTH-GAME-$slotNumber") ?: "EARTH-GAME-$slotNumber"
    }

    fun getSlotPlayerNames(context: Context, slotNumber: Int): Pair<String, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val p1 = prefs.getString("$KEY_P1_PREFIX$slotNumber", "Player 1")?.ifBlank { "Player 1" } ?: "Player 1"
        val p2 = prefs.getString("$KEY_P2_PREFIX$slotNumber", "Player 2")?.ifBlank { "Player 2" } ?: "Player 2"
        return Pair(p1, p2)
    }

    private fun saveSlotPlayerNamesLocal(context: Context, slotNumber: Int, p1Name: String, p2Name: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("$KEY_P1_PREFIX$slotNumber", p1Name.trim().ifBlank { "Player 1" })
            .putString("$KEY_P2_PREFIX$slotNumber", p2Name.trim().ifBlank { "Player 2" })
            .apply()
    }

    private fun recordUsedMatchIds(context: Context, vararg matchIds: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_USED_IDS, emptySet()) ?: emptySet()).toMutableSet()
        for (id in matchIds) {
            val clean = id.trim().uppercase()
            if (clean.isNotBlank()) updated.add(clean)
        }
        prefs.edit().putStringSet(KEY_USED_IDS, updated).apply()
    }

    private fun getLocalUsedMatchIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ids = (prefs.getStringSet(KEY_USED_IDS, emptySet()) ?: emptySet()).map { it.trim().uppercase() }.toMutableSet()
        for (slotNum in 1..TOTAL_SLOTS) {
            ids.add(getSlotMatchId(context, slotNum).trim().uppercase())
        }
        return ids
    }

    private fun generateUniqueMatchId(slotNumber: Int, existingIds: Set<String>): String {
        val normalizedExisting = existingIds.map { it.trim().uppercase() }.toSet()
        val rand = kotlin.random.Random.Default
        repeat(200) {
            val code = (1..4).map { UNIQUE_CODE_CHARS[rand.nextInt(UNIQUE_CODE_CHARS.length)] }.joinToString("")
            val candidate = "EARTH-GAME-$slotNumber-$code"
            if (candidate !in normalizedExisting) return candidate
        }
        return "EARTH-GAME-$slotNumber-${System.currentTimeMillis().toString(36).uppercase().takeLast(6)}"
    }

    fun setSlotMatchId(context: Context, slotNumber: Int, matchId: String) {
        val cleanId = matchId.trim()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_SLOT_PREFIX$slotNumber", cleanId).apply()
        recordUsedMatchIds(context, cleanId)

        val updated = _slotsState.value.map { slot ->
            if (slot.slotNumber == slotNumber) slot.copy(matchId = cleanId) else slot
        }
        _slotsState.value = updated
    }

    /**
     * Updates player names for a specific slot match both locally and in MariaDB.
     */
    suspend fun updateSlotPlayerNames(
        context: Context,
        slotNumber: Int,
        p1Name: String,
        p2Name: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val cleanP1 = p1Name.trim().ifBlank { "Player 1" }
        val cleanP2 = p2Name.trim().ifBlank { "Player 2" }
        val matchId = getSlotMatchId(context, slotNumber)

        val res = MariaDbManager.updateMatchPlayerNames(context, matchId, cleanP1, cleanP2)
        if (res.isSuccess) {
            saveSlotPlayerNamesLocal(context, slotNumber, cleanP1, cleanP2)
            _slotsState.value = _slotsState.value.map { slot ->
                if (slot.slotNumber == slotNumber) {
                    slot.copy(p1Name = cleanP1, p2Name = cleanP2)
                } else {
                    slot
                }
            }
            refreshAllSlots(context)
        }
        res
    }

    /**
     * Deletes the completed match from MariaDB, assigns a brand-new unused unique Match ID to the slot,
     * and returns that new Match ID on success.
     */
    suspend fun resetSlotGame(context: Context, slotNumber: Int): Result<String> = withContext(Dispatchers.IO) {
        val oldMatchId = getSlotMatchId(context, slotNumber)
        val usedIds = getLocalUsedMatchIds(context).toMutableSet()
        usedIds.add(oldMatchId.trim().uppercase())
        MariaDbManager.fetchAllUsedMatchIds(context).getOrNull()?.let { serverIds ->
            usedIds.addAll(serverIds)
        }

        val deleteRes = MariaDbManager.resetMatch(context, oldMatchId)
        if (deleteRes.isFailure) {
            return@withContext Result.failure(
                deleteRes.exceptionOrNull() ?: IllegalStateException("Failed to delete completed game")
            )
        }

        val newMatchId = generateUniqueMatchId(slotNumber, usedIds)
        recordUsedMatchIds(context, oldMatchId, newMatchId)
        setSlotMatchId(context, slotNumber, newMatchId)

        val (savedP1, savedP2) = getSlotPlayerNames(context, slotNumber)
        _slotsState.value = _slotsState.value.map { slot ->
            if (slot.slotNumber == slotNumber) {
                slot.copy(
                    matchId = newMatchId,
                    turnNumber = 0,
                    roundNumber = 1,
                    activeTankIndex = 0,
                    p1Name = savedP1,
                    p2Name = savedP2,
                    isGameOver = false,
                    winnerName = "",
                    lastUpdated = "",
                    existsOnServer = false,
                    isLoading = false
                )
            } else {
                slot
            }
        }
        refreshAllSlots(context)
        Result.success(newMatchId)
    }

    /**
     * Deletes the game currently occupying a slot from MariaDB and resets the slot to empty.
     */
    suspend fun deleteSlotGame(context: Context, slotNumber: Int): Result<Boolean> = withContext(Dispatchers.IO) {
        val matchId = getSlotMatchId(context, slotNumber)
        val deleteRes = MariaDbManager.resetMatch(context, matchId)
        if (deleteRes.isFailure) {
            return@withContext Result.failure(
                deleteRes.exceptionOrNull() ?: IllegalStateException("Failed to delete game")
            )
        }

        recordUsedMatchIds(context, matchId)
        saveSlotPlayerNamesLocal(context, slotNumber, "Player 1", "Player 2")
        _slotsState.value = _slotsState.value.map { slot ->
            if (slot.slotNumber == slotNumber) {
                slot.copy(
                    turnNumber = 0,
                    roundNumber = 1,
                    activeTankIndex = 0,
                    p1Name = "Player 1",
                    p2Name = "Player 2",
                    isGameOver = false,
                    winnerName = "",
                    lastUpdated = "",
                    existsOnServer = false,
                    isLoading = false
                )
            } else {
                slot
            }
        }
        refreshAllSlots(context)
        Result.success(true)
    }

    /**
     * Initializes slots from preferences and fetches their live status from MariaDB earth.
     */
    suspend fun refreshAllSlots(context: Context) = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentSlots = (1..TOTAL_SLOTS).map { slotNum ->
            val matchId = prefs.getString("$KEY_SLOT_PREFIX$slotNum", "EARTH-GAME-$slotNum") ?: "EARTH-GAME-$slotNum"
            val (p1, p2) = getSlotPlayerNames(context, slotNum)
            CorrespondenceSlotState(
                slotNumber = slotNum,
                matchId = matchId,
                title = "Game $slotNum",
                p1Name = p1,
                p2Name = p2,
                isLoading = true
            )
        }
        _slotsState.value = currentSlots

        val matchIds = currentSlots.map { it.matchId }
        val result = MariaDbManager.fetchMatchesForSlots(context, matchIds)

        result.fold(
            onSuccess = { map ->
                val normalizedMap = map.mapKeys { it.key.trim().lowercase() }
                val updated = currentSlots.map { slot ->
                    val serverSummary = normalizedMap[slot.matchId.trim().lowercase()]
                    if (serverSummary != null) {
                        val resolvedP1 = serverSummary.p1Name.ifBlank { slot.p1Name }
                        val resolvedP2 = serverSummary.p2Name.ifBlank { slot.p2Name }
                        saveSlotPlayerNamesLocal(context, slot.slotNumber, resolvedP1, resolvedP2)
                        if (serverSummary.hasTurnData) {
                            slot.copy(
                                turnNumber = serverSummary.turnNumber,
                                roundNumber = serverSummary.roundNumber,
                                activeTankIndex = serverSummary.activeTankIndex,
                                p1Name = resolvedP1,
                                p2Name = resolvedP2,
                                isGameOver = serverSummary.isGameOver,
                                winnerName = serverSummary.winnerName,
                                lastUpdated = serverSummary.lastUpdated,
                                existsOnServer = true,
                                isLoading = false
                            )
                        } else {
                            slot.copy(
                                turnNumber = 0,
                                roundNumber = 1,
                                activeTankIndex = 0,
                                p1Name = resolvedP1,
                                p2Name = resolvedP2,
                                isGameOver = false,
                                winnerName = "",
                                lastUpdated = "",
                                existsOnServer = false,
                                isLoading = false
                            )
                        }
                    } else {
                        slot.copy(
                            turnNumber = 0,
                            isGameOver = false,
                            winnerName = "",
                            lastUpdated = "",
                            existsOnServer = false,
                            isLoading = false
                        )
                    }
                }
                _slotsState.value = updated
            },
            onFailure = {
                val updated = currentSlots.map { it.copy(isLoading = false) }
                _slotsState.value = updated
            }
        )
    }
}
