package com.sap.ec.api.push

import kotlin.time.Instant
import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.event.PushEvent
import com.sap.ec.api.push.PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.api.push.PushConstants.PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.api.push.model.PushCall
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.channel.SdkEventWaiterApi
import com.sap.ec.core.collections.ThreadSafePersistentStore
import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.networking.model.UrlRequest
import com.sap.ec.core.storage.StorageApi
import com.sap.ec.core.storage.StringStorageApi
import com.sap.ec.event.OnlineSdkEvent
import com.sap.ec.event.SdkEvent
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.matcher.capture.Capture
import dev.mokkery.matcher.capture.Capture.Companion.slot
import dev.mokkery.matcher.capture.SlotCapture
import dev.mokkery.matcher.capture.capture
import dev.mokkery.matcher.capture.get
import dev.mokkery.matcher.capture.isAbsent
import dev.mokkery.mock
import dev.mokkery.resetAnswers
import dev.mokkery.resetCalls
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.KSerializer
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class PushInternalTests {
    private companion object {
        const val STORE_ID = "testStoreId"
        const val PUSH_TOKEN = "testPushToken"
        const val APPLICATION_CODE = "testAppCode"
        val registerPushToken = PushCall.RegisterPushToken(PUSH_TOKEN)
        val clearPushToken = PushCall.ClearPushToken(APPLICATION_CODE)
        val expectedCalls = mutableListOf(
            registerPushToken,
            clearPushToken
        )
    }

    private lateinit var mockEventWaiter: SdkEventWaiterApi
    private lateinit var mockStringStorage: StringStorageApi
    private lateinit var mockSdkEventDistributor: SdkEventDistributorApi
    private lateinit var mockPushEventFactory: PushEventFactoryApi
    private lateinit var eventSlot: SlotCapture<SdkEvent>
    private lateinit var mockLogger: Logger
    private lateinit var threadSafePersistentStore: ThreadSafePersistentStoreApi<PushCall>
    private lateinit var mockStorage: StorageApi
    private lateinit var pushInternal: PushInternal

    @BeforeTest
    fun setup() {
        mockEventWaiter = mock(MockMode.autofill)
        mockStringStorage = mock()
        mockStorage = mock(MockMode.autofill)
        eventSlot = slot()
        mockSdkEventDistributor = mock(MockMode.autofill)
        mockPushEventFactory = mock()
        everySuspend { mockPushEventFactory.create(PushApiEvent.RegisterPushToken(PUSH_TOKEN)) } returns
            Result.success(
                PushEvent.RegisterPushToken(id = "registerPushToken", timestamp = Instant.fromEpochMilliseconds(0), pushToken = PUSH_TOKEN)
            )
        everySuspend { mockPushEventFactory.create(PushApiEvent.ClearPushToken) } returns
            Result.success(
                PushEvent.ClearPushToken(id = "clearPushToken", timestamp = Instant.fromEpochMilliseconds(0), applicationCode = APPLICATION_CODE)
            )
        mockLogger = mock(MockMode.autofill)
        threadSafePersistentStore = createSafeStore()
        pushInternal = createPushInternal()
    }

    @AfterTest
    fun teardown() {
        resetCalls()
        resetAnswers()
    }

    @Test
    fun testRegisterPushToken_shouldNotDoAnything_whenTokenStoredAlready() = runTest {
        everySuspend { mockSdkEventDistributor.registerEvent(capture(eventSlot)) } returns mockEventWaiter
        everySuspend { mockStringStorage.get(PUSH_TOKEN_STORAGE_KEY) } returns PUSH_TOKEN
        everySuspend { mockStringStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns PUSH_TOKEN
        everySuspend { mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN) } returns Unit
        everySuspend {
            mockStringStorage.put(
                LAST_SENT_PUSH_TOKEN_STORAGE_KEY,
                PUSH_TOKEN
            )
        } returns Unit

        pushInternal.registerPushToken(PUSH_TOKEN)

        eventSlot.isAbsent shouldBe true
    }

    @Test
    fun testRegisterPushToken_shouldRegisterPushToken_whenStoredPushTokenIsDifferent_andStoreToken_onNetworkSuccess() =
        runTest {
            val successResponse: SdkEvent.Internal.Sdk.Answer.Response<Response> =
                SdkEvent.Internal.Sdk.Answer.Response(
                    "any",
                    Result.success(
                        value = Response(
                            originalRequest = UrlRequest(
                                url = Url("sap.com"),
                                method = HttpMethod.Get
                            ),
                            status = HttpStatusCode.OK,
                            headers = Headers.Empty,
                            bodyAsText = ""
                        )
                    )
                )
            val mockSdkEventWaiter: SdkEventWaiterApi = mock()
            everySuspend { mockSdkEventWaiter.await<Response>() } returns successResponse
            everySuspend { mockSdkEventDistributor.registerEvent(capture(eventSlot)) } returns mockSdkEventWaiter
            everySuspend { mockStringStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns "Different Push Token"
            everySuspend { mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN) } returns Unit
            everySuspend {
                mockStringStorage.put(
                    LAST_SENT_PUSH_TOKEN_STORAGE_KEY,
                    PUSH_TOKEN
                )
            } returns Unit

            pushInternal.registerPushToken(PUSH_TOKEN)

            verifySuspend(VerifyMode.order) {
                mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN)
                mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN)
            }
            val emitted = eventSlot.get()
            (emitted is PushEvent.RegisterPushToken) shouldBe true
            (emitted as PushEvent.RegisterPushToken).pushToken shouldBe PUSH_TOKEN
        }

    @Test
    fun testRegisterPushToken_shouldRegisterPushToken_whenPushTokenWasNotStoredPreviously_andStoreToken_onNetworkSuccess() =
        runTest {
            val successResponse: SdkEvent.Internal.Sdk.Answer.Response<Response> =
                SdkEvent.Internal.Sdk.Answer.Response(
                    "any",
                    Result.success(
                        value = Response(
                            originalRequest = UrlRequest(
                                url = Url("sap.com"),
                                method = HttpMethod.Get
                            ),
                            status = HttpStatusCode.OK,
                            headers = Headers.Empty,
                            bodyAsText = ""
                        )
                    )
                )
            val mockSdkEventWaiter: SdkEventWaiterApi = mock()
            everySuspend { mockSdkEventWaiter.await<Response>() } returns successResponse
            everySuspend { mockSdkEventDistributor.registerEvent(capture(eventSlot)) } returns mockSdkEventWaiter
            everySuspend { mockStringStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns null
            everySuspend { mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN) } returns Unit
            everySuspend {
                mockStringStorage.put(
                    LAST_SENT_PUSH_TOKEN_STORAGE_KEY,
                    PUSH_TOKEN
                )
            } returns Unit

            pushInternal.registerPushToken(PUSH_TOKEN)

            verifySuspend(VerifyMode.order) {
                mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN)
                mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN)
            }
            val emitted = eventSlot.get()
            (emitted is PushEvent.RegisterPushToken) shouldBe true
            (emitted as PushEvent.RegisterPushToken).pushToken shouldBe PUSH_TOKEN
        }

    @Test
    fun testRegisterPushToken_shouldRegisterPushToken_whenStoredPushTokenIsDifferent_andShouldNotStoreToken_onNetworkFailure() =
        runTest {
            val failureResponse: SdkEvent.Internal.Sdk.Answer.Response<Response> =
                SdkEvent.Internal.Sdk.Answer.Response(
                    "any",
                    Result.failure(
                        exception = RuntimeException("Any push token registration error")
                    )
                )
            val mockSdkEventWaiter: SdkEventWaiterApi = mock()
            everySuspend { mockSdkEventWaiter.await<Response>() } returns failureResponse
            everySuspend { mockSdkEventDistributor.registerEvent(capture(eventSlot)) } returns mockSdkEventWaiter
            everySuspend { mockStringStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns null
            everySuspend { mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN) } returns Unit

            pushInternal.registerPushToken(PUSH_TOKEN)

            verifySuspend { mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN) }
            verifySuspend(VerifyMode.exactly(0)) {
                mockStringStorage.put(
                    LAST_SENT_PUSH_TOKEN_STORAGE_KEY,
                    PUSH_TOKEN
                )
            }
            val emitted = eventSlot.get()
            (emitted is PushEvent.RegisterPushToken) shouldBe true
            (emitted as PushEvent.RegisterPushToken).pushToken shouldBe PUSH_TOKEN
        }

    @Test
    fun testRegisterPushToken_shouldNotRegisterPushToken_whenStoredTokenIsTheSame() = runTest {
        everySuspend { mockStringStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns PUSH_TOKEN
        everySuspend { mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN) } returns Unit

        pushInternal.registerPushToken(PUSH_TOKEN)

        verifySuspend {
            mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN)
            mockStringStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY)
        }
        verifySuspend(VerifyMode.exactly(0)) {
            mockStringStorage.put(
                LAST_SENT_PUSH_TOKEN_STORAGE_KEY,
                PUSH_TOKEN
            )
        }
    }

    @Test
    fun testClearPushToken_shouldRegisterEventOnSdkDistributor_andClear_lastSentPushToken_fromStorage() =
        runTest {
            everySuspend {
                mockSdkEventDistributor.registerEvent(capture(eventSlot))
            } returns mockEventWaiter
            everySuspend {
                mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null)
            } returns Unit

            pushInternal.clearPushToken()

            verifySuspend { mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null) }
            val emitted = eventSlot.get()
            (emitted is PushEvent.ClearPushToken) shouldBe true
            (emitted as PushEvent.ClearPushToken).applicationCode shouldBe APPLICATION_CODE
        }

    @Test
    fun testActivate_should_replayStoredCalls_throughPublicMethods_andKeepStorageInSync() = runTest {
        val eventContainer = Capture.container<OnlineSdkEvent>()
        val successResponse: SdkEvent.Internal.Sdk.Answer.Response<Response> =
            SdkEvent.Internal.Sdk.Answer.Response(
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
        val mockSdkEventWaiter: SdkEventWaiterApi = mock()
        everySuspend { mockSdkEventWaiter.await<Response>() } returns successResponse
        every { mockStorage.get(STORE_ID, any<KSerializer<List<Any>>>()) } returns expectedCalls
        everySuspend {
            mockSdkEventDistributor.registerEvent(capture(eventContainer))
        } returns mockSdkEventWaiter
        everySuspend { mockStringStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns null
        everySuspend { mockStringStorage.put(any(), any()) } returns Unit
        val safeStore = createSafeStore()
        val testInternal = createPushInternal(safeStore)

        testInternal.activate()

        val emittedValues = eventContainer.values
        emittedValues.first { it is PushEvent.RegisterPushToken }.apply {
            (this as PushEvent.RegisterPushToken).pushToken shouldBe PUSH_TOKEN
        }
        emittedValues.firstOrNull { it is PushEvent.ClearPushToken }.apply {
            this shouldNotBe null
            (this as PushEvent.ClearPushToken).applicationCode shouldBe APPLICATION_CODE
        }
        verifySuspend {
            mockStringStorage.put(PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN)
            mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, PUSH_TOKEN)
            mockStringStorage.put(LAST_SENT_PUSH_TOKEN_STORAGE_KEY, null)
        }
    }

    private fun createPushInternal(safeStore: ThreadSafePersistentStoreApi<PushCall> = threadSafePersistentStore): PushInternal =
        PushInternal(
            mockStringStorage,
            safeStore,
            mockSdkEventDistributor,
            mockPushEventFactory,
            mockLogger
        )

    private fun createSafeStore(storage: StorageApi = mockStorage): ThreadSafePersistentStoreApi<PushCall> {
        return ThreadSafePersistentStore(
            STORE_ID,
            storage,
            PushCall.serializer()
        )
    }
}
