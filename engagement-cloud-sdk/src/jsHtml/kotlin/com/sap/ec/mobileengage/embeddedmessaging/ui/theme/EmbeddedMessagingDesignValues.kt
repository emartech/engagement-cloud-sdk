package com.sap.ec.mobileengage.embeddedmessaging.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingConstants.Image.DEFAULT_IMAGE_CLIP_SHAPE
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.DEFAULT_ELEVATION
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.DEFAULT_PADDING
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.MESSAGE_ITEM_IMAGE_SIZE
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.ZERO_SPACING
import com.sap.ec.networking.clients.embedded.messaging.model.ShapeCornerRadius
import org.jetbrains.compose.web.css.CSSSizeValue
import org.jetbrains.compose.web.css.CSSUnit

@Immutable
internal data class EmbeddedMessagingDesignValues(
    val messageItemMargin: CSSSizeValue<CSSUnit.px> = DEFAULT_PADDING,
    val messageItemElevation: CSSSizeValue<CSSUnit.px> = DEFAULT_ELEVATION,

    val buttonElevation: CSSSizeValue<CSSUnit.px> = DEFAULT_ELEVATION,

    val listContentPadding: CSSSizeValue<CSSUnit.px> = DEFAULT_PADDING,
    val listItemSpacing: CSSSizeValue<CSSUnit.px> = ZERO_SPACING,

    val compactOverlayWidth: CSSSizeValue<CSSUnit.px>? = null,
    val compactOverlayMaxHeight: CSSSizeValue<CSSUnit.px>? = null,
    val compactOverlayCornerRadius: CSSSizeValue<CSSUnit.px> = DEFAULT_PADDING,
    val compactOverlayElevation: CSSSizeValue<CSSUnit.px> = DEFAULT_ELEVATION,

    val emptyStateImageUrl: String? = null,
    val messageItemImageHeight: CSSSizeValue<CSSUnit.px> = MESSAGE_ITEM_IMAGE_SIZE,
    val messageItemImageClipShape: String = DEFAULT_IMAGE_CLIP_SHAPE,
    val messageItemImageCornerRadius: CSSSizeValue<CSSUnit.px> = DEFAULT_PADDING,
    val messageItemCustomShape: ShapeCornerRadius? = null,
)

internal val LocalDesignValues = compositionLocalOf {
    EmbeddedMessagingDesignValues()
}
