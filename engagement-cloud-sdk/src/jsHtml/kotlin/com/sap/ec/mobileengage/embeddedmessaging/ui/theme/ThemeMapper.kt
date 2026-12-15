package com.sap.ec.mobileengage.embeddedmessaging.ui.theme

import androidx.compose.runtime.Composable
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingConstants
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.DEFAULT_ELEVATION
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.EXTRA_LARGE_CORNER_RADIUS
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.EXTRA_SMALL_CORNER_RADIUS
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.LARGE_CORNER_RADIUS
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.MEDIUM_CORNER_RADIUS
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.SMALL_CORNER_RADIUS
import com.sap.ec.networking.clients.embedded.messaging.model.MetaData
import com.sap.ec.networking.clients.embedded.messaging.model.Misc
import org.jetbrains.compose.web.css.px
import org.jetbrains.compose.web.dom.Style
import kotlin.math.roundToInt

internal class ThemeMapper(private val metaData: MetaData?) {

    @Composable
    fun generateThemeCSS() {
        val design = metaData?.design
        mapMiscStyles(design?.misc)

        val colors = design?.fillColor
        val typography = design?.text
        val shapes = design?.shapes

        Style {
            ":root" style {
                setVar(
                    CssColorVars.colorPrimary,
                    colors?.primary ?: EmbeddedMessagingConstants.ColorDefaults.PRIMARY,
                )
                setVar(
                    CssColorVars.colorOnPrimary,
                    colors?.onPrimary ?: EmbeddedMessagingConstants.ColorDefaults.ON_PRIMARY,
                )
                setVar(
                    CssColorVars.colorPrimaryContainer,
                    colors?.primaryContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.PRIMARY_CONTAINER,
                )
                setVar(
                    CssColorVars.colorOnPrimaryContainer,
                    colors?.onPrimaryContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_PRIMARY_CONTAINER,
                )
                setVar(
                    CssColorVars.colorSecondary,
                    colors?.secondary ?: EmbeddedMessagingConstants.ColorDefaults.SECONDARY,
                )
                setVar(
                    CssColorVars.colorOnSecondary,
                    colors?.onSecondary ?: EmbeddedMessagingConstants.ColorDefaults.ON_SECONDARY,
                )
                setVar(
                    CssColorVars.colorSecondaryContainer,
                    colors?.secondaryContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.SECONDARY_CONTAINER,
                )
                setVar(
                    CssColorVars.colorOnSecondaryContainer,
                    colors?.onSecondaryContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_SECONDARY_CONTAINER,
                )
                setVar(
                    CssColorVars.colorTertiary,
                    colors?.tertiary ?: EmbeddedMessagingConstants.ColorDefaults.TERTIARY,
                )
                setVar(
                    CssColorVars.colorOnTertiary,
                    colors?.onTertiary ?: EmbeddedMessagingConstants.ColorDefaults.ON_TERTIARY,
                )
                setVar(
                    CssColorVars.colorTertiaryContainer,
                    colors?.tertiaryContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.TERTIARY_CONTAINER,
                )
                setVar(
                    CssColorVars.colorOnTertiaryContainer,
                    colors?.onTertiaryContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_TERTIARY_CONTAINER,
                )
                setVar(
                    CssColorVars.colorError,
                    colors?.error ?: EmbeddedMessagingConstants.ColorDefaults.ERROR,
                )
                setVar(
                    CssColorVars.colorOnError,
                    colors?.onError ?: EmbeddedMessagingConstants.ColorDefaults.ON_ERROR,
                )
                setVar(
                    CssColorVars.colorErrorContainer,
                    colors?.errorContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.ERROR_CONTAINER,
                )
                setVar(
                    CssColorVars.colorOnErrorContainer,
                    colors?.onErrorContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_ERROR_CONTAINER,
                )
                setVar(
                    CssColorVars.colorBackground,
                    colors?.background ?: EmbeddedMessagingConstants.ColorDefaults.BACKGROUND,
                )
                setVar(
                    CssColorVars.colorOnBackground,
                    colors?.onBackground ?: EmbeddedMessagingConstants.ColorDefaults.ON_BACKGROUND,
                )
                setVar(
                    CssColorVars.colorSurface,
                    colors?.surface ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE,
                )
                setVar(
                    CssColorVars.colorOnSurface,
                    colors?.onSurface ?: EmbeddedMessagingConstants.ColorDefaults.ON_SURFACE,
                )
                setVar(
                    CssColorVars.colorSurfaceVariant,
                    colors?.surfaceVariant
                        ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_VARIANT,
                )
                setVar(
                    CssColorVars.colorOnSurfaceVariant,
                    colors?.onSurfaceVariant
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_SURFACE_VARIANT,
                )
                setVar(
                    CssColorVars.colorSurfaceContainer,
                    colors?.surfaceContainer
                        ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_CONTAINER,
                )
                setVar(
                    CssColorVars.colorSurfaceContainerHigh,
                    colors?.surfaceContainerHigh
                        ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_CONTAINER_HIGH,
                )
                setVar(
                    CssColorVars.colorSurfaceContainerHighest,
                    colors?.surfaceContainerHighest
                        ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_CONTAINER_HIGHEST,
                )
                setVar(
                    CssColorVars.colorSurfaceContainerLow,
                    colors?.surfaceContainerLow
                        ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_CONTAINER_LOW,
                )
                setVar(
                    CssColorVars.colorSurfaceContainerLowest,
                    colors?.surfaceContainerLowest
                        ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_CONTAINER_LOWEST,
                )
                setVar(
                    CssColorVars.colorSurfaceDim,
                    colors?.surfaceDim ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_DIM,
                )
                setVar(
                    CssColorVars.colorSurfaceBright,
                    colors?.surfaceBright ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_BRIGHT,
                )
                setVar(
                    CssColorVars.colorOutline,
                    colors?.outline ?: EmbeddedMessagingConstants.ColorDefaults.OUTLINE,
                )
                setVar(
                    CssColorVars.colorOutlineVariant,
                    colors?.outlineVariant
                        ?: EmbeddedMessagingConstants.ColorDefaults.OUTLINE_VARIANT,
                )
                setVar(
                    CssColorVars.colorInverseSurface,
                    colors?.inverseSurface
                        ?: EmbeddedMessagingConstants.ColorDefaults.INVERSE_SURFACE,
                )
                setVar(
                    CssColorVars.colorInverseOnSurface,
                    colors?.inverseOnSurface
                        ?: EmbeddedMessagingConstants.ColorDefaults.INVERSE_ON_SURFACE,
                )
                setVar(
                    CssColorVars.colorInversePrimary,
                    colors?.inversePrimary
                        ?: EmbeddedMessagingConstants.ColorDefaults.INVERSE_PRIMARY,
                )
                setVar(
                    CssColorVars.colorScrim,
                    colors?.scrim ?: EmbeddedMessagingConstants.ColorDefaults.SCRIM,
                )
                setVar(
                    CssColorVars.colorSurfaceTint,
                    colors?.surfaceTint ?: EmbeddedMessagingConstants.ColorDefaults.SURFACE_TINT,
                )
                setVar(
                    CssColorVars.colorPrimaryFixed,
                    colors?.primaryFixed ?: EmbeddedMessagingConstants.ColorDefaults.PRIMARY_FIXED,
                )
                setVar(
                    CssColorVars.colorPrimaryFixedDim,
                    colors?.primaryFixedDim
                        ?: EmbeddedMessagingConstants.ColorDefaults.PRIMARY_FIXED_DIM,
                )
                setVar(
                    CssColorVars.colorOnPrimaryFixed,
                    colors?.onPrimaryFixed
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_PRIMARY_FIXED,
                )
                setVar(
                    CssColorVars.colorOnPrimaryFixedVariant,
                    colors?.onPrimaryFixedVariant
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_PRIMARY_FIXED_VARIANT,
                )
                setVar(
                    CssColorVars.colorSecondaryFixed,
                    colors?.secondaryFixed
                        ?: EmbeddedMessagingConstants.ColorDefaults.SECONDARY_FIXED,
                )
                setVar(
                    CssColorVars.colorSecondaryFixedDim,
                    colors?.secondaryFixedDim
                        ?: EmbeddedMessagingConstants.ColorDefaults.SECONDARY_FIXED_DIM,
                )
                setVar(
                    CssColorVars.colorOnSecondaryFixed,
                    colors?.onSecondaryFixed
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_SECONDARY_FIXED,
                )
                setVar(
                    CssColorVars.colorOnSecondaryFixedVariant,
                    colors?.onSecondaryFixedVariant
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_SECONDARY_FIXED_VARIANT,
                )
                setVar(
                    CssColorVars.colorTertiaryFixed,
                    colors?.tertiaryFixed ?: EmbeddedMessagingConstants.ColorDefaults.TERTIARY_FIXED,
                )
                setVar(
                    CssColorVars.colorTertiaryFixedDim,
                    colors?.tertiaryFixedDim
                        ?: EmbeddedMessagingConstants.ColorDefaults.TERTIARY_FIXED_DIM,
                )
                setVar(
                    CssColorVars.colorOnTertiaryFixed,
                    colors?.onTertiaryFixed
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_TERTIARY_FIXED,
                )
                setVar(
                    CssColorVars.colorOnTertiaryFixedVariant,
                    colors?.onTertiaryFixedVariant
                        ?: EmbeddedMessagingConstants.ColorDefaults.ON_TERTIARY_FIXED_VARIANT,
                )

                setVar(
                    CssFontVars.fontSizeDisplayLarge,
                    typography?.displayLargeFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeDisplayLarge.toString(),
                )
                setVar(
                    CssFontVars.fontSizeDisplayMedium,
                    typography?.displayMediumFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeDisplayMedium.toString(),
                )
                setVar(
                    CssFontVars.fontSizeDisplaySmall,
                    typography?.displaySmallFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeDisplaySmall.toString(),
                )
                setVar(
                    CssFontVars.fontSizeHeadlineLarge,
                    typography?.headlineLargeFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeHeadlineLarge.toString(),
                )
                setVar(
                    CssFontVars.fontSizeHeadlineMedium,
                    typography?.headlineMediumFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeHeadlineMedium.toString(),
                )
                setVar(
                    CssFontVars.fontSizeHeadlineSmall,
                    typography?.headlineSmallFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeHeadlineSmall.toString(),
                )
                setVar(
                    CssFontVars.fontSizeTitleLarge,
                    typography?.titleLargeFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeTitleLarge.toString(),
                )
                setVar(
                    CssFontVars.fontSizeTitleMedium,
                    typography?.titleMediumFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeTitleMedium.toString(),
                )
                setVar(
                    CssFontVars.fontSizeTitleSmall,
                    typography?.titleSmallFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeTitleSmall.toString(),
                )
                setVar(
                    CssFontVars.fontSizeBodyLarge,
                    typography?.bodyLargeFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeBodyLarge.toString(),
                )
                setVar(
                    CssFontVars.fontSizeBodyMedium,
                    typography?.bodyMediumFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeBodyMedium.toString(),
                )
                setVar(
                    CssFontVars.fontSizeBodySmall,
                    typography?.bodySmallFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeBodySmall.toString(),
                )
                setVar(
                    CssFontVars.fontSizeLabelLarge,
                    typography?.labelLargeFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeLabelLarge.toString(),
                )
                setVar(
                    CssFontVars.fontSizeLabelMedium,
                    typography?.labelMediumFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeLabelMedium.toString(),
                )
                setVar(
                    CssFontVars.fontSizeLabelSmall,
                    typography?.labelSmallFontSize?.roundToInt()?.let { "${it}px" } ?: DefaultFontVars.fontSizeLabelSmall.toString(),
                )

                setVar(
                    CssShapeVars.borderRadiusExtraSmallTopStart,
                    shapes?.extraSmall?.topStart?.roundToInt()?.let { "${it}px" } ?: EXTRA_SMALL_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusExtraSmallTopEnd,
                    shapes?.extraSmall?.topEnd?.roundToInt()?.let { "${it}px" } ?: EXTRA_SMALL_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusExtraSmallBottomStart,
                    shapes?.extraSmall?.bottomStart?.roundToInt()?.let { "${it}px" } ?: EXTRA_SMALL_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusExtraSmallBottomEnd,
                    shapes?.extraSmall?.bottomEnd?.roundToInt()?.let { "${it}px" } ?: EXTRA_SMALL_CORNER_RADIUS.toString(),
                )

                setVar(
                    CssShapeVars.borderRadiusSmallTopStart,
                    shapes?.small?.topStart?.roundToInt()?.let { "${it}px" } ?: SMALL_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusSmallTopEnd,
                    shapes?.small?.topEnd?.roundToInt()?.let { "${it}px" } ?: SMALL_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusSmallBottomStart,
                    shapes?.small?.bottomStart?.roundToInt()?.let { "${it}px" } ?: SMALL_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusSmallBottomEnd,
                    shapes?.small?.bottomEnd?.roundToInt()?.let { "${it}px" } ?: SMALL_CORNER_RADIUS.toString(),
                )

                setVar(
                    CssShapeVars.borderRadiusMediumTopStart,
                    shapes?.medium?.topStart?.roundToInt()?.let { "${it}px" } ?: MEDIUM_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusMediumTopEnd,
                    shapes?.medium?.topEnd?.roundToInt()?.let { "${it}px" } ?: MEDIUM_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusMediumBottomStart,
                    shapes?.medium?.bottomStart?.roundToInt()?.let { "${it}px" } ?: MEDIUM_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusMediumBottomEnd,
                    shapes?.medium?.bottomEnd?.roundToInt()?.let { "${it}px" } ?: MEDIUM_CORNER_RADIUS.toString(),
                )

                setVar(
                    CssShapeVars.borderRadiusLargeTopStart,
                    shapes?.large?.topStart?.roundToInt()?.let { "${it}px" } ?: LARGE_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusLargeTopEnd,
                    shapes?.large?.topEnd?.roundToInt()?.let { "${it}px" } ?: LARGE_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusLargeBottomStart,
                    shapes?.large?.bottomStart?.roundToInt()?.let { "${it}px" } ?: LARGE_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusLargeBottomEnd,
                    shapes?.large?.bottomEnd?.roundToInt()?.let { "${it}px" } ?: LARGE_CORNER_RADIUS.toString(),
                )

                setVar(
                    CssShapeVars.borderRadiusExtraLargeTopStart,
                    shapes?.extraLarge?.topStart?.roundToInt()?.let { "${it}px" } ?: EXTRA_LARGE_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusExtraLargeTopEnd,
                    shapes?.extraLarge?.topEnd?.roundToInt()?.let { "${it}px" } ?: EXTRA_LARGE_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusExtraLargeBottomStart,
                    shapes?.extraLarge?.bottomStart?.roundToInt()?.let { "${it}px" } ?: EXTRA_LARGE_CORNER_RADIUS.toString(),
                )
                setVar(
                    CssShapeVars.borderRadiusExtraLargeBottomEnd,
                    shapes?.extraLarge?.bottomEnd?.roundToInt()?.let { "${it}px" } ?: EXTRA_LARGE_CORNER_RADIUS.toString(),
                )
            }
        }
    }

    fun mapMisc(metaData: MetaData?): EmbeddedMessagingDesignValues {
        val misc = metaData?.design?.misc

        return misc?.let {
            EmbeddedMessagingDesignValues(
                messageItemMargin = it.messageItemMargin.roundToInt().px,
                messageItemElevation = it.messageItemElevation.roundToInt().px,
                buttonElevation = it.buttonElevation.roundToInt().px,
                listContentPadding = it.listContentPadding.roundToInt().px,
                listItemSpacing = it.listItemSpacing.roundToInt().px,
                compactOverlayWidth = it.compactOverlayWidth.roundToInt().px,
                compactOverlayMaxHeight = it.compactOverlayMaxHeight.roundToInt().px,
                compactOverlayCornerRadius = it.compactOverlayCornerRadius.roundToInt().px,
                compactOverlayElevation = it.compactOverlayElevation.roundToInt().px,
                emptyStateImageUrl = it.emptyStateImageUrl,
                messageItemImageHeight = it.messageItemImageHeight.roundToInt().px,
                messageItemImageClipShape = it.messageItemImageClipShape,
                messageItemImageCornerRadius = it.messageItemImageCornerRadius.roundToInt().px,
                messageItemCustomShape = it.messageItemCustomShape,
            )
        } ?: EmbeddedMessagingDesignValues()
    }

    private fun mapMiscStyles(misc: Misc?) {
        CssMiscVars.buttonBoxShadow = "0 2px ${misc?.buttonElevation?.roundToInt() ?: DEFAULT_ELEVATION} rgba(0,0,0,0.1)"
    }
}
