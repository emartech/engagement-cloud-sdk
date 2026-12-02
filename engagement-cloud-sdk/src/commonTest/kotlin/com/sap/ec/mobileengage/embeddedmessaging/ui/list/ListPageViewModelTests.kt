package com.sap.ec.mobileengage.embeddedmessaging.ui.list

import androidx.paging.PagingData
import com.sap.ec.api.SdkState
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.inputmode.InputModeProviderApi
import com.sap.ec.core.providers.platform.PlatformCategoryProviderApi
import com.sap.ec.core.util.DownloaderApi
import com.sap.ec.event.SdkEvent
import com.sap.ec.mobileengage.action.ActionFactoryApi
import com.sap.ec.mobileengage.action.models.ActionModel
import com.sap.ec.mobileengage.embeddedmessaging.EmbeddedMessagingContextApi
import com.sap.ec.mobileengage.embeddedmessaging.ui.item.MessageItemViewModelApi
import com.sap.ec.networking.clients.embedded.messaging.model.Category
import com.sap.ec.watchdog.connection.ConnectionWatchDog
import dev.mokkery.MockMode
import dev.mokkery.answering.calls
import dev.mokkery.answering.returns
import dev.mokkery.answering.sequentiallyReturns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalCoroutinesApi::class)
class ListPageViewModelTests {
    companion object {
        const val TEST_MESSAGE_ID = "test-message-id"
        const val PLATFORM_CATEGORY = "testCategory"
        const val TEST_ID = "testId"
        val testCategory = Category(TEST_ID, "testValue")
    }

    private lateinit var categories: MutableStateFlow<List<Category>>
    private lateinit var mockModel: ListPageModelApi
    private lateinit var mockDownloaderApi: DownloaderApi
    private lateinit var mockSdkEventDistributor: SdkEventDistributorApi
    private lateinit var mockActionFactory: ActionFactoryApi<ActionModel>
    private lateinit var viewModel: ListPageViewModel
    private lateinit var mockEmbeddedMessagingContext: EmbeddedMessagingContextApi
    private lateinit var mockPagerFactory: PagerFactoryApi
    private lateinit var mockTimestampProvider: InstantProvider
    private lateinit var mockConnectionWatchDog: ConnectionWatchDog
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var deletedMessageIds: MutableStateFlow<Set<String>>
    private lateinit var readMessageIds: MutableStateFlow<Set<String>>
    private lateinit var mockPlatformCategoryProvider: PlatformCategoryProviderApi
    private lateinit var mockInputModeProvider: InputModeProviderApi
    private lateinit var mockSdkContext: SdkContextApi

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        categories = MutableStateFlow(listOf(testCategory))
        mockModel = mock(MockMode.autofill)
        mockDownloaderApi = mock(MockMode.autofill)
        mockSdkEventDistributor = mock(MockMode.autofill)
        mockActionFactory = mock(MockMode.autofill)
        mockPagerFactory = mock(MockMode.autofill)
        mockTimestampProvider = mock(MockMode.autofill)
        mockConnectionWatchDog = mock(MockMode.autofill)
        mockEmbeddedMessagingContext = mock(MockMode.autofill)
        mockPlatformCategoryProvider = mock(MockMode.autofill)
        mockInputModeProvider = mock(MockMode.autofill)
        mockSdkContext = mock(MockMode.autofill)
        everySuspend { mockSdkContext.currentSdkState } returns MutableStateFlow(SdkState.Active)
        every { mockPlatformCategoryProvider.provide() } returns PLATFORM_CATEGORY
        every { mockInputModeProvider.hasTouchSupport() } returns true
        deletedMessageIds = MutableStateFlow(emptySet())
        readMessageIds = MutableStateFlow(emptySet())

        every { mockSdkEventDistributor.sdkEventFlow } returns MutableSharedFlow()

        viewModel = ListPageViewModel(
            embeddedMessagingContext = mockEmbeddedMessagingContext,
            timestampProvider = mockTimestampProvider,
            coroutineScope = CoroutineScope(SupervisorJob() + testDispatcher),
            pagerFactory = mockPagerFactory,
            connectionWatchDog = mockConnectionWatchDog,
            locallyDeletedMessageIds = deletedMessageIds,
            locallyOpenedMessageIds = readMessageIds,
            platformCategoryProvider = mockPlatformCategoryProvider,
            inputModeProvider = mockInputModeProvider,
            sdkEventDistributor = mockSdkEventDistributor,
            _categories = categories,
            sdkContext = mockSdkContext
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testSetFilterUnopenedOnly_shouldCallPagerFactory_withFilterUnopenedOnlyTrue() = runTest {
        viewModel.filterUnopenedOnly.value shouldBe false
        viewModel.selectedCategoryIds.value shouldBe emptySet()
        viewModel.categories.value shouldBe listOf(testCategory)

        every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
            PagingData.from(
                data = emptyList(),
                placeholdersBefore = 0,
                placeholdersAfter = 0
            )
        )

        viewModel.setFilterUnopenedOnly(true)

        val firstMessage = viewModel.messagePagingDataFlowFiltered.first()

        viewModel.filterUnopenedOnly.value shouldBe true
        firstMessage shouldNotBe null
        verify {
            mockPagerFactory.create(
                filterUnopenedOnly = true,
                selectedCategoryIds = viewModel.selectedCategoryIds.value.toList(),
                categories = any()
            )
        }
    }

    @Test
    fun testSetSelectCategoryIds_shouldCallPagerFactory_withCorrectSelectedCategoryIds() = runTest {
        val testId2 = "testId2"
        val testCategory2 = Category(testId2, "testValue2")
        categories.value = listOf(testCategory, testCategory2)

        viewModel.filterUnopenedOnly.value shouldBe false
        viewModel.selectedCategoryIds.value shouldBe emptySet()

        val selectedCategoryIds = setOf(TEST_ID, testId2, "3")

        every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
            PagingData.from(
                data = emptyList(),
                placeholdersBefore = 0,
                placeholdersAfter = 0
            )
        )

        viewModel.setSelectedCategoryIds(selectedCategoryIds)

        val firstMessage = viewModel.messagePagingDataFlowFiltered.first()

        viewModel.selectedCategoryIds.value shouldBe listOf(TEST_ID, testId2)

        firstMessage shouldNotBe null
        verify {
            mockPagerFactory.create(
                filterUnopenedOnly = false,
                selectedCategoryIds = listOf(TEST_ID, testId2),
                categories = any()
            )
        }
    }

    @Test
    fun testSetSelectCategoryIds_shouldOmit_nonExistingCategoryIds() = runTest {
        viewModel.filterUnopenedOnly.value shouldBe false
        viewModel.selectedCategoryIds.value shouldBe emptySet()

        val testCategoryIds = setOf(TEST_ID, "nonExistingId")

        every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
            PagingData.from(
                data = emptyList(),
                placeholdersBefore = 0,
                placeholdersAfter = 0
            )
        )

        viewModel.setSelectedCategoryIds(testCategoryIds)

        val firstMessage = viewModel.messagePagingDataFlowFiltered.first()

        viewModel.selectedCategoryIds.value shouldBe listOf(TEST_ID)

        firstMessage shouldNotBe null
        verify {
            mockPagerFactory.create(
                filterUnopenedOnly = false,
                selectedCategoryIds = listOf(TEST_ID),
                categories = any()
            )
        }
    }

    @Test
    fun testSetSelectCategoryIds_shouldClearMessageSelection_ifMessageCategoriesAreNotIncluded_inTheSet() =
        runTest {
            viewModel.filterUnopenedOnly.value shouldBe false
            viewModel.selectedCategoryIds.value shouldBe emptySet()
            viewModel.categories.value shouldBe listOf(testCategory)
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.categories } returns listOf(Category("5", "five"))

            val selectedCategoryIds = setOf("1", "2", "3")

            every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
                PagingData.from(
                    data = emptyList(),
                    placeholdersBefore = 0,
                    placeholdersAfter = 0
                )
            )

            viewModel.selectMessage(mockMessageViewModel) {}
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe mockMessageViewModel

            viewModel.setSelectedCategoryIds(selectedCategoryIds)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe null
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun testRefreshMessages_WithThrottling_shouldApplyThrottling_whenRequestIsTooFrequent() =
        runTest {
            var count = 0
            val canCallRefresh: () -> Unit = { count++ }

            val firstRequest = Clock.System.now()
            val secondRequestThatShouldBeThrottled = firstRequest.plus(2.seconds)
            val thirdRequest = firstRequest.plus(12.seconds)
            val fourthRequest = firstRequest.plus(25.seconds)

            every { mockTimestampProvider.provide() } sequentiallyReturns listOf(
                firstRequest,
                secondRequestThatShouldBeThrottled,
                thirdRequest,
                fourthRequest
            )
            every { mockEmbeddedMessagingContext.embeddedMessagingFrequencyCapSeconds } returns 10

            viewModel.refreshMessagesWithThrottling(canCallRefresh)
            count shouldBe 1

            viewModel.refreshMessagesWithThrottling(canCallRefresh)
            count shouldBe 1

            viewModel.refreshMessagesWithThrottling(canCallRefresh)
            count shouldBe 2
        }

    @Test
    fun testSelectMessage_shouldUpdateSelectedMessageAndCache_withoutNavigation_andHandleDefaultAction() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
            every { mockMessageViewModel.isNotOpened } returns true
            every { mockMessageViewModel.hasRichContent() } returns false
            everySuspend { mockMessageViewModel.tagMessageOpened() } returns Result.success(Unit)

            viewModel.selectedMessage.value shouldBe null

            var navigationCalled = false
            viewModel.selectMessage(mockMessageViewModel) {
                navigationCalled = true
            }

            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe mockMessageViewModel
            navigationCalled shouldBe false
            readMessageIds.value shouldBe setOf(TEST_MESSAGE_ID)
            verifySuspend {
                mockMessageViewModel.handleDefaultAction()
            }
        }

    @Test
    fun testSelectMessage_shouldCallNavigationCallback_whenMessageShouldNavigateToDetailView_andNotHandleDefaultAction() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
            every { mockMessageViewModel.isNotOpened } returns true
            every { mockMessageViewModel.hasRichContent() } returns true
            everySuspend { mockMessageViewModel.tagMessageOpened() } returns Result.success(Unit)

            var navigationCalled = false
            viewModel.selectMessage(mockMessageViewModel) {
                navigationCalled = true
            }

            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe mockMessageViewModel
            navigationCalled shouldBe true
            readMessageIds.value shouldBe setOf(TEST_MESSAGE_ID)
            verifySuspend(VerifyMode.exactly(0)) {
                mockMessageViewModel.handleDefaultAction()
            }
        }

    @Test
    fun testSelectMessage_shouldCall_tagMessageRead_ifTheMessage_isNotOpened_andNotInLocallyOpened() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
            every { mockMessageViewModel.isNotOpened } returns true
            everySuspend { mockMessageViewModel.tagMessageOpened() } returns Result.success(Unit)

            viewModel.selectMessage(mockMessageViewModel) {}

            testDispatcher.scheduler.advanceUntilIdle()

            verifySuspend { mockMessageViewModel.tagMessageOpened() }
        }

    @Test
    fun testSelectMessage_shouldNotCall_tagMessageRead_ifTheMessage_read() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
            every { mockMessageViewModel.isNotOpened } returns false
            everySuspend { mockMessageViewModel.tagMessageOpened() } returns Result.success(Unit)

            viewModel.selectMessage(mockMessageViewModel) {}
            testDispatcher.scheduler.advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(0)) { mockMessageViewModel.tagMessageOpened() }
        }

    @Test
    fun testSelectMessage_shouldNotCall_tagMessageRead_ifTheMessage_isNotOpened_butIncludedInLocallyOpened() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
            every { mockMessageViewModel.isNotOpened } returns true
            everySuspend { mockMessageViewModel.tagMessageOpened() } returns Result.success(Unit)

            viewModel.selectMessage(mockMessageViewModel) {}
            testDispatcher.scheduler.advanceUntilIdle()

            readMessageIds.value shouldBe setOf(TEST_MESSAGE_ID)

            viewModel.selectMessage(mockMessageViewModel) {}
            testDispatcher.scheduler.advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(1)) { mockMessageViewModel.tagMessageOpened() }
        }

    @Test
    fun testDeleteMessage_shouldCallMessageViewModel_deleteMessage_andUpdateDeletedMessageIdsFilter() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
            everySuspend { mockMessageViewModel.deleteMessage() } returns Result.success(Unit)

            every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
                PagingData.from(
                    data = listOf(mockMessageViewModel),
                    placeholdersBefore = 0,
                    placeholdersAfter = 0
                )
            )

            val pagingDataList = mutableListOf<PagingData<MessageItemViewModelApi>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.messagePagingDataFlowFiltered.collect {
                    pagingDataList.add(it)
                }
            }

            viewModel.deleteMessage(mockMessageViewModel)
            advanceUntilIdle()

            pagingDataList.size shouldBe 1
            verify(VerifyMode.exactly(1)) {
                mockPagerFactory.create(any(), any(), any())
            }
            verifySuspend {
                mockMessageViewModel.deleteMessage()
            }
            deletedMessageIds.value shouldBe setOf(TEST_MESSAGE_ID)
        }

    @Test
    fun testDeleteMessage_shouldClearMessageSelection_whenDeleteSucceeded_andSelectedMessageWasDeleted() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
            everySuspend { mockMessageViewModel.deleteMessage() } returns Result.success(Unit)

            viewModel.selectMessage(mockMessageViewModel) {}
            advanceUntilIdle()
            viewModel.deleteMessage(mockMessageViewModel)
            advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe null
            verifySuspend {
                mockMessageViewModel.deleteMessage()
            }
            deletedMessageIds.value shouldBe setOf(TEST_MESSAGE_ID)
        }

    @Test
    fun testTagMessageRead_shouldTagMessageRead_whenNotAlreadyRead() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.isRead } returns false
            everySuspend { mockMessageViewModel.tagMessageRead() } returns Result.success(Unit)

            viewModel.tagMessageRead(mockMessageViewModel) shouldBe Result.success(Unit)

            verifySuspend {
                mockMessageViewModel.tagMessageRead()
            }
        }

    @Test
    fun testTagMessageRead_shouldReturnSuccess_whenAlreadyRead() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.isRead } returns true

            viewModel.tagMessageRead(mockMessageViewModel) shouldBe Result.success(Unit)

            verifySuspend(VerifyMode.exactly(0)) {
                mockMessageViewModel.tagMessageRead()
            }
        }

    @Test
    fun testClearSelection_shouldSetSelectedMessageAndCacheToNull() = runTest {
        val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
        every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
        every { mockMessageViewModel.hasRichContent() } returns false

        viewModel.selectMessage(mockMessageViewModel) {}
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.selectedMessage.value shouldNotBe null

        viewModel.clearMessageSelection()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.selectedMessage.value shouldBe null
    }

    @Test
    fun testSelectMessage_shouldCancelPreviousSelection_andOnlyApplyLastMessageSideEffects_whenCalledRapidly() =
        runTest {
            val mockMessageA = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageA.id } returns "msg-a"
            every { mockMessageA.isNotOpened } returns true
            every { mockMessageA.hasRichContent() } returns false
            everySuspend { mockMessageA.tagMessageOpened() } calls {
                delay(1000.milliseconds)
                Result.success(Unit)
            }

            val mockMessageB = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageB.id } returns "msg-b"
            every { mockMessageB.isNotOpened } returns true
            every { mockMessageB.hasRichContent() } returns false
            everySuspend { mockMessageB.tagMessageOpened() } returns Result.success(Unit)

            viewModel.selectMessage(mockMessageA) {}
            viewModel.selectMessage(mockMessageB) {}
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe mockMessageB
            readMessageIds.value shouldBe setOf("msg-b")
            verifySuspend(VerifyMode.exactly(0)) { mockMessageA.handleDefaultAction() }
            verifySuspend { mockMessageB.handleDefaultAction() }
        }

    @Test
    fun testClearMessageSelection_shouldCancelInFlightSelectionCoroutine() =
        runTest {
            val mockMessageA = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageA.id } returns "msg-a"
            every { mockMessageA.isNotOpened } returns true
            every { mockMessageA.hasRichContent() } returns false
            everySuspend { mockMessageA.tagMessageOpened() } calls {
                delay(1000.milliseconds)
                Result.success(Unit)
            }

            viewModel.selectMessage(mockMessageA) {}
            viewModel.clearMessageSelection()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe null
            readMessageIds.value shouldBe emptySet()
            verifySuspend(VerifyMode.exactly(0)) { mockMessageA.handleDefaultAction() }
        }

    @Test
    fun testSelectMessage_shouldNotCorruptLocallyOpenedMessageIds_whenStaleTagMessageOpenedCompletes() =
        runTest {
            val mockMessageA = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageA.id } returns "msg-a"
            every { mockMessageA.isNotOpened } returns true
            every { mockMessageA.hasRichContent() } returns true
            everySuspend { mockMessageA.tagMessageOpened() } calls {
                delay(1000.milliseconds)
                Result.success(Unit)
            }

            val mockMessageB = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageB.id } returns "msg-b"
            every { mockMessageB.isNotOpened } returns true
            every { mockMessageB.hasRichContent() } returns true
            everySuspend { mockMessageB.tagMessageOpened() } returns Result.success(Unit)

            var navigationCountA = 0
            var navigationCountB = 0
            viewModel.selectMessage(mockMessageA) { navigationCountA++ }
            viewModel.selectMessage(mockMessageB) { navigationCountB++ }
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe mockMessageB
            readMessageIds.value shouldBe setOf("msg-b")
            navigationCountA shouldBe 0
            navigationCountB shouldBe 1
        }

    @Test
    fun testSelectMessage_shouldNotInvokeHandleDefaultAction_whenMessageDeselectedBeforeActionRuns() =
        runTest {
            val mockMessageA = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageA.id } returns "msg-a"
            every { mockMessageA.isNotOpened } returns false
            every { mockMessageA.hasRichContent() } returns false
            everySuspend { mockMessageA.handleDefaultAction() } calls { delay(500.milliseconds) }

            val mockMessageB = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageB.id } returns "msg-b"
            every { mockMessageB.isNotOpened } returns false
            every { mockMessageB.hasRichContent() } returns false
            everySuspend { mockMessageB.handleDefaultAction() } calls { }

            viewModel.selectMessage(mockMessageA) {}
            viewModel.selectMessage(mockMessageB) {}
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.selectedMessage.value shouldBe mockMessageB
            verifySuspend(VerifyMode.exactly(0)) { mockMessageA.handleDefaultAction() }
            verifySuspend { mockMessageB.handleDefaultAction() }
        }

    @Test
    fun testOpenCategorySelector_shouldSetShowCategorySelectorToTrue() = runTest {
        viewModel.showCategorySelector.value shouldBe false

        viewModel.openCategorySelector()

        viewModel.showCategorySelector.value shouldBe true
    }

    @Test
    fun testCloseCategorySelector_shouldSetShowCategorySelectorToFalse() = runTest {
        viewModel.openCategorySelector()
        viewModel.showCategorySelector.value shouldBe true

        viewModel.closeCategorySelector()

        viewModel.showCategorySelector.value shouldBe false
    }

    @Test
    fun testApplyCategorySelection_shouldSetCategoryIdsAndCloseDialog() = runTest {
        val selectedCategoryIds = setOf(TEST_ID)

        every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
            PagingData.from(
                data = emptyList(),
                placeholdersBefore = 0,
                placeholdersAfter = 0
            )
        )

        viewModel.openCategorySelector()
        viewModel.showCategorySelector.value shouldBe true
        viewModel.selectedCategoryIds.value shouldBe emptySet()

        viewModel.applyCategorySelection(selectedCategoryIds)

        viewModel.selectedCategoryIds.value shouldBe selectedCategoryIds
        viewModel.showCategorySelector.value shouldBe false
    }

    @Test
    fun testHasFiltersApplied_shouldReturnTrue_whenFilterUnopenedOnlyIsTrue() = runTest {
        every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
            PagingData.from(
                data = emptyList(),
                placeholdersBefore = 0,
                placeholdersAfter = 0
            )
        )

        viewModel.hasFiltersApplied.value shouldBe false

        viewModel.setFilterUnopenedOnly(true)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.hasFiltersApplied.value shouldBe true
    }

    @Test
    fun testHasFiltersApplied_shouldReturnTrue_whenSelectedCategoryIdsIsNotEmpty() = runTest {
        val selectedCategoryIds = setOf(TEST_ID)

        every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
            PagingData.from(
                data = emptyList(),
                placeholdersBefore = 0,
                placeholdersAfter = 0
            )
        )

        viewModel.hasFiltersApplied.value shouldBe false

        viewModel.setSelectedCategoryIds(selectedCategoryIds)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.hasFiltersApplied.value shouldBe true
    }

    @Test
    fun testHasFiltersApplied_shouldReturnTrue_whenBothFiltersAreApplied() = runTest {
        val selectedCategoryIds = setOf("3", "4")

        every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
            PagingData.from(
                data = emptyList(),
                placeholdersBefore = 0,
                placeholdersAfter = 0
            )
        )

        viewModel.hasFiltersApplied.value shouldBe false

        viewModel.setFilterUnopenedOnly(true)
        viewModel.setSelectedCategoryIds(selectedCategoryIds)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.hasFiltersApplied.value shouldBe true
    }

    @Test
    fun testHasFiltersApplied_shouldReturnFalse_whenNoFiltersAreApplied() = runTest {
        viewModel.hasFiltersApplied.value shouldBe false

        viewModel.setFilterUnopenedOnly(false)
        viewModel.setSelectedCategoryIds(emptySet())
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.hasFiltersApplied.value shouldBe false
    }

    @Test
    fun testClearAllFilters_shouldResetFilterUnopenedOnly_whenItWasTrue() = runTest {
        viewModel.setFilterUnopenedOnly(true)
        viewModel.filterUnopenedOnly.value shouldBe true

        viewModel.clearAllFilters()

        viewModel.filterUnopenedOnly.value shouldBe false
    }

    @Test
    fun testClearAllFilters_shouldResetSelectedCategoryIds_whenCategoriesWereSelected() = runTest {
        viewModel.setSelectedCategoryIds(setOf(TEST_ID))
        viewModel.selectedCategoryIds.value shouldBe setOf(TEST_ID)

        viewModel.clearAllFilters()

        viewModel.selectedCategoryIds.value shouldBe emptySet()
    }

    @Test
    fun testClearAllFilters_shouldResetBothFilters_whenBothWereActive() = runTest {
        viewModel.setFilterUnopenedOnly(true)
        viewModel.setSelectedCategoryIds(setOf(TEST_ID))
        viewModel.filterUnopenedOnly.value shouldBe true
        viewModel.selectedCategoryIds.value shouldBe setOf(TEST_ID)

        viewModel.clearAllFilters()

        viewModel.filterUnopenedOnly.value shouldBe false
        viewModel.selectedCategoryIds.value shouldBe emptySet()
    }

    @Test
    fun testClearAllFilters_shouldNotClearSelectedMessage() = runTest {
        val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
        every { mockMessageViewModel.id } returns TEST_MESSAGE_ID
        every { mockMessageViewModel.hasRichContent() } returns false
        viewModel.selectMessage(mockMessageViewModel) {}
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.selectedMessage.value shouldBe mockMessageViewModel

        viewModel.clearAllFilters()

        viewModel.selectedMessage.value shouldBe mockMessageViewModel
    }

    @Test
    fun testHasFiltersApplied_shouldEmitFalse_afterClearAllFilters_whenBothFiltersWereActive() =
        runTest {
            viewModel.setFilterUnopenedOnly(true)
            viewModel.setSelectedCategoryIds(setOf(TEST_ID))
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.hasFiltersApplied.value shouldBe true

            viewModel.clearAllFilters()
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.hasFiltersApplied.value shouldBe false
        }

    @Test
    fun platformCategory_shouldReturn_platformCategory_fromProvider() {
        viewModel.platformCategory shouldBe PLATFORM_CATEGORY
    }

    @Test
    fun hasTouchInput_shouldReturn_true_whenProviderReturnsTrue() {
        every { mockInputModeProvider.hasTouchSupport() } returns true

        viewModel.hasTouchInput shouldBe true
    }

    @Test
    fun hasTouchInput_shouldReturn_false_whenProviderReturnsFalse() {
        val falseProvider = mock<InputModeProviderApi>()
        every { falseProvider.hasTouchSupport() } returns false
        every { mockSdkEventDistributor.sdkEventFlow } returns MutableSharedFlow()
        every { mockPlatformCategoryProvider.provide() } returns PLATFORM_CATEGORY

        val viewModelWithNoTouch = ListPageViewModel(
            embeddedMessagingContext = mockEmbeddedMessagingContext,
            timestampProvider = mockTimestampProvider,
            coroutineScope = CoroutineScope(SupervisorJob() + testDispatcher),
            pagerFactory = mockPagerFactory,
            connectionWatchDog = mockConnectionWatchDog,
            locallyDeletedMessageIds = deletedMessageIds,
            locallyOpenedMessageIds = readMessageIds,
            platformCategoryProvider = mockPlatformCategoryProvider,
            inputModeProvider = falseProvider,
            sdkEventDistributor = mockSdkEventDistributor,
            _categories = categories,
            sdkContext = mockSdkContext
        )

        viewModelWithNoTouch.hasTouchInput shouldBe false
    }

    @Test
    fun testTriggerEmbeddedMessagingRefresh_shouldTriggerPagerRecreation_andClearSelectedMessage() =
        runTest {
            val mockMessageViewModel = mock<MessageItemViewModelApi>(MockMode.autofill)
            every { mockMessageViewModel.id } returns TEST_MESSAGE_ID

            val sdkEventFlow = MutableSharedFlow<SdkEvent>(replay = 1)
            every { mockSdkEventDistributor.sdkEventFlow } returns sdkEventFlow

            every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
                PagingData.from(
                    data = emptyList(),
                    placeholdersBefore = 0,
                    placeholdersAfter = 0
                )
            )

            val refreshViewModel = ListPageViewModel(
                embeddedMessagingContext = mockEmbeddedMessagingContext,
                timestampProvider = mockTimestampProvider,
                coroutineScope = CoroutineScope(SupervisorJob() + testDispatcher),
                pagerFactory = mockPagerFactory,
                connectionWatchDog = mockConnectionWatchDog,
                locallyDeletedMessageIds = deletedMessageIds,
                locallyOpenedMessageIds = readMessageIds,
                platformCategoryProvider = mockPlatformCategoryProvider,
                inputModeProvider = mockInputModeProvider,
                sdkEventDistributor = mockSdkEventDistributor,
                _categories = categories,
                sdkContext = mockSdkContext
            )

            val pagingDataList = mutableListOf<PagingData<MessageItemViewModelApi>>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                refreshViewModel.messagePagingDataFlowFiltered.collect {
                    pagingDataList.add(it)
                }
            }
            advanceUntilIdle()

            val initialCount = pagingDataList.size

            refreshViewModel.selectMessage(mockMessageViewModel) {}
            advanceUntilIdle()

            refreshViewModel.selectedMessage.value shouldBe mockMessageViewModel

            sdkEventFlow.emit(SdkEvent.Internal.EmbeddedMessaging.TriggerRefresh())
            advanceUntilIdle()

            pagingDataList.size shouldBe initialCount + 1

            refreshViewModel.selectedMessage.value shouldBe null
        }

    @Test
    fun testCurrentSdkStateChange_shouldTriggerPagerRecreation() =
        runTest {
            val sdkEventFlow = MutableSharedFlow<SdkEvent>(replay = 1)
            every { mockSdkEventDistributor.sdkEventFlow } returns sdkEventFlow

            every { mockPagerFactory.create(any(), any(), any()) } returns flowOf(
                PagingData.from(
                    data = emptyList(),
                    placeholdersBefore = 0,
                    placeholdersAfter = 0
                )
            )

            val currentSdkState = MutableStateFlow(SdkState.Active)
            everySuspend { mockSdkContext.currentSdkState } returns currentSdkState

            val viewModel = ListPageViewModel(
                embeddedMessagingContext = mockEmbeddedMessagingContext,
                timestampProvider = mockTimestampProvider,
                coroutineScope = CoroutineScope(SupervisorJob() + testDispatcher),
                pagerFactory = mockPagerFactory,
                connectionWatchDog = mockConnectionWatchDog,
                locallyDeletedMessageIds = deletedMessageIds,
                locallyOpenedMessageIds = readMessageIds,
                platformCategoryProvider = mockPlatformCategoryProvider,
                inputModeProvider = mockInputModeProvider,
                sdkEventDistributor = mockSdkEventDistributor,
                _categories = categories,
                sdkContext = mockSdkContext
            )
            currentSdkState.value = SdkState.OnHold
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                viewModel.messagePagingDataFlowFiltered.collect()
            }
            advanceUntilIdle()

            verifySuspend { mockPagerFactory.create(any(), any(), any()) }
        }
}

