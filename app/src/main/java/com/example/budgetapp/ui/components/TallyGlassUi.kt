package com.example.budgetapp.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.budgetapp.ui.theme.LocalPageBackdrop
import com.example.budgetapp.ui.theme.primaryTextButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardColors
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldColors
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.glass.GlassTextFieldDefaults
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 标记当前内容是否位于已锁存的 Glass 弹窗/抽屉内容中，
 * 用于在 Glass 表面内统一切换到官方 GlassCard / GlassTextField / GlassDialogButton。
 */
internal val LocalTallyGlassOverlay = compositionLocalOf { false }

/**
 * 当前 Glass 弹窗/抽屉锁存并采样的页面 Backdrop。
 * 弹层内的 Glass 标签、Glass 下拉菜单复用同一采样源，避免自采样。
 */
internal val LocalTallyOverlayBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * 页面内容区用于 Glass 控件的背景 Backdrop。
 * 页面滚动内容自身通常已被记录到顶栏采样源中；内容区内的 Glass 标签采样独立的
 * 不透明背景层，避免采样祖先记录层被 Miuix 自采样保护跳过。
 */
internal val LocalTallyContentBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/**
 * GlassTopAppBar 底部内容区的材质进度（0..1），
 * 供 GlassSegmentedTabRow 对齐官方 surfaceAlpha 滚动联动规则。
 */
internal val LocalTallyTopBarSurfaceAlpha = compositionLocalOf { 1f }

/**
 * 内容区卡片：位于 Glass 弹窗/抽屉内使用官方 GlassCard（含默认 20.dp 圆角与半透明填充），
 * 普通页面/非 Glass 弹层保持标准 Card。
 */
@Composable
fun TallyOverlayCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalTallyGlassOverlay.current) {
        GlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius ?: GlassCardDefaults.CornerRadius,
            insideMargin = insideMargin,
            colors = colors ?: GlassCardDefaults.colors(),
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            cornerRadius = cornerRadius ?: CardDefaults.CornerRadius,
            insideMargin = insideMargin,
            colors = colors ?: CardDefaults.defaultColors(),
            content = content,
        )
    }
}

/**
 * 可交互内容区卡片：位于 Glass 弹窗/抽屉内使用官方交互式 GlassCard。
 */
@Composable
fun TallyOverlayCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp? = null,
    insideMargin: PaddingValues = CardDefaults.InsideMargin,
    colors: CardColors? = null,
    pressFeedbackType: PressFeedbackType = PressFeedbackType.None,
    showIndication: Boolean = false,
    holdDownState: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalTallyGlassOverlay.current) {
        GlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius ?: GlassCardDefaults.CornerRadius,
            insideMargin = insideMargin,
            colors = colors ?: GlassCardDefaults.colors(),
            pressFeedbackType = pressFeedbackType,
            showIndication = showIndication,
            holdDownState = holdDownState,
            onClick = onClick,
            onLongPress = onLongPress,
            content = content,
        )
    } else {
        Card(
            modifier = modifier,
            cornerRadius = cornerRadius ?: CardDefaults.CornerRadius,
            insideMargin = insideMargin,
            colors = colors ?: CardDefaults.defaultColors(),
            pressFeedbackType = pressFeedbackType,
            showIndication = showIndication,
            holdDownState = holdDownState,
            onClick = onClick,
            onLongPress = onLongPress,
            content = content,
        )
    }
}

/**
 * 内容区输入框：位于 Glass 弹窗/抽屉内使用官方 GlassTextField 的玻璃配色，
 * 普通页面/非 Glass 弹层保持标准 TextField 默认配色。
 */
@Composable
fun TallyOverlayTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    insideMargin: DpSize = TextFieldDefaults.InsideMargin,
    colors: TextFieldColors? = null,
    cornerRadius: Dp = TextFieldDefaults.CornerRadius,
    label: String = "",
    useLabelAsPlaceholder: Boolean = false,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    inputTransformation: InputTransformation? = null,
    textStyle: TextStyle = MiuixTheme.textStyles.main,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    onTextLayout: (Density.(getResult: () -> TextLayoutResult?) -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    cursorBrush: Brush? = null,
    outputTransformation: OutputTransformation? = null,
    scrollState: ScrollState = rememberScrollState(),
) {
    if (LocalTallyGlassOverlay.current) {
        val resolvedColors = colors ?: GlassTextFieldDefaults.textFieldColors()
        GlassTextField(
            state = state,
            modifier = modifier,
            insideMargin = insideMargin,
            colors = resolvedColors,
            cornerRadius = cornerRadius,
            label = label,
            useLabelAsPlaceholder = useLabelAsPlaceholder,
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            onTextLayout = onTextLayout,
            interactionSource = interactionSource,
            cursorBrush = cursorBrush ?: SolidColor(resolvedColors.borderColor),
            outputTransformation = outputTransformation,
            scrollState = scrollState,
        )
    } else {
        val resolvedColors = colors ?: TextFieldDefaults.textFieldColors()
        TextField(
            state = state,
            modifier = modifier,
            insideMargin = insideMargin,
            colors = resolvedColors,
            cornerRadius = cornerRadius,
            label = label,
            useLabelAsPlaceholder = useLabelAsPlaceholder,
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            onTextLayout = onTextLayout,
            interactionSource = interactionSource,
            cursorBrush = cursorBrush ?: SolidColor(resolvedColors.borderColor),
            outputTransformation = outputTransformation,
            scrollState = scrollState,
        )
    }
}

/**
 * 对话框动作按钮：GlassDialog 内使用官方 GlassDialogButton（Normal / Primary / Destructive），
 * 非 Glass 弹窗保持普通 Miuix TextButton 配色。
 */
@Composable
fun TallyDialogActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: GlassDialogButtonRole = GlassDialogButtonRole.Normal,
) {
    if (LocalTallyGlassOverlay.current) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = role,
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    } else {
        val colors = when (role) {
            GlassDialogButtonRole.Primary -> primaryTextButtonColors()
            GlassDialogButtonRole.Destructive -> ButtonDefaults.textButtonColors(
                color = MiuixTheme.colorScheme.errorContainer,
                textColor = MiuixTheme.colorScheme.error,
            )
            GlassDialogButtonRole.Normal -> ButtonDefaults.textButtonColors()
        }
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = colors,
        )
    }
}

/**
 * 对话框动作行：Glass 弹窗使用官方 12.dp 间距，非 Glass 弹窗保持 20.dp 间距。
 */
@Composable
fun TallyDialogActionRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (LocalTallyGlassOverlay.current) 12.dp else 20.dp),
        content = content,
    )
}

/**
 * 下拉选择行：Glass 弹窗/抽屉内使用 Scaffold 托管的官方 GlassDropdownPreference，
 * 普通内容与非 Glass 弹层保持 OverlayDropdownPreference。
 */
@Composable
fun TallyOverlayDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    summary: String? = null,
) {
    val backdrop = LocalTallyOverlayBackdrop.current ?: LocalPageBackdrop.current
    if (LocalTallyGlassOverlay.current && backdrop != null) {
        GlassDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            backdrop = backdrop,
            modifier = modifier,
            enabled = enabled,
            summary = summary,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = modifier,
            enabled = enabled,
            summary = summary,
        )
    }
}
