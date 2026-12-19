package com.example.budgetapp.ui.appearance

import com.example.budgetapp.util.ThemeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TallyAppearanceTest {

    @Test
    fun normalizeUiScale_clampsAndHandlesNonFinite() {
        assertEquals(0.95f, normalizeUiScale(0.95f), 0.0001f)
        assertEquals(UI_SCALE_MIN, normalizeUiScale(0.2f), 0.0001f)
        assertEquals(UI_SCALE_MAX, normalizeUiScale(2.0f), 0.0001f)
        assertEquals(UI_SCALE_DEFAULT, normalizeUiScale(Float.NaN), 0.0001f)
        assertEquals(UI_SCALE_DEFAULT, normalizeUiScale(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(UI_SCALE_DEFAULT, normalizeUiScale(Float.NEGATIVE_INFINITY), 0.0001f)
    }

    @Test
    fun normalizeLiquidBlur_clampsAndHandlesNonFinite() {
        assertEquals(12f, normalizeLiquidBlur(12f), 0.0001f)
        assertEquals(LIQUID_BLUR_MIN, normalizeLiquidBlur(0f), 0.0001f)
        assertEquals(LIQUID_BLUR_MAX, normalizeLiquidBlur(99f), 0.0001f)
        assertEquals(LIQUID_BLUR_DEFAULT, normalizeLiquidBlur(Float.NaN), 0.0001f)
        assertEquals(LIQUID_BLUR_DEFAULT, normalizeLiquidBlur(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun normalized_clampsAllNumericRanges() {
        val raw = TallyAppearance(
            themeMode = 9,
            paletteStyle = 99,
            colorSpec = -3,
            keyColorIndex = 50,
            floatingNavBarStyle = 7,
            pagerInterceptionMode = -1,
            liquidBarBlurRadius = Float.NaN,
            uiScale = 5f,
            fontChoice = 99,
            fontScope = -5,
            fontWeight = 5000,
        )
        val normalized = raw.normalized()
        assertEquals(2, normalized.themeMode)
        assertEquals(PALETTE_STYLE_MAX, normalized.paletteStyle)
        assertEquals(0, normalized.colorSpec)
        assertEquals(KEY_COLOR_COUNT, normalized.keyColorIndex)
        assertEquals(2, normalized.floatingNavBarStyle)
        assertEquals(0, normalized.pagerInterceptionMode)
        assertEquals(LIQUID_BLUR_DEFAULT, normalized.liquidBarBlurRadius, 0.0001f)
        assertEquals(UI_SCALE_MAX, normalized.uiScale, 0.0001f)
        assertEquals(AppFonts.CUSTOM, normalized.fontChoice)
        assertEquals(AppFonts.SCOPE_ALL, normalized.fontScope)
        assertEquals(AppFonts.MAX_WEIGHT, normalized.fontWeight)
    }

    @Test
    fun legacyColorMode_roundTripsAllSixModes() {
        val modes = listOf(
            ThemeConfig.MIUIX_COLOR_SYSTEM,
            ThemeConfig.MIUIX_COLOR_LIGHT,
            ThemeConfig.MIUIX_COLOR_DARK,
            ThemeConfig.MIUIX_COLOR_MONET_SYSTEM,
            ThemeConfig.MIUIX_COLOR_MONET_LIGHT,
            ThemeConfig.MIUIX_COLOR_MONET_DARK,
        )
        modes.forEach { mode ->
            val migrated = TallyAppearanceStore.fromLegacyColorMode(mode)
            assertEquals(mode, migrated.toLegacyColorMode())
        }
    }

    @Test
    fun jsonCodec_roundTripsAndToleratesUnknownOrInvalid() {
        val original = TallyAppearance(
            themeMode = 2,
            monetEnabled = true,
            keyColorIndex = 3,
            paletteStyle = 4,
            colorSpec = 0,
            pureBlackDark = true,
            blurEnabled = true,
            useGlassStyle = false,
            floatingNavBar = true,
            floatingNavBarStyle = 2,
            liquidBarBlurRadius = 14f,
            swipeBackEnabled = false,
            pagerInterceptionMode = 0,
            uiScale = 0.9f,
            fontChoice = AppFonts.DOWNLOADED_SERIF,
            fontScope = AppFonts.SCOPE_TITLE,
            fontWeight = 700,
            predictiveBackEnabled = false,
            predictiveBackFix = true,
        )
        val encoded = TallyAppearanceStore.encodeJson(original)
        val decoded = TallyAppearanceStore.decodeJsonOrNull(encoded)
        assertEquals(original, decoded)

        val withUnknownKey = """{"themeMode":1,"monetEnabled":true,"futureField":"ignored","paletteStyle":999}"""
        val parsedUnknown = TallyAppearanceStore.decodeJsonOrNull(withUnknownKey)
        assertEquals(1, parsedUnknown?.themeMode)
        assertTrue(parsedUnknown?.monetEnabled == true)
        assertEquals(PALETTE_STYLE_MAX, parsedUnknown?.paletteStyle)

        assertNull(TallyAppearanceStore.decodeJsonOrNull(null))
        assertNull(TallyAppearanceStore.decodeJsonOrNull("   "))
        assertNull(TallyAppearanceStore.decodeJsonOrNull("{not-valid-json"))
    }
}
