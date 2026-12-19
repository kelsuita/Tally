package com.example.budgetapp.ui.liquidglass

// Ported from Kyant0/AndroidLiquidGlass catalog (Apache-2.0):
// https://github.com/Kyant0/AndroidLiquidGlass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.example.budgetapp.ui.components.floatingGlassBarWidth
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.sign

internal val LocalLiquidBottomTabScale = staticCompositionLocalOf { { 1f } }
private val LocalLiquidTabTint = staticCompositionLocalOf<Color?> { null }
private val LocalLiquidTabInteractive = staticCompositionLocalOf { true }

@Composable
internal fun RowScope.LiquidBottomTab(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scale = LocalLiquidBottomTabScale.current
    val interactive = LocalLiquidTabInteractive.current
    val semanticsModifier = if (interactive) {
        Modifier
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.Tab
                onClick {
                    onClick()
                    true
                }
            }
            .onKeyEvent { event ->
                val activationKey = event.key == Key.Enter ||
                    event.key == Key.NumPadEnter ||
                    event.key == Key.Spacebar
                if (activationKey) {
                    if (event.type == KeyEventType.KeyUp) onClick()
                    true
                } else {
                    false
                }
            }
            .focusable()
    } else {
        Modifier
    }
    Column(
        modifier
            .then(semanticsModifier)
            .clip(Capsule())
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2f.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
internal fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop?,
    tabsCount: Int,
    isDark: Boolean,
    accentColor: Color,
    containerBase: Color,
    blurRadiusPx: Float,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(activate: (Int) -> Unit) -> Unit,
) {
    val isLightTheme = !isDark
    val glassActive = backdrop != null
    val containerColor = if (glassActive) containerBase.copy(alpha = 0.4f) else containerBase
    val tabsBackdrop = rememberLayerBackdrop()
    val onTabSelectedUpdated by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val horizontalPaddingPx = with(density) { 4f.dp.toPx() }
        val totalWidthPx = constraints.maxWidth.toFloat()
        val tabWidth = ((totalWidthPx - horizontalPaddingPx * 2f) / tabsCount).coerceAtLeast(0f)

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density, constraints.maxWidth) {
            derivedStateOf {
                if (constraints.maxWidth == 0) {
                    0f
                } else {
                    val fraction =
                        (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                    with(density) {
                        4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                    }
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        var currentIndex by remember(tabsCount) {
            mutableIntStateOf(selectedTabIndex().fastCoerceIn(0, tabsCount - 1))
        }

        fun indexAt(positionX: Float): Int {
            if (tabWidth <= 0f) return currentIndex
            val logicalX = if (isLtr) positionX else totalWidthPx - positionX
            return ((logicalX - horizontalPaddingPx) / tabWidth)
                .toInt()
                .fastCoerceIn(0, tabsCount - 1)
        }

        val dampedDragAnimation = remember(animationScope, tabsCount, tabWidth, isLtr) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = currentIndex.toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = 78f / 56f,
                onDragStarted = { position ->
                    // Touching any tab immediately pulls the inflated glass indicator onto it so
                    // the user can either lift to select or keep dragging across tabs seamlessly.
                    updateValue(indexAt(position.x).toFloat())
                },
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    updateValue(targetIndex.toFloat())
                    if (currentIndex != targetIndex) {
                        currentIndex = targetIndex
                        onTabSelectedUpdated(targetIndex)
                    }
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDragCancelled = {
                    updateValue(currentIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                },
                onDrag = { _, dragAmount ->
                    if (tabWidth > 0f && dragAmount.x != 0f) {
                        updateValue(
                            (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                                .fastCoerceIn(0f, (tabsCount - 1).toFloat()),
                        )
                        animationScope.launch {
                            offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                        }
                    }
                },
            )
        }

        val activateTab: (Int) -> Unit = { index ->
            val clamped = index.fastCoerceIn(0, tabsCount - 1)
            if (currentIndex != clamped) {
                currentIndex = clamped
                onTabSelectedUpdated(clamped)
            }
            dampedDragAnimation.animateToValue(clamped.toFloat())
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { selectedTabIndex().fastCoerceIn(0, tabsCount - 1) }
                .collectLatest { index ->
                    if (currentIndex != index) {
                        currentIndex = index
                        dampedDragAnimation.animateToValue(index.toFloat())
                    }
                }
        }

        // Key on the drag animation itself: a tabsCount change can recreate it while tabWidth
        // stays equal, and the highlight must never point at the retired instance.
        val interactiveHighlight = remember(animationScope, tabWidth, isLtr, tabsCount, dampedDragAnimation) {
            InteractiveHighlight(
                animationScope = animationScope,
                position = { size, _ ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f,
                    )
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Base bar surface and accessible tab semantics.
            CompositionLocalProvider(LocalLiquidTabInteractive provides true) {
                Row(
                    Modifier
                        .graphicsLayer { translationX = panelOffset }
                        .then(
                            if (glassActive) {
                                Modifier.drawBackdrop(
                                    backdrop = backdrop,
                                    shape = { Capsule() },
                                    effects = {
                                        vibrancy()
                                        if (blurRadiusPx > 0f) blur(blurRadiusPx)
                                        lens(24f.dp.toPx(), 24f.dp.toPx())
                                    },
                                    layerBlock = {
                                        val progress = dampedDragAnimation.pressProgress
                                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                                        scaleX = scale
                                        scaleY = scale
                                    },
                                    onDrawSurface = { drawRect(containerColor) },
                                )
                            } else {
                                Modifier
                                    .clip(Capsule())
                                    .background(containerColor)
                            },
                        )
                        .then(interactiveHighlight.modifier)
                        .height(64f.dp)
                        .fillMaxWidth()
                        .selectableGroup()
                        .padding(4f.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { content(activateTab) }
            }

            // Invisible tinted source layer sampled by the floating lens pill.
            if (glassActive) {
                CompositionLocalProvider(
                    LocalLiquidBottomTabScale provides {
                        lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
                    },
                    LocalLiquidTabTint provides accentColor,
                    LocalLiquidTabInteractive provides false,
                ) {
                    Row(
                        Modifier
                            .clearAndSetSemantics {}
                            .alpha(0f)
                            .layerBackdrop(tabsBackdrop)
                            .graphicsLayer { translationX = panelOffset }
                            .drawBackdrop(
                                backdrop = backdrop,
                                shape = { Capsule() },
                                effects = {
                                    val progress = dampedDragAnimation.pressProgress
                                    vibrancy()
                                    if (blurRadiusPx > 0f) blur(blurRadiusPx)
                                    lens(
                                        24f.dp.toPx() * progress,
                                        24f.dp.toPx() * progress,
                                    )
                                },
                                highlight = {
                                    Highlight.Default.copy(alpha = dampedDragAnimation.pressProgress)
                                },
                                onDrawSurface = { drawRect(containerColor) },
                            )
                            .then(interactiveHighlight.modifier)
                            .height(56f.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 4f.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { content(activateTab) }
                }
            }

            // Floating glass indicator pill with refraction, chromatic aberration, and shadow.
            Box(
                Modifier
                    .padding(horizontal = 4f.dp)
                    .graphicsLayer {
                        translationX =
                            if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                            else -dampedDragAnimation.value * tabWidth + panelOffset
                    }
                    .then(
                        if (glassActive) {
                            Modifier.drawBackdrop(
                                backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                                shape = { Capsule() },
                                effects = {
                                    val progress = dampedDragAnimation.pressProgress
                                    lens(
                                        10f.dp.toPx() * progress,
                                        14f.dp.toPx() * progress,
                                        chromaticAberration = true,
                                    )
                                },
                                highlight = {
                                    Highlight.Default.copy(alpha = dampedDragAnimation.pressProgress)
                                },
                                shadow = { Shadow(alpha = dampedDragAnimation.pressProgress) },
                                innerShadow = {
                                    InnerShadow(
                                        radius = 8f.dp * dampedDragAnimation.pressProgress,
                                        alpha = dampedDragAnimation.pressProgress,
                                    )
                                },
                                layerBlock = {
                                    scaleX = dampedDragAnimation.scaleX
                                    scaleY = dampedDragAnimation.scaleY
                                    val velocity = dampedDragAnimation.velocity / 10f
                                    scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                                    scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                                },
                                onDrawSurface = {
                                    val progress = dampedDragAnimation.pressProgress
                                    drawRect(
                                        if (isLightTheme) Color.Black.copy(0.1f)
                                        else Color.White.copy(0.1f),
                                        alpha = 1f - progress,
                                    )
                                    drawRect(Color.Black.copy(alpha = 0.03f * progress))
                                },
                            )
                        } else {
                            Modifier
                                .clip(Capsule())
                                .background(accentColor.copy(alpha = 0.14f))
                        },
                    )
                    .height(56f.dp)
                    .fillMaxWidth(1f / tabsCount),
            )
        }
    }
}

@Composable
internal fun LiquidGlassNavigationBar(
    items: List<Pair<String, ImageVector>>,
    badges: List<(@Composable () -> Unit)?>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    selectedColor: Color,
    backdrop: Backdrop?,
    isDark: Boolean,
    blurRadiusPx: Float,
    defaultWindowInsetsPadding: Boolean,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val contentColor = MiuixTheme.colorScheme.onSurface
    val containerBase = MiuixTheme.colorScheme.surfaceContainer
    val glassActive = backdrop != null
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)

    val navBarBottomPadding =
        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues()
            .calculateBottomPadding()
    val bottomPadding = if (defaultWindowInsetsPadding) {
        if (navBarBottomPadding != 0.dp) 8.dp + navBarBottomPadding else 36.dp
    } else {
        0.dp
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val barWidth = floatingGlassBarWidth(maxWidth)
        LiquidBottomTabs(
            selectedTabIndex = { currentSelectedIndex },
            onTabSelected = onSelect,
            backdrop = backdrop,
            tabsCount = items.size,
            isDark = isDark,
            accentColor = selectedColor,
            containerBase = containerBase,
            blurRadiusPx = blurRadiusPx,
            modifier = Modifier
                .padding(bottom = bottomPadding)
                .width(barWidth),
        ) { activate ->
            val layerTint = LocalLiquidTabTint.current
            items.forEachIndexed { index, (label, icon) ->
                val itemColor = layerTint ?: if (!glassActive && index == selectedIndex) {
                    selectedColor
                } else {
                    contentColor
                }
                LiquidBottomTab(
                    selected = index == selectedIndex,
                    onClick = { activate(index) },
                ) {
                    CompositionLocalProvider(LocalContentColor provides itemColor) {
                        BadgedBox(badge = { badges.getOrNull(index)?.invoke() }) {
                            Icon(
                                modifier = Modifier.size(22.dp),
                                imageVector = icon,
                                contentDescription = null,
                                tint = itemColor,
                            )
                        }
                        Text(
                            text = label,
                            color = itemColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
