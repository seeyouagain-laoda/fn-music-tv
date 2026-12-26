package com.fnmusic.tv.core.data.repository

import com.fnmusic.tv.core.data.api.LyricDto
import com.fnmusic.tv.core.data.api.LyricListDto
import com.fnmusic.tv.core.model.LyricDocument
import com.fnmusic.tv.core.lyrics.lyricText
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

class MusicRepositoryLyricsTest {
    @Test fun `parses preferred yrc even when api does not mark it as lrc`() {
        val response = LyricListDto(
            list = listOf(
                LyricDto(
                    guid = "yrc",
                    content = "[20630,5210](20630,180,0)あ(20810,160,0)な",
                    isLRC = false,
                ),
            ),
            preferred = "yrc",
        )

        val (document, syncedLyrics) = decodeLyrics(response)

        assertFalse(document!!.isLrc)
        assertNotNull(syncedLyrics)
        assertEquals(20_630, syncedLyrics!!.lines.single().start)
        assertEquals("あな", syncedLyrics.lines.single().lyricText())
    }

    @Test fun `first party lyrics win while missing local lyrics fall back to online`() = runBlocking {
        val onlineCalls = AtomicInteger()
        val readyFirstParty = { CurrentResourceResult.Ready(currentLyrics("first party")) }
        val absentFirstParty = { CurrentResourceResult.Absent }

        val localHit = resolveLyricsWithFallback(true, {
            onlineCalls.incrementAndGet()
            currentLyrics("online")
        }, readyFirstParty)
        assertEquals("first party", (localHit as CurrentResourceResult.Ready).value.document.content)
        assertEquals(0, onlineCalls.get())

        val onlineFallback = resolveLyricsWithFallback(true, {
            onlineCalls.incrementAndGet()
            currentLyrics("online")
        }, absentFirstParty)
        assertEquals("online", (onlineFallback as CurrentResourceResult.Ready).value.document.content)

        val failedFallback = resolveLyricsWithFallback(true, { error("provider failed") }, absentFirstParty)
        assertEquals(CurrentResourceResult.Absent, failedFallback)

        val disabled = resolveLyricsWithFallback(false, { error("must not search") }, absentFirstParty)
        assertEquals(CurrentResourceResult.Absent, disabled)
    }

    @Test fun `lyrics fallback never swallows caller cancellation`() {
        assertThrows(CancellationException::class.java) {
            runBlocking {
                resolveLyricsWithFallback(
                    onlineMatchingEnabled = true,
                    online = { throw CancellationException("track changed") },
                    firstParty = { CurrentResourceResult.Absent },
                )
            }
        }
    }

    private fun currentLyrics(content: String) = CurrentLyrics(
        document = LyricDocument("lyric", content, false, 0L),
        syncedLyrics = null,
    )
}
