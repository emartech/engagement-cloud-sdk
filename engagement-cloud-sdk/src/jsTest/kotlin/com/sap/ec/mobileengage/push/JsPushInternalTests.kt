package com.sap.ec.mobileengage.push

import kotlin.time.Instant
import com.sap.ec.event.PushEvent
import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.api.push.PushEventFactoryApi
import com.sap.ec.api.push.model.PushCall
import com.sap.ec.api.push.PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.collections.ThreadSafePersistentStore
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.storage.StorageApi
import com.sap.ec.core.storage.StringStorageApi
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class JsPushInternalTests {

    private companion object {
        const val STORE_ID = "testStoreId"
        const val APPLICATION_CODE = "testAppCode"
    }

    private lateinit var mockStringStorage: StringStorageApi
    private lateinit var threadSafePersistentStore: ThreadSafePersistentStoreApi<PushCall>
    private lateinit var mockStorage: StorageApi
    private lateinit var mockSdkEventDistributor: SdkEventDistributorApi
    private lateinit var mockPushEventFactory: PushEventFactoryApi
    private lateinit var mockLogger: Logger
    private lateinit var mockPushService: PushServiceApi
    private lateinit var jsPushInternal: JsPushInternal

    @BeforeTest
    fun setup() {
        mockStringStorage = mock(MockMode.autofill)
        mockStorage = mock(MockMode.autofill)
        threadSafePersistentStore =
            ThreadSafePersistentStore(STORE_ID, mockStorage, PushCall.serializer())
        mockSdkEventDistributor = mock(MockMode.autofill)
        mockPushEventFactory = mock()
        everySuspend { mockPushEventFactory.create(PushApiEvent.ClearPushToken) } returns
            Result.success(PushEvent.ClearPushToken(id = "clearPushToken", timestamp = Instant.fromEpochMilliseconds(0), applicationCode = APPLICATION_CODE))
        mockLogger = mock(MockMode.autofill)
        mockPushService = mock(MockMode.autofill)
        jsPushInternal = JsPushInternal(
            mockStringStorage,
            threadSafePersistentStore,
            mockSdkEventDistributor,
            mockPushEventFactory,
            mockLogger,
            mockPushService
        )
    }

    @Test
    fun unsubscribe_shouldClearPushToken_andUnsubscribeFromPushService() = runTest {
        everySuspend { mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null) } returns Unit
        everySuspend { mockPushService.unsubscribe() } returns Result.success(Unit)

        val result = jsPushInternal.unsubscribe()

        result.isSuccess shouldBe true
        verifySuspend { mockSdkEventDistributor.registerEvent(any()) }
        verifySuspend { mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null) }
        verifySuspend { mockPushService.unsubscribe() }
    }

    @Test
    fun unsubscribe_shouldReturnFailure_whenPushServiceUnsubscribeFails() = runTest {
        everySuspend { mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null) } returns Unit
        everySuspend { mockPushService.unsubscribe() } returns Result.failure(
            RuntimeException("test error")
        )

        val result = jsPushInternal.unsubscribe()

        result.isFailure shouldBe true
    }
}
