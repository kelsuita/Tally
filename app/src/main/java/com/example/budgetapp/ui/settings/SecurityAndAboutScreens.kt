@file:OptIn(ExperimentalScrollBarApi::class)

package com.example.budgetapp.ui.settings

import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.budgetapp.BuildConfig
import com.example.budgetapp.MyApplication
import com.example.budgetapp.R
import com.example.budgetapp.ui.components.SecondaryTopBarIcon
import com.example.budgetapp.ui.components.TallyConfirmDialog
import com.example.budgetapp.ui.components.TallyDialog
import com.example.budgetapp.ui.components.TallyDialogActionButton
import com.example.budgetapp.ui.components.TallyDialogActionRow
import com.example.budgetapp.ui.components.TallyOverlayCard
import com.example.budgetapp.ui.components.TallyOverlayTextField
import com.example.budgetapp.ui.components.TallySecondaryScaffold
import com.example.budgetapp.ui.components.TallyTagChip
import com.example.budgetapp.ui.components.TallyTopAppBar
import com.example.budgetapp.ui.components.combineScrollPadding
import com.example.budgetapp.ui.components.isMiuixWideWindow
import com.example.budgetapp.ui.icons.TallyIcons
import com.example.budgetapp.ui.navigation.TallyRoute
import com.example.budgetapp.ui.theme.LocalBlurActive
import com.example.budgetapp.ui.theme.LocalGlassActive
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.LocalPageBackground
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import com.example.budgetapp.util.CurrencyUtils
import com.example.budgetapp.util.ThemeConfig
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 安全锁与通用显示偏好页面。
 */
@Composable
fun SecuritySettingsScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    onOpenCurrency: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg -> scope.launch { snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short) } }
    }

    val prefs = remember { context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE) }
    var hasPassword by remember { mutableStateOf(com.example.budgetapp.util.AppPassword.isEnabled(context)) }
    var biometricEnabled by remember { mutableStateOf(ThemeConfig.isBiometricEnabled(context)) }
    var singleLineRemark by remember { mutableStateOf(ThemeConfig.isSingleLineRemarkEnabled(context)) }
    var hideOvertime by remember { mutableStateOf(ThemeConfig.isHideOvertimeEnabled(context)) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val currentPinState = rememberTextFieldState()
    val pinState = rememberTextFieldState()
    val confirmPinState = rememberTextFieldState()
    var pinDialogWasEdit by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    TallySecondaryScaffold(
        title = "安全与通用",
        onBack = onBack,
        showBackButton = showBackButton,
        snackbarHostState = snackbarHostState,
        overlays = {
            TallyDialog(
                show = showPinDialog,
                title = if (pinDialogWasEdit) "修改应用锁密码" else "设置应用锁密码",
                onDismissRequest = { showPinDialog = false },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (pinDialogWasEdit) {
                        TallyOverlayTextField(
                            state = currentPinState,
                            label = "输入当前密码",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            outputTransformation = OutputTransformation {
                                if (length > 0) replace(0, length, "•".repeat(length))
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    TallyOverlayTextField(
                        state = pinState,
                        label = "输入新数字密码（至少 4 位）",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = OutputTransformation {
                            if (length > 0) replace(0, length, "•".repeat(length))
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    TallyOverlayTextField(
                        state = confirmPinState,
                        label = "再次确认新密码",
                        useLabelAsPlaceholder = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        outputTransformation = OutputTransformation {
                            if (length > 0) replace(0, length, "•".repeat(length))
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pinError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = pinError.orEmpty(),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.error,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    TallyDialogActionRow {
                        TallyDialogActionButton(
                            text = "取消",
                            onClick = { showPinDialog = false },
                            role = GlassDialogButtonRole.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        TallyDialogActionButton(
                            text = "保存",
                            onClick = {
                                if (pinDialogWasEdit) {
                                    if (!com.example.budgetapp.util.AppPassword.verify(context, currentPinState.text.toString())) {
                                        pinError = "当前密码不正确"
                                        return@TallyDialogActionButton
                                    }
                                }
                                val pwd = pinState.text.toString()
                                val confirm = confirmPinState.text.toString()
                                if (pwd.length < 4 || !pwd.all { it.isDigit() }) {
                                    pinError = "密码至少需要 4 位纯数字"
                                    return@TallyDialogActionButton
                                }
                                if (pwd != confirm) {
                                    pinError = "两次输入的密码不一致"
                                    return@TallyDialogActionButton
                                }
                                com.example.budgetapp.util.AppPassword.set(context, pwd)
                                MyApplication.isUnlocked = true
                                hasPassword = true
                                pinError = null
                                showPinDialog = false
                                notify("应用锁密码已保存")
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            TallyConfirmDialog(
                show = showClearConfirm,
                title = "清除应用锁密码",
                summary = "清除后打开应用将不再需要密码或生物识别验证。",
                confirmText = "清除",
                destructive = true,
                onDismiss = { showClearConfirm = false },
                onConfirm = {
                    com.example.budgetapp.util.AppPassword.clear(context)
                    MyApplication.isUnlocked = true
                    hasPassword = false
                    notify("已清除应用锁密码")
                },
            )
        },
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CardSection(title = "应用锁") {
                TallyOverlayCard(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    ArrowPreference(
                        title = if (hasPassword) "修改应用锁密码" else "设置应用锁密码",
                        modifier = Modifier.preferenceFlashTarget("应用锁密码"),
                        summary = if (hasPassword) "已启用密码保护（支持生物识别）" else "开启后进入应用需要验证密码或指纹",
                        onClick = {
                            pinDialogWasEdit = hasPassword
                            pinError = null
                            currentPinState.edit { replace(0, length, "") }
                            pinState.edit { replace(0, length, "") }
                            confirmPinState.edit { replace(0, length, "") }
                            showPinDialog = true
                        },
                    )
                    if (hasPassword) {
                        SwitchPreference(
                            title = "启用生物识别解锁",
                            summary = if (hasPassword) "解锁时优先使用指纹/面容验证" else "设置应用锁密码后可开启",
                            checked = biometricEnabled,
                            enabled = hasPassword,
                            onCheckedChange = {
                                biometricEnabled = it
                                ThemeConfig.setBiometricEnabled(context, it)
                                notify(if (it) "已开启生物识别解锁" else "已关闭生物识别解锁，仅使用密码")
                            },
                        )
                        ArrowPreference(
                            title = "关闭并清除密码",
                            modifier = Modifier.preferenceFlashTarget("关闭并清除密码"),
                            onClick = { showClearConfirm = true },
                        )
                    }
                }
            }

            CardSection(title = "显示偏好") {
                TallyOverlayCard(modifier = Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
                    SwitchPreference(
                        title = "账单备注单行显示",
                        modifier = Modifier.preferenceFlashTarget("账单备注单行显示"),
                        summary = "长备注超出部分使用省略号截断",
                        checked = singleLineRemark,
                        onCheckedChange = {
                            singleLineRemark = it
                            ThemeConfig.setSingleLineRemarkEnabled(context, it)
                        },
                    )
                    SwitchPreference(
                        title = "隐藏加班相关元素",
                        modifier = Modifier.preferenceFlashTarget("隐藏加班相关元素"),
                        checked = hideOvertime,
                        onCheckedChange = {
                            hideOvertime = it
                            ThemeConfig.setHideOvertimeEnabled(context, it)
                        },
                    )
                }
            }

            CardSection(title = "支持的币种") {
                TallyOverlayCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .preferenceFlashTarget("支持的币种"),
                    cornerRadius = AppCardRadius,
                ) {
                    ArrowPreference(
                        title = "货币单位设置",
                        summary = "选择默认货币、启用多币种与单币种模式",
                        onClick = onOpenCurrency,
                    )
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CurrencyUtils.CURRENCY_DISPLAY.forEach { display ->
                            TallyTagChip(text = display, selected = false)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Miuix 0.9.5 / 星愿 OS3 动态背景渐隐「关于柏芸记账」页面。
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    onNavigate: (TallyRoute) -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current
    val scheme = MiuixTheme.colorScheme
    val blurActive = LocalBlurActive.current
    val glassActive = LocalGlassActive.current
    val pageBackground = LocalPageBackground.current
    val isWide = isMiuixWideWindow()
    val scrollBehavior = MiuixScrollBehavior()
    val scrollState = rememberScrollState()
    val shaderSupported = remember { Build.VERSION.SDK_INT >= 33 && isRuntimeShaderSupported() }
    val backdrop = rememberLayerBackdrop(backgroundColor = pageBackground)
    val aboutBackdrop = if (shaderSupported && blurActive) {
        rememberLayerBackdrop(backgroundColor = pageBackground)
    } else null
    val effectiveBackdrop = if (blurActive) backdrop else null

    val headerHeight = remember { mutableIntStateOf(0) }
    val fadeDistance = headerHeight.intValue + with(density) { 126.dp.roundToPx() }
    fun fade(start: Float, end: Float): Float {
        if (fadeDistance <= 0) return 0f
        val progress = scrollState.value.toFloat() / fadeDistance
        return ((progress - start) / (end - start)).coerceIn(0f, 1f)
    }

    val titleAlpha by remember(density) {
        derivedStateOf {
            val start = with(density) { 144.dp.roundToPx() }
            val range = with(density) { 48.dp.roundToPx() }
            ((scrollState.value - start).toFloat() / range).coerceIn(0f, 1f)
        }
    }
    val underTopBar by remember {
        derivedStateOf {
            scrollState.canScrollBackward || scrollBehavior.state.overscrollOffset < -1f
        }
    }
    val gradientGone by remember(fadeDistance) {
        derivedStateOf { fadeDistance > 0 && scrollState.value >= fadeDistance }
    }

    val isDarkScheme = scheme.background.luminance() < 0.5f
    val titleBlend = remember(isDarkScheme) {
        if (isDarkScheme) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }
    val titleColors = BlurDefaults.blurColors(blendColors = titleBlend)
    val glassFill = if (isDarkScheme) {
        scheme.onSurfaceContainer.copy(alpha = 0x14 / 255f)
    } else {
        scheme.surfaceContainer.copy(alpha = 0x6B / 255f)
    }

    val licenses = remember {
        listOf(
            "Miuix Compose Multiplatform" to "Apache-2.0 · 0.9.5-rc06",
            "AndroidLiquidGlass / Backdrop" to "Apache-2.0 · Kyant0",
            "Jetpack Compose & AndroidX" to "Apache-2.0 · Google",
            "Room Persistence Library" to "Apache-2.0 · Google",
            "ONNX Runtime Android" to "MIT · Microsoft",
            "OkHttp & Gson & ZXing" to "Apache-2.0",
            "Apache POI" to "Apache-2.0",
            "Lunar Java" to "MIT · 6tail",
        )
    }

    CompositionLocalProvider(
        LocalPageBackdrop provides effectiveBackdrop,
        LocalSettingsScrollState provides scrollState,
    ) {
        Scaffold(
            containerColor = pageBackground,
            topBar = {
                TallyTopAppBar(
                    title = "关于柏芸记账",
                    expandable = false,
                    glass = glassActive,
                    blurEnabled = blurActive,
                    pageBackground = when {
                        !shaderSupported || blurActive -> pageBackground
                        gradientGone -> scheme.surface
                        else -> Color.Transparent
                    },
                    backdrop = effectiveBackdrop,
                    scrollBehavior = scrollBehavior,
                    isContentScrolled = underTopBar,
                    titleAlpha = { titleAlpha },
                    navigationIcon = {
                        if (showBackButton) {
                            SecondaryTopBarIcon(
                                icon = TallyIcons.Back,
                                contentDescription = "返回",
                                onClick = onBack,
                            )
                        }
                    },
                )
            },
        ) { innerPadding ->
            val dir = LocalLayoutDirection.current
            val basePadding = combineScrollPadding(innerPadding, extraBottom = 32.dp)
            val contentPadding = PaddingValues(
                start = basePadding.calculateStartPadding(dir),
                end = basePadding.calculateEndPadding(dir),
                top = basePadding.calculateTopPadding(),
                bottom = basePadding.calculateBottomPadding(),
            )
            val scrollAdapter = rememberScrollBarAdapter(scrollState)

            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (effectiveBackdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
                ) {
                    if (shaderSupported) {
                        AboutBackground(
                            dynamicBackground = true,
                            isDarkTheme = isDarkScheme,
                            isWide = isWide,
                            surface = pageBackground,
                            alpha = {
                                if (fadeDistance <= 0) 1f
                                else 1f - (scrollState.value.toFloat() / fadeDistance).coerceIn(0f, 1f)
                            },
                            modifier = if (aboutBackdrop != null) Modifier.layerBackdrop(aboutBackdrop) else Modifier,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (shaderSupported) Color.Transparent else pageBackground)
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .verticalScroll(scrollState, overscrollEffect = null)
                            .padding(contentPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // 顶部固定渐隐 Hero 区域（图标 -> 应用名 -> 版本号分层渐隐）
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer { translationY = scrollState.value.toFloat() }
                                .onSizeChanged { headerHeight.intValue = it.height }
                                .padding(top = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .graphicsLayer {
                                        val p = fade(0.35f, 0.50f)
                                        clip = true
                                        shape = RoundedCornerShape(24.dp)
                                        alpha = 1f - p
                                        scaleX = 1f - p * 0.05f
                                        scaleY = 1f - p * 0.05f
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_background),
                                    contentDescription = null,
                                    modifier = Modifier.requiredSize(132.dp),
                                )
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = null,
                                    modifier = Modifier.requiredSize(132.dp),
                                )
                            }
                            Text(
                                text = "柏芸记账",
                                modifier = Modifier
                                    .padding(top = 12.dp, bottom = 5.dp)
                                    .graphicsLayer {
                                        val p = fade(0.20f, 0.35f)
                                        alpha = 1f - p
                                        scaleX = 1f - p * 0.05f
                                        scaleY = 1f - p * 0.05f
                                    }
                                    .then(
                                        if (aboutBackdrop != null) {
                                            Modifier.textureBlur(
                                                backdrop = aboutBackdrop,
                                                shape = RoundedCornerShape(16.dp),
                                                blurRadius = 100f,
                                                colors = titleColors,
                                                contentBlendMode = BlendMode.DstIn,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ),
                                color = scheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 35.sp,
                            )
                            Text(
                                text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        val p = fade(0.05f, 0.20f)
                                        alpha = 1f - p
                                        scaleX = 1f - p * 0.05f
                                        scaleY = 1f - p * 0.05f
                                    },
                                color = scheme.onSurfaceVariantSummary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                            )
                        }

                        Spacer(Modifier.height(126.dp))

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = GlassCardDefaults.colors(color = glassFill),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "应用包名",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = scheme.onSurfaceVariantSummary,
                                    )
                                    Text(
                                        text = BuildConfig.APPLICATION_ID,
                                        style = MiuixTheme.textStyles.body1,
                                        color = scheme.onSurface,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        TallyTagChip(text = "Miuix 0.9.5-rc06", selected = true)
                                        TallyTagChip(text = "OS4 Glass", selected = false)
                                        TallyTagChip(text = "Liquid Glass", selected = false)
                                    }
                                }
                            }

                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = GlassCardDefaults.colors(color = glassFill),
                                pressFeedbackType = PressFeedbackType.Sink,
                                showIndication = true,
                                onClick = { uriHandler.openUri("https://github.com/kelsuita/Tally") },
                            ) {
                                ArrowPreference(
                                    title = "项目源码仓库",
                                    modifier = Modifier.preferenceFlashTarget("关于柏芸记账"),
                                    summary = "查看更新记录、提交反馈与开源协议",
                                    endActions = {
                                        Text(
                                            text = "GitHub",
                                            style = MiuixTheme.textStyles.body2,
                                            color = scheme.onSurfaceVariantActions,
                                        )
                                    },
                                    onClick = { uriHandler.openUri("https://github.com/kelsuita/Tally") },
                                )
                            }

                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = GlassCardDefaults.colors(color = glassFill),
                            ) {
                                ArrowPreference(
                                    title = "用户须知",
                                    summary = "功能说明、自动记账原理与权限清单",
                                    onClick = { onNavigate(TallyRoute.UserNotice) },
                                )
                                ArrowPreference(
                                    title = "隐私政策",
                                    summary = "本地数据、AI 与云同步的隐私说明",
                                    onClick = { onNavigate(TallyRoute.PrivacyPolicy) },
                                )
                                ArrowPreference(
                                    title = "AI 记账配置指南",
                                    summary = "模型接口配置步骤与常见问题",
                                    onClick = { onNavigate(TallyRoute.AiGuide) },
                                )
                                ArrowPreference(
                                    title = "新手引导",
                                    summary = "重新查看欢迎页与基础偏好设置",
                                    onClick = { onNavigate(TallyRoute.Onboarding) },
                                )
                                ArrowPreference(
                                    title = "赞赏支持",
                                    summary = "支持项目持续更新",
                                    onClick = { onNavigate(TallyRoute.Donate) },
                                )
                            }

                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = GlassCardDefaults.colors(color = glassFill),
                            ) {
                                licenses.forEach { (name, info) ->
                                    BasicComponent(
                                        title = name,
                                        summary = info,
                                    )
                                }
                            }
                        }
                    }

                    VerticalScrollBar(
                        adapter = scrollAdapter,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(),
                        trackPadding = basePadding,
                    )
                }
            }
        }
    }
}
