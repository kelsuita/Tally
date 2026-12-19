package com.kelsuita.tally.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.tally.ui.appearance.LIQUID_BLUR_DEFAULT
import com.kelsuita.tally.ui.appearance.LIQUID_BLUR_MAX
import com.kelsuita.tally.ui.appearance.LIQUID_BLUR_MIN
import com.kelsuita.tally.ui.appearance.UI_SCALE_DEFAULT
import com.kelsuita.tally.ui.appearance.UI_SCALE_MAX
import com.kelsuita.tally.ui.appearance.UI_SCALE_MIN
import com.kelsuita.tally.ui.appearance.normalizeLiquidBlur
import com.kelsuita.tally.ui.appearance.normalizeUiScale
import com.kelsuita.tally.ui.components.TallyDialog
import com.kelsuita.tally.ui.components.TallyDialogActionButton
import com.kelsuita.tally.ui.components.TallyDialogActionRow
import com.kelsuita.tally.ui.components.TallyOverlayCard
import com.kelsuita.tally.ui.components.TallyOverlayDropdownPreference
import com.kelsuita.tally.ui.components.TallyOverlayTextField
import com.kelsuita.tally.ui.theme.LocalGlassActive
import com.kelsuita.tally.ui.theme.LocalPageBackdrop
import com.kelsuita.tally.ui.theme.LocalStockPalette
import com.kelsuita.tally.ui.theme.primaryTextButtonColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** 对齐星愿（Starwish）与 Miuix 0.9.5 GlassCard 的统一卡片圆角。 */
val AppCardRadius = 20.dp

/** 将 SmallTitle 与其后的 Card 放入同一布局节点，保持组内紧凑、组间 12.dp 呼吸感。 */
@Composable
fun CardSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier) {
        SmallTitle(text = title)
        content()
    }
}

/** 星愿设置首页默认色板（非 Monet 模式下彩色圆角图标块）。 */
internal object SettingsAccents {
    val Blue = Color(0xFF3482FF)
    val Green = Color(0xFF1DCD3A)
    val Purple = Color(0xFF7767F9)
    val Red = Color(0xFFFA382E)
    val Orange = Color(0xFFFF8A00)
    val Gray = Color(0xFF8C9DB0)
}

@Stable
internal class SettingsAccentResolver(
    private val unifiedAccent: Boolean,
    private val primary: Color,
    private val onPrimary: Color,
) {
    fun background(accent: Color): Color = if (unifiedAccent) primary else accent
    fun foreground(): Color = if (unifiedAccent) onPrimary else Color.White
}

@Composable
internal fun rememberSettingsAccentResolver(): SettingsAccentResolver {
    val unified = !LocalStockPalette.current
    val scheme = MiuixTheme.colorScheme
    return remember(unified, scheme.primary, scheme.onPrimary) {
        SettingsAccentResolver(
            unifiedAccent = unified,
            primary = scheme.primary,
            onPrimary = scheme.onPrimary,
        )
    }
}

/** 28dp squircle 彩色图标块，内部 18dp 矢量图标。 */
@Composable
internal fun SettingsEntryIcon(
    accent: Color,
    icon: ImageVector,
) {
    val resolver = rememberSettingsAccentResolver()
    Box(
        modifier = Modifier
            .size(28.dp)
            .squircleSurface(color = resolver.background(accent), cornerRadius = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = resolver.foreground(),
        )
    }
}

/** 对齐星愿 SettingsEntryRow：简洁单行目录项，支持右侧简短状态值与分屏选中态。 */
@Composable
internal fun SettingsEntryRow(
    title: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    endText: String? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = title,
        modifier = modifier,
        summary = summary,
        startAction = {
            Box(Modifier.padding(end = 4.dp)) {
                icon()
            }
        },
        endActions = {
            if (!endText.isNullOrEmpty()) {
                Text(
                    text = endText,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        holdDownState = selected,
        onClick = onClick,
    )
}

/** 搜索跳转高亮总线（对齐星愿 PreferenceFlash）。 */
object PreferenceFlash {
    var targetKey by mutableStateOf<String?>(null)
    var nonce by mutableIntStateOf(0)

    fun trigger(key: String) {
        targetKey = key
        nonce++
    }

    fun consumeIfMatching(key: String): Boolean {
        if (targetKey != key) return false
        targetKey = null
        return true
    }
}

val LocalSettingsScrollState = compositionLocalOf<ScrollState?> { null }
val LocalSettingsViewportTop = compositionLocalOf { 0f }
val LocalSettingsViewportHeight = compositionLocalOf { 0f }

/** 标记设置项为搜索跳转闪烁高亮目标：等待转场稳定后自动滚入视口并闪烁主题色。 */
fun Modifier.preferenceFlashTarget(key: String): Modifier = composed {
    val scrollState = LocalSettingsScrollState.current
    val viewportTop = LocalSettingsViewportTop.current
    val viewportHeight = LocalSettingsViewportHeight.current
    var nodeTopY by remember { mutableFloatStateOf(Float.NaN) }
    var nodeHeightPx by remember { mutableFloatStateOf(0f) }
    val flashAlpha = remember { Animatable(0f) }
    val highlightColor = MiuixTheme.colorScheme.primary

    LaunchedEffect(PreferenceFlash.targetKey, PreferenceFlash.nonce, key) {
        if (PreferenceFlash.targetKey != key) return@LaunchedEffect
        delay(180)
        if (!PreferenceFlash.consumeIfMatching(key)) return@LaunchedEffect
        if (scrollState != null && viewportHeight > 0f && !nodeTopY.isNaN()) {
            val desiredWindowTop = viewportTop + viewportHeight * 0.28f
            val delta = nodeTopY - desiredWindowTop
            if (abs(delta) > maxOf(nodeHeightPx * 0.25f, 12f)) {
                val next = (scrollState.value + delta.roundToInt()).coerceIn(0, scrollState.maxValue)
                scrollState.animateScrollTo(next)
            }
        }
        flashAlpha.snapTo(0f)
        flashAlpha.animateTo(0.22f, animationSpec = tween(150))
        flashAlpha.animateTo(0.04f, animationSpec = tween(180))
        flashAlpha.animateTo(0.18f, animationSpec = tween(150))
        flashAlpha.animateTo(0f, animationSpec = tween(320))
    }

    onGloballyPositioned { coordinates ->
        nodeTopY = coordinates.positionInWindow().y
        nodeHeightPx = coordinates.size.height.toFloat()
    }.drawWithContent {
        drawContent()
        val alpha = flashAlpha.value
        if (alpha > 0.001f) {
            drawRect(highlightColor.copy(alpha = alpha))
        }
    }
}

/** 统一设置下拉项：在 OS4 Glass 且有 Backdrop 时使用 GlassDropdownPreference，否则使用 OverlayDropdownPreference。 */
@Composable
fun SettingsDropdownRow(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val glassActive = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glassActive && backdrop != null) {
        GlassDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            backdrop = backdrop,
            modifier = modifier,
            summary = summary,
            enabled = enabled,
        )
    } else {
        TallyOverlayDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = modifier,
            summary = summary,
            enabled = enabled,
        )
    }
}

/** 浅色/深色双卡可视化主题选择器（移植自星愿 ThemeModePicker）。 */
@Composable
fun ThemeModePicker(
    dark: Boolean,
    followSystem: Boolean,
    wide: Boolean,
    onSelectMode: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ThemeModePreview(
                title = "浅色模式",
                dark = false,
                wide = wide,
                isSelected = !dark,
                onClick = { onSelectMode(1) },
                modifier = Modifier.weight(1f),
            )
            ThemeModePreview(
                title = "深色模式",
                dark = true,
                wide = wide,
                isSelected = dark,
                onClick = { onSelectMode(2) },
                modifier = Modifier.weight(1f),
            )
        }
        TallyOverlayCard(Modifier.fillMaxWidth(), cornerRadius = AppCardRadius) {
            SwitchPreference(
                title = "跟随系统",
                modifier = Modifier.preferenceFlashTarget("跟随系统"),
                checked = followSystem,
                onCheckedChange = { follow -> onSelectMode(if (follow) 0 else if (dark) 2 else 1) },
            )
        }
    }
}

@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    wide: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "ThemeModePreviewBorder",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isSelected) colors.primary else colors.onSurfaceSecondary,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "ThemeModePreviewTitle",
    )
    TallyOverlayCard(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            selected = isSelected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onClick,
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .squircleBorder(3.dp, borderColor, 26.dp)
                .padding(6.dp)
                .aspectRatio(if (wide) 2f else 1f)
                .squircleClip(20.dp),
        ) {
            drawRect(ThemePreviewGradient)
            val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
            val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0x99285ABC)
            val illustrationWidth = size.width * if (wide) 0.7f else 1f
            val start = (size.width - illustrationWidth) / 2f
            val unitX = illustrationWidth / 680f
            val unitY = size.height / 680f
            val cornerUnit = minOf(unitX, unitY)
            val lineX = start + 112f * unitX
            for (row in 0..1) {
                val top = (148f + 208f * row) * unitY
                drawRoundRect(
                    panelColor,
                    Offset(start + 48f * unitX, top),
                    Size(584f * unitX, 176f * unitY),
                    CornerRadius(44f * cornerUnit),
                )
                drawRoundRect(
                    lineColor,
                    Offset(lineX, top + 52f * unitY),
                    Size(460f * unitX, 24f * unitY),
                    CornerRadius(12f * cornerUnit),
                )
                drawRoundRect(
                    lineColor,
                    Offset(lineX, top + 100f * unitY),
                    Size(312f * unitX, 24f * unitY),
                    CornerRadius(12f * cornerUnit),
                )
            }
        }
        Text(
            text = title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            color = titleColor,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

private val ThemePreviewGradient = Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA)))

private val PageScaleKeyPoints = listOf(80f, 90f, 100f, 110f)

/** 全局界面缩放设置项（带磁吸刻度滑块 + 点击行弹出精确百分比输入对话框）。 */
@Composable
fun PageScalePreference(
    scale: Float,
    onScaleChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by remember { mutableFloatStateOf((scale * 100f).roundToInt().toFloat()) }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var holdDown by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()

    LaunchedEffect(scale) {
        draft = (scale * 100f).roundToInt().toFloat()
    }

    fun commit(percent: Float) {
        val nextPercent = percent.roundToInt().coerceIn(
            (UI_SCALE_MIN * 100f).roundToInt(),
            (UI_SCALE_MAX * 100f).roundToInt(),
        )
        val nextScale = normalizeUiScale(nextPercent / 100f)
        draft = nextScale * 100f
        onScaleChange(nextScale)
    }

    ArrowPreference(
        title = "全局界面缩放",
        modifier = modifier.preferenceFlashTarget("全局界面缩放"),
        summary = "调整字体与组件比例，点击可精确输入",
        endActions = {
            Text(
                text = "${draft.roundToInt()}%",
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        bottomAction = {
            Slider(
                value = draft.coerceIn(UI_SCALE_MIN * 100f, UI_SCALE_MAX * 100f),
                onValueChange = { value -> draft = value },
                modifier = Modifier.fillMaxWidth(),
                valueRange = (UI_SCALE_MIN * 100f)..(UI_SCALE_MAX * 100f),
                onValueChangeFinished = { commit(draft) },
                showKeyPoints = true,
                keyPoints = PageScaleKeyPoints,
                magnetThreshold = 0.01f,
                hapticEffect = SliderDefaults.SliderHapticEffect.Step,
            )
        },
        onClick = {
            input.setTextAndPlaceCursorAtEnd(draft.roundToInt().toString())
            holdDown = true
            showDialog = true
        },
        holdDownState = holdDown,
    )
    TallyDialog(
        show = showDialog,
        title = "全局界面缩放",
        summary = "默认 ${(UI_SCALE_DEFAULT * 100f).roundToInt()}%，可选范围 ${(UI_SCALE_MIN * 100f).roundToInt()}% - ${(UI_SCALE_MAX * 100f).roundToInt()}%",
        onDismissRequest = { showDialog = false },
        onDismissFinished = { holdDown = false },
    ) {
        TallyOverlayTextField(
            state = input,
            inputTransformation = InputTransformation {
                if (!asCharSequence().all { it.isDigit() }) revertAllChanges()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            label = "缩放百分比（%）",
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        TallyDialogActionRow {
            TallyDialogActionButton(
                text = "取消",
                onClick = { showDialog = false },
                role = GlassDialogButtonRole.Normal,
                modifier = Modifier.weight(1f),
            )
            TallyDialogActionButton(
                text = "确定",
                onClick = {
                    commit(
                        input.text.toString().toFloatOrNull()
                            ?: (UI_SCALE_DEFAULT * 100f).roundToInt().toFloat(),
                    )
                    showDialog = false
                },
                role = GlassDialogButtonRole.Primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Liquid Glass 模糊强度设置项（支持滑块 + 点击行精确输入 dp 数值）。 */
@Composable
fun LiquidBlurPreference(
    enabled: Boolean,
    radiusDp: Float,
    onRadiusChange: (Float) -> Unit,
    onRadiusChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val valueText = "${radiusDp.roundToInt()} dp"
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var holdDown by rememberSaveable { mutableStateOf(false) }
    val input = rememberTextFieldState()

    if (enabled) {
        SliderPreference(
            title = "Liquid Glass 模糊强度",
            modifier = modifier.preferenceFlashTarget("Liquid Glass 模糊强度"),
            summary = "实时调整液态玻璃导航栏折射模糊半径",
            valueText = valueText,
            value = radiusDp.coerceIn(LIQUID_BLUR_MIN, LIQUID_BLUR_MAX),
            valueRange = LIQUID_BLUR_MIN..LIQUID_BLUR_MAX,
            steps = (LIQUID_BLUR_MAX - LIQUID_BLUR_MIN).roundToInt() - 1,
            onValueChange = { onRadiusChange(normalizeLiquidBlur(it)) },
            onValueChangeFinished = onRadiusChangeFinished,
            onClick = {
                input.setTextAndPlaceCursorAtEnd(radiusDp.roundToInt().toString())
                holdDown = true
                showDialog = true
            },
            holdDownState = holdDown,
        )
    } else {
        ArrowPreference(
            title = "Liquid Glass 模糊强度",
            modifier = modifier,
            summary = "需要开启实时模糊与 Liquid Glass 悬浮栏",
            enabled = false,
            endActions = {
                Text(
                    text = valueText,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                )
            },
        )
    }

    TallyDialog(
        show = enabled && showDialog,
        title = "Liquid Glass 模糊强度",
        summary = "默认 ${LIQUID_BLUR_DEFAULT.roundToInt()} dp，可选范围 ${LIQUID_BLUR_MIN.roundToInt()} - ${LIQUID_BLUR_MAX.roundToInt()} dp",
        onDismissRequest = { showDialog = false },
        onDismissFinished = { holdDown = false },
    ) {
        TallyOverlayTextField(
            state = input,
            inputTransformation = InputTransformation {
                val digits = asCharSequence().mapNotNull { it.digitToIntOrNull() }.joinToString("")
                val normalized = if (digits.isEmpty()) "" else {
                    (digits.toIntOrNull() ?: LIQUID_BLUR_MAX.roundToInt())
                        .coerceAtMost(LIQUID_BLUR_MAX.roundToInt()).toString()
                }
                if (normalized != asCharSequence().toString()) replace(0, length, normalized)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            label = "模糊半径（dp）",
            useLabelAsPlaceholder = true,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        TallyDialogActionRow {
            TallyDialogActionButton(
                text = "取消",
                onClick = { showDialog = false },
                role = GlassDialogButtonRole.Normal,
                modifier = Modifier.weight(1f),
            )
            TallyDialogActionButton(
                text = "确定",
                onClick = {
                    val parsed = input.text.toString().toFloatOrNull() ?: LIQUID_BLUR_DEFAULT
                    onRadiusChange(normalizeLiquidBlur(parsed))
                    onRadiusChangeFinished()
                    showDialog = false
                },
                role = GlassDialogButtonRole.Primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
