package com.kelsuita.tally.ui.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import com.kelsuita.tally.ui.components.TallyConfirmDialog
import com.kelsuita.tally.util.ShizukuManager

internal fun isOverlayPermissionGranted(context: Context): Boolean =
    runCatching { ShizukuManager.canDrawOverlays(context) }.getOrDefault(false)

internal fun openOverlayPermissionSettings(context: Context): Boolean {
    val packageUri = Uri.parse("package:${context.packageName}")
    val attempts = listOf(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri),
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
    )
    for (intent in attempts) {
        try {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return true
        } catch (_: Throwable) {
        }
    }
    return false
}

@Composable
internal fun OverlayPermissionRequiredDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    TallyConfirmDialog(
        show = show,
        title = "需要悬浮窗权限",
        summary = "自动记账命中支付页面后需要通过悬浮窗弹出确认窗。未授予时命中后会直接后台保存，不会弹出确认窗。",
        confirmText = "去授权",
        cancelText = "稍后再说",
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}
