package com.example.budgetapp

import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent

/**
 * 在部分设备只上报手势边界、不上报逐帧进度时提供一段短暂的前置返回预览动画
 * （对齐星愿 StarwishBackPreview）。
 */
@RequiresApi(34)
@Composable
fun TallyBackPreview(activity: ComponentActivity) {
    DisposableEffect(activity) {
        val dispatcher = activity.navigationEventDispatcher
        val input = DirectNavigationEventInput()
        dispatcher.addInput(input)
        var active = false
        var receivingProgress = false
        var animation: ValueAnimator? = null
        var fallback: Runnable? = null
        val handler = Handler(Looper.getMainLooper())
        fun cancel() {
            fallback?.let { handler.removeCallbacks(it) }
            fallback = null
            animation?.cancel()
            animation = null
            if (active) input.backCancelled()
            active = false
        }
        val callback = object : OnBackAnimationCallback {
            override fun onBackStarted(event: BackEvent) {
                cancel()
                fun frame(progress: Float) = NavigationEvent(
                    swipeEdge = event.swipeEdge,
                    touchX = event.touchX,
                    touchY = event.touchY,
                    progress = progress,
                    frameTimeMillis = SystemClock.uptimeMillis(),
                )
                active = true
                receivingProgress = false
                input.backStarted(frame(0f))
                // 部分机型不上报逐帧进度：延迟 60ms 后再启动前置预览补偿，避免与真实进度抢帧
                val runnable = Runnable {
                    if (!active || receivingProgress) return@Runnable
                    animation = ValueAnimator.ofFloat(0f, 0.42f).apply {
                        duration = 220
                        addUpdateListener {
                            if (active && !receivingProgress) {
                                input.backProgressed(frame(it.animatedValue as Float))
                            }
                        }
                        start()
                    }
                }
                fallback = runnable
                handler.postDelayed(runnable, 60L)
            }

            override fun onBackProgressed(event: BackEvent) {
                if (!active || (!receivingProgress && event.progress == 0f)) return
                receivingProgress = true
                fallback?.let { handler.removeCallbacks(it) }
                fallback = null
                animation?.cancel()
                animation = null
                input.backProgressed(
                    NavigationEvent(
                        swipeEdge = event.swipeEdge,
                        touchX = event.touchX,
                        touchY = event.touchY,
                        progress = event.progress,
                        frameTimeMillis = SystemClock.uptimeMillis(),
                    ),
                )
            }

            override fun onBackCancelled() = cancel()

            override fun onBackInvoked() {
                fallback?.let { handler.removeCallbacks(it) }
                fallback = null
                animation?.cancel()
                animation = null
                active = false
                input.backCompleted()
            }
        }
        activity.onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_OVERLAY,
            callback,
        )
        onDispose {
            activity.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
            cancel()
            dispatcher.removeInput(input)
        }
    }
}
