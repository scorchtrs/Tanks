package com.example.correspondence

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Player identity for correspondence play.
 * No password is required yet; passwordHash/auth fields can be added here later.
 */
data class PlayerProfile(
    val username: String = "",
    val hasPassword: Boolean = false
)

object PlayerProfileManager {
    private const val PREFS_NAME = "scorched_player_profile"
    private const val KEY_USERNAME = "correspondence_username"
    private const val KEY_HAS_PASSWORD = "correspondence_has_password"
    private const val MAX_USERNAME_LENGTH = 24

    private val _profileFlow = MutableStateFlow(PlayerProfile())
    val profileFlow: StateFlow<PlayerProfile> = _profileFlow.asStateFlow()

    fun loadProfile(context: Context): PlayerProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val profile = PlayerProfile(
            username = prefs.getString(KEY_USERNAME, "")?.trim() ?: "",
            hasPassword = prefs.getBoolean(KEY_HAS_PASSWORD, false)
        )
        _profileFlow.value = profile
        return profile
    }

    fun loadUsername(context: Context): String {
        return loadProfile(context).username
    }

    fun hasUsername(context: Context): Boolean {
        return loadUsername(context).isNotBlank()
    }

    fun saveUsername(context: Context, username: String): String {
        val clean = username.trim().take(MAX_USERNAME_LENGTH)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_USERNAME, clean)
            .apply()
        val updated = PlayerProfile(
            username = clean,
            hasPassword = prefs.getBoolean(KEY_HAS_PASSWORD, false)
        )
        _profileFlow.value = updated
        return clean
    }
}
