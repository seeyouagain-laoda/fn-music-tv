package com.fnmusic.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.fnmusic.tv.AppUiDependencies
import com.fnmusic.tv.R
import com.fnmusic.tv.core.data.repository.LoginDraft
import com.fnmusic.tv.core.data.repository.LoginHistoryEntry
import com.fnmusic.tv.core.data.repository.SessionState
import com.fnmusic.tv.core.data.server.ConnectionResolver
import com.fnmusic.tv.core.data.server.ServerUrlNormalizer
import com.fnmusic.tv.core.data.server.ServerUrlResult
import com.fnmusic.tv.core.model.AppError
import com.fnmusic.tv.core.model.AppException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun FnMusicApp(container: AppUiDependencies, onExitApplication: () -> Unit) {
    val session by container.sessionRepository.state.collectAsStateWithLifecycle()
    val playback by container.playbackController.state.collectAsStateWithLifecycle()
    val updateState by container.updateController.state.collectAsStateWithLifecycle()
    FnMusicTheme {
        Box(Modifier.fillMaxSize().background(FnColors.Background)) {
            when (val current = session) {
                SessionState.Loading -> BrandLoading()
                is SessionState.Recovering -> SessionRecoveryScreen(
                    state = current,
                    onRetry = container.authenticatedActions::retrySessionRestore,
                    onShowLogin = container.authenticatedActions::showLogin,
                )
                is SessionState.SignedOut -> {
                    LoginScreen(
                        savedServer = current.savedServer,
                        recentServers = current.recentServers,
                        loginHistory = current.loginHistory,
                        initialSelectedProfileId = current.selectedProfileId,
                        initialError = current.error,
                        onLogin = { server, https, user, password, remember, accessCode ->
                            container.sessionRepository.login(server, https, user, password, remember, accessCode)
                        },
                        onHistoryLogin = container.sessionRepository::loginWithHistory,
                        onHistoryDelete = container.sessionRepository::deleteLoginHistory,
                        onHistoryClear = container.sessionRepository::clearLoginHistory,
                        historyDraft = container.sessionRepository::loginDraft,
                    )
                }
                is SessionState.SignedIn -> {
                    AuthenticatedApp(container, current, playback, onExitApplication)
                }
            }
            UpdateDialogHost(updateState, container.updateController)
        }
    }
}

/** 登录与恢复页共享的深色翡翠微光氛围背景（纯 Canvas 绘制，零位图内存开销）。 */
@Composable
private fun EmeraldAmbientBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(FnColors.Emerald.copy(alpha = 0.13f), Color.Transparent),
                center = Offset(size.width * 0.16f, size.height * 0.18f),
                radius = size.minDimension * 0.68f,
            ),
            radius = size.minDimension * 0.68f,
            center = Offset(size.width * 0.16f, size.height * 0.18f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(FnColors.Teal.copy(alpha = 0.09f), Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.85f),
                radius = size.minDimension * 0.62f,
            ),
            radius = size.minDimension * 0.62f,
            center = Offset(size.width * 0.86f, size.height * 0.85f),
        )
    }
}

@Composable
private fun SessionRecoveryScreen(
    state: SessionState.Recovering,
    onRetry: suspend () -> Unit,
    onShowLogin: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val retryFocus = remember { FocusRequester() }
    val loginFocus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(FnColors.Background), contentAlignment = Alignment.Center) {
        EmeraldAmbientBackdrop()
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.88f)
                .background(FnColors.Surface, RoundedCornerShape(20.dp))
                .border(1.dp, FnColors.CardBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 32.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .background(FnColors.EmeraldSoft, RoundedCornerShape(14.dp))
                    .border(1.dp, FnColors.Emerald.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text("正在重新连接飞牛 NAS", color = FnColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Row(
                Modifier
                    .background(Color(0xFF10151A), RoundedCornerShape(999.dp))
                    .border(1.dp, FnColors.Divider, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).background(FnColors.Emerald, CircleShape))
                Text(state.server, color = FnColors.Text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                state.username?.takeIf(String::isNotBlank)?.let { username ->
                    Text("· $username", color = FnColors.Muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(
                "${errorMessage(state.error)} · 第 ${state.attempt} 次自动重试",
                color = FnColors.Warning,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LoginActionButton(
                    onClick = { scope.launch { onRetry() } },
                    primary = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                        .focusProperties { right = loginFocus }
                        .focusRequester(retryFocus),
                ) {
                    Text("立即重试", color = Color(0xFF07150D), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                LoginActionButton(
                    onClick = { scope.launch { onShowLogin() } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                        .focusProperties { left = retryFocus }
                        .focusRequester(loginFocus),
                ) {
                    Text("切换账号 / 地址", color = FnColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { retryFocus.requestFocus() } }
}

@Composable
private fun BrandLoading() {
    Box(Modifier.fillMaxSize().background(FnColors.Background), contentAlignment = Alignment.Center) {
        EmeraldAmbientBackdrop()
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(64.dp)
                    .background(FnColors.EmeraldSoft, RoundedCornerShape(18.dp))
                    .border(1.dp, FnColors.Emerald.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
            }
            Text("回声台", color = FnColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("正在连接飞牛音乐曲库…", color = FnColors.Muted, fontSize = 15.sp)
        }
    }
}

private enum class LoginFieldGlyph { Server, User, Shield, Lock }

@Composable
internal fun LoginScreen(
    savedServer: String,
    recentServers: List<String>,
    initialError: AppError?,
    onLogin: suspend (String, Boolean, String, CharArray, Boolean, CharArray) -> Unit,
    loginHistory: List<LoginHistoryEntry> = emptyList(),
    initialSelectedProfileId: String? = null,
    onHistoryLogin: suspend (String, CharArray?, Boolean) -> Unit = { _, accessCode, _ ->
        accessCode?.fill('\u0000')
    },
    onHistoryDelete: suspend (String) -> Unit = {},
    onHistoryClear: suspend () -> Unit = {},
    historyDraft: (String) -> LoginDraft? = { null },
) {
    val selectedDraft = remember(initialSelectedProfileId, loginHistory) {
        initialSelectedProfileId?.let(historyDraft)
    }
    val initialServer = remember(savedServer, selectedDraft) {
        selectedDraft?.let { ServerUrlNormalizer.editableInput(it.server, it.useHttps) }
            ?: ServerUrlNormalizer.editableInput(savedServer, false)
    }
    var server by remember(initialServer, selectedDraft?.profileId) { mutableStateOf(initialServer.address) }
    var username by remember(selectedDraft?.profileId) { mutableStateOf(selectedDraft?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var accessCode by remember(selectedDraft?.profileId) { mutableStateOf(selectedDraft?.accessCode.orEmpty()) }
    var rememberLogin by remember { mutableStateOf(true) }
    var https by remember(initialServer) { mutableStateOf(initialServer.useHttps) }
    var selectedProfileId by remember(initialSelectedProfileId) { mutableStateOf(initialSelectedProfileId) }
    var hasSavedPassword by remember(selectedDraft?.profileId) {
        mutableStateOf(selectedDraft?.hasSavedPassword == true)
    }
    var passwordVisible by remember { mutableStateOf(false) }
    var showServerHistory by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var loginAttempted by remember { mutableStateOf(false) }
    var error by remember(initialError) { mutableStateOf(initialError) }
    val scope = rememberCoroutineScope()

    val serverFocus = remember { FocusRequester() }
    val historyFocus = remember { FocusRequester() }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val visibilityFocus = remember { FocusRequester() }
    val accessCodeFocus = remember { FocusRequester() }
    val rememberFocus = remember { FocusRequester() }
    val httpsFocus = remember { FocusRequester() }
    val loginFocus = remember { FocusRequester() }

    val hasHistory = loginHistory.isNotEmpty() || recentServers.isNotEmpty()
    val fnIdInput = ConnectionResolver.isFnId(server)
    val normalizedResult = remember(server, https) { ServerUrlNormalizer.normalize(server, https) }
    val validServer = fnIdInput || normalizedResult is ServerUrlResult.Valid
    val resolvedEndpointPreview = remember(server, https, fnIdInput, normalizedResult) {
        when {
            server.isBlank() -> if (https) "等待输入 (默认 https://<地址>:5667 或 :443)" else "等待输入 (默认 http://<局域网IP>:5666)"
            fnIdInput -> "FNID 智能寻址 -> ${server.trim()}"
            normalizedResult is ServerUrlResult.Valid -> normalizedResult.server.origin.toString().trimEnd('/')
            else -> "地址格式待完善（示例 192.168.1.10:5666 或 fnOS:5667）"
        }
    }
    val canSubmit = !submitting && validServer && username.isNotBlank() &&
        (password.isNotBlank() || (hasSavedPassword && selectedProfileId != null))

    LaunchedEffect(Unit) {
        runCatching {
            if (savedServer.isBlank()) serverFocus.requestFocus() else usernameFocus.requestFocus()
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(FnColors.Background),
        contentAlignment = Alignment.Center,
    ) {
        EmeraldAmbientBackdrop()
        val wideLayout = maxWidth >= 760.dp

        Row(
            Modifier
                .widthIn(max = 980.dp)
                .fillMaxWidth(0.94f)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (wideLayout) {
                LoginGuideSidePanel(
                    https = https,
                    fnIdInput = fnIdInput,
                    validServer = validServer,
                    resolvedPreview = resolvedEndpointPreview,
                    onApplyTemplate = { presetAddress, presetHttps ->
                        server = presetAddress
                        https = presetHttps
                        selectedProfileId = null
                        hasSavedPassword = false
                        error = null
                        runCatching {
                            if (presetAddress.endsWith(".")) serverFocus.requestFocus() else usernameFocus.requestFocus()
                        }
                    },
                    modifier = Modifier.width(302.dp),
                )
            }

            Column(
                Modifier
                    .weight(1f)
                    .background(FnColors.Surface, RoundedCornerShape(20.dp))
                    .border(1.dp, FnColors.CardBorder, RoundedCornerShape(20.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .semantics { contentDescription = "登录表单" },
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 表单卡片标题栏
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!wideLayout) {
                            Image(
                                painter = painterResource(R.drawable.ic_logo),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Column {
                            Text("连接飞牛音乐", color = FnColors.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text(
                                resolvedEndpointPreview,
                                color = if (server.isNotBlank() && !validServer) FnColors.Coral else FnColors.Emerald,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Box(
                        Modifier
                            .background(
                                if (https || fnIdInput) FnColors.EmeraldSoft else Color(0xFF2B2416),
                                RoundedCornerShape(999.dp),
                            )
                            .border(
                                1.dp,
                                if (https || fnIdInput) FnColors.Emerald.copy(alpha = 0.45f) else FnColors.Warning.copy(alpha = 0.45f),
                                RoundedCornerShape(999.dp),
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            when {
                                fnIdInput -> "FNID 自动选路"
                                https -> "HTTPS 加密"
                                else -> "局域网 HTTP"
                            },
                            color = if (https || fnIdInput) FnColors.Emerald else FnColors.Warning,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                // 第一行：NAS 地址或 FNID + 历史记录按钮
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    TvTextField(
                        value = server,
                        onValueChange = {
                            server = it
                            Regex("^(https?)://", RegexOption.IGNORE_CASE).find(it.trim())
                                ?.groupValues?.get(1)
                                ?.let { scheme -> https = scheme.equals("https", ignoreCase = true) }
                            selectedProfileId = null
                            hasSavedPassword = false
                        },
                        label = "NAS 地址或 FNID",
                        placeholder = "如 192.168.1.10:5666 或 fnOS:5667",
                        glyph = LoginFieldGlyph.Server,
                        focusRequester = serverFocus,
                        modifier = Modifier.weight(1f),
                        downFocus = usernameFocus,
                        rightFocus = historyFocus.takeIf { hasHistory },
                        inputModifier = Modifier.focusRequester(serverFocus).focusProperties {
                            right = if (hasHistory) historyFocus else FocusRequester.Cancel
                            down = usernameFocus
                        },
                    )
                    LoginActionButton(
                        enabled = hasHistory,
                        onClick = { showServerHistory = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(46.dp)
                            .semantics { contentDescription = "历史" }
                            .focusProperties {
                                left = serverFocus
                                down = usernameFocus
                            }
                            .focusRequester(historyFocus),
                    ) {
                        HistoryIcon(enabled = hasHistory)
                    }
                }

                // 第二行：账号 + 安全码
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            selectedProfileId = null
                            hasSavedPassword = false
                        },
                        label = "账号",
                        placeholder = "飞牛登录用户名",
                        glyph = LoginFieldGlyph.User,
                        focusRequester = usernameFocus,
                        modifier = Modifier.weight(1f),
                        upFocus = serverFocus,
                        downFocus = passwordFocus,
                        rightFocus = accessCodeFocus,
                        inputModifier = Modifier.focusRequester(usernameFocus).focusProperties {
                            up = serverFocus
                            right = accessCodeFocus
                            down = passwordFocus
                        },
                    )
                    TvTextField(
                        value = accessCode,
                        onValueChange = { accessCode = it },
                        label = "安全码（未启用可留空）",
                        placeholder = "未设访问码请留空",
                        glyph = LoginFieldGlyph.Shield,
                        focusRequester = accessCodeFocus,
                        modifier = Modifier.weight(1f),
                        upFocus = serverFocus,
                        downFocus = passwordFocus,
                        leftFocus = usernameFocus,
                        inputModifier = Modifier.focusRequester(accessCodeFocus).focusProperties {
                            up = serverFocus
                            left = usernameFocus
                            down = passwordFocus
                        },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }

                // 第三行：密码 + 显隐切换
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    TvTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            hasSavedPassword = false
                        },
                        label = "密码",
                        placeholder = if (hasSavedPassword) "已保存密码（可直接登录）" else "输入飞牛账号密码",
                        glyph = LoginFieldGlyph.Lock,
                        focusRequester = passwordFocus,
                        modifier = Modifier.weight(1f),
                        upFocus = usernameFocus,
                        downFocus = rememberFocus,
                        rightFocus = visibilityFocus,
                        inputModifier = Modifier.focusRequester(passwordFocus).focusProperties {
                            up = usernameFocus
                            right = visibilityFocus
                            down = rememberFocus
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    )
                    LoginActionButton(
                        onClick = { passwordVisible = !passwordVisible },
                        shape = RoundedCornerShape(12.dp),
                        selected = passwordVisible,
                        modifier = Modifier.size(46.dp)
                            .semantics { contentDescription = "显示或隐藏密码" }
                            .focusProperties {
                                up = usernameFocus
                                left = passwordFocus
                                down = rememberFocus
                            }
                            .focusRequester(visibilityFocus),
                    ) {
                        VisibilityIcon(hidden = passwordVisible)
                    }
                }

                // 第四行：保持登录 & HTTPS 选项卡片
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LoginCheckbox(
                        label = "保持登录",
                        subtitle = "自动加密保存会话",
                        selected = rememberLogin,
                        modifier = Modifier.weight(1f)
                            .focusProperties {
                                up = passwordFocus
                                right = httpsFocus
                                down = httpsFocus
                            }
                            .focusRequester(rememberFocus),
                    ) { rememberLogin = !rememberLogin }
                    LoginCheckbox(
                        label = "HTTPS",
                        subtitle = if (https) "TLS 加密 (5667/443)" else "局域网明文 (5666)",
                        selected = https,
                        modifier = Modifier.weight(1f)
                            .focusProperties {
                                up = rememberFocus
                                left = rememberFocus
                                down = if (canSubmit) loginFocus else FocusRequester.Cancel
                            }
                            .focusRequester(httpsFocus),
                    ) {
                        https = !https
                        selectedProfileId = null
                        hasSavedPassword = false
                    }
                }

                // 状态或错误提示横幅
                val statusMessage = error?.let {
                    if (loginAttempted && it == AppError.Unauthenticated) "账号或密码错误，请核对后重试" else errorMessage(it)
                } ?: when {
                    fnIdInput -> "FNID 模式：将自动按局域网 -> 公网 -> 飞牛中继探测可用连接"
                    !https -> "局域网 HTTP 模式：免证书直连（默认端口 5666），适合家庭内网快速接入"
                    else -> "HTTPS 加密模式：飞牛自签证书请填 fnOS:5667（需导入 CA），反代域名直接填域名"
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            if (error != null) FnColors.Coral.copy(alpha = 0.14f) else Color(0xFF10151A),
                            RoundedCornerShape(10.dp),
                        )
                        .border(
                            1.dp,
                            if (error != null) FnColors.Coral.copy(alpha = 0.45f) else FnColors.Divider,
                            RoundedCornerShape(10.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(
                        statusMessage,
                        color = if (error != null) FnColors.Coral else FnColors.Muted,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // 主登录按钮
                LoginActionButton(
                    enabled = canSubmit,
                    primary = true,
                    shape = RoundedCornerShape(13.dp),
                    onClick = {
                        if (submitting) return@LoginActionButton
                        submitting = true
                        loginAttempted = true
                        error = null
                        val submittedPassword = password.toCharArray()
                        val submittedAccessCode = accessCode.toCharArray()
                        val savedProfileId = selectedProfileId.takeIf { hasSavedPassword && password.isBlank() }
                        password = ""
                        accessCode = ""
                        scope.launch {
                            runCatching {
                                if (savedProfileId != null) {
                                    submittedPassword.fill('\u0000')
                                    onHistoryLogin(savedProfileId, submittedAccessCode, rememberLogin)
                                } else {
                                    onLogin(server, https, username, submittedPassword, rememberLogin, submittedAccessCode)
                                }
                            }
                                .onFailure { error = (it as? AppException)?.error ?: AppError.Unknown() }
                            submitting = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                        .semantics { contentDescription = "登录" }
                        .focusProperties { up = httpsFocus }
                        .focusRequester(loginFocus),
                ) {
                    Text(
                        if (submitting) "正在验证并连接 NAS…" else "连接并登录",
                        modifier = Modifier.fillMaxWidth(),
                        color = if (canSubmit) Color(0xFF07150D) else FnColors.Muted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    if (showServerHistory) {
        val profileIds = loginHistory.map(LoginHistoryEntry::id)
        val profileRowFocus = remember(profileIds) { List(loginHistory.size) { FocusRequester() } }
        val profileDeleteFocus = remember(profileIds) { List(loginHistory.size) { FocusRequester() } }
        val legacyRowFocus = remember(recentServers) { List(recentServers.size) { FocusRequester() } }
        val clearHistoryFocus = remember { FocusRequester() }
        val firstHistoryFocus = profileRowFocus.firstOrNull() ?: legacyRowFocus.firstOrNull()
        Dialog(onDismissRequest = { showServerHistory = false }) {
            Column(
                Modifier
                    .width(560.dp)
                    .background(FnColors.Surface, RoundedCornerShape(18.dp))
                    .border(1.dp, FnColors.CardBorder, RoundedCornerShape(18.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("已保存的登录历史", color = FnColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "点击账号即刻重连",
                        color = FnColors.Muted,
                        fontSize = 12.sp,
                    )
                }
                loginHistory.forEachIndexed { index, entry ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LoginActionButton(
                            onClick = {
                                val draft = historyDraft(entry.id) ?: return@LoginActionButton
                                server = draft.server
                                https = draft.useHttps
                                username = draft.username
                                accessCode = draft.accessCode
                                password = ""
                                selectedProfileId = draft.profileId
                                hasSavedPassword = draft.hasSavedPassword
                                showServerHistory = false
                                submitting = true
                                loginAttempted = true
                                error = null
                                scope.launch {
                                    runCatching {
                                        onHistoryLogin(
                                            draft.profileId,
                                            draft.accessCode.toCharArray(),
                                            rememberLogin,
                                        )
                                    }.onFailure {
                                        error = (it as? AppException)?.error ?: AppError.Unknown()
                                    }
                                    submitting = false
                                }
                            },
                            modifier = Modifier.weight(1f).height(62.dp)
                                .semantics { contentDescription = "登录历史：${entry.username}" }
                                .focusProperties {
                                    right = profileDeleteFocus[index]
                                    up = profileRowFocus.getOrNull(index - 1) ?: FocusRequester.Cancel
                                    down = profileRowFocus.getOrNull(index + 1) ?: clearHistoryFocus
                                }
                                .focusRequester(profileRowFocus[index]),
                            shape = RoundedCornerShape(12.dp),
                            selected = entry.id == selectedProfileId,
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                                Text(
                                    entry.username,
                                    color = FnColors.Text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${entry.server} (${if (entry.useHttps) "HTTPS" else "HTTP"})",
                                    color = FnColors.Muted,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        LoginActionButton(
                            onClick = { scope.launch { onHistoryDelete(entry.id) } },
                            modifier = Modifier.size(62.dp)
                                .semantics { contentDescription = "删除历史：${entry.username}" }
                                .focusProperties {
                                    left = profileRowFocus[index]
                                    up = profileDeleteFocus.getOrNull(index - 1) ?: FocusRequester.Cancel
                                    down = profileDeleteFocus.getOrNull(index + 1) ?: clearHistoryFocus
                                }
                                .focusRequester(profileDeleteFocus[index]),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            DeleteHistoryIcon()
                        }
                    }
                }
                if (loginHistory.isEmpty()) {
                    recentServers.forEachIndexed { index, recent ->
                        val editable = ServerUrlNormalizer.editableInput(recent, https)
                        LoginActionButton(
                            onClick = {
                                server = editable.address
                                https = editable.useHttps
                                selectedProfileId = null
                                hasSavedPassword = false
                                showServerHistory = false
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                                .focusProperties {
                                    up = legacyRowFocus.getOrNull(index - 1) ?: FocusRequester.Cancel
                                    down = legacyRowFocus.getOrNull(index + 1) ?: clearHistoryFocus
                                }
                                .focusRequester(legacyRowFocus[index]),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(editable.address, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                LoginActionButton(
                    onClick = {
                        scope.launch {
                            onHistoryClear()
                            showServerHistory = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                        .focusProperties {
                            up = profileRowFocus.lastOrNull()
                                ?: legacyRowFocus.lastOrNull()
                                ?: FocusRequester.Cancel
                        }
                        .focusRequester(clearHistoryFocus),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("清除所有历史记录", color = FnColors.Coral, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        LaunchedEffect(firstHistoryFocus) { firstHistoryFocus?.requestFocus() }
    }
}

/** 宽屏左侧品牌与局域网接入向导面板（快捷模板胶囊设为不可抢占遥控器焦点，纯触屏一键填入）。 */
@Composable
private fun LoginGuideSidePanel(
    https: Boolean,
    fnIdInput: Boolean,
    validServer: Boolean,
    resolvedPreview: String,
    onApplyTemplate: (address: String, useHttps: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .background(Color(0xFF12171C), RoundedCornerShape(20.dp))
            .border(1.dp, FnColors.CardBorder, RoundedCornerShape(20.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(48.dp)
                    .background(FnColors.EmeraldSoft, RoundedCornerShape(14.dp))
                    .border(1.dp, FnColors.Emerald.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_logo),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp),
                )
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("回声台", color = FnColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "触屏增强版",
                        color = FnColors.Emerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(FnColors.EmeraldSoft, RoundedCornerShape(999.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                Text("飞牛 fnOS 音乐第三方客户端", color = FnColors.Muted, fontSize = 12.sp)
            }
        }

        // 接入方式说明卡
        Column(
            Modifier
                .fillMaxWidth()
                .background(FnColors.Surface, RoundedCornerShape(14.dp))
                .border(1.dp, FnColors.Divider, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("局域网 / 远程填写指南", color = FnColors.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            GuideBullet("局域网免证书", "填 IP:5666 并取消勾选 HTTPS")
            GuideBullet("飞牛自签 HTTPS", "填 fnOS:5667 并勾选 HTTPS")
            GuideBullet("反代域名 / 外网", "填 https://音乐域名 并勾选 HTTPS")
        }

        // 触屏一键快捷模板
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("触屏快捷填入模板", color = FnColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTemplateChip(
                    label = "192.168.x:5666",
                    active = !https && !fnIdInput,
                    onClick = { onApplyTemplate("192.168.", false) },
                    modifier = Modifier.weight(1f),
                )
                QuickTemplateChip(
                    label = "fnOS:5667",
                    active = https && resolvedPreview.contains("fnOS:5667", ignoreCase = true),
                    onClick = { onApplyTemplate("fnOS:5667", true) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 当前解析状态预览
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF0E1317), RoundedCornerShape(12.dp))
                .border(
                    1.dp,
                    if (validServer) FnColors.Emerald.copy(alpha = 0.32f) else FnColors.Divider,
                    RoundedCornerShape(12.dp),
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text("目标连接端点", color = FnColors.Muted, fontSize = 10.sp)
            Text(
                resolvedPreview,
                color = if (validServer) FnColors.Emerald else FnColors.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GuideBullet(title: String, detail: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(
            Modifier
                .padding(top = 5.dp)
                .size(5.dp)
                .background(FnColors.Emerald, CircleShape),
        )
        Column {
            Text(title, color = FnColors.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = FnColors.Muted, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun QuickTemplateChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .height(34.dp)
            .clip(shape)
            .background(if (active) FnColors.EmeraldSoft else FnColors.SurfaceElevated)
            .border(
                1.dp,
                if (active) FnColors.Emerald.copy(alpha = 0.55f) else FnColors.CardBorder,
                shape,
            )
            .focusProperties { canFocus = false }
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (active) FnColors.Emerald else FnColors.Text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun FieldLeadingGlyph(glyph: LoginFieldGlyph, tint: Color) {
    Canvas(Modifier.size(17.dp)) {
        val stroke = 1.6.dp.toPx()
        when (glyph) {
            LoginFieldGlyph.Server -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(size.width * 0.12f, size.height * 0.14f),
                    size = Size(size.width * 0.76f, size.height * 0.30f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(stroke),
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(size.width * 0.12f, size.height * 0.56f),
                    size = Size(size.width * 0.76f, size.height * 0.30f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(stroke),
                )
                drawCircle(tint, radius = 1.5.dp.toPx(), center = Offset(size.width * 0.28f, size.height * 0.29f))
                drawCircle(tint, radius = 1.5.dp.toPx(), center = Offset(size.width * 0.28f, size.height * 0.71f))
            }
            LoginFieldGlyph.User -> {
                drawCircle(
                    color = tint,
                    radius = size.minDimension * 0.21f,
                    center = Offset(size.width * 0.5f, size.height * 0.32f),
                    style = Stroke(stroke),
                )
                drawArc(
                    color = tint,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.16f, size.height * 0.52f),
                    size = Size(size.width * 0.68f, size.height * 0.56f),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            LoginFieldGlyph.Shield -> {
                val p = Path().apply {
                    moveTo(size.width * 0.50f, size.height * 0.10f)
                    lineTo(size.width * 0.84f, size.height * 0.24f)
                    lineTo(size.width * 0.84f, size.height * 0.54f)
                    cubicTo(
                        size.width * 0.84f, size.height * 0.74f,
                        size.width * 0.66f, size.height * 0.86f,
                        size.width * 0.50f, size.height * 0.92f,
                    )
                    cubicTo(
                        size.width * 0.34f, size.height * 0.86f,
                        size.width * 0.16f, size.height * 0.74f,
                        size.width * 0.16f, size.height * 0.54f,
                    )
                    lineTo(size.width * 0.16f, size.height * 0.24f)
                    close()
                }
                drawPath(p, tint, style = Stroke(stroke))
            }
            LoginFieldGlyph.Lock -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(size.width * 0.18f, size.height * 0.44f),
                    size = Size(size.width * 0.64f, size.height * 0.44f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = Stroke(stroke),
                )
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(size.width * 0.29f, size.height * 0.14f),
                    size = Size(size.width * 0.42f, size.height * 0.52f),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
private fun HistoryIcon(enabled: Boolean) {
    Canvas(Modifier.size(21.dp)) {
        val iconColor = if (enabled) FnColors.Text else FnColors.Muted.copy(alpha = 0.45f)
        val stroke = 1.9.dp.toPx()
        val center = this.center
        val radius = size.minDimension * 0.34f
        drawArc(
            color = iconColor,
            startAngle = 35f,
            sweepAngle = 285f,
            useCenter = false,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        drawLine(
            color = iconColor,
            start = Offset(center.x - radius, center.y - radius * 0.2f),
            end = Offset(center.x - radius * 1.05f, center.y - radius * 0.9f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = iconColor,
            start = center,
            end = Offset(center.x, center.y - radius * 0.58f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = iconColor,
            start = center,
            end = Offset(center.x + radius * 0.48f, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun DeleteHistoryIcon() {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 2.1.dp.toPx()
        drawLine(
            FnColors.Coral,
            start = Offset(size.width * 0.24f, size.height * 0.24f),
            end = Offset(size.width * 0.76f, size.height * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            FnColors.Coral,
            start = Offset(size.width * 0.76f, size.height * 0.24f),
            end = Offset(size.width * 0.24f, size.height * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun VisibilityIcon(hidden: Boolean) {
    Canvas(Modifier.size(21.dp)) {
        val stroke = 1.8.dp.toPx()
        val tint = if (hidden) FnColors.Emerald else FnColors.Text
        val eye = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.5f)
            cubicTo(
                size.width * 0.27f, size.height * 0.18f,
                size.width * 0.73f, size.height * 0.18f,
                size.width * 0.92f, size.height * 0.5f,
            )
            cubicTo(
                size.width * 0.73f, size.height * 0.82f,
                size.width * 0.27f, size.height * 0.82f,
                size.width * 0.08f, size.height * 0.5f,
            )
        }
        drawPath(eye, tint, style = Stroke(stroke, cap = StrokeCap.Round))
        drawCircle(tint, radius = size.minDimension * 0.12f, center = center, style = Stroke(stroke))
        if (!hidden) {
            drawLine(
                color = FnColors.Muted,
                start = Offset(size.width * 0.16f, size.height * 0.16f),
                end = Offset(size.width * 0.84f, size.height * 0.84f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun TvTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    glyph: LoginFieldGlyph = LoginFieldGlyph.Server,
    focusRequester: FocusRequester? = null,
    inputModifier: Modifier = Modifier,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    upFocus: FocusRequester? = null,
    downFocus: FocusRequester? = null,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var imeWasVisible by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible = WindowInsets.isImeVisible
    val fieldShape = RoundedCornerShape(12.dp)

    LaunchedEffect(editing) {
        if (editing) {
            delay(120)
            keyboard?.show()
        }
    }
    LaunchedEffect(editing, imeVisible) {
        when {
            !editing -> imeWasVisible = false
            imeVisible -> imeWasVisible = true
            imeWasVisible -> {
                editing = false
                imeWasVisible = false
            }
        }
    }
    BackHandler(enabled = focused && editing) {
        editing = false
        imeWasVisible = false
        keyboard?.hide()
    }

    fun finishEditing(target: FocusRequester?) {
        editing = false
        imeWasVisible = false
        keyboard?.hide()
        target?.requestFocus()
    }

    Column(
        modifier.onPreviewKeyEvent { event ->
            if (editing) {
                val target = when (event.key) {
                    Key.DirectionUp -> upFocus
                    Key.DirectionDown -> downFocus
                    Key.DirectionLeft -> leftFocus
                    Key.DirectionRight -> rightFocus
                    else -> null
                }
                if (!imeVisible && event.type == KeyEventType.KeyDown && target != null) {
                    finishEditing(target)
                    return@onPreviewKeyEvent true
                }
                return@onPreviewKeyEvent false
            }
            if (event.key == Key.Enter || event.key == Key.DirectionCenter) {
                if (event.type == KeyEventType.KeyDown) editing = true
                return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val target = when (event.key) {
                Key.DirectionUp -> upFocus
                Key.DirectionDown -> downFocus
                Key.DirectionLeft -> leftFocus
                Key.DirectionRight -> rightFocus
                else -> null
            }
            when {
                target != null -> {
                    target.requestFocus()
                    true
                }
                else -> false
            }
        },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            label,
            color = if (focused) FnColors.Emerald else FnColors.Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = inputModifier
                .fillMaxWidth()
                .height(46.dp)
                .semantics { contentDescription = label }
                .onFocusChanged {
                    focused = it.isFocused
                    if (!it.isFocused) {
                        editing = false
                        imeWasVisible = false
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                            focusRequester?.let { runCatching { it.requestFocus() } }
                            editing = true
                        }
                    }
                }
                .background(
                    if (focused) Color(0xFF111C18) else Color(0xFF0F1419),
                    fieldShape,
                )
                .border(
                    width = if (focused) 1.6.dp else 1.dp,
                    color = if (focused) FnColors.Emerald else Color(0xFF28323C),
                    shape = fieldShape,
                ),
            readOnly = !editing,
            textStyle = TextStyle(color = FnColors.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            cursorBrush = SolidColor(FnColors.Emerald),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = if (downFocus == null) ImeAction.Done else ImeAction.Next),
            keyboardActions = KeyboardActions(
                onNext = { finishEditing(downFocus) },
                onDone = { finishEditing(null) },
            ),
            visualTransformation = visualTransformation,
            decorationBox = { innerTextField ->
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FieldLeadingGlyph(
                        glyph = glyph,
                        tint = if (focused) FnColors.Emerald else FnColors.Muted,
                    )
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                color = FnColors.Muted.copy(alpha = 0.62f),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                }
            },
        )
    }
}

@Composable
private fun LoginCheckbox(
    label: String,
    subtitle: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .height(48.dp)
            .onFocusChanged { focused = it.isFocused }
            .background(
                when {
                    focused -> Color(0xFF14241D)
                    selected -> FnColors.EmeraldSoft.copy(alpha = 0.62f)
                    else -> Color(0xFF10151A)
                },
                shape,
            )
            .border(
                width = if (focused) 1.6.dp else 1.dp,
                color = when {
                    focused -> FnColors.Emerald
                    selected -> FnColors.Emerald.copy(alpha = 0.42f)
                    else -> Color(0xFF28323C)
                },
                shape = shape,
            )
            .focusable()
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = { onClick() },
            )
            .semantics { contentDescription = label }
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(20.dp)
                .background(if (selected) FnColors.Emerald else Color.Transparent, RoundedCornerShape(6.dp))
                .border(
                    1.5.dp,
                    if (selected) FnColors.Emerald else FnColors.Muted,
                    RoundedCornerShape(6.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Text("✓", color = Color(0xFF07150D), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(verticalArrangement = Arrangement.Center) {
            Text(label, color = FnColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = FnColors.Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LoginActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    shape: Shape = RoundedCornerShape(12.dp),
    selected: Boolean = false,
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var centerKeyDown by remember { mutableStateOf(false) }
    val backgroundColor = when {
        !enabled -> Color(0xFF171C22)
        primary && focused -> FnColors.EmeraldDeep
        primary -> FnColors.Emerald
        focused -> FnColors.EmeraldSoft
        selected -> FnColors.EmeraldSoft
        else -> FnColors.SurfaceElevated
    }
    val borderColor = when {
        !enabled -> Color(0xFF222A33)
        focused -> if (primary) FnColors.Text else FnColors.Emerald
        primary -> FnColors.Emerald
        selected -> FnColors.Emerald.copy(alpha = 0.55f)
        else -> Color(0xFF2C3640)
    }
    Box(
        modifier
            .clip(shape)
            .onFocusChanged {
                focused = it.isFocused
                if (!it.isFocused) centerKeyDown = false
            }
            .background(backgroundColor, shape)
            .border(
                width = if (focused) 1.8.dp else 1.dp,
                color = borderColor,
                shape = shape,
            )
            .onPreviewKeyEvent { event ->
                if (!enabled || (event.key != Key.Enter && event.key != Key.DirectionCenter)) {
                    return@onPreviewKeyEvent false
                }
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        centerKeyDown = true
                        true
                    }
                    KeyEventType.KeyUp -> {
                        if (centerKeyDown) onClick()
                        centerKeyDown = false
                        true
                    }
                    else -> false
                }
            }
            .focusable(enabled)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun errorMessage(error: AppError): String = when (error) {
    AppError.Unauthenticated -> "登录已失效，请重新登录"
    AppError.AccountDisabled -> "账号已被禁用"
    AppError.AccessCodeRequired -> "此飞牛 NAS 已启用访问安全码，请填写安全码"
    AppError.InvalidAccessCode -> "安全码错误，请核对飞牛外网访问码设置"
    AppError.NetworkUnavailable -> "无法连接 NAS，请检查地址、端口及证书信任状态"
    AppError.NotFound -> "飞牛音乐服务接口不可用，请确认已在 NAS 启动飞牛音乐"
    AppError.FnIdUnavailable -> "FNID 暂不可用，请改填局域网 IP:端口 或域名"
    else -> "连接失败，请重试"
}
