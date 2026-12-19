package com.kelsuita.tally.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kelsuita.tally.ui.icons.TallyIcons
import com.kelsuita.tally.ui.theme.LocalBlurActive
import com.kelsuita.tally.ui.theme.LocalGlassActive
import com.kelsuita.tally.ui.theme.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.SinkFeedback
import top.yukonga.miuix.kmp.utils.pressable

val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState?> { null }

/**
 * 统一紧凑标签组件（遵循 Miuix 规范：10.dp 水平 / 6.dp 垂直，可选 16.dp 图标 + 4.dp 间距）。
 */
@Composable
fun TallyTagChip(
    text: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.16f) else MiuixTheme.colorScheme.secondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "TallyTagChipBackground",
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) accentColor else MiuixTheme.colorScheme.onSecondaryContainer,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "TallyTagChipForeground",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val sinkFeedback = remember { SinkFeedback() }
    val localIndication = LocalIndication.current

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (onClick != null) {
                    Modifier.pressable(
                        interactionSource = interactionSource,
                        indication = sinkFeedback,
                        delay = null,
                    )
                } else {
                    Modifier
                }
            )
            .background(bgColor)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = localIndication,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote1.copy(
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/**
 * 统一分段标签栏：Glass 激活且存在可用采样源时使用官方 GlassSegmentedTabRow
 * （连体玻璃轨道 + 滑动指示器，surfaceAlpha 随顶栏重叠状态联动），
 * 否则回退到标准 TabRow（selectedTabIndex/onTabSelected）。
 */
@Composable
fun TallySegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    floatingOverBackdrop: Boolean = false,
    surfaceAlpha: Float? = null,
) {
    val glassActive = LocalGlassActive.current
    val blurActive = LocalBlurActive.current
    val overlayGlass = LocalTallyGlassOverlay.current
    val backdrop = LocalTallyOverlayBackdrop.current
        ?: LocalTallyContentBackdrop.current
        ?: LocalPageBackdrop.current
    if ((overlayGlass || glassActive) && backdrop != null) {
        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            modifier = modifier,
            surfaceAlpha = surfaceAlpha ?: LocalTallyTopBarSurfaceAlpha.current,
        )
    } else {
        TabRow(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onSelect,
            colors = if (floatingOverBackdrop && blurActive) {
                TabRowDefaults.tabRowColors(backgroundColor = Color.Transparent)
            } else {
                TabRowDefaults.tabRowColors()
            },
            modifier = modifier,
        )
    }
}

/**
 * 统一悬浮操作按钮：显式设置图标 tint = onPrimary，防止 Miuix Surface 默认 onSurface 导致的低对比度。
 */
@Composable
fun TallyFab(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glassActive = LocalGlassActive.current
    val backdrop = LocalPageBackdrop.current
    if (glassActive && backdrop != null) {
        GlassFloatingActionButton(
            onClick = onClick,
            backdrop = backdrop,
            modifier = modifier,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
    } else {
        FloatingActionButton(
            onClick = onClick,
            modifier = modifier,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MiuixTheme.colorScheme.onPrimary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * 统一确认弹窗（始终保持组合，通过 show 控制退场动画）。
 */
@Composable
fun TallyConfirmDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String = "确认",
    cancelText: String = "取消",
    destructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    var confirmed by remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) confirmed = false
    }

    TallyDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        TallyDialogActionRow {
            TallyDialogActionButton(
                text = cancelText,
                onClick = onDismiss,
                role = GlassDialogButtonRole.Normal,
                modifier = Modifier.weight(1f),
            )
            TallyDialogActionButton(
                text = confirmText,
                onClick = {
                    if (!show || confirmed) return@TallyDialogActionButton
                    confirmed = true
                    onConfirm()
                    onDismiss()
                },
                role = if (destructive) GlassDialogButtonRole.Destructive else GlassDialogButtonRole.Primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 周期切换条（上月/下月 或 上年/下年）。
 */
@Composable
fun PeriodStepperRow(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 56.dp),
            style = MiuixTheme.textStyles.headline2.copy(fontWeight = FontWeight.SemiBold),
            color = MiuixTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    imageVector = TallyIcons.Back,
                    contentDescription = "上一周期",
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onNext) {
                Icon(
                    imageVector = TallyIcons.Forward,
                    contentDescription = "下一周期",
                    modifier = Modifier.size(20.dp),
                )
            }
            if (trailingAction != null) {
                trailingAction()
            }
        }
    }
}
