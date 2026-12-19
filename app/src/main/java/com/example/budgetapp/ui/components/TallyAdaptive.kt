package com.example.budgetapp.ui.components

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween

/** Miuix 官方规范：宽屏窗口判定（宽度 >= 840dp，或宽度 >= 600dp 且高宽比 < 1.2）。 */
@Composable
fun isMiuixWideWindow(): Boolean {
    val dpSize = LocalWindowInfo.current.containerDpSize
    val config = LocalConfiguration.current
    val width = if (dpSize.width > 0.dp) dpSize.width.value else config.screenWidthDp.toFloat()
    val height = if (dpSize.height > 0.dp) dpSize.height.value else config.screenHeightDp.toFloat()
    if (width <= 0f || height <= 0f) return false
    return width >= 840f || (width >= 600f && height / width < 1.2f)
}

/**
 * 悬浮玻璃导航栏自适应宽度（对齐星愿 Starwish 规范）。
 */
fun floatingGlassBarWidth(availableWidth: Dp): Dp =
    (availableWidth - 40.dp).coerceIn(0.dp, 380.dp)

/**
 * 合并宿主/页面安全边距，确保单点消费、不重复叠加底部留白。
 */
@Composable
fun combineScrollPadding(
    innerPadding: PaddingValues,
    extraBottom: Dp = 16.dp,
    extraTop: Dp = 0.dp,
): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(
        start = innerPadding.calculateStartPadding(dir),
        end = innerPadding.calculateEndPadding(dir),
        top = innerPadding.calculateTopPadding() + extraTop,
        bottom = innerPadding.calculateBottomPadding() + extraBottom,
    )
}

/**
 * 对等页面共享选择协调器（带意图锁 Intent Lock）。
 * - 点击切换时同步更新 selectedIndex 并加锁，避免指示器回弹（0 -> 1 -> 0）。
 * - 解锁状态下仅从 pagerState.currentPage 同步，绝不读取预测性 targetPage。
 * - 2 页使用 300ms EaseInOut 平滑过渡；3+ 页直接切换。
 * - 用户手动滑动接管时立即取消旧任务并释放锁。
 */
@Stable
class SelectionCoordinator(
    private val pagerState: PagerState,
    private val scope: CoroutineScope,
    private val pageCountProvider: () -> Int,
) {
    var selectedIndex by mutableIntStateOf(pagerState.currentPage)
        private set

    private var isNavigating = false
    private var generation = 0
    private var activeJob: Job? = null

    fun select(target: Int) {
        val count = pageCountProvider()
        if (count <= 0) return
        val clamped = target.coerceIn(0, count - 1)
        val token = ++generation
        activeJob?.cancel()
        selectedIndex = clamped
        isNavigating = true
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                if (count == 2) {
                    pagerState.animateScrollToPage(
                        page = clamped,
                        animationSpec = tween(durationMillis = 300, easing = EaseInOut),
                    )
                } else {
                    pagerState.scrollToPage(clamped)
                }
            } finally {
                if (token == generation) {
                    isNavigating = false
                    selectedIndex = pagerState.currentPage.coerceIn(0, pageCountProvider().coerceAtLeast(1) - 1)
                    activeJob = null
                }
            }
        }
        activeJob = job
        job.start()
    }

    fun onUserSwipeTakeover() {
        ++generation
        activeJob?.cancel()
        activeJob = null
        isNavigating = false
        val count = pageCountProvider()
        if (count > 0) {
            selectedIndex = pagerState.currentPage.coerceIn(0, count - 1)
        }
    }

    fun syncFromCurrentPage() {
        if (!isNavigating) {
            val count = pageCountProvider()
            if (count > 0) {
                selectedIndex = pagerState.currentPage.coerceIn(0, count - 1)
            }
        }
    }

    fun reconcileOnPageCountChange(newCount: Int) {
        ++generation
        activeJob?.cancel()
        activeJob = null
        isNavigating = false
        if (newCount > 0) {
            selectedIndex = selectedIndex.coerceIn(0, newCount - 1)
        } else {
            selectedIndex = 0
        }
    }
}

@Composable
fun rememberSelectionCoordinator(
    pagerState: PagerState,
    pageCount: Int,
): SelectionCoordinator {
    val scope = rememberCoroutineScope()
    val coordinator = remember(pagerState) {
        SelectionCoordinator(pagerState, scope) { pagerState.pageCount }
    }
    LaunchedEffect(pageCount) {
        coordinator.reconcileOnPageCountChange(pageCount)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { coordinator.syncFromCurrentPage() }
    }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                coordinator.onUserSwipeTakeover()
            }
        }
    }
    return coordinator
}
