package com.fnmusic.tv.core.data.preferences

import android.content.Context
import com.fnmusic.tv.core.data.local.LocalStore
import com.fnmusic.tv.core.model.PlayerStyle
import com.fnmusic.tv.core.model.preferences.AppPreferencesState
import com.fnmusic.tv.core.model.preferences.AutoScreenOffTimeout
import com.fnmusic.tv.core.model.preferences.CacheBudget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppPreferences(context: Context, private val localStore: LocalStore) {
    private val store = context.getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppPreferencesState> = _state.asStateFlow()
    private val _searchHistory = MutableStateFlow(readSearchHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var namespace: String? = null

    suspend fun bindNamespace(value: String) {
        namespace = value
        val account = localStore.account(value)
        val migratedNamespace = store.getString(MIGRATED_NAMESPACE, null)
        val currentAutoScreenOffTimeout = readAutoScreenOffTimeout()
        val currentAutoPlayOnLaunch = readAutoPlayOnLaunch()
        val initial = when {
            account != null -> AppPreferencesState(
                playerStyle = account.playerStyle?.let { runCatching { PlayerStyle.valueOf(it) }.getOrNull() } ?: PlayerStyle.Poster,
                cacheBudget = account.cacheBudget?.let { runCatching { CacheBudget.valueOf(it) }.getOrNull() } ?: CacheBudget.Default,
                onlineLyricsMatchingEnabled = account.onlineLyricsMatchingEnabled,
                autoScreenOffTimeout = currentAutoScreenOffTimeout,
                autoPlayOnLaunch = currentAutoPlayOnLaunch,
            )
            migratedNamespace == null -> read().also { store.edit().putString(MIGRATED_NAMESPACE, value).apply() }
            else -> AppPreferencesState(
                autoScreenOffTimeout = currentAutoScreenOffTimeout,
                autoPlayOnLaunch = currentAutoPlayOnLaunch,
            )
        }
        _state.value = initial
        store.edit()
            .putString(PLAYER_STYLE, initial.playerStyle.name)
            .putString(CACHE_BUDGET, initial.cacheBudget.name)
            .putBoolean(ONLINE_LYRICS_MATCHING, initial.onlineLyricsMatchingEnabled)
            .apply()
        localStore.saveSettings(
            value,
            initial.playerStyle.name,
            initial.cacheBudget.name,
            initial.onlineLyricsMatchingEnabled,
        )
    }

    fun setPlayerStyle(style: PlayerStyle) {
        store.edit().putString(PLAYER_STYLE, style.name).apply()
        _state.value = _state.value.copy(playerStyle = style)
        persist()
    }

    fun setCacheBudget(budget: CacheBudget) {
        store.edit().putString(CACHE_BUDGET, budget.name).apply()
        _state.value = _state.value.copy(cacheBudget = budget)
        persist()
    }

    fun setOnlineLyricsMatchingEnabled(enabled: Boolean) {
        store.edit().putBoolean(ONLINE_LYRICS_MATCHING, enabled).apply()
        _state.value = _state.value.copy(onlineLyricsMatchingEnabled = enabled)
        persist()
    }

    fun setAutoScreenOffTimeout(timeout: AutoScreenOffTimeout) {
        store.edit().putString(AUTO_SCREEN_OFF_TIMEOUT, timeout.name).apply()
        _state.value = _state.value.copy(autoScreenOffTimeout = timeout)
    }

    fun setAutoPlayOnLaunch(enabled: Boolean) {
        store.edit().putBoolean(AUTO_PLAY_ON_LAUNCH, enabled).apply()
        _state.value = _state.value.copy(autoPlayOnLaunch = enabled)
    }

    fun recordSearchKeyword(keyword: String) {
        val cleaned = keyword.trim().replace('\n', ' ')
        if (cleaned.isEmpty()) return
        val updated = (listOf(cleaned) + _searchHistory.value.filterNot { it.equals(cleaned, ignoreCase = true) })
            .take(MAX_SEARCH_HISTORY)
        writeSearchHistory(updated)
    }

    fun clearSearchHistory() {
        writeSearchHistory(emptyList())
    }

    private fun writeSearchHistory(items: List<String>) {
        _searchHistory.value = items
        store.edit().putString(SEARCH_HISTORY, items.joinToString("\n")).apply()
    }

    private fun readSearchHistory(): List<String> =
        store.getString(SEARCH_HISTORY, null)
            ?.lineSequence()
            ?.map(String::trim)
            ?.filter(String::isNotEmpty)
            ?.distinct()
            ?.take(MAX_SEARCH_HISTORY)
            ?.toList()
            .orEmpty()

    private fun persist() {
        val currentNamespace = namespace ?: return
        val current = _state.value
        scope.launch {
            localStore.saveSettings(
                currentNamespace,
                current.playerStyle.name,
                current.cacheBudget.name,
                current.onlineLyricsMatchingEnabled,
            )
        }
    }

    private fun readAutoScreenOffTimeout(): AutoScreenOffTimeout =
        store.getString(AUTO_SCREEN_OFF_TIMEOUT, null)?.let {
            runCatching { AutoScreenOffTimeout.valueOf(it) }.getOrNull()
        } ?: AutoScreenOffTimeout.FiveMinutes

    private fun readAutoPlayOnLaunch(): Boolean =
        store.getBoolean(AUTO_PLAY_ON_LAUNCH, false)

    private fun read() = AppPreferencesState(
        playerStyle = store.getString(PLAYER_STYLE, null)?.let { runCatching { PlayerStyle.valueOf(it) }.getOrNull() }
            ?: PlayerStyle.Poster,
        cacheBudget = store.getString(CACHE_BUDGET, null)?.let { runCatching { CacheBudget.valueOf(it) }.getOrNull() }
            ?: CacheBudget.Default,
        onlineLyricsMatchingEnabled = store.getBoolean(ONLINE_LYRICS_MATCHING, true),
        autoScreenOffTimeout = readAutoScreenOffTimeout(),
        autoPlayOnLaunch = readAutoPlayOnLaunch(),
    )

    private companion object {
        const val PLAYER_STYLE = "player_style"
        const val CACHE_BUDGET = "cache_budget"
        const val ONLINE_LYRICS_MATCHING = "online_lyrics_matching"
        const val AUTO_SCREEN_OFF_TIMEOUT = "auto_screen_off_timeout"
        const val AUTO_PLAY_ON_LAUNCH = "auto_play_on_launch"
        const val SEARCH_HISTORY = "recent_search_keywords"
        const val MAX_SEARCH_HISTORY = 10
        const val MIGRATED_NAMESPACE = "room_migrated_namespace"
    }
}
