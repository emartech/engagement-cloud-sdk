package com.sap.ec.mobileengage.embeddedmessaging.ui.item

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.decodeToImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.DEFAULT_PADDING
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.MESSAGE_ITEM_HORIZONTAL_PADDING
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.MESSAGE_ITEM_IMAGE_SIZE
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.MESSAGE_ITEM_VERTICAL_PADDING
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.READ_MESSAGE_LEAD_FONT_WEIGHT
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.READ_MESSAGE_TITLE_FONT_WEIGHT
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.TIMESTAMP_FONT_WEIGHT
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.UNREAD_MESSAGE_LEAD_FONT_WEIGHT
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.UNREAD_MESSAGE_TITLE_FONT_WEIGHT
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Dimensions.ZERO_PADDING
import com.sap.ec.mobileengage.embeddedmessaging.ui.EmbeddedMessagingUiConstants.Shapes.ZERO_CORNER_RADIUS
import com.sap.ec.mobileengage.embeddedmessaging.ui.theme.EmbeddedMessagingTheme
import com.sap.ec.mobileengage.embeddedmessaging.ui.theme.LocalDesignValues
import com.sap.ec.mobileengage.embeddedmessaging.util.asFormattedTimestamp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive


@Composable
internal fun MessageItemView(viewModel: MessageItemViewModelApi, isSelected: Boolean = false, onClick: () -> Unit) {
    var imageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    val hasThumbnailImage = viewModel.imageUrl != null

    LaunchedEffect(viewModel.imageUrl) {
        imageBitmap = viewModel.imageUrl?.let {
            try {
                viewModel.fetchImage().decodeToImageBitmap().takeIf {
                    it.width > 0 && it.height > 0
                }
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                null
            }
        }
    }

    EmbeddedMessagingTheme {
        Card(
            shape = RoundedCornerShape(LocalDesignValues.current.messageItemCardCornerRadius),
            elevation = CardDefaults.cardElevation(LocalDesignValues.current.messageItemCardElevation),
            colors = if (isSelected) {
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            } else {
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                )
            },
            modifier = Modifier.clickable(onClick = { onClick() }),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    MESSAGE_ITEM_HORIZONTAL_PADDING,
                    MESSAGE_ITEM_VERTICAL_PADDING,
                ),
            ) {
                if (hasThumbnailImage) {
                    imageBitmap?.let {
                        Box(
                            modifier = Modifier
                                .size(MESSAGE_ITEM_IMAGE_SIZE)
                                .padding(DEFAULT_PADDING),
                        ) {
                            val alignment = if (it.height > it.width) {
                                Alignment.Center
                            } else {
                                Alignment.TopCenter
                            }
                            Image(
                                bitmap = it,
                                contentDescription = viewModel.imageAltText,
                                contentScale = ContentScale.Inside,
                                modifier = Modifier
                                    .fillMaxSize(1f)
                                    .clip(imageClipShape()),
                                alignment = alignment,
                            )
                        }
                    }
                        ?: LoadingSpinner()
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(
                            if (hasThumbnailImage) MESSAGE_ITEM_HORIZONTAL_PADDING else ZERO_PADDING,
                            MESSAGE_ITEM_VERTICAL_PADDING,
                        ),
                ) {
                    Text(
                        text = viewModel.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (viewModel.isNotOpened) UNREAD_MESSAGE_TITLE_FONT_WEIGHT else READ_MESSAGE_TITLE_FONT_WEIGHT,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 0.16.sp,
                    )
                    Text(
                        text = viewModel.lead,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (viewModel.isNotOpened) UNREAD_MESSAGE_LEAD_FONT_WEIGHT else READ_MESSAGE_LEAD_FONT_WEIGHT,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.27.sp,
                    )

                    Text(
                        text = viewModel.receivedAt.asFormattedTimestamp(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = TIMESTAMP_FONT_WEIGHT,
                        letterSpacing = 0.27.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun imageClipShape(): RoundedCornerShape {
    val fallbackShape = RoundedCornerShape(ZERO_CORNER_RADIUS)
    return when (LocalDesignValues.current.messageItemImageClipShape) {
        "Rectangle" -> fallbackShape

        "Circle" -> CircleShape

        "Rounded" -> RoundedCornerShape(LocalDesignValues.current.messageItemImageCornerRadius)

        "Custom" -> {
            val customShape = LocalDesignValues.current.messageItemCustomShape
            customShape?.let {
                RoundedCornerShape(
                    topStart = customShape.topStart.dp,
                    topEnd = customShape.topEnd.dp,
                    bottomStart = customShape.bottomStart.dp,
                    bottomEnd = customShape.bottomEnd.dp,
                )
            } ?: fallbackShape
        }

        else -> fallbackShape
    }
}

@Composable
internal fun LoadingSpinner() {
    EmbeddedMessagingTheme {
        CircularProgressIndicator(
            modifier = Modifier.size(MESSAGE_ITEM_IMAGE_SIZE),
        )
    }
}
