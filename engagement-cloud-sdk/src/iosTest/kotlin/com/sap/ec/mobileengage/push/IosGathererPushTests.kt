package com.sap.ec.mobileengage.push

import com.sap.ec.TestEngagementCloudSDKConfig
import com.sap.ec.api.push.model.Ems
import com.sap.ec.api.push.NotificationCenterDelegateRegistration
import com.sap.ec.api.push.NotificationCenterDelegateRegistrationOptions
import com.sap.ec.api.push.model.PushCall
import com.sap.ec.api.push.model.SilentNotification
import com.sap.ec.api.push.model.SilentPushUserInfo
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.collections.ThreadSafePersistentStore
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.storage.StorageApi
import com.sap.ec.core.storage.StringStorageApi
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import kotlin.test.BeforeTest
import kotlin.test.Test

class IosGathererPushTests {
    private companion object {
        const val STORE_ID = "storeId"
        const val TEST_APPLICATION_CODE = "testAppCode"
    }

    private lateinit var mockStringStorage: StringStorageApi
    private lateinit var mockSdkContext: SdkContextApi
    private lateinit var threadSafePersistentStore: ThreadSafePersistentStoreApi<PushCall>
    private lateinit var mockStorage: StorageApi
    private lateinit var mockIosPushInternal: IosPushInstance
    private lateinit var iosGathererPush: IosGathererPush
    private lateinit var testNotificationCenterDelegateProtocol: UNUserNotificationCenterDelegateProtocol

    @BeforeTest
    fun setup() {
        mockStringStorage = mock()
        mockStorage = mock(MockMode.autofill)
        threadSafePersistentStore =
            ThreadSafePersistentStore(STORE_ID, mockStorage, PushCall.serializer())
        mockIosPushInternal = mock()
        mockSdkContext = mock()
        everySuspend { mockSdkContext.getSdkConfig() } returns TestEngagementCloudSDKConfig(
            TEST_APPLICATION_CODE
        )
        testNotificationCenterDelegateProtocol =
            object : NSObject(), UNUserNotificationCenterDelegateProtocol {}
        iosGathererPush =
            IosGathererPush(
                mockStringStorage,
                mockIosPushInternal,
                mockSdkContext,
                threadSafePersistentStore
            )
    }

    @Test
    fun testEmarsysUserNotificationCenterDelegate_shouldInvokeOnInternalInstance() {
        every { mockIosPushInternal.userNotificationCenterDelegate } returns testNotificationCenterDelegateProtocol
        val result = iosGathererPush.userNotificationCenterDelegate

        verify { mockIosPushInternal.userNotificationCenterDelegate }
        result shouldBe testNotificationCenterDelegateProtocol
    }

    @Test
    fun testHandleSilentMessageWithUserInfo_shouldStoreCallInContext() = runTest {
        val userInfo = SilentPushUserInfo(
            Ems(version = "testVersion", trackingInfo = "testTrackingInfo"),
            SilentNotification(
                silent = true,
                defaultAction = null,
                actions = null,
                badgeCount = null,
                reporting = """{"defaultReportingKey":"defaultReportingValue"}"""
            )
        )

        iosGathererPush.handleSilentMessageWithUserInfo(userInfo)

        threadSafePersistentStore.items.contains(PushCall.HandleSilentMessageWithUserInfo(userInfo)) shouldBe true
        threadSafePersistentStore.items.size shouldBe 1
    }

    @Test
    fun testRegisteredNotificationDelegates_shouldDelegateToInternal() {
        val expectedRegistrations = listOf(
            NotificationCenterDelegateRegistration(testNotificationCenterDelegateProtocol)
        )
        every { mockIosPushInternal.registeredNotificationCenterDelegates } returns expectedRegistrations

        val result = iosGathererPush.registeredNotificationCenterDelegates

        verify { mockIosPushInternal.registeredNotificationCenterDelegates }
        result shouldBe expectedRegistrations
    }

    @Test
    fun testRegisterNotificationDelegate_shouldDelegateToInternal() {
        val options =
            NotificationCenterDelegateRegistrationOptions(includeEngagementCloudMessages = true)
        every { mockIosPushInternal.registerNotificationCenterDelegate(any(), any()) } returns Unit

        iosGathererPush.registerNotificationCenterDelegate(
            testNotificationCenterDelegateProtocol,
            options
        )

        verify {
            mockIosPushInternal.registerNotificationCenterDelegate(
                testNotificationCenterDelegateProtocol,
                options
            )
        }
    }

    @Test
    fun testUnregisterNotificationCenterDelegate_shouldDelegateToInternal() {
        every { mockIosPushInternal.unregisterNotificationCenterDelegate(any()) } returns Unit

        iosGathererPush.unregisterNotificationCenterDelegate(testNotificationCenterDelegateProtocol)

        verify {
            mockIosPushInternal.unregisterNotificationCenterDelegate(
                testNotificationCenterDelegateProtocol
            )
        }
    }
}