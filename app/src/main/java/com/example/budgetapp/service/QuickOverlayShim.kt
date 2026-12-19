package com.example.budgetapp.service

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun interface OnOverlayTimestampChangedListener {
    fun onTimestampChanged(timestampMillis: Long)
}

fun interface OnOverlaySubCategoryPickedListener {
    fun onSubCategoryPicked(subCategory: String?)
}

/**
 * 轻量悬浮窗布局兼容垫片，供 QuickAddTileService / FloatingConfirmWindowHelper / SelectToSpeakService 使用，
 * 移除旧版 MiuixViewStyler / MiuixWallpaperGlass 依赖。后续阶段将替换为纯 Compose Miuix 悬浮窗。
 */
object QuickOverlayShim {
    @JvmStatic
    fun formatNoteTimestamp(millis: Long): String {
        val ts = if (millis > 0L) millis else System.currentTimeMillis()
        return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))
    }

    @JvmStatic
    fun configureLayoutParams(context: Context, params: WindowManager.LayoutParams) {
        params.gravity = Gravity.BOTTOM
        params.y = 0
        @Suppress("DEPRECATION")
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    }

    @JvmStatic
    @JvmOverloads
    fun attach(
        context: Context,
        floatView: View,
        isAutoDetected: Boolean,
        initialTimestampMillis: Long = System.currentTimeMillis(),
        onTimestampChanged: OnOverlayTimestampChangedListener? = null,
        initialSubCategory: String? = null,
        onSubCategoryPicked: OnOverlaySubCategoryPickedListener? = null,
    ) {
        // 保留原生悬浮窗基础交互，不再注入旧版 XML MiuixViewStyler 伪装层。
    }
}
