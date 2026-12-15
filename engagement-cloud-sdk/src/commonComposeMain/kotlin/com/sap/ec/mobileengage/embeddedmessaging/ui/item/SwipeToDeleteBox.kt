package com.sap.ec.mobileengage.embeddedmessaging.ui.item

import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun SwipeToDeleteBox(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundContent: @Composable RowScope.() -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val state = remember {
        AnchoredDraggableState(
            initialValue = SwipeValue.Visible,
            anchors = DraggableAnchors { SwipeValue.Visible at 0f },
        )
    }

    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Cancel) {
                state.snapTo(SwipeValue.Visible)
            }
        }
    }

    LaunchedEffect(state.settledValue) {
        if (state.settledValue == SwipeValue.Dismissed) {
            onDelete()
            state.snapTo(SwipeValue.Visible)
        }
    }

    Box(
        modifier = modifier.anchoredDraggable(
            state = state,
            orientation = Orientation.Horizontal,
            enabled = state.settledValue == SwipeValue.Visible,
            interactionSource = interactionSource,
            flingBehavior = AnchoredDraggableDefaults.flingBehavior(
                state = state,
                positionalThreshold = { distance -> distance * 0.3f },
            ),
        ),
        propagateMinConstraints = true,
    ) {
        Row(modifier = Modifier.matchParentSize(), content = backgroundContent)
        Row(
            modifier = Modifier
                .onSizeChanged { size ->
                    state.updateAnchors(
                        newAnchors = DraggableAnchors {
                            SwipeValue.Visible at 0f
                            if (size.width > 0) {
                                SwipeValue.Dismissed at -size.width.toFloat()
                            }
                        },
                        newTarget = SwipeValue.Visible,
                    )
                    scope.launch { state.snapTo(SwipeValue.Visible) }
                }
                .offset { IntOffset(state.requireOffset().roundToInt(), 0) },
            content = content,
        )
    }
}

private enum class SwipeValue {
    Visible,
    Dismissed,
}
