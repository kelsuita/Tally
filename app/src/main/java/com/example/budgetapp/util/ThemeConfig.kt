package com.example.budgetapp.util

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.example.budgetapp.R
import com.example.budgetapp.database.AssetAccount

/**
 * 保留供业务层/备份/小组件/悬浮窗共享的主题偏好键与备注解析工具。
 * 所有自定义壁纸与旧 Miuix 0.8.8 皮肤分支已移除，统一使用纯净 Miuix 0.9.5 主题体系。
 */
object ThemeConfig {
    const val PREFS_NAME = "app_prefs"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_MIUIX_COLOR_MODE = "miuix_color_mode"
    const val KEY_UNIFIED_REMARK_MODE = "unified_remark_mode"
    const val KEY_SINGLE_LINE_REMARK = "single_line_remark"
    const val KEY_HIDE_OVERTIME = "hide_overtime"
    const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"

    const val THEME_MODE_MIUIX = 4

    const val MIUIX_COLOR_SYSTEM = 0
    const val MIUIX_COLOR_LIGHT = 1
    const val MIUIX_COLOR_DARK = 2
    const val MIUIX_COLOR_MONET_SYSTEM = 3
    const val MIUIX_COLOR_MONET_LIGHT = 4
    const val MIUIX_COLOR_MONET_DARK = 5

    @JvmStatic
    fun getSafeInt(prefs: SharedPreferences, key: String, defValue: Int): Int {
        return try {
            prefs.getInt(key, defValue)
        } catch (_: ClassCastException) {
            try {
                val parsed = prefs.getString(key, defValue.toString())?.toInt() ?: defValue
                prefs.edit().putInt(key, parsed).apply()
                parsed
            } catch (_: Exception) {
                defValue
            }
        }
    }

    @JvmStatic
    fun ensureMiuixMode(context: Context) {
        ensureMiuixMode(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
    }

    internal fun ensureMiuixMode(prefs: SharedPreferences) {
        val stored = getSafeInt(prefs, KEY_THEME_MODE, THEME_MODE_MIUIX)
        if (stored != THEME_MODE_MIUIX) {
            val editor = prefs.edit().putInt(KEY_THEME_MODE, THEME_MODE_MIUIX)
            if (!prefs.contains(KEY_MIUIX_COLOR_MODE)) {
                val mappedColorMode = when (stored) {
                    AppCompatDelegate.MODE_NIGHT_NO -> MIUIX_COLOR_LIGHT
                    AppCompatDelegate.MODE_NIGHT_YES -> MIUIX_COLOR_DARK
                    else -> MIUIX_COLOR_SYSTEM
                }
                editor.putInt(KEY_MIUIX_COLOR_MODE, mappedColorMode)
            }
            editor.apply()
        }
    }

    @JvmStatic
    fun isMiuixMode(context: Context): Boolean = true

    @JvmStatic
    fun getMiuixColorMode(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return getSafeInt(prefs, KEY_MIUIX_COLOR_MODE, MIUIX_COLOR_SYSTEM)
    }

    @JvmStatic
    fun setMiuixColorMode(context: Context, colorMode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MIUIX_COLOR_MODE, colorMode)
            .apply()
    }

    @JvmStatic
    fun isMiuixEffectiveDark(context: Context): Boolean {
        val colorMode = getMiuixColorMode(context)
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return when (colorMode) {
            MIUIX_COLOR_LIGHT, MIUIX_COLOR_MONET_LIGHT -> false
            MIUIX_COLOR_DARK, MIUIX_COLOR_MONET_DARK -> true
            else -> systemDark
        }
    }

    @JvmStatic
    fun isUnifiedRemarkMode(context: Context): Boolean = true

    @JvmStatic
    fun isSingleLineRemarkEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SINGLE_LINE_REMARK, false)

    @JvmStatic
    fun setSingleLineRemarkEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SINGLE_LINE_REMARK, enabled)
            .apply()
    }

    @JvmStatic
    fun isHideOvertimeEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_HIDE_OVERTIME, false)

    @JvmStatic
    fun isBiometricEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BIOMETRIC_ENABLED, true)

    @JvmStatic
    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    @JvmStatic
    fun setHideOvertimeEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit().putBoolean(KEY_HIDE_OVERTIME, enabled)
        if (enabled && prefs.getInt("default_record_mode", 0) >= 3) {
            editor.putInt("default_record_mode", 0)
        }
        editor.apply()
    }

    private val LEADING_NOTE_TIME_REGEX = Regex("^\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}\\s*")

    @JvmStatic
    fun stripLeadingNoteTime(note: String?): String {
        val raw = note?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        return raw.replaceFirst(LEADING_NOTE_TIME_REGEX, "").trim()
    }

    @JvmStatic
    fun extractEditableRemark(note: String?, remark: String?): String {
        val r = remark?.trim().orEmpty()
        if (r.isNotEmpty() && r != "PREVIEW_BILL") return r
        return stripLeadingNoteTime(note)
    }

    @JvmStatic
    fun resolveAssetDisplayColor(context: Context, asset: AssetAccount?): Int {
        val defaultColor = ContextCompat.getColor(context, R.color.text_secondary)
        if (asset == null) return defaultColor
        return when (asset.colorType) {
            1 -> ContextCompat.getColor(context, R.color.income_red)
            2 -> ContextCompat.getColor(context, R.color.expense_green)
            3 -> {
                val raw = asset.customColorHex?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    try {
                        android.graphics.Color.parseColor(if (raw.startsWith("#")) raw else "#$raw")
                    } catch (_: Exception) {
                        defaultColor
                    }
                } else {
                    defaultColor
                }
            }
            else -> defaultColor
        }
    }

    @JvmStatic
    fun applyNightMode(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ensureMiuixMode(prefs)
        val delegateMode = when (getSafeInt(prefs, KEY_MIUIX_COLOR_MODE, MIUIX_COLOR_SYSTEM)) {
            MIUIX_COLOR_LIGHT, MIUIX_COLOR_MONET_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            MIUIX_COLOR_DARK, MIUIX_COLOR_MONET_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(delegateMode)
    }
}
