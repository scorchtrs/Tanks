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
    private const val KEY_P1_PREFIX = "slot_p1_name_"
    private const val KEY_P2_PREFIX = "slot_p2_name_"
    private const val KEY_SLOT_PREFIX = "slot_match_id_"
    private const val KEY_USED_IDS = "used_match_ids"

    val FIXED_SLOT_IDS: List<String> = listOf(
        "EARTH-GAME-1",
        "EARTH-GAME-2",
        "EARTH-GAME-3",
        "EARTH-GAME-4",
        "EARTH-GAME-5"
    )
    const val TOTAL_SLOTS = 5

    private val _slotsState = MutableStateFlow<List<CorrespondenceSlotState>>(
        (1..TOTAL_SLOTS).map { slot ->
            CorrespondenceSlotState(
                slotNumber = slot,
                matchId = FIXED_SLOT_IDS[slot - 1],
                title = "Game $slot"
            )
        }
    )
    val slotsState: StateFlow<List<CorrespondenceSlotState>> = _slotsState.asStateFlow()

    fun getSlotMatchId(slotNumber: Int): String {
        return FIXED_SLOT_IDS[(slotNumber - 1).coerceIn(0, TOTAL_SLOTS - 1)]
    }

    fun getSlotMatchId(context: Context, slotNumber: Int): String {
        return getSlotMatchId(slotNumber)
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

    private fun clearLegacySlotIdOverrides(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for (slotNum in 1..TOTAL_SLOTS) {
            editor.remove("$KEY_SLOT_PREFIX$slotNum")
        }
        editor.remove(KEY_USED_IDS).apply()

        val dbPrefs = context.getSharedPreferences("scorched_mariadb_prefs", Context.MODE_PRIVATE)
        val lastId = dbPrefs.getString("last_active_match_id", null)
        if (lastId != null && lastId !in FIXED_SLOT_IDS) {
            dbPrefs.edit().putString("last_active_match_id", FIXED_SLOT_IDS[0]).apply()
        }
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
     * Deletes the completed match from MariaDB while keeping the slot's static EARTH-GAME-<n> Match ID.
     */
    suspend fun resetSlotGame(context: Context, slotNumber: Int): Result<String> = withContext(Dispatchers.IO) {
        val matchId = getSlotMatchId(slotNumber)
        val deleteRes = MariaDbManager.resetMatch(context, matchId)
        if (deleteRes.isFailure) {
            return@withContext Result.failure(
                deleteRes.exceptionOrNull() ?: IllegalStateException("Failed to reset game")
            )
        }

        val (savedP1, savedP2) = getSlotPlayerNames(context, slotNumber)
        _slotsState.value = _slotsState.value.map { slot ->
            if (slot.slotNumber == slotNumber) {
                slot.copy(
                    matchId = matchId,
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
        Result.success(matchId)
    }

    /**
     * Deletes the game currently occupying a slot from MariaDB and resets the slot to empty.
     */
    suspend fun deleteSlotGame(context: Context, slotNumber: Int): Result<Boolean> = withContext(Dispatchers.IO) {
        val matchId = getSlotMatchId(slotNumber)
        val deleteRes = MariaDbManager.resetMatch(context, matchId)
        if (deleteRes.isFailure) {
            return@withContext Result.failure(
                deleteRes.exceptionOrNull() ?: IllegalStateException("Failed to delete game")
            )
        }

        saveSlotPlayerNamesLocal(context, slotNumber, "Player 1", "Player 2")
        _slotsState.value = _slotsState.value.map { slot ->
            if (slot.slotNumber == slotNumber) {
                slot.copy(
                    matchId = matchId,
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
     * Wipes all matches and history in MariaDB and resets all 5 fixed slots locally so the database starts fresh.
     */
    suspend fun resetDatabaseFresh(context: Context): Result<Boolean> = withContext(Dispatchers.IO) {
        val res = MariaDbManager.resetAllMatchesForFreshStart(context, FIXED_SLOT_IDS)
        if (res.isFailure) {
            return@withContext Result.failure(
                res.exceptionOrNull() ?: IllegalStateException("Failed to reset database")
            )
        }

        clearLegacySlotIdOverrides(context)
        for (slotNum in 1..TOTAL_SLOTS) {
            saveSlotPlayerNamesLocal(context, slotNum, "Player 1", "Player 2")
        }
        _slotsState.value = (1..TOTAL_SLOTS).map { slot ->
            CorrespondenceSlotState(
                slotNumber = slot,
                matchId = FIXED_SLOT_IDS[slot - 1],
                title = "Game $slot",
                p1Name = "Player 1",
                p2Name = "Player 2",
                isGameOver = false,
                winnerName = "",
                lastUpdated = "",
                existsOnServer = false,
                isLoading = false
            )
        }
        Result.success(true)
    }

    /**
     * Initializes the 5 fixed slots, cleans up non-canonical server rows, and fetches live status from MariaDB earth.
     */
    suspend fun refreshAllSlots(context: Context) = withContext(Dispatchers.IO) {
        clearLegacySlotIdOverrides(context)
        val currentSlots = (1..TOTAL_SLOTS).map { slotNum ->
            val matchId = FIXED_SLOT_IDS[slotNum - 1]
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

        // Remove any legacy non-canonical match IDs from the database
        val config = MariaDbManager.loadConfig(context)
        if (config.user.isNotBlank()) {
            MariaDbManager.cleanupDatabaseForFixedSlots(context, FIXED_SLOT_IDS)
        }

        val matchIds = FIXED_SLOT_IDS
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
