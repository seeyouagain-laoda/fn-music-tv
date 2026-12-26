package com.fnmusic.tv.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import com.fnmusic.tv.AuthenticatedAppDependencies
import com.fnmusic.tv.core.model.Album
import com.fnmusic.tv.core.model.AppError
import com.fnmusic.tv.core.model.AppException
import com.fnmusic.tv.core.model.Artist
import com.fnmusic.tv.core.model.Page
import com.fnmusic.tv.core.model.Track
import com.fnmusic.tv.core.model.playback.QueueSource
import com.fnmusic.tv.core.playback.PlaybackUiState
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 全库搜索页（移植自上游社区 PR #14 并针对小爱触屏音箱 Pro 8 触控交互与翡翠绿视觉重构）：
 * 支持歌曲 / 歌手 / 专辑并发检索、搜索历史快捷胶囊、点击单曲即刻构建搜索队列起播。
 */
@Composable
internal fun SearchScreen(
    container: AuthenticatedAppDependencies,
    playback: PlaybackUiState,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenPlayer: (Track?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val searchHistory by container.appPreferences.searchHistory.collectAsStateWithLifecycle()
    val favoriteState by container.musicRepository.favoriteState.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var submittedKeyword by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<AppError?>(null) }
    var trackPage by remember { mutableStateOf<Page<Track>?>(null) }
    var artistPage by remember { mutableStateOf<Page<Artist>?>(null) }
    var albumPage by remember { mutableStateOf<Page<Album>?>(null) }
    var inputFocused by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    fun executeSearch(rawKeyword: String, recordHistory: Boolean) {
        val keyword = rawKeyword.trim()
        if (keyword.isEmpty()) {
            submittedKeyword = ""
            trackPage = null
            artistPage = null
            albumPage = null
            searchError = null
            return
        }
        submittedKeyword = keyword
        if (recordHistory) {
            container.appPreferences.recordSearchKeyword(keyword)
        }
        loading = true
        searchError = null
        scope.launch {
            val tracksDeferred = async { runCatching { container.musicRepository.searchTracks(keyword, page = 1) } }
            val artistsDeferred = async { runCatching { container.musicRepository.searchArtists(keyword, page = 1) } }
            val albumsDeferred = async { runCatching { container.musicRepository.searchAlbums(keyword, page = 1) } }

            val tracksResult = tracksDeferred.await()
            val artistsResult = artistsDeferred.await()
            val albumsResult = albumsDeferred.await()

            trackPage = tracksResult.getOrNull()
            artistPage = artistsResult.getOrNull()
            albumPage = albumsResult.getOrNull()
            val failure = tracksResult.exceptionOrNull()
                ?: artistsResult.exceptionOrNull()
                ?: albumsResult.exceptionOrNull()
            if (trackPage == null && artistPage == null && albumPage == null && failure != null) {
                searchError = (failure as? AppException)?.error ?: AppError.Unknown(failure.message)
            }
            loading = false
        }
    }

    // 输入停顿 380ms 自动实时联想搜索；回车或点“搜索”按钮则同时记入历史
    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            submittedKeyword = ""
            trackPage = null
            artistPage = null
            albumPage = null
            searchError = null
            loading = false
        } else if (trimmed != submittedKeyword) {
            delay(380L)
            executeSearch(trimmed, recordHistory = false)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        // 顶部触控搜索栏
        Row(
            Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val inputShape = RoundedCornerShape(999.dp)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(FnColors.Surface, inputShape)
                    .border(
                        width = if (inputFocused) 1.5.dp else 1.dp,
                        color = if (inputFocused) FnColors.Emerald else FnColors.CardBorder,
                        shape = inputShape,
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                                runCatching { inputFocusRequester.requestFocus() }
                                keyboard?.show()
                            }
                        }
                    }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("⌕", color = FnColors.Emerald, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = FnColors.Text, fontSize = 16.sp),
                        cursorBrush = SolidColor(FnColors.Emerald),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboard?.hide()
                                executeSearch(query, recordHistory = true)
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(inputFocusRequester)
                            .onFocusChanged { inputFocused = it.isFocused }
                            .semantics { contentDescription = "搜索歌曲、歌手或专辑" },
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) {
                                    Text("搜索 NAS 曲库中的歌名、歌手或专辑…", color = FnColors.Muted, fontSize = 15.sp)
                                }
                                innerTextField()
                            }
                        },
                    )
                }
            }
            if (query.isNotEmpty()) {
                val clearShape = RoundedCornerShape(999.dp)
                Button(
                    onClick = {
                        query = ""
                        keyboard?.show()
                    },
                    modifier = Modifier.height(44.dp),
                    shape = ButtonDefaults.shape(clearShape, clearShape, clearShape, clearShape, clearShape),
                    colors = ButtonDefaults.colors(
                        containerColor = FnColors.SurfaceElevated,
                        contentColor = FnColors.Muted,
                        focusedContainerColor = Color.White.copy(alpha = 0.14f),
                        focusedContentColor = FnColors.Text,
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                ) {
                    Text("清空", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            val searchBtnShape = RoundedCornerShape(999.dp)
            Button(
                enabled = query.isNotBlank() && !loading,
                onClick = {
                    keyboard?.hide()
                    executeSearch(query, recordHistory = true)
                },
                modifier = Modifier.height(44.dp),
                shape = ButtonDefaults.shape(searchBtnShape, searchBtnShape, searchBtnShape, searchBtnShape, searchBtnShape),
                colors = ButtonDefaults.colors(
                    containerColor = FnColors.Emerald,
                    contentColor = FnColors.Background,
                    focusedContainerColor = FnColors.EmeraldDeep,
                    focusedContentColor = FnColors.Background,
                    disabledContainerColor = FnColors.Surface,
                    disabledContentColor = FnColors.Muted,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
            ) {
                Text(if (loading) "搜索中…" else "搜索", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 最近搜索胶囊条（输入框为空时展示）
        if (query.isBlank() && searchHistory.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("最近搜索", color = FnColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                val clearHistoryShape = RoundedCornerShape(999.dp)
                Button(
                    onClick = { container.appPreferences.clearSearchHistory() },
                    modifier = Modifier.height(30.dp),
                    shape = ButtonDefaults.shape(clearHistoryShape, clearHistoryShape, clearHistoryShape, clearHistoryShape, clearHistoryShape),
                    colors = ButtonDefaults.colors(
                        containerColor = Color.Transparent,
                        contentColor = FnColors.Muted,
                        focusedContainerColor = Color.White.copy(alpha = 0.08f),
                        focusedContentColor = FnColors.Text,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text("清除历史", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(searchHistory, key = { it }) { item ->
                    val chipShape = RoundedCornerShape(999.dp)
                    Button(
                        onClick = {
                            query = item
                            keyboard?.hide()
                            executeSearch(item, recordHistory = true)
                        },
                        modifier = Modifier.height(36.dp),
                        shape = ButtonDefaults.shape(chipShape, chipShape, chipShape, chipShape, chipShape),
                        colors = ButtonDefaults.colors(
                            containerColor = FnColors.Surface,
                            contentColor = FnColors.Text,
                            focusedContainerColor = FnColors.EmeraldSoft,
                            focusedContentColor = FnColors.Emerald,
                        ),
                        border = ButtonDefaults.border(
                            border = Border(BorderStroke(1.dp, FnColors.CardBorder), shape = chipShape),
                            focusedBorder = Border(BorderStroke(1.dp, FnColors.Emerald), shape = chipShape),
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    ) {
                        Text(item, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        val tracks = trackPage?.items.orEmpty()
        val artists = artistPage?.items.orEmpty()
        val albums = albumPage?.items.orEmpty()

        when {
            submittedKeyword.isBlank() && !loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "输入歌名、歌手名或专辑关键词即可检索全部曲库",
                        color = FnColors.Muted,
                        fontSize = 15.sp,
                    )
                }
            }
            searchError != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(appErrorMessage(searchError!!), color = FnColors.Coral, fontSize = 16.sp)
                }
            }
            !loading && tracks.isEmpty() && artists.isEmpty() && albums.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("未找到与「$submittedKeyword」相关的歌曲、歌手或专辑", color = FnColors.Muted, fontSize = 16.sp)
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (artists.isNotEmpty()) {
                        item(key = "section-artists") {
                            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                Text(
                                    "匹配歌手（${artistPage?.total ?: artists.size}）",
                                    color = FnColors.Text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(artists, key = { it.guid.value }) { artist ->
                                        val sub = artist.trackCount?.let { "$it 首歌曲" }.orEmpty()
                                        ArtistLockup(
                                            title = artist.name,
                                            subtitle = sub,
                                            coverId = artist.coverId,
                                            onClick = {
                                                container.appPreferences.recordSearchKeyword(submittedKeyword)
                                                onOpenArtist(artist)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (albums.isNotEmpty()) {
                        item(key = "section-albums") {
                            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                Text(
                                    "匹配专辑（${albumPage?.total ?: albums.size}）",
                                    color = FnColors.Text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(albums, key = { it.guid.value }) { album ->
                                        AlbumLockup(
                                            title = album.name,
                                            subtitle = album.artistName.orEmpty(),
                                            coverId = album.coverId,
                                            onClick = {
                                                container.appPreferences.recordSearchKeyword(submittedKeyword)
                                                onOpenAlbum(album)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (tracks.isNotEmpty()) {
                        item(key = "section-tracks-header") {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "匹配单曲",
                                        color = FnColors.Text,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "共 ${trackPage?.total ?: tracks.size} 首",
                                        color = FnColors.Emerald,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .background(FnColors.EmeraldSoft, RoundedCornerShape(999.dp))
                                            .padding(horizontal = 10.dp, vertical = 2.dp),
                                    )
                                }
                                val currentTrackPage = trackPage
                                if (currentTrackPage != null && tracks.any(::isTrackPlayable)) {
                                    val pillShape = RoundedCornerShape(999.dp)
                                    Button(
                                        onClick = {
                                            val firstIdx = tracks.indexOfFirst(::isTrackPlayable)
                                            if (firstIdx >= 0) {
                                                container.appPreferences.recordSearchKeyword(submittedKeyword)
                                                playTracksWindowFromPages(
                                                    container = container,
                                                    scope = scope,
                                                    tracks = tracks,
                                                    loadedPages = listOf(currentTrackPage),
                                                    expectedTotal = currentTrackPage.total,
                                                    expectedSort = currentTrackPage.sort,
                                                    index = firstIdx,
                                                    queueSource = { sort -> QueueSource.Search(submittedKeyword, sort) },
                                                    onError = { err ->
                                                        err?.let { Toast.makeText(context, appErrorMessage(it), Toast.LENGTH_SHORT).show() }
                                                    },
                                                    onSuccess = { onOpenPlayer(null) },
                                                )
                                            }
                                        },
                                        modifier = Modifier.height(34.dp),
                                        shape = ButtonDefaults.shape(pillShape, pillShape, pillShape, pillShape, pillShape),
                                        colors = ButtonDefaults.colors(
                                            containerColor = FnColors.Emerald,
                                            contentColor = FnColors.Background,
                                            focusedContainerColor = FnColors.EmeraldDeep,
                                            focusedContentColor = FnColors.Background,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                    ) {
                                        Text("▶ 播放搜索结果", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        itemsIndexed(tracks, key = { _, track -> track.guid.value }) { index, track ->
                            val isPlayingCurrent = playback.hasMedia && playback.mediaId == track.guid.value
                            val isFav = favoriteState.statuses[track.guid.value] ?: track.isFavorite
                            val favPending = track.guid.value in favoriteState.pending
                            QqTrackRow(
                                container = container,
                                index = index,
                                track = track,
                                enabled = isTrackPlayable(track),
                                isPlayingCurrent = isPlayingCurrent,
                                isFavorite = isFav,
                                favoriteEnabled = !favPending,
                                onPlayClick = {
                                    val currentTrackPage = trackPage ?: return@QqTrackRow
                                    container.appPreferences.recordSearchKeyword(submittedKeyword)
                                    playTracksWindowFromPages(
                                        container = container,
                                        scope = scope,
                                        tracks = tracks,
                                        loadedPages = listOf(currentTrackPage),
                                        expectedTotal = currentTrackPage.total,
                                        expectedSort = currentTrackPage.sort,
                                        index = index,
                                        queueSource = { sort -> QueueSource.Search(submittedKeyword, sort) },
                                        onError = { err ->
                                            err?.let { Toast.makeText(context, appErrorMessage(it), Toast.LENGTH_SHORT).show() }
                                        },
                                        onSuccess = {},
                                    )
                                },
                                onToggleFavorite = {
                                    if (!favPending) {
                                        scope.launch {
                                            container.musicRepository.toggleFavorite(track.guid.value, isFav).onFailure {
                                                Toast.makeText(context, "收藏操作失败", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
