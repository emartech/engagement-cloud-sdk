package com.sap.ec.mobileengage.embeddedmessaging.ui.theme

import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.DEFAULT_ELEVATION
import org.jetbrains.compose.web.css.CSSColorValue
import org.jetbrains.compose.web.css.CSSNumeric
import org.jetbrains.compose.web.css.Color
import org.jetbrains.compose.web.css.StyleScope
import org.jetbrains.compose.web.css.px

internal data class CssColorVar(val name: String) {
    fun value(): CSSColorValue = Color("var($name)")
}

internal data class CssSizeVar(val name: String) {
    fun value(): String = "var($name)"
}

internal fun StyleScope.setVar(variable: CssColorVar, value: String) {
    property(variable.name, value)
}

internal fun StyleScope.setVar(variable: CssSizeVar, value: String) {
    property(variable.name, value)
}

internal object CssColorVars {
    val colorPrimary = CssColorVar("--sap-color-primary")
    val colorOnPrimary = CssColorVar("--sap-color-on-primary")
    val colorPrimaryContainer = CssColorVar("--sap-color-primary-container")
    val colorOnPrimaryContainer = CssColorVar("--sap-color-on-primary-container")

    val colorSecondary = CssColorVar("--sap-color-secondary")
    val colorOnSecondary = CssColorVar("--sap-color-on-secondary")
    val colorSecondaryContainer = CssColorVar("--sap-color-secondary-container")
    val colorOnSecondaryContainer = CssColorVar("--sap-color-on-secondary-container")

    val colorTertiary = CssColorVar("--sap-color-tertiary")
    val colorOnTertiary = CssColorVar("--sap-color-on-tertiary")
    val colorTertiaryContainer = CssColorVar("--sap-color-tertiary-container")
    val colorOnTertiaryContainer = CssColorVar("--sap-color-on-tertiary-container")

    val colorError = CssColorVar("--sap-color-error")
    val colorOnError = CssColorVar("--sap-color-on-error")
    val colorErrorContainer = CssColorVar("--sap-color-error-container")
    val colorOnErrorContainer = CssColorVar("--sap-color-on-error-container")

    val colorBackground = CssColorVar("--sap-color-background")
    val colorOnBackground = CssColorVar("--sap-color-on-background")
    val colorSurface = CssColorVar("--sap-color-surface")
    val colorOnSurface = CssColorVar("--sap-color-on-surface")
    val colorSurfaceVariant = CssColorVar("--sap-color-surface-variant")
    val colorOnSurfaceVariant = CssColorVar("--sap-color-on-surface-variant")

    val colorSurfaceContainer = CssColorVar("--sap-color-surface-container")
    val colorSurfaceContainerHigh = CssColorVar("--sap-color-surface-container-high")
    val colorSurfaceContainerHighest = CssColorVar("--sap-color-surface-container-highest")
    val colorSurfaceContainerLow = CssColorVar("--sap-color-surface-container-low")
    val colorSurfaceContainerLowest = CssColorVar("--sap-color-surface-container-lowest")
    val colorSurfaceDim = CssColorVar("--sap-color-surface-dim")
    val colorSurfaceBright = CssColorVar("--sap-color-surface-bright")
    val colorSurfaceTint = CssColorVar("--sap-color-surface-tint")

    val colorOutline = CssColorVar("--sap-color-outline")
    val colorOutlineVariant = CssColorVar("--sap-color-outline-variant")

    val colorInverseSurface = CssColorVar("--sap-color-inverse-surface")
    val colorInverseOnSurface = CssColorVar("--sap-color-inverse-on-surface")
    val colorInversePrimary = CssColorVar("--sap-color-inverse-primary")

    val colorScrim = CssColorVar("--sap-color-scrim")

    val colorPrimaryFixed = CssColorVar("--sap-color-colorPrimaryFixed")
    val colorPrimaryFixedDim = CssColorVar("--sap-color-colorPrimaryFixedDim")
    val colorOnPrimaryFixed = CssColorVar("--sap-color-colorOnPrimaryFixed")
    val colorOnPrimaryFixedVariant = CssColorVar("--sap-color-colorOnPrimaryFixedVariant")
    val colorSecondaryFixed = CssColorVar("--sap-color-colorSecondaryFixed")
    val colorSecondaryFixedDim = CssColorVar("--sap-color-colorSecondaryFixedDim")
    val colorOnSecondaryFixed = CssColorVar("--sap-color-colorOnSecondaryFixed")
    val colorOnSecondaryFixedVariant = CssColorVar("--sap-color-colorOnSecondaryFixedVariant")
    val colorTertiaryFixed = CssColorVar("--sap-color-colorTertiaryFixed")
    val colorTertiaryFixedDim = CssColorVar("--sap-color-colorTertiaryFixedDim")
    val colorOnTertiaryFixed = CssColorVar("--sap-color-colorOnTertiaryFixed")
    val colorOnTertiaryFixedVariant = CssColorVar("--sap-color-colorOnTertiaryFixedVariant")
}

internal object CssFontVars {
    val fontSizeDisplayLarge = CssSizeVar("--sap-font-size-display-large")
    val fontSizeDisplayMedium = CssSizeVar("--sap-font-size-display-medium")
    val fontSizeDisplaySmall = CssSizeVar("--sap-font-size-display-small")
    val fontSizeHeadlineLarge = CssSizeVar("--sap-font-size-headline-large")
    val fontSizeHeadlineMedium = CssSizeVar("--sap-font-size-headline-medium")
    val fontSizeHeadlineSmall = CssSizeVar("--sap-font-size-headline-small")
    val fontSizeTitleLarge = CssSizeVar("--sap-font-size-title-large")
    val fontSizeTitleMedium = CssSizeVar("--sap-font-size-title-medium")
    val fontSizeTitleSmall = CssSizeVar("--sap-font-size-title-small")
    val fontSizeBodyLarge = CssSizeVar("--sap-font-size-body-large")
    val fontSizeBodyMedium = CssSizeVar("--sap-font-size-body-medium")
    val fontSizeBodySmall = CssSizeVar("--sap-font-size-body-small")
    val fontSizeLabelLarge = CssSizeVar("--sap-font-size-label-large")
    val fontSizeLabelMedium = CssSizeVar("--sap-font-size-label-medium")
    val fontSizeLabelSmall = CssSizeVar("--sap-font-size-label-small")
}

internal object CssMiscVars {
    var buttonBoxShadow: String = "0 2px $DEFAULT_ELEVATION rgba(0,0,0,0.1)"
}

internal object CssShapeVars {
    val borderRadiusExtraSmallTopStart = CssSizeVar("--sap-corner-radius-extra-small-top-start")
    val borderRadiusExtraSmallTopEnd = CssSizeVar("--sap-corner-radius-extra-small-top-end")
    val borderRadiusExtraSmallBottomStart = CssSizeVar("--sap-corner-radius-extra-small-bottom-start")
    val borderRadiusExtraSmallBottomEnd = CssSizeVar("--sap-corner-radius-extra-small-bottom-end")

    val borderRadiusSmallTopStart = CssSizeVar("--sap-corner-radius-small-top-start")
    val borderRadiusSmallTopEnd = CssSizeVar("--sap-corner-radius-small-top-end")
    val borderRadiusSmallBottomStart = CssSizeVar("--sap-corner-radius-small-bottom-start")
    val borderRadiusSmallBottomEnd = CssSizeVar("--sap-corner-radius-small-bottom-end")

    val borderRadiusMediumTopStart = CssSizeVar("--sap-corner-radius-medium-top-start")
    val borderRadiusMediumTopEnd = CssSizeVar("--sap-corner-radius-medium-top-end")
    val borderRadiusMediumBottomStart = CssSizeVar("--sap-corner-radius-medium-bottom-start")
    val borderRadiusMediumBottomEnd = CssSizeVar("--sap-corner-radius-medium-bottom-end")

    val borderRadiusLargeTopStart = CssSizeVar("--sap-corner-radius-large-top-start")
    val borderRadiusLargeTopEnd = CssSizeVar("--sap-corner-radius-large-top-end")
    val borderRadiusLargeBottomStart = CssSizeVar("--sap-corner-radius-large-bottom-start")
    val borderRadiusLargeBottomEnd = CssSizeVar("--sap-corner-radius-large-bottom-end")

    val borderRadiusExtraLargeTopStart = CssSizeVar("--sap-corner-radius-extra-large-top-start")
    val borderRadiusExtraLargeTopEnd = CssSizeVar("--sap-corner-radius-extra-large-top-end")
    val borderRadiusExtraLargeBottomStart = CssSizeVar("--sap-corner-radius-extra-large-bottom-start")
    val borderRadiusExtraLargeBottomEnd = CssSizeVar("--sap-corner-radius-extra-large-bottom-end")
}

internal object DefaultFontVars {
    val fontSizeDisplayLarge: CSSNumeric = 56.px
    val fontSizeDisplayMedium: CSSNumeric = 44.px
    val fontSizeDisplaySmall: CSSNumeric = 36.px
    val fontSizeHeadlineLarge: CSSNumeric = 32.px
    val fontSizeHeadlineMedium: CSSNumeric = 28.px
    val fontSizeHeadlineSmall: CSSNumeric = 24.px
    val fontSizeTitleLarge: CSSNumeric = 24.px
    val fontSizeTitleMedium: CSSNumeric = 17.px
    val fontSizeTitleSmall: CSSNumeric = 14.px
    val fontSizeBodyLarge: CSSNumeric = 17.px
    val fontSizeBodyMedium: CSSNumeric = 15.px
    val fontSizeBodySmall: CSSNumeric = 13.px
    val fontSizeLabelLarge: CSSNumeric = 17.px
    val fontSizeLabelMedium: CSSNumeric = 15.px
    val fontSizeLabelSmall: CSSNumeric = 10.px
}
