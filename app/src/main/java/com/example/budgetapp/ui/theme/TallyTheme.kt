package com.example.budgetapp.ui.theme

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import com.example.budgetapp.ui.appearance.KEY_COLOR_VALUES
import com.example.budgetapp.ui.appearance.TallyAppearance
import com.example.budgetapp.ui.appearance.normalizeUiScale
import com.kyant.backdrop.Backdrop as LiquidBackdrop
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButtonColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

internal val LocalStockPalette = staticCompositionLocalOf { true }
internal val LocalCmfPalette = staticCompositionLocalOf { false }
internal val LocalTallyAppearance = staticCompositionLocalOf { TallyAppearance() }
internal val LocalBlurActive = staticCompositionLocalOf { false }
internal val LocalGlassActive = staticCompositionLocalOf { false }
internal val LocalIsDarkTheme = staticCompositionLocalOf { false }
internal val LocalPageBackground = staticCompositionLocalOf { Color.Unspecified }
internal val LocalShellBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalPageBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
internal val LocalLiquidBackdrop = staticCompositionLocalOf<LiquidBackdrop?> { null }

/**
 * 财务语义色 Token（遵循中国记账习惯：收入红 / 支出绿 / 预警琥珀）。
 * Miuix 核心 ColorScheme 无 success / warning 语义位，在此集中管理，禁止页面内散落硬编码 hex。
 */
object FinanceColors {
    private val IncomeLight = Color(0xFFE53935)
    private val IncomeDark = Color(0xFFFF6B60)
    private val ExpenseLight = Color(0xFF1EA870)
    private val ExpenseDark = Color(0xFF4CD99A)
    private val WarningLight = Color(0xFFF08C00)
    private val WarningDark = Color(0xFFFFB74D)

    val income: Color
        @Composable get() = if (LocalIsDarkTheme.current) IncomeDark else IncomeLight

    val expense: Color
        @Composable get() = if (LocalIsDarkTheme.current) ExpenseDark else ExpenseLight

    val warning: Color
        @Composable get() = if (LocalIsDarkTheme.current) WarningDark else WarningLight

    val destructive: Color
        @Composable get() = MiuixTheme.colorScheme.error
}

@Composable
internal fun isDarkScheme(): Boolean = LocalIsDarkTheme.current

@Composable
fun progressAccent(): Color =
    if (LocalStockPalette.current && isDarkScheme()) MiuixTheme.colorScheme.primaryContainer
    else MiuixTheme.colorScheme.primary

@Composable
fun primaryButtonColors(): ButtonColors =
    if (LocalStockPalette.current && isDarkScheme()) {
        ButtonDefaults.buttonColors(
            color = MiuixTheme.colorScheme.primaryContainer,
            contentColor = MiuixTheme.colorScheme.onPrimaryContainer,
        )
    } else {
        ButtonDefaults.buttonColorsPrimary()
    }

@Composable
fun primaryTextButtonColors(): TextButtonColors =
    if (LocalStockPalette.current && isDarkScheme()) {
        ButtonDefaults.textButtonColors(
            color = MiuixTheme.colorScheme.primaryContainer,
            textColor = MiuixTheme.colorScheme.onPrimaryContainer,
        )
    } else {
        ButtonDefaults.textButtonColorsPrimary()
    }

@SuppressLint("InlinedApi")
internal fun monetSeedColor(context: Context): Color? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        try {
            val json = Settings.Secure.getString(context.contentResolver, "theme_customization_overlay_packages")
            val hex = json?.let { JSONObject(it).optString("android.theme.customization.system_palette") }.orEmpty()
            if (hex.isNotBlank()) {
                return Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
            }
        } catch (_: Throwable) {
        }
    }
    return runCatching {
        Color(context.resources.getColor(android.R.color.system_accent1_500, context.theme))
    }.getOrNull()
}

internal fun isWallpaperPaletteAvailable(context: Context): Boolean = monetSeedColor(context) != null

@Composable
fun TallyTheme(
    appearance: TallyAppearance,
    monetTick: Int = 0,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (appearance.themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }

    val monetSeed = remember(context, monetTick) { monetSeedColor(context) }
    val keyColor: Color? = if (appearance.monetEnabled && appearance.keyColorIndex in 1..KEY_COLOR_VALUES.size) {
        Color(KEY_COLOR_VALUES[appearance.keyColorIndex - 1])
    } else if (appearance.monetEnabled) {
        monetSeed
    } else {
        null
    }

    val colorSchemeMode = when {
        !appearance.monetEnabled -> if (isDark) ColorSchemeMode.Dark else ColorSchemeMode.Light
        keyColor != null -> if (isDark) ColorSchemeMode.MonetDark else ColorSchemeMode.MonetLight
        else -> ColorSchemeMode.MonetSystem
    }

    val paletteStyle = remember(appearance.paletteStyle) {
        ThemePaletteStyle.entries.getOrElse(appearance.paletteStyle) { ThemePaletteStyle.TonalSpot }
    }
    val colorSpec = remember(appearance.colorSpec) {
        if (appearance.colorSpec == 0) ThemeColorSpec.Spec2021 else ThemeColorSpec.Spec2025
    }

    val isStockPalette = !appearance.monetEnabled
    val isCmfPalette = keyColor != null && paletteStyle == ThemePaletteStyle.Cmf

    val controller = remember(colorSchemeMode, keyColor, paletteStyle, colorSpec, isDark) {
        ThemeController(
            colorSchemeMode = colorSchemeMode,
            keyColor = keyColor,
            paletteStyle = paletteStyle,
            colorSpec = colorSpec,
            isDark = isDark,
        )
    }

    val shaderSupported = remember { isRuntimeShaderSupported() }
    val blurActive = appearance.blurEnabled && shaderSupported
    val glassActive = appearance.useGlassStyle && blurActive

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var ctx: Context? = view.context
            var activity: Activity? = null
            while (ctx is ContextWrapper) {
                if (ctx is Activity) {
                    activity = ctx
                    break
                }
                ctx = ctx.baseContext
            }
            val window = activity?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !isDark
                isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, appearance.uiScale) {
        val scale = normalizeUiScale(appearance.uiScale)
        Density(density = baseDensity.density * scale, fontScale = baseDensity.fontScale)
    }

    MiuixTheme(controller = controller) {
        val pageBackground = if (isDark && appearance.pureBlackDark) {
            Color.Black
        } else {
            MiuixTheme.colorScheme.surface
        }
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalContentColor provides MiuixTheme.colorScheme.onBackground,
            LocalStockPalette provides isStockPalette,
            LocalCmfPalette provides isCmfPalette,
            LocalTallyAppearance provides appearance,
            LocalBlurActive provides blurActive,
            LocalGlassActive provides glassActive,
            LocalIsDarkTheme provides isDark,
            LocalPageBackground provides pageBackground,
            content = content,
        )
    }
}
