package com.sap.ec.mobileengage.push

import io.ktor.http.Url
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpMethod
import io.ktor.http.Headers
import com.sap.ec.core.networking.model.UrlRequest
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.channel.SdkEventWaiterApi
import com.sap.ec.event.PushEvent
import com.sap.ec.SdkConstants.SILENT_PUSH_RECEIVED_EVENT_NAME
import com.sap.ec.TestEngagementCloudSDKConfig
import com.sap.ec.api.SdkState
import com.sap.ec.api.event.model.AppEvent
import com.sap.ec.api.event.model.EventSource
import com.sap.ec.api.push.model.Ems
import com.sap.ec.api.push.NotificationCenterDelegateRegistration
import com.sap.ec.api.push.NotificationCenterDelegateRegistrationOptions
import com.sap.ec.api.push.model.PushCall
import com.sap.ec.api.push.model.PushCall.ClearPushToken
import com.sap.ec.api.push.model.PushCall.HandleSilentMessageWithUserInfo
import com.sap.ec.api.push.model.PushCall.RegisterPushToken
import com.sap.ec.api.push.model.SilentNotification
import com.sap.ec.api.push.model.SilentPushUserInfo
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.actions.ActionHandlerApi
import com.sap.ec.core.actions.badge.BadgeCountHandlerApi
import com.sap.ec.core.actions.pushtoinapp.PushToInAppHandlerApi
import com.sap.ec.api.push.PushEventFactoryApi
import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.collections.ThreadSafePersistentStore
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.core.storage.StorageApi
import com.sap.ec.core.storage.StringStorageApi
import com.sap.ec.core.url.ExternalUrlOpenerApi
import com.sap.ec.event.SdkEvent
import com.sap.ec.mobileengage.action.PushActionFactoryApi
import com.sap.ec.mobileengage.action.actions.Action
import com.sap.ec.mobileengage.action.actions.OpenExternalUrlAction
import com.sap.ec.mobileengage.action.actions.PushToInappAction
import com.sap.ec.mobileengage.action.actions.ReportingAction
import com.sap.ec.mobileengage.action.models.BadgeCount
import com.sap.ec.mobileengage.action.models.BadgeCountMethod.SET
import com.sap.ec.mobileengage.action.models.BasicAppEventActionModel
import com.sap.ec.mobileengage.action.models.BasicOpenExternalUrlActionModel
import com.sap.ec.mobileengage.action.models.BasicPushButtonClickedActionModel
import com.sap.ec.mobileengage.action.models.BasicPushToInAppActionModel
import com.sap.ec.mobileengage.action.models.NotificationOpenedActionModel
import com.sap.ec.mobileengage.action.models.PresentableOpenExternalUrlActionModel
import com.sap.ec.mobileengage.inapp.networking.models.PushToInAppPayload
import com.sap.ec.util.JsonUtil
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.answering.sequentially
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.matcher.capture.Capture
import dev.mokkery.matcher.capture.capture
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import platform.UserNotifications.UNNotificationDefaultActionIdentifier
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)
internal class IosPushInternalTests {
    private companion object {
        const val STORE_ID = "testStoreId"
        const val UUID = "testUUID"
        const val TEST_APPLICATION_CODE = "testAppCode"
        const val PUSH_TOKEN = "testPushToken"
        const val VERSION = "APNS_V2"
        const val TRACKING_INFO = """{"trackingInfo":"testTrackingInfo"}"""
        const val REPORTING = """{"id":"testId"}"""
        const val REPORTING2 = """{"id":"testId2"}"""
        const val DEFAULT_REPORTING = """{"defaultReportingKey":"defaultReportingValue"}"""
        val REGISTER_PUSH_TOKEN = RegisterPushToken(PUSH_TOKEN)
        val CLEAR_PUSH_TOKEN = ClearPushToken(TEST_APPLICATION_CODE)
        val HANDLE_SILENT_MESSAGE_WITH_USER_INFO = HandleSilentMessageWithUserInfo(
            SilentPushUserInfo(
                ems = Ems(
                    version = "testVersion",
                    trackingInfo = "testTrackingInfo"
                ),
                notification = SilentNotification(
                    silent = true,
                    actions = emptyList(),
                    badgeCount = BadgeCount(SET, 42),
                    reporting = DEFAULT_REPORTING
                )
            )
        )

        val pushCalls = mutableListOf(
            REGISTER_PUSH_TOKEN,
            CLEAR_PUSH_TOKEN,
            HANDLE_SILENT_MESSAGE_WITH_USER_INFO

        )
    }

    private lateinit var iosPushInternal: IosPushInternal
    private lateinit var mockStringStorage: StringStorageApi
    private lateinit var threadSafePersistentStore: ThreadSafePersistentStoreApi<PushCall>
    private lateinit var mockStorage: StorageApi
    private lateinit var mockSdkContext: SdkContextApi
    private lateinit var mockActionFactory: PushActionFactoryApi
    private lateinit var mockActionHandler: ActionHandlerApi
    private lateinit var mockBadgeCountHandler: BadgeCountHandlerApi
    private lateinit var json: Json
    private lateinit var sdkDispatcher: CoroutineDispatcher
    private lateinit var mockSdkEventDistributor: SdkEventDistributorApi
    private lateinit var mockPushEventFactory: PushEventFactoryApi
    private lateinit var mockSdkLogger: Logger
    private lateinit var mockTimestampProvider: InstantProvider
    private lateinit var mockUuidProvider: UuidProviderApi

    private lateinit var testDelegate1: UNUserNotificationCenterDelegateProtocol
    private lateinit var testDelegate2: UNUserNotificationCenterDelegateProtocol
    private lateinit var sdkStateFlow: MutableStateFlow<SdkState>

    @BeforeTest
    fun setup() = runTest {
        Dispatchers.setMain(StandardTestDispatcher())
        mockStringStorage = mock()
        mockSdkContext = mock()
        mockStorage = mock(MockMode.autofill)
        threadSafePersistentStore =
            ThreadSafePersistentStore(STORE_ID, mockStorage, PushCall.serializer())
        sdkStateFlow = MutableStateFlow(SdkState.Active)
        everySuspend { mockSdkContext.getSdkConfig() } returns TestEngagementCloudSDKConfig(
            TEST_APPLICATION_CODE
        )
        every { mockSdkContext.currentSdkState } returns sdkStateFlow
        mockActionFactory = mock()
        mockActionHandler = mock()
        mockBadgeCountHandler = mock()
        json = JsonUtil.json
        mockTimestampProvider = mock()
        mockUuidProvider = mock()
        sdkDispatcher = StandardTestDispatcher()
        mockSdkEventDistributor = mock(MockMode.autofill)
        mockPushEventFactory = mock()
        everySuspend { mockPushEventFactory.create(PushApiEvent.RegisterPushToken(PUSH_TOKEN)) } returns
            Result.success(PushEvent.RegisterPushToken(id = "registerPushToken", timestamp = Instant.DISTANT_PAST, pushToken = PUSH_TOKEN))
        everySuspend { mockPushEventFactory.create(PushApiEvent.ClearPushToken) } returns
            Result.success(PushEvent.ClearPushToken(id = "clearPushToken", timestamp = Instant.DISTANT_PAST, applicationCode = TEST_APPLICATION_CODE))
        mockSdkLogger = mock(MockMode.autofill)
        everySuspend { mockActionHandler.handleActions(any(), any()) } returns Unit
        everySuspend { mockTimestampProvider.provide() } returns Instant.DISTANT_PAST
        everySuspend { mockUuidProvider.provide() } returns UUID

        iosPushInternal = IosPushInternal(
            mockStringStorage,
            mockSdkContext,
            threadSafePersistentStore,
            mockActionFactory,
            mockActionHandler,
            mockBadgeCountHandler,
            json,
            sdkDispatcher,
            mockSdkLogger,
            mockSdkEventDistributor,
            mockPushEventFactory,
            mockUuidProvider
        )

        testDelegate1 = object : NSObject(), UNUserNotificationCenterDelegateProtocol {}
        testDelegate2 = object : NSObject(), UNUserNotificationCenterDelegateProtocol {}
    }

    @AfterTest
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `didReceiveNotificationResponse should handle defaultAction`() = runTest {
        val actionModel =
            BasicOpenExternalUrlActionModel(REPORTING, url = "https://www.emarsys.com")
        val notificationOpenedActionModel = NotificationOpenedActionModel(
            REPORTING,
            TRACKING_INFO
        )
        val mockAction: Action<Unit> = mock(MockMode.autoUnit)
        val mockReportingAction: Action<Unit> = mock(MockMode.autoUnit)

        everySuspend { mockActionFactory.create(actionModel) } returns mockAction
        everySuspend { mockActionFactory.create(notificationOpenedActionModel) } returns mockReportingAction

        val actionIdentifier = UNNotificationDefaultActionIdentifier
        val userInfo = createUserInfoMap(
            defaultAction = mapOf(
                "type" to "OpenExternalUrl",
                "reporting" to REPORTING,
                "url" to "https://www.emarsys.com"
            ),
            actions = null
        )

        iosPushInternal.didReceiveNotificationResponse(actionIdentifier, userInfo) {}

        advanceUntilIdle()

        verifySuspend {
            mockActionFactory.create(actionModel)
            mockActionHandler.handleActions(listOf(mockReportingAction), mockAction)
        }
    }

    @Test
    fun `didReceiveNotificationResponse should handle action`() = runTest {
        val mockUrlOpener: ExternalUrlOpenerApi = mock(MockMode.autoUnit)
        val actionModel = PresentableOpenExternalUrlActionModel(
            "testId",
            reporting = REPORTING,
            title = "testTitle",
            url = "https://www.emarsys.com"
        )
        val action = OpenExternalUrlAction(actionModel, mockUrlOpener)

        everySuspend { mockActionFactory.create(any()) } returns action

        val actionIdentifier = "testId"
        val defaultActionMap = mapOf(
            "type" to "OpenExternalUrl",
            "id" to "testId2",
            "title" to "testTitle2",
            "reporting" to REPORTING2,
            "url" to "https://www.sap.com"
        )
        val actions = listOf(
            mapOf(
                "type" to "OpenExternalUrl",
                "id" to "testId",
                "title" to "testTitle",
                "reporting" to REPORTING,
                "url" to "https://www.emarsys.com"
            )
        )
        val userInfo = createUserInfoMap(
            defaultActionMap,
            actions
        )

        iosPushInternal.didReceiveNotificationResponse(actionIdentifier, userInfo) {}

        advanceUntilIdle()

        verifySuspend {
            mockActionFactory.create(actionModel)
            mockActionHandler.handleActions(any(), action)
        }
    }

    @Test
    fun `didReceiveNotificationResponse should handle pushToInAppAction`() = runTest {
        val url = "https://sap.com"

        val mockPushToInAppHandler: PushToInAppHandlerApi = mock()

        val actionModel =
            BasicPushToInAppActionModel(
                reporting = REPORTING,
                payload = PushToInAppPayload(url)
            )
        val action = PushToInappAction(
            actionModel,
            mockPushToInAppHandler
        )

        everySuspend { mockActionFactory.create(any()) } sequentially {
            returns(action)
            returns(mock())
        }
        everySuspend { mockPushToInAppHandler.handle(any()) } returns Unit

        val actionIdentifier = UNNotificationDefaultActionIdentifier

        val userInfo = createUserInfoMap(
            defaultAction = mapOf(
                "type" to "InApp",
                "id" to UUID,
                "reporting" to REPORTING,
                "payload" to mapOf(
                    "url" to url
                )
            )
        )

        iosPushInternal.didReceiveNotificationResponse(actionIdentifier, userInfo) {}

        advanceUntilIdle()

        verifySuspend {
            mockActionFactory.create(actionModel)
            mockActionHandler.handleActions(any(), action)
        }
    }

    @Test
    fun `didReceiveNotificationResponse should handle badgeCount if present`() = runTest {
        val actionIdentifier = UNNotificationDefaultActionIdentifier
        everySuspend {
            mockActionFactory.create(
                NotificationOpenedActionModel(
                    DEFAULT_REPORTING,
                    TRACKING_INFO
                )
            )
        } returns mock()
        val userInfo = createUserInfoMap(
            null,
            null,
            badgeCount = mapOf(
                "method" to "set",
                "value" to 42
            )
        )
        everySuspend { mockBadgeCountHandler.handle(any()) } returns Unit
        val expectedBadgeCount = BadgeCount(SET, 42)

        iosPushInternal.didReceiveNotificationResponse(actionIdentifier, userInfo) {}

        advanceUntilIdle()

        verifySuspend {
            mockBadgeCountHandler.handle(expectedBadgeCount)
        }
    }

    @Test
    fun `didReceiveNotificationResponse should report buttonClick`() = runTest {
        val mockUrlOpener: ExternalUrlOpenerApi = mock()
        val actionModel = PresentableOpenExternalUrlActionModel(
            id = "testId",
            reporting = REPORTING,
            title = "testTitle",
            url = "https://www.emarsys.com"
        )
        val action = OpenExternalUrlAction(actionModel, mockUrlOpener)

        everySuspend {
            mockActionFactory.create(actionModel)
        } returns action
        everySuspend {
            mockUrlOpener.open(any())
        } returns Unit

        val actionIdentifier = "testId"
        val userInfo = createUserInfoMap(
            null, listOf(
                mapOf(
                    "type" to "OpenExternalUrl",
                    "id" to "testId",
                    "title" to "testTitle",
                    "reporting" to REPORTING,
                    "url" to "https://www.emarsys.com"
                )
            )
        )
        val buttonClickedActionModel = BasicPushButtonClickedActionModel(
            actionModel.reporting,
            TRACKING_INFO
        )
        val reportingAction = ReportingAction(buttonClickedActionModel, mock(MockMode.autoUnit))

        everySuspend { mockActionFactory.create(buttonClickedActionModel) } returns reportingAction

        iosPushInternal.didReceiveNotificationResponse(actionIdentifier, userInfo) {}

        advanceUntilIdle()

        verifySuspend {
            mockActionFactory.create(actionModel)
            mockActionHandler.handleActions(listOf(reportingAction), action)
        }
    }

    @Test
    fun `didReceiveNotificationResponse should report defaultAction`() =
        runTest {
            val mockUrlOpener: ExternalUrlOpenerApi = mock()
            val actionModel =
                BasicOpenExternalUrlActionModel(REPORTING, url = "https://www.emarsys.com")
            val action = OpenExternalUrlAction(actionModel, mockUrlOpener)

            everySuspend { mockActionFactory.create(actionModel) } returns action
            everySuspend { mockUrlOpener.open(any()) } returns Unit

            val actionIdentifier = UNNotificationDefaultActionIdentifier
            val userInfo = createUserInfoMap(
                defaultAction = mapOf(
                    "type" to "OpenExternalUrl",
                    "reporting" to REPORTING,
                    "url" to "https://www.emarsys.com"
                ),
                actions = listOf(
                    mapOf(
                        "type" to "OpenExternalUrl",
                        "id" to "testId",
                        "title" to "testTitle",
                        "reporting" to REPORTING,
                        "url" to "https://www.emarsys.com"
                    )
                )
            )

            val notificationOpenedActionModel =
                NotificationOpenedActionModel(
                    REPORTING,
                    TRACKING_INFO
                )

            val reportingAction = ReportingAction(notificationOpenedActionModel, mock())

            everySuspend { mockActionFactory.create(notificationOpenedActionModel) } returns reportingAction

            iosPushInternal.didReceiveNotificationResponse(actionIdentifier, userInfo) {}

            advanceUntilIdle()

            verifySuspend {
                mockActionFactory.create(actionModel)
                mockActionHandler.handleActions(listOf(reportingAction), action)
            }
        }

    @Test
    fun `didReceiveNotificationResponse should execute mandatory actions event if there was no action triggered`() =
        runTest {
            val actionIdentifier = UNNotificationDefaultActionIdentifier
            val userInfo = createUserInfoMap(
                defaultAction = null,
                actions = null
            )

            val notificationOpenedActionModel = NotificationOpenedActionModel(
                DEFAULT_REPORTING,
                TRACKING_INFO
            )

            val reportingAction = ReportingAction(notificationOpenedActionModel, mock())

            everySuspend { mockActionFactory.create(notificationOpenedActionModel) } returns reportingAction

            iosPushInternal.didReceiveNotificationResponse(actionIdentifier, userInfo) {}

            advanceUntilIdle()

            verifySuspend {
                mockActionHandler.handleActions(listOf(reportingAction), null)
            }
        }

    @Test
    fun `handleMessageWithUserInfo should execute actions`() = runTest {
        val openExternalUrlActionModel = BasicOpenExternalUrlActionModel(
            reporting = REPORTING,
            url = "https://www.emarsys.com"
        )
        val appEventActionModel = BasicAppEventActionModel(
            REPORTING2,
            "name",
            mapOf("key" to "value")
        )
        val pushUserInfo =
            SilentPushUserInfo(
                ems = Ems(
                    version = VERSION,
                    trackingInfo = TRACKING_INFO
                ),
                notification = SilentNotification(
                    actions = listOf(
                        appEventActionModel,
                        openExternalUrlActionModel
                    ),
                    reporting = DEFAULT_REPORTING
                ),
            )

        val mockOpenExternalUrlAction: Action<*> = mock(MockMode.autoUnit)
        val mockAppEventAction: Action<*> = mock(MockMode.autoUnit)
        everySuspend { mockSdkEventDistributor.registerPublicEvent(any()) }

        everySuspend { mockActionFactory.create(openExternalUrlActionModel) } returns mockOpenExternalUrlAction
        everySuspend { mockActionFactory.create(appEventActionModel) } returns mockAppEventAction

        iosPushInternal.handleSilentMessageWithUserInfo(pushUserInfo)

        verifySuspend { mockActionFactory.create(openExternalUrlActionModel) }
        verifySuspend { mockActionFactory.create(appEventActionModel) }
        verifySuspend { mockOpenExternalUrlAction.invoke() }
        verifySuspend { mockAppEventAction.invoke() }
    }

    @Test
    fun `handleSilentMessageWithUserInfo should handle badgeCount`() = runTest {
        val expectedBadgeCount = BadgeCount(SET, 42)
        val userInfo = SilentPushUserInfo(
            ems = Ems(
                version = VERSION,
                trackingInfo = TRACKING_INFO
            ),
            notification = SilentNotification(
                silent = true,
                actions = emptyList(),
                badgeCount = expectedBadgeCount,
                reporting = DEFAULT_REPORTING
            ),
        )
        everySuspend { mockSdkEventDistributor.registerPublicEvent(any()) }
        everySuspend { mockBadgeCountHandler.handle(any()) } returns Unit

        iosPushInternal.handleSilentMessageWithUserInfo(userInfo)

        verifySuspend { mockBadgeCountHandler.handle(expectedBadgeCount) }
    }

    @Test
    fun `handleMessageWithUserInfo should emit event with campaignId`() = runTest {
        val openExternalUrlActionModel =
            BasicOpenExternalUrlActionModel(
                REPORTING,
                "https://www.emarsys.com"
            )
        val mockOpenExternalUrlAction = mock<Action<*>>()
        everySuspend { mockOpenExternalUrlAction.invoke() } returns Unit

        val userInfo = SilentPushUserInfo(
            ems = Ems(
                version = VERSION,
                trackingInfo = TRACKING_INFO
            ),
            notification = SilentNotification(
                actions = listOf(
                    openExternalUrlActionModel
                ),
                reporting = DEFAULT_REPORTING
            ),
        )
        everySuspend { mockActionFactory.create(openExternalUrlActionModel) } returns mockOpenExternalUrlAction
        everySuspend { mockSdkEventDistributor.registerPublicEvent(any()) }

        iosPushInternal.handleSilentMessageWithUserInfo(userInfo)

        verifySuspend { mockOpenExternalUrlAction.invoke() }
        verifySuspend {
            mockSdkEventDistributor.registerPublicEvent(
                AppEvent(
                    id = UUID,
                    name = SILENT_PUSH_RECEIVED_EVENT_NAME,
                    source = EventSource.Push
                )
            )
        }
    }

    @Test
    fun `testActivate should handle pushCalls`() = runTest {
        val eventContainer = Capture.container<SdkEvent>()
        every { mockStorage.get(STORE_ID, any<KSerializer<List<Any>>>()) } returns pushCalls
        val mockSdkEventWaiter: SdkEventWaiterApi = mock()
        everySuspend { mockSdkEventWaiter.await<Response>() } returns SdkEvent.Internal.Sdk.Answer.Response(
            "any",
            Result.success(
                Response(
                    originalRequest = UrlRequest(url = Url("sap.com"), method = HttpMethod.Get),
                    status = HttpStatusCode.OK,
                    headers = Headers.Empty,
                    bodyAsText = ""
                )
            )
        )
        everySuspend { mockSdkEventDistributor.registerEvent(capture(eventContainer)) } returns mockSdkEventWaiter
        everySuspend { mockStringStorage.get(any()) } returns null
        everySuspend { mockStringStorage.put(any(), any()) } returns Unit
        everySuspend { mockBadgeCountHandler.handle(any()) } returns Unit
        val safeStore = ThreadSafePersistentStore(STORE_ID, mockStorage, PushCall.serializer())
        val testInternal = IosPushInternal(
            mockStringStorage,
            mockSdkContext,
            safeStore,
            mockActionFactory,
            mockActionHandler,
            mockBadgeCountHandler,
            json,
            sdkDispatcher,
            mockSdkLogger,
            mockSdkEventDistributor,
            mockPushEventFactory,
            mockUuidProvider
        )

        testInternal.activate()

        advanceUntilIdle()

        val emittedValues = eventContainer.values
        emittedValues.first { it is PushEvent.RegisterPushToken }.apply {
            (this as PushEvent.RegisterPushToken).pushToken shouldBe PUSH_TOKEN
        }
        emittedValues.firstOrNull { it is PushEvent.ClearPushToken } shouldNotBe null
    }

    private fun createUserInfoMap(
        defaultAction: Map<String, Any>? = null,
        actions: List<Map<String, Any>>? = null,
        badgeCount: Map<String, Any>? = null
    ): Map<String, Any> {
        return buildMap {
            put(
                "ems", mapOf(
                    "version" to VERSION,
                    "trackingInfo" to TRACKING_INFO
                )
            )
            put("notification", buildMap {
                put("reporting", DEFAULT_REPORTING)
                defaultAction?.let { put("defaultAction", it) }
                actions?.let { put("actions", it) }
                badgeCount?.let { put("badgeCount", it) }
            })
        }
    }

    // MARK: - Notification Delegate Registration Tests

    @Test
    fun `registerNotificationCenterDelegate should add delegate to list`() {
        iosPushInternal.registerNotificationCenterDelegate(testDelegate1)

        iosPushInternal.registeredNotificationCenterDelegates.size shouldBe 1
        iosPushInternal.registeredNotificationCenterDelegates[0].delegate shouldBe testDelegate1
    }

    @Test
    fun `registerNotificationCenterDelegate should use default options when not provided`() {
        iosPushInternal.registerNotificationCenterDelegate(testDelegate1)

        val registration = iosPushInternal.registeredNotificationCenterDelegates[0]
        registration.options.includeEngagementCloudMessages shouldBe false
    }

    @Test
    fun `registerNotificationCenterDelegate should use provided options`() {
        val options =
            NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = true)

        iosPushInternal.registerNotificationCenterDelegate(testDelegate1, options)

        val registration = iosPushInternal.registeredNotificationCenterDelegates[0]
        registration.options.includeEngagementCloudMessages shouldBe true
    }

    @Test
    fun `registerNotificationCenterDelegate should register multiple delegates`() {
        iosPushInternal.registerNotificationCenterDelegate(testDelegate1)
        iosPushInternal.registerNotificationCenterDelegate(testDelegate2)

        iosPushInternal.registeredNotificationCenterDelegates.size shouldBe 2
    }

    @Test
    fun `registerNotificationCenterDelegate should replace existing registration for same delegate`() {
        val options1 =
            NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = false)
        val options2 =
            NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = true)

        iosPushInternal.registerNotificationCenterDelegate(testDelegate1, options1)
        iosPushInternal.registerNotificationCenterDelegate(testDelegate1, options2)

        iosPushInternal.registeredNotificationCenterDelegates.size shouldBe 1
        iosPushInternal.registeredNotificationCenterDelegates[0].options.includeEngagementCloudMessages shouldBe true
    }

    @Test
    fun `unregisterNotificationCenterDelegate should remove delegate from list`() {
        iosPushInternal.registerNotificationCenterDelegate(testDelegate1)
        iosPushInternal.registerNotificationCenterDelegate(testDelegate2)

        iosPushInternal.unregisterNotificationCenterDelegate(testDelegate1)

        iosPushInternal.registeredNotificationCenterDelegates.size shouldBe 1
        iosPushInternal.registeredNotificationCenterDelegates[0].delegate shouldBe testDelegate2
    }

    @Test
    fun `unregisterNotificationCenterDelegate should do nothing if delegate not registered`() {
        iosPushInternal.registerNotificationCenterDelegate(testDelegate1)

        iosPushInternal.unregisterNotificationCenterDelegate(testDelegate2)

        iosPushInternal.registeredNotificationCenterDelegates.size shouldBe 1
    }

    @Test
    fun `registeredNotificationCenterDelegates should return immutable copy`() {
        iosPushInternal.registerNotificationCenterDelegate(testDelegate1)

        val list1 = iosPushInternal.registeredNotificationCenterDelegates
        iosPushInternal.registerNotificationCenterDelegate(testDelegate2)
        val list2 = iosPushInternal.registeredNotificationCenterDelegates

        list1.size shouldBe 1
        list2.size shouldBe 2
    }

    // MARK: - Notification Filtering Tests

    @Test
    fun `isEngagementCloudNotification should return true when userInfo contains ems key`() {
        val userInfo = mapOf<Any?, Any?>("ems" to mapOf("version" to "1.0"))

        val result = IosPushInternal.isEngagementCloudNotification(userInfo)

        result shouldBe true
    }

    @Test
    fun `isEngagementCloudNotification should return false when userInfo does not contain ems key`() {
        val userInfo = mapOf<Any?, Any?>("someOtherKey" to "value")

        val result = IosPushInternal.isEngagementCloudNotification(userInfo)

        result shouldBe false
    }

    @Test
    fun `isEngagementCloudNotification should return false for empty userInfo`() {
        val userInfo = emptyMap<Any?, Any?>()

        val result = IosPushInternal.isEngagementCloudNotification(userInfo)

        result shouldBe false
    }

    @Test
    fun `filterDelegates should return all delegates for non-EC notification`() {
        val registrations = listOf(
            NotificationCenterDelegateRegistration(
                testDelegate1,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = false)
            ),
            NotificationCenterDelegateRegistration(
                testDelegate2,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = true)
            )
        )
        val nonEcUserInfo = mapOf<Any?, Any?>("someKey" to "value")

        val result = IosPushInternal.filterDelegates(registrations, nonEcUserInfo)

        result.size shouldBe 2
        result shouldBe listOf(testDelegate1, testDelegate2)
    }

    @Test
    fun `filterDelegates should only return delegates with includeEngagementCloudMessages true for EC notification`() {
        val registrations = listOf(
            NotificationCenterDelegateRegistration(
                testDelegate1,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = false)
            ),
            NotificationCenterDelegateRegistration(
                testDelegate2,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = true)
            )
        )
        val ecUserInfo = mapOf<Any?, Any?>("ems" to mapOf("version" to "1.0"))

        val result = IosPushInternal.filterDelegates(registrations, ecUserInfo)

        result.size shouldBe 1
        result[0] shouldBe testDelegate2
    }

    @Test
    fun `filterDelegates should return empty list when no delegates match for EC notification`() {
        val registrations = listOf(
            NotificationCenterDelegateRegistration(
                testDelegate1,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = false)
            ),
            NotificationCenterDelegateRegistration(
                testDelegate2,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = false)
            )
        )
        val ecUserInfo = mapOf<Any?, Any?>("ems" to mapOf("version" to "1.0"))

        val result = IosPushInternal.filterDelegates(registrations, ecUserInfo)

        result.size shouldBe 0
    }

    @Test
    fun `filterDelegates should return all delegates when all have includeEngagementCloudMessages true for EC notification`() {
        val registrations = listOf(
            NotificationCenterDelegateRegistration(
                testDelegate1,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = true)
            ),
            NotificationCenterDelegateRegistration(
                testDelegate2,
                NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = true)
            )
        )
        val ecUserInfo = mapOf<Any?, Any?>("ems" to mapOf("version" to "1.0"))

        val result = IosPushInternal.filterDelegates(registrations, ecUserInfo)

        result.size shouldBe 2
    }

    @Test
    fun `filterDelegates should return empty list for empty registrations`() {
        val emptyRegistrations = emptyList<NotificationCenterDelegateRegistration>()
        val ecUserInfo = mapOf<Any?, Any?>("ems" to mapOf("version" to "1.0"))

        val result = IosPushInternal.filterDelegates(emptyRegistrations, ecUserInfo)

        result.size shouldBe 0
    }

    @Test
    fun `didReceiveNotificationResponse should always call completion handler even when parsing fails`() =
        runTest {
            var completionHandlerCalled = false
            val invalidUserInfo = mapOf<String, Any>("invalid" to "data")

            iosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                invalidUserInfo
            ) {
                completionHandlerCalled = true
            }

            advanceUntilIdle()

            completionHandlerCalled shouldBe true
        }

    @Test
    fun `didReceiveNotificationResponse should always call completion handler on success`() =
        runTest {
            var completionHandlerCalled = false
            val actionModel =
                BasicOpenExternalUrlActionModel(REPORTING, url = "https://www.sap.com")
            val notificationOpenedActionModel =
                NotificationOpenedActionModel(REPORTING, TRACKING_INFO)
            val mockAction: Action<Unit> = mock(MockMode.autoUnit)
            val mockReportingAction: Action<Unit> = mock(MockMode.autoUnit)

            everySuspend { mockActionFactory.create(actionModel) } returns mockAction
            everySuspend { mockActionFactory.create(notificationOpenedActionModel) } returns mockReportingAction

            val userInfo = createUserInfoMap(
                defaultAction = mapOf(
                    "type" to "OpenExternalUrl",
                    "reporting" to REPORTING,
                    "url" to "https://www.sap.com"
                ),
                actions = null
            )

            iosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                userInfo
            ) {
                completionHandlerCalled = true
            }

            advanceUntilIdle()

            completionHandlerCalled shouldBe true
        }

    @Test
    fun `userNotificationCenterDelegate should process notification immediately when SDK is Active`() =
        runTest {
            sdkStateFlow.value = SdkState.Active
            var handlerProcessed = false
            val actionModel =
                BasicOpenExternalUrlActionModel(REPORTING, url = "https://www.sap.com")
            val notificationOpenedActionModel =
                NotificationOpenedActionModel(REPORTING, TRACKING_INFO)
            val mockAction: Action<Unit> = mock(MockMode.autoUnit)
            val mockReportingAction: Action<Unit> = mock(MockMode.autoUnit)

            everySuspend { mockActionFactory.create(actionModel) } returns mockAction
            everySuspend { mockActionFactory.create(notificationOpenedActionModel) } returns mockReportingAction

            val userInfo = createUserInfoMap(
                defaultAction = mapOf(
                    "type" to "OpenExternalUrl",
                    "reporting" to REPORTING,
                    "url" to "https://www.sap.com"
                ),
                actions = null
            )

            iosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                userInfo
            ) {
                handlerProcessed = true
            }

            advanceUntilIdle()

            handlerProcessed shouldBe true
            verifySuspend {
                mockActionFactory.create(actionModel)
                mockActionHandler.handleActions(listOf(mockReportingAction), mockAction)
            }
        }

    @Test
    fun `proxy delegate should queue notification when SDK is not Active and process when Active`() =
        runTest {
            sdkStateFlow.value = SdkState.Initialized

            val nonActiveIosPushInternal = IosPushInternal(
                mockStringStorage,
                mockSdkContext,
                threadSafePersistentStore,
                mockActionFactory,
                mockActionHandler,
                mockBadgeCountHandler,
                json,
                sdkDispatcher,
                mockSdkLogger,
                mockSdkEventDistributor,
                mockPushEventFactory,
                mockUuidProvider
            )

            var completionHandlerCalled = false
            val actionModel =
                BasicOpenExternalUrlActionModel(REPORTING, url = "https://www.sap.com")
            val notificationOpenedActionModel =
                NotificationOpenedActionModel(REPORTING, TRACKING_INFO)
            val mockAction: Action<Unit> = mock(MockMode.autoUnit)
            val mockReportingAction: Action<Unit> = mock(MockMode.autoUnit)

            everySuspend { mockActionFactory.create(actionModel) } returns mockAction
            everySuspend { mockActionFactory.create(notificationOpenedActionModel) } returns mockReportingAction

            val userInfo = createUserInfoMap(
                defaultAction = mapOf(
                    "type" to "OpenExternalUrl",
                    "reporting" to REPORTING,
                    "url" to "https://www.sap.com"
                ),
                actions = null
            )

            nonActiveIosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                userInfo
            ) {
                completionHandlerCalled = true
            }

            advanceUntilIdle()

            completionHandlerCalled shouldBe true
        }

    @Test
    fun `didReceiveNotificationResponse should handle empty userInfo gracefully`() =
        runTest {
            var completionHandlerCalled = false
            val emptyUserInfo = emptyMap<String, Any>()

            iosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                emptyUserInfo
            ) {
                completionHandlerCalled = true
            }

            advanceUntilIdle()

            completionHandlerCalled shouldBe true
        }

    @Test
    fun `multiple concurrent didReceiveNotificationResponse calls should all complete`() =
        runTest {
            var completionHandler1Called = false
            var completionHandler2Called = false
            var completionHandler3Called = false

            val invalidUserInfo = mapOf<String, Any>("invalid" to "data")

            iosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                invalidUserInfo
            ) {
                completionHandler1Called = true
            }

            iosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                invalidUserInfo
            ) {
                completionHandler2Called = true
            }

            iosPushInternal.didReceiveNotificationResponse(
                UNNotificationDefaultActionIdentifier,
                invalidUserInfo
            ) {
                completionHandler3Called = true
            }

            advanceUntilIdle()

            completionHandler1Called shouldBe true
            completionHandler2Called shouldBe true
            completionHandler3Called shouldBe true
        }

    @Test
    fun `didReceiveNotificationResponse should correctly match action by id`() = runTest {
        val actionId1 = "bd3d06fa-9dae-452c-9a0b-90500c3e8942"
        val actionId2 = "b92eafa5-9204-42d6-b9d0-9abf67688ccc"
        val actionId3 = "3e4e2461-90bd-4220-bd6f-321e3cbedefe"

        val mockUrlOpener: ExternalUrlOpenerApi = mock(MockMode.autoUnit)
        val actionModel1 = PresentableOpenExternalUrlActionModel(
            id = actionId1,
            reporting = """{"id":"sap.com"}""",
            title = "sap.com",
            url = "https://www.sap.com"
        )

        val action1 = OpenExternalUrlAction(actionModel1, mockUrlOpener)
        everySuspend { mockActionFactory.create(actionModel1) } returns action1

        val actions = listOf(
            mapOf(
                "type" to "OpenExternalUrl",
                "id" to actionId1,
                "title" to "sap.com",
                "reporting" to """{"id":"sap.com"}""",
                "url" to "https://www.sap.com"
            ),
            mapOf(
                "type" to "MECustomEvent",
                "id" to actionId2,
                "title" to "mysy2",
                "reporting" to """{"id":"mysy2"}""",
                "name" to "mysy2"
            ),
            mapOf(
                "type" to "Dismiss",
                "id" to actionId3,
                "title" to "dismiss",
                "reporting" to """{"id":"dismiss"}"""
            )
        )

        val userInfo = createUserInfoMap(
            defaultAction = mapOf(
                "type" to "MEAppEvent",
                "reporting" to """{"id":"MEAppEvent"}""",
                "name" to "testApppEventName",
                "payload" to mapOf("testeAppEventPayloadKey" to "testAppEventPayloadValue")
            ),
            actions = actions
        )

        val buttonClickedActionModel = BasicPushButtonClickedActionModel(
            actionModel1.reporting,
            TRACKING_INFO
        )
        val reportingAction = ReportingAction(buttonClickedActionModel, mock(MockMode.autoUnit))
        everySuspend { mockActionFactory.create(buttonClickedActionModel) } returns reportingAction

        iosPushInternal.didReceiveNotificationResponse(actionId1, userInfo) {}

        advanceUntilIdle()

        verifySuspend {
            mockActionFactory.create(actionModel1)
            mockActionHandler.handleActions(listOf(reportingAction), action1)
        }
    }

    @Test
    fun `didReceiveNotificationResponse should not find action with wrong id`() = runTest {
        val correctActionId = "bd3d06fa-9dae-452c-9a0b-90500c3e8942"
        val wrongActionId = "wrong-id-that-does-not-exist"

        val actions = listOf(
            mapOf(
                "type" to "OpenExternalUrl",
                "id" to correctActionId,
                "title" to "sap.com",
                "reporting" to """{"id":"sap.com"}""",
                "url" to "https://www.sap.com"
            )
        )

        val userInfo = createUserInfoMap(
            defaultAction = null,
            actions = actions
        )

        val notificationOpenedActionModel =
            NotificationOpenedActionModel(DEFAULT_REPORTING, TRACKING_INFO)
        val reportingAction =
            ReportingAction(notificationOpenedActionModel, mock(MockMode.autoUnit))
        everySuspend { mockActionFactory.create(notificationOpenedActionModel) } returns reportingAction

        iosPushInternal.didReceiveNotificationResponse(wrongActionId, userInfo) {}

        advanceUntilIdle()

        verifySuspend {
            mockActionHandler.handleActions(listOf(reportingAction), null)
        }
    }
}