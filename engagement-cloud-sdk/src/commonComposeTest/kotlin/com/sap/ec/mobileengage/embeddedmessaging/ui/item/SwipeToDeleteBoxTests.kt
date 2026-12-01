package com.sap.ec.mobileengage.embeddedmessaging.ui.item

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sap.ec.mobileengage.embeddedmessaging.ui.list.AdaptiveCardContainer
import com.sap.ec.mobileengage.embeddedmessaging.ui.translation.StringResources
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SwipeToDeleteBoxTests {
    @Test
    fun resizeThroughZeroWidth_doesNotRequestDeletion() = runComposeUiTest {
        var width by mutableStateOf(320.dp)
        var deleteRequests = 0
        setContent {
            LookaheadScope {
                SwipeToDeleteBox(
                    onDelete = { deleteRequests++ },
                    modifier = Modifier.requiredWidth(width).height(80.dp),
                    backgroundContent = {}
                ) {
                    Box(Modifier.fillMaxSize().testTag("message"))
                }
            }
        }

        repeat(3) {
            listOf(0.dp, 240.dp, 400.dp, 320.dp).forEach { newWidth ->
                runOnIdle { width = newWidth }
                waitForIdle()
                assertEquals(0, deleteRequests)
            }
        }
        onNodeWithTag("message").performTouchInput { swipeLeftSlowly() }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    @Test
    fun tapThenResize_doesNotRequestDeletion() = runComposeUiTest {
        var width by mutableStateOf(320.dp)
        var deleteRequests = 0
        var clicks = 0
        setContent {
            LookaheadScope {
                SwipeToDeleteBox(
                    onDelete = { deleteRequests++ },
                    modifier = Modifier.requiredWidth(width).height(80.dp),
                    backgroundContent = {}
                ) {
                    Box(Modifier.fillMaxSize().testTag("message").clickable { clicks++ })
                }
            }
        }

        onNodeWithTag("message").performTouchInput { click() }
        runOnIdle { width = 240.dp }
        runOnIdle {
            assertEquals(1, clicks)
            assertEquals(0, deleteRequests)
        }
    }

    @Test
    fun completedSwipe_requestsDeletionOnce_andAllowsAnotherSwipe() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        repeat(2) { index ->
            onNodeWithTag("message").performTouchInput { swipeLeftSlowly() }
            runOnIdle { assertEquals(index + 1, deleteRequests) }
        }
    }

    @Test
    fun crossingHalfwayWhilePressed_doesNotRequestDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            down(Offset(width * 0.9f, centerY))
            moveTo(Offset(width * 0.2f, centerY), delayMillis = 400)
        }
        runOnIdle { assertEquals(0, deleteRequests) }
        onNodeWithTag("message").performTouchInput { up() }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    @Test
    fun swipingBackBeforeRelease_doesNotRequestDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            down(Offset(width * 0.9f, centerY))
            moveTo(Offset(width * 0.2f, centerY), delayMillis = 400)
            moveTo(Offset(width * 0.88f, centerY), delayMillis = 400)
            up()
        }
        runOnIdle { assertEquals(0, deleteRequests) }
    }

    @Test
    fun shortSlowSwipe_doesNotRequestDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            swipe(Offset(width * 0.8f, centerY), Offset(width * 0.65f, centerY), 1000)
        }
        runOnIdle { assertEquals(0, deleteRequests) }
    }

    @Test
    fun shortFastFling_requestsDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            swipe(Offset(width * 0.8f, centerY), Offset(width * 0.6f, centerY), 80)
        }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    @Test
    fun oppositeSwipe_doesNotRequestDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            swipe(Offset(width * 0.1f, centerY), Offset(width * 0.9f, centerY), 1000)
        }
        runOnIdle { assertEquals(0, deleteRequests) }
    }

    @Test
    fun verticalSwipe_doesNotRequestDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            swipe(Offset(centerX, height * 0.9f), Offset(centerX, height * 0.1f), 400)
        }
        runOnIdle { assertEquals(0, deleteRequests) }
    }

    @Test
    fun rightToLeftLayout_swipeRightRequestsDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage(layoutDirection = LayoutDirection.Rtl) { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            swipe(Offset(width * 0.1f, centerY), Offset(width * 0.9f, centerY), 1000)
        }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    @Test
    fun cancelledShortSwipe_doesNotRequestDeletion_andAllowsAnotherSwipe() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            down(Offset(width * 0.8f, centerY))
            moveTo(Offset(width * 0.65f, centerY), delayMillis = 400)
            cancel()
        }
        runOnIdle { assertEquals(0, deleteRequests) }
        onNodeWithTag("message").performTouchInput { swipeLeftSlowly() }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    @Test
    fun resizeDuringSwipe_doesNotRequestDeletion() = runComposeUiTest {
        var width by mutableStateOf(320.dp)
        var deleteRequests = 0
        setContent {
            LookaheadScope {
                SwipeToDeleteBox(
                    onDelete = { deleteRequests++ },
                    modifier = Modifier.requiredWidth(width).height(80.dp),
                    backgroundContent = {}
                ) {
                    Box(Modifier.fillMaxSize().testTag("message"))
                }
            }
        }

        onNodeWithTag("message").performTouchInput {
            down(Offset(this.width * 0.9f, centerY))
            moveTo(Offset(this.width * 0.2f, centerY), delayMillis = 400)
        }
        runOnIdle { width = 240.dp }
        onNodeWithTag("message").performTouchInput { up() }
        runOnIdle { assertEquals(0, deleteRequests) }
    }

    @Test
    fun cancelledSwipePastThreshold_doesNotRequestDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            down(Offset(width * 0.9f, centerY))
            moveTo(Offset(width * 0.2f, centerY), delayMillis = 400)
        }
        runOnIdle { assertEquals(0, deleteRequests) }
        onNodeWithTag("message").performTouchInput { cancel() }
        runOnIdle { assertEquals(0, deleteRequests) }
    }

    @Test
    fun slowSwipePastThirtyPercent_requestsDeletion() = runComposeUiTest {
        var deleteRequests = 0
        setMessage { deleteRequests++ }

        onNodeWithTag("message").performTouchInput {
            swipe(Offset(width * 0.9f, centerY), Offset(width * 0.5f, centerY), 2000)
        }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    @Test
    fun resizeDuringFling_doesNotRequestDeletion_andAllowsAnotherSwipe() = runComposeUiTest {
        var rowWidth by mutableStateOf(320.dp)
        var deleteRequests = 0
        setContent {
            LookaheadScope {
                SwipeToDeleteBox(
                    onDelete = { deleteRequests++ },
                    modifier = Modifier.requiredWidth(rowWidth).height(80.dp),
                    backgroundContent = {}
                ) {
                    Box(Modifier.fillMaxSize().testTag("message"))
                }
            }
        }

        mainClock.autoAdvance = false
        onNodeWithTag("message").performTouchInput {
            swipe(Offset(width * 0.8f, centerY), Offset(width * 0.6f, centerY), 80)
        }
        mainClock.advanceTimeByFrame()
        runOnIdle { rowWidth = 240.dp }
        mainClock.advanceTimeByFrame()
        mainClock.autoAdvance = true
        runOnIdle { assertEquals(0, deleteRequests) }
        onNodeWithTag("message").performTouchInput { swipeLeftSlowly() }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    @Test
    fun verticalSwipe_scrollsParentList_withoutRequestingDeletion() = runComposeUiTest {
        var deleteRequests = 0
        var scrolled = false
        setContent {
            val listState = rememberLazyListState()
            scrolled = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
            LazyColumn(state = listState, modifier = Modifier.requiredWidth(320.dp).height(240.dp).testTag("list")) {
                items(20, key = { it }) {
                    SwipeToDeleteBox(
                        onDelete = { deleteRequests++ },
                        modifier = Modifier.height(80.dp),
                        backgroundContent = {}
                    ) {
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
        }

        onNodeWithTag("list").performTouchInput {
            swipe(Offset(centerX, height * 0.9f), Offset(centerX, height * 0.1f), 400)
        }
        runOnIdle {
            assertTrue(scrolled)
            assertEquals(0, deleteRequests)
        }
    }

    @Test
    fun pendingConfirmation_survivesAdaptiveCardChange_andCanBeCancelled() = runComposeUiTest {
        var isTabletScale by mutableStateOf(false)
        var deletions = 0
        val strings = StringResources()
        setContent {
            AdaptiveCardContainer(isTabletScale) {
                var pending by rememberSaveable { mutableStateOf(false) }
                SwipeToDeleteBox(
                    onDelete = { pending = true },
                    modifier = Modifier.requiredWidth(320.dp).height(80.dp),
                    backgroundContent = {}
                ) {
                    Box(Modifier.fillMaxSize().testTag("message"))
                }
                if (pending) {
                    DeleteMessageItemConfirmationDialog(
                        onDismiss = { pending = false },
                        onConfirm = {
                            deletions++
                            pending = false
                        }
                    )
                }
            }
        }

        onNodeWithTag("message").performTouchInput { swipeLeftSlowly() }
        runOnIdle { isTabletScale = true }
        onNodeWithText(strings.deleteMessageDialogTitle).assertIsDisplayed()
        onNodeWithText(strings.deleteMessageDialogCancelButtonLabel).performClick()
        onNodeWithText(strings.deleteMessageDialogTitle).assertDoesNotExist()
        runOnIdle { assertEquals(0, deletions) }
        onNodeWithTag("message").performTouchInput { swipeLeftSlowly() }
        runOnIdle { isTabletScale = false }
        onNodeWithText(strings.deleteMessageDialogConfirmButtonLabel).performClick()
        runOnIdle { assertEquals(1, deletions) }
    }

    @OptIn(ExperimentalMaterial3AdaptiveApi::class)
    @Test
    fun openingDetailThenChangingPaneLayout_doesNotRequestDeletion() = runComposeUiTest {
        var isLandscape by mutableStateOf(false)
        var showDetail by mutableStateOf(false)
        var deleteRequests = 0
        setContent {
            ListDetailPaneScaffold(
                modifier = Modifier.requiredWidth(if (isLandscape) 900.dp else 400.dp).height(300.dp),
                directive = PaneScaffoldDirective.Default.copy(
                    maxHorizontalPartitions = if (isLandscape) 2 else 1
                ),
                value = ThreePaneScaffoldValue(
                    primary = if (showDetail) PaneAdaptedValue.Expanded else PaneAdaptedValue.Hidden,
                    secondary = if (isLandscape || !showDetail) PaneAdaptedValue.Expanded else PaneAdaptedValue.Hidden,
                    tertiary = PaneAdaptedValue.Hidden
                ),
                listPane = {
                    AnimatedPane {
                        AdaptiveCardContainer(isTabletScale = isLandscape) {
                            SwipeToDeleteBox(
                                onDelete = { deleteRequests++ },
                                modifier = Modifier.height(80.dp),
                                backgroundContent = {}
                            ) {
                                Box(Modifier.fillMaxSize().testTag("message").clickable { showDetail = true })
                            }
                        }
                    }
                },
                detailPane = { Box(Modifier.fillMaxSize()) }
            )
        }

        onNodeWithTag("message").performTouchInput { click() }
        repeat(3) {
            runOnIdle { isLandscape = true }
            runOnIdle { assertEquals(0, deleteRequests) }
            runOnIdle { isLandscape = false }
            runOnIdle { assertEquals(0, deleteRequests) }
        }
        runOnIdle { isLandscape = true }
        onNodeWithTag("message").performTouchInput { swipeLeftSlowly() }
        runOnIdle { assertEquals(1, deleteRequests) }
    }

    private fun ComposeUiTest.setMessage(
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        onDelete: () -> Unit
    ) {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                SwipeToDeleteBox(
                    onDelete = onDelete,
                    modifier = Modifier.requiredWidth(320.dp).height(80.dp),
                    backgroundContent = {}
                ) {
                    Box(Modifier.fillMaxSize().testTag("message"))
                }
            }
        }
    }

    private fun TouchInjectionScope.swipeLeftSlowly() {
        swipe(Offset(width * 0.9f, centerY), Offset(width * 0.1f, centerY), 1000)
    }
}
