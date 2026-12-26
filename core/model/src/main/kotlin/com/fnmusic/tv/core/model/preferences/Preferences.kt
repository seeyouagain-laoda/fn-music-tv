package com.fnmusic.tv.core.model.preferences

import com.fnmusic.tv.core.model.PlayerStyle

enum class CacheBudget(val megabytes: Int) {
    Small(32), Medium(64), Default(128), Large(256);

    val artworkBytes: Long get() = megabytes * 1024L * 1024L
}

enum class AutoScreenOffTimeout(val label: String, val timeoutMs: Int?) {
    OneMinute("1 分钟", 60_000),
    TwoMinutes("2 分钟", 120_000),
    FiveMinutes("5 分钟", 300_000),
    TenMinutes("10 分钟", 600_000),
    Never("常亮", null),
}

data class AppPreferencesState(
    val playerStyle: PlayerStyle = PlayerStyle.Poster,
    val cacheBudget: CacheBudget = CacheBudget.Default,
    val onlineLyricsMatchingEnabled: Boolean = true,
    val autoScreenOffTimeout: AutoScreenOffTimeout = AutoScreenOffTimeout.FiveMinutes,
    val autoPlayOnLaunch: Boolean = false,
)

data class CacheUsage(
    val artworkBytes: Long,
    val indexBytes: Long = 0,
) {
    val totalBytes: Long get() = artworkBytes + indexBytes
}
