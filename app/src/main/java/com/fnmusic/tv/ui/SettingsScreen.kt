package com.fnmusic.tv.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Text
import com.fnmusic.tv.AuthenticatedAppDependencies
import com.fnmusic.tv.BuildConfig
import com.fnmusic.tv.R
import com.fnmusic.tv.ScreenTimeoutController
import com.fnmusic.tv.core.model.PlayerStyle
import com.fnmusic.tv.core.model.preferences.AutoScreenOffTimeout
import com.fnmusic.tv.core.model.preferences.CacheBudget
import com.fnmusic.tv.core.model.preferences.CacheUsage
import com.fnmusic.tv.update.UpdateCheckSource
import com.fnmusic.tv.update.UpdateUiState
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

private val SettingsPanel = FnColors.Surface
private val SettingsControl = FnColors.SurfaceElevated
private val SettingsDividerColor = FnColors.Divider
private val SettingsBorderColor = FnColors.CardBorder

@Composable
internal fun SettingsScreen(
    container: AuthenticatedAppDependencies,
    onBack: () -> Unit = {},
) {
    val preferences by container.appPreferences.state.collectAsStateWithLifecycle()
    val updateState by container.updateController.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = LocalLibraryRetainedState.current.scope
    val coverStyleFocus = remember { FocusRequester() }
    val posterStyleFocus = remember { FocusRequester() }
    val onlineLyricsFocus = remember { FocusRequester() }
    val autoPlayFocus = remember { FocusRequester() }
    val screenOffFocuses = remember { List(AutoScreenOffTimeout.entries.size) { FocusRequester() } }
    val cacheFocuses = remember { List(CacheBudget.entries.size) { FocusRequester() } }
    val clearCacheFocus = remember { FocusRequester() }
    val updateFocus = remember { FocusRequester() }
    var usage by remember { mutableStateOf(CacheUsage(artworkBytes = 0, indexBytes = 0)) }

    suspend fun refreshUsage() {
        usage = container.musicRepository.cacheUsage()
    }

    LaunchedEffect(Unit) {
        container.musicRepository.applyArtworkBudget()
        refreshUsage()
    }
    LaunchedEffect(Unit) {
        yield()
        runCatching { coverStyleFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize().background(FnColors.Background)) {
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 84.dp, y = (-132).dp)
                .size(280.dp)
                .background(Color(0xFF141719), CircleShape),
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 70.dp, y = 104.dp)
                .size(230.dp)
                .background(Color(0xFF131617), CircleShape),
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 36.dp, vertical = 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsActionButton(
                    label = "返回",
                    leading = "‹",
                    onClick = onBack,
                    modifier = Modifier.width(96.dp).height(40.dp),
                )
                Text("设置", fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = FnColors.Text)
            }
            Spacer(Modifier.height(14.dp))
            Text("播放与歌词", fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(SettingsPanel, RoundedCornerShape(9.dp))
                    .border(0.75.dp, SettingsBorderColor, RoundedCornerShape(9.dp))
                    .padding(horizontal = 22.dp),
            ) {
                SettingsRow(label = "播放界面", height = 65.dp) {
                    SettingsChoiceButton(
                        label = "CD 模式",
                        selected = preferences.playerStyle == PlayerStyle.Cover,
                        onClick = { container.appPreferences.setPlayerStyle(PlayerStyle.Cover) },
                        modifier = Modifier
                            .width(123.dp)
                            .focusProperties {
                                left = FocusRequester.Cancel
                                right = posterStyleFocus
                                down = onlineLyricsFocus
                            }
                            .focusRequester(coverStyleFocus),
                    )
                    SettingsChoiceButton(
                        label = "大海报模式",
                        selected = preferences.playerStyle == PlayerStyle.Poster,
                        onClick = { container.appPreferences.setPlayerStyle(PlayerStyle.Poster) },
                        modifier = Modifier
                            .width(123.dp)
                            .focusProperties {
                                left = coverStyleFocus
                                right = FocusRequester.Cancel
                                down = onlineLyricsFocus
                            }
                            .focusRequester(posterStyleFocus),
                    )
                }
                SettingsDivider()
                SettingsRow(label = "歌词与启动", height = 65.dp) {
                    SettingsCheckbox(
                        label = "在线歌词匹配",
                        selected = preferences.onlineLyricsMatchingEnabled,
                        onClick = {
                            container.appPreferences.setOnlineLyricsMatchingEnabled(
                                !preferences.onlineLyricsMatchingEnabled,
                            )
                        },
                        modifier = Modifier
                            .focusProperties {
                                up = coverStyleFocus
                                down = screenOffFocuses.first()
                                left = FocusRequester.Cancel
                                right = autoPlayFocus
                            }
                            .focusRequester(onlineLyricsFocus),
                    )
                    SettingsCheckbox(
                        label = "启动自动续播",
                        selected = preferences.autoPlayOnLaunch,
                        onClick = {
                            container.appPreferences.setAutoPlayOnLaunch(!preferences.autoPlayOnLaunch)
                        },
                        modifier = Modifier
                            .focusProperties {
                                up = posterStyleFocus
                                down = screenOffFocuses.first()
                                left = onlineLyricsFocus
                                right = FocusRequester.Cancel
                            }
                            .focusRequester(autoPlayFocus),
                    )
                }
                SettingsDivider()
                SettingsRow(label = "无操作自动息屏", height = 65.dp) {
                    AutoScreenOffTimeout.entries.forEachIndexed { index, timeout ->
                        SettingsChoiceButton(
                            label = timeout.label,
                            selected = preferences.autoScreenOffTimeout == timeout,
                            onClick = {
                                container.appPreferences.setAutoScreenOffTimeout(timeout)
                                ScreenTimeoutController.syncSystemTimeout(context, timeout)
                            },
                            modifier = Modifier
                                .width(92.dp)
                                .focusProperties {
                                    up = onlineLyricsFocus
                                    down = cacheFocuses.first()
                                    left = screenOffFocuses.getOrNull(index - 1)
                                        ?: FocusRequester.Cancel
                                    right = screenOffFocuses.getOrNull(index + 1)
                                        ?: FocusRequester.Cancel
                                }
                                .focusRequester(screenOffFocuses[index]),
                        )
                    }
                }
                SettingsDivider()
                Row(
                    Modifier.fillMaxWidth().height(80.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "图片磁盘缓存上限",
                        color = FnColors.Muted,
                        fontSize = 12.sp,
                        modifier = Modifier.width(144.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            CacheBudget.entries.forEachIndexed { index, budget ->
                                SettingsChoiceButton(
                                    label = "${budget.megabytes} MB",
                                    selected = preferences.cacheBudget == budget,
                                    onClick = {
                                        scope.launch {
                                            container.appPreferences.setCacheBudget(budget)
                                            container.musicRepository.applyArtworkBudget()
                                            refreshUsage()
                                        }
                                    },
                                    modifier = Modifier
                                        .width(104.dp)
                                        .focusProperties {
                                            up = screenOffFocuses.first()
                                            down = if (container.updateController.enabled) {
                                                updateFocus
                                            } else {
                                                FocusRequester.Cancel
                                            }
                                            left = cacheFocuses.getOrNull(index - 1)
                                                ?: FocusRequester.Cancel
                                            right = cacheFocuses.getOrNull(index + 1)
                                                ?: clearCacheFocus
                                        }
                                        .focusRequester(cacheFocuses[index]),
                                )
                            }
                        }
                        Text(
                            "当前 ${formatBytes(usage.totalBytes)}（图片 ${formatBytes(usage.artworkBytes)} / 资料 ${formatBytes(usage.indexBytes)}）",
                            color = FnColors.Muted,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    SettingsActionButton(
                        label = "清除图片和资料缓存",
                        onClick = {
                            scope.launch {
                                container.authenticatedActions.clearAllEvictableCaches()
                                refreshUsage()
                            }
                        },
                        modifier = Modifier
                            .width(166.dp)
                            .focusProperties {
                                up = screenOffFocuses.first()
                                down = if (container.updateController.enabled) {
                                    updateFocus
                                } else {
                                    FocusRequester.Cancel
                                }
                                left = cacheFocuses.last()
                                right = FocusRequester.Cancel
                            }
                            .focusRequester(clearCacheFocus),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("关于", fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .background(SettingsPanel, RoundedCornerShape(9.dp))
                    .border(0.75.dp, SettingsBorderColor, RoundedCornerShape(9.dp))
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.width(238.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_logo),
                        contentDescription = null,
                        modifier = Modifier.size(46.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("回声台", fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Android TV 飞牛音乐第三方客户端",
                            color = FnColors.Muted,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AboutDivider()
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AboutValue("版本", "${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）")
                    AboutValue("原作者", "Tag mig hånden (GPL-3.0)")
                    AboutValue("GitHub", "github.com/seeyouagain-laoda/fn-music-tv")
                }
                if (container.updateController.enabled) {
                    AboutDivider()
                    Column(
                        Modifier.width(175.dp).padding(start = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text("软件更新", color = FnColors.Muted, fontSize = 12.sp, lineHeight = 14.sp)
                        SettingsActionButton(
                            label = updateButtonLabel(updateState),
                            leading = "↓",
                            enabled = (updateState as? UpdateUiState.Checking)?.source != UpdateCheckSource.Manual,
                            onClick = container.updateController::checkManually,
                            modifier = Modifier
                                .width(128.dp)
                                .height(36.dp)
                                .focusProperties {
                                    up = clearCacheFocus
                                    down = FocusRequester.Cancel
                                    left = FocusRequester.Cancel
                                    right = FocusRequester.Cancel
                                }
                                .focusRequester(updateFocus),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    label: String,
    height: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(height),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = FnColors.Muted, fontSize = 12.sp, modifier = Modifier.width(144.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            content()
        }
    }
}

@Composable
private fun SettingsDivider() {
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(SettingsDividerColor))
}

@Composable
private fun AboutDivider() {
    Box(Modifier.width(0.5.dp).height(82.dp).background(SettingsDividerColor))
}

@Composable
private fun AboutValue(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = FnColors.Muted, fontSize = 12.sp, modifier = Modifier.width(63.dp))
        Text(
            value,
            modifier = Modifier.weight(1f),
            fontSize = 13.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    Button(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = ButtonDefaults.shape(shape, shape, shape, shape, shape),
        scale = ButtonDefaults.scale(focusedScale = 1.025f),
        colors = ButtonDefaults.colors(
            containerColor = if (selected) FnColors.EmeraldSoft else SettingsControl,
            contentColor = if (selected) FnColors.Emerald else FnColors.Text,
            focusedContainerColor = if (selected) FnColors.Emerald else FnColors.FocusFill,
            focusedContentColor = if (selected) FnColors.Background else FnColors.Text,
            pressedContainerColor = FnColors.EmeraldDeep,
            pressedContentColor = FnColors.Background,
        ),
        border = ButtonDefaults.border(
            border = Border(
                BorderStroke(if (selected) 1.5.dp else 0.75.dp, if (selected) FnColors.Emerald else Color(0xFF454B4D)),
                shape = shape,
            ),
            focusedBorder = Border(BorderStroke(1.5.dp, FnColors.Emerald), shape = shape),
            pressedBorder = Border(BorderStroke(1.5.dp, FnColors.Emerald), shape = shape),
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: String? = null,
) {
    val shape = RoundedCornerShape(19.dp)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(38.dp),
        shape = ButtonDefaults.shape(shape, shape, shape, shape, shape),
        scale = ButtonDefaults.scale(focusedScale = 1.025f),
        colors = ButtonDefaults.colors(
            containerColor = SettingsControl,
            contentColor = FnColors.Text,
            focusedContainerColor = FnColors.Emerald,
            focusedContentColor = FnColors.Background,
            pressedContainerColor = FnColors.EmeraldDeep,
            pressedContentColor = FnColors.Background,
            disabledContainerColor = Color(0xFF24282B),
            disabledContentColor = FnColors.Muted,
        ),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(0.75.dp, Color(0xFF454B4D)), shape = shape),
            focusedBorder = Border(BorderStroke(1.5.dp, FnColors.Emerald), shape = shape),
            pressedBorder = Border(BorderStroke(1.5.dp, FnColors.Emerald), shape = shape),
        ),
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (leading != null) Text(leading, fontSize = 16.sp, lineHeight = 16.sp)
                Text(label, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun SettingsCheckbox(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .width(176.dp)
            .height(38.dp)
            .onFocusChanged { focused = it.isFocused }
            .background(SettingsControl, RoundedCornerShape(8.dp))
            .border(
                if (focused) 1.5.dp else 0.75.dp,
                if (focused) FnColors.Emerald else Color(0xFF454B4D),
                RoundedCornerShape(8.dp),
            )
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
            .semantics { contentDescription = label }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Box(
            Modifier
                .size(18.dp)
                .background(if (selected) FnColors.Emerald else Color.Transparent, RoundedCornerShape(4.dp))
                .border(1.5.dp, if (selected) FnColors.Emerald else FnColors.Muted, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Text("✓", color = FnColors.Background, fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(label, fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private fun updateButtonLabel(state: UpdateUiState): String = when (state) {
    is UpdateUiState.Checking -> "正在检查…"
    is UpdateUiState.UpToDate -> "已是最新版本"
    is UpdateUiState.Error -> if (state.manifest == null) "检查失败，重试" else "检查更新"
    else -> "检查更新"
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    else -> "%.1f KB".format(bytes / 1024.0)
}
