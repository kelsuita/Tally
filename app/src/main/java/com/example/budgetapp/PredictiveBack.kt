package com.example.budgetapp

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import org.lsposed.hiddenapibypass.HiddenApiBypass

fun findComponentActivity(context: Context): ComponentActivity? {
    var ctx: Context? = context
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * 预测性返回开关（对齐星愿 PredictiveBack）。
 * 清单中通过 android:enableOnBackInvokedCallback 提供默认值，Android 14+ 可通过隐藏 API
 * 在运行时动态切换该应用级标志（需在 Activity 重建或启动前应用）。
 */
object PredictiveBack {
    private const val Tag = "TallyPredictiveBack"
    private const val Setter =
        "Landroid/content/pm/ApplicationInfo;->setEnableOnBackInvokedCallback"

    @Volatile
    var isAvailable: Boolean = false
        private set

    fun apply(appInfo: ApplicationInfo, enabled: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 34) {
            isAvailable = false
            return false
        }
        val result = runCatching {
            HiddenApiBypass.addHiddenApiExemptions(Setter)
            ApplicationInfo::class.java
                .getDeclaredMethod("setEnableOnBackInvokedCallback", Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .invoke(appInfo, enabled)
        }
        result.onFailure { Log.w(Tag, "Unable to set predictive back=$enabled", it) }
        isAvailable = result.isSuccess
        return isAvailable
    }
}
