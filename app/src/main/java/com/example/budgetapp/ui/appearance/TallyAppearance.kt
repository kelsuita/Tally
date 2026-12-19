package com.example.budgetapp.ui.appearance

import android.content.Context
import android.content.SharedPreferences
import com.example.budgetapp.util.ThemeConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val PALETTE_STYLE_MAX = 9
const val KEY_COLOR_COUNT = 7

val KEY_COLOR_VALUES = listOf(
    0xFF3482FF,
    0xFF36D167,
    0xFF7C4DFF,
    0xFFFFB21D,
    0xFFFF5722,
    0xFFE91E63,
    0xFF00BCD4,
)

val KEY_COLOR_LABELS = listOf(
    "经典蓝",
    "活力绿",
    "极光紫",
    "琥珀黄",
    "晨曦橙",
    "樱花粉",
    "碧海青",
)

val PALETTE_STYLE_LABELS = listOf(
    "TonalSpot",
    "Neutral",
    "Vibrant",
    "Expressive",
    "Rainbow",
    "FruitSalad",
    "Monochrome",
    "Fidelity",
    "Content",
    "Cmf",
)

val COLOR_SPEC_LABELS = listOf(
    "Spec 2021",
    "Spec 2025",
)

const val UI_SCALE_MIN = 0.8f
const val UI_SCALE_MAX = 1.1f
const val UI_SCALE_DEFAULT = 1.0f

const val LIQUID_BLUR_MIN = 2f
const val LIQUID_BLUR_MAX = 24f
const val LIQUID_BLUR_DEFAULT = 8f

fun normalizeUiScale(value: Float): Float =
    if (value.isFinite()) value.coerceIn(UI_SCALE_MIN, UI_SCALE_MAX) else UI_SCALE_DEFAULT

fun normalizeLiquidBlur(value: Float): Float =
    if (value.isFinite()) value.coerceIn(LIQUID_BLUR_MIN, LIQUID_BLUR_MAX) else LIQUID_BLUR_DEFAULT

/**
 * 对齐星愿（Starwish）的纯净 Miuix 0.9.5-rc06 外观配置模型。
 */
@Serializable
data class TallyAppearance(
    /** 0 = 跟随系统, 1 = 浅色, 2 = 深色 */
    val themeMode: Int = 0,
    /** Monet 动态取色开关 */
    val monetEnabled: Boolean = false,
    /** 0 = 系统壁纸动态色, 1..7 = 预置种子色 */
    val keyColorIndex: Int = 0,
    /** ThemePaletteStyle ordinal (0..9) */
    val paletteStyle: Int = 0,
    /** 0 = Spec2021, 1 = Spec2025 */
    val colorSpec: Int = 1,
    /** 深色模式纯黑背景（OLED 友好） */
    val pureBlackDark: Boolean = false,
    /** 运行时实时模糊开关（不支持 RuntimeShader 的设备会自动回退） */
    val blurEnabled: Boolean = true,
    /** 启用 OS4 Glass 顶栏/弹窗/抽屉材质（需要 blurEnabled 为 true） */
    val useGlassStyle: Boolean = true,
    /** 启用悬浮底部导航栏 */
    val floatingNavBar: Boolean = true,
    /** 0 = Miuix 原生悬浮, 1 = OS4 Glass, 2 = Liquid Glass 液态玻璃 */
    val floatingNavBarStyle: Int = 1,
    /** Liquid Glass 导航栏模糊半径（dp，渲染时转 px） */
    val liquidBarBlurRadius: Float = LIQUID_BLUR_DEFAULT,
    /** 侧滑返回 */
    val swipeBackEnabled: Boolean = true,
    /** Pager 手势模式：0 = 原生, 1 = CrossAxis 交叉轴拦截 */
    val pagerInterceptionMode: Int = 1,
    /** 全局 UI 缩放（0.8..1.1） */
    val uiScale: Float = UI_SCALE_DEFAULT,
    /** 底部导航可见性（沿用 Tally 旧 prefs 键） */
    val showBudgetTab: Boolean = true,
    val showAssetsTab: Boolean = true,
    val showDetailsTab: Boolean = true,
    /** 字体选择：0 = 跟随系统, 1 = 梦源宋体 Full VF, 2 = 自定义字体 */
    val fontChoice: Int = AppFonts.FOLLOW_SYSTEM,
    /** 字体作用范围：0 = 全部生效, 1 = 仅标题生效, 2 = 仅正文生效 */
    val fontScope: Int = AppFonts.SCOPE_ALL,
    /** 字体粗细（100..900，400 为默认常规） */
    val fontWeight: Int = AppFonts.DEFAULT_WEIGHT,
    /** 预测性返回开关（Android 13+） */
    val predictiveBackEnabled: Boolean = true,
    /** 预测性返回修复（Android 14+ 部分设备缺少逐帧进度补偿） */
    val predictiveBackFix: Boolean = false,
) {
    fun normalized(): TallyAppearance = copy(
        themeMode = themeMode.coerceIn(0, 2),
        paletteStyle = paletteStyle.coerceIn(0, PALETTE_STYLE_MAX),
        colorSpec = colorSpec.coerceIn(0, 1),
        keyColorIndex = keyColorIndex.coerceIn(0, KEY_COLOR_COUNT),
        floatingNavBarStyle = floatingNavBarStyle.coerceIn(0, 2),
        pagerInterceptionMode = pagerInterceptionMode.coerceIn(0, 1),
        liquidBarBlurRadius = normalizeLiquidBlur(liquidBarBlurRadius),
        uiScale = normalizeUiScale(uiScale),
        fontChoice = fontChoice.coerceIn(AppFonts.FOLLOW_SYSTEM, AppFonts.CUSTOM),
        fontScope = fontScope.coerceIn(AppFonts.SCOPE_ALL, AppFonts.SCOPE_BODY),
        fontWeight = AppFonts.normalizeWeight(fontWeight),
    )

    /** 兼容旧版 ThemeConfig 常量映射，用于通知小组件与系统悬浮窗暗色判断 */
    fun toLegacyColorMode(): Int = when {
        monetEnabled && themeMode == 1 -> ThemeConfig.MIUIX_COLOR_MONET_LIGHT
        monetEnabled && themeMode == 2 -> ThemeConfig.MIUIX_COLOR_MONET_DARK
        monetEnabled -> ThemeConfig.MIUIX_COLOR_MONET_SYSTEM
        themeMode == 1 -> ThemeConfig.MIUIX_COLOR_LIGHT
        themeMode == 2 -> ThemeConfig.MIUIX_COLOR_DARK
        else -> ThemeConfig.MIUIX_COLOR_SYSTEM
    }
}

object TallyAppearanceStore {
    private const val KEY_APPEARANCE_JSON = "tally_appearance_v2_json"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)

    internal fun encodeJson(appearance: TallyAppearance): String =
        json.encodeToString(appearance.normalized())

    internal fun decodeJsonOrNull(raw: String?): TallyAppearance? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<TallyAppearance>(raw).normalized() }.getOrNull()
    }

    internal fun fromLegacyColorMode(legacyMode: Int): TallyAppearance {
        val themeMode = when (legacyMode) {
            ThemeConfig.MIUIX_COLOR_LIGHT, ThemeConfig.MIUIX_COLOR_MONET_LIGHT -> 1
            ThemeConfig.MIUIX_COLOR_DARK, ThemeConfig.MIUIX_COLOR_MONET_DARK -> 2
            else -> 0
        }
        val monet = legacyMode == ThemeConfig.MIUIX_COLOR_MONET_SYSTEM ||
            legacyMode == ThemeConfig.MIUIX_COLOR_MONET_LIGHT ||
            legacyMode == ThemeConfig.MIUIX_COLOR_MONET_DARK
        return TallyAppearance(
            themeMode = themeMode,
            monetEnabled = monet,
            keyColorIndex = 0,
        )
    }

    fun load(context: Context): TallyAppearance {
        val sp = prefs(context)
        val showBudget = sp.getBoolean("show_budget", true)
        val showAssets = sp.getBoolean("show_assets", true)
        val showDetails = sp.getBoolean("show_details", true)
        val base = decodeJsonOrNull(sp.getString(KEY_APPEARANCE_JSON, null))
            ?: migrateFromLegacy(sp)
        return base.normalized().copy(
            showBudgetTab = showBudget,
            showAssetsTab = showAssets,
            showDetailsTab = showDetails,
        )
    }

    fun save(context: Context, appearance: TallyAppearance) {
        val sp = prefs(context)
        val normalized = appearance.normalized()
        sp.edit()
            .putString(KEY_APPEARANCE_JSON, encodeJson(normalized))
            .putInt(ThemeConfig.KEY_THEME_MODE, ThemeConfig.THEME_MODE_MIUIX)
            .putInt(ThemeConfig.KEY_MIUIX_COLOR_MODE, normalized.toLegacyColorMode())
            .putBoolean("show_budget", normalized.showBudgetTab)
            .putBoolean("show_assets", normalized.showAssetsTab)
            .putBoolean("show_details", normalized.showDetailsTab)
            .apply()
    }

    private fun migrateFromLegacy(sp: SharedPreferences): TallyAppearance {
        val legacyMode = ThemeConfig.getSafeInt(sp, ThemeConfig.KEY_MIUIX_COLOR_MODE, ThemeConfig.MIUIX_COLOR_SYSTEM)
        return fromLegacyColorMode(legacyMode)
    }
}
