package com.sap.ec.disable.states

import kotlin.time.Instant
import com.sap.ec.event.PushEvent
import com.sap.ec.api.push.PushConstants.LAST_SENT_PUSH_TOKEN_STORAGE_KEY
import com.sap.ec.api.push.PushEventFactoryApi
import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.channel.SdkEventWaiterApi
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.networking.model.UrlRequest
import com.sap.ec.core.storage.StringStorageApi
import com.sap.ec.event.SdkEvent
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.matcher.capture.Capture.Companion.slot
import dev.mokkery.matcher.capture.SlotCapture
import dev.mokkery.matcher.capture.capture
import dev.mokkery.matcher.capture.get
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test


@OptIn(ExperimentalCoroutinesApi::class)
class ClearPushTokenOnDisableStateTests {
    private companion object {
        const val TEST_APPLICATION_CODE = "testAppCode"
        val successResult = SdkEvent.Internal.Sdk.Answer.Response(
            "0",
            Result.success(
                Response(
                    originalRequest = UrlRequest(Url("https://example.com"), HttpMethod.Post),
                    status = HttpStatusCode.OK,
                    headers = headersOf(),
                    bodyAsText = "testBody"
                )
            )
        )
        val testException = Exception("testExceptionMessage")
        val failureResult =
            successResult.copy(result = Result.failure(testException))
    }

    private lateinit var mockSdkEventDistributor: SdkEventDistributorApi
    private lateinit var mockPushEventFactory: PushEventFactoryApi
    private lateinit var mockWaiter: SdkEventWaiterApi
    private lateinit var mockStorage: StringStorageApi
    private lateinit var slot: SlotCapture<SdkEvent>
    private lateinit var clearPushTokenOnDisableState: ClearPushTokenOnDisableState

    @BeforeTest
    fun setup() {
        mockSdkEventDistributor = mock(MockMode.autofill)
        mockPushEventFactory = mock()
        everySuspend { mockPushEventFactory.create(PushApiEvent.ClearPushToken) } returns
            Result.success(
                PushEvent.ClearPushToken(
                    id = "clearPushToken",
                    timestamp = Instant.fromEpochMilliseconds(0),
                    applicationCode = TEST_APPLICATION_CODE
                )
            )
        mockStorage = mock()
        everySuspend { mockStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns "testToken"
        mockWaiter = mock(MockMode.autofill)
        slot = slot()
        everySuspend { mockWaiter.await<Response>() } returns successResult
        clearPushTokenOnDisableState =
            ClearPushTokenOnDisableState(mockSdkEventDistributor, mockPushEventFactory, mockStorage)
    }

    @Test
    fun active_shouldRegisterClearPushTokenEvent_without_deletingTokenFromStorage_onSuccess() =
        runTest {
            everySuspend { mockSdkEventDistributor.registerEvent(capture(slot)) } returns mockWaiter

            val result = clearPushTokenOnDisableState.active()

            result shouldBe Result.success(Unit)
            val emittedEvent = slot.get()
            (emittedEvent is PushEvent.ClearPushToken) shouldBe true
            (emittedEvent as PushEvent.ClearPushToken).applicationCode shouldBe TEST_APPLICATION_CODE
        }

    @Test
    fun active_shouldRegisterClearPushTokenEvent_without_deletingTokenFromStorage_onFailure() =
        runTest {
            everySuspend { mockSdkEventDistributor.registerEvent(capture(slot)) } returns mockWaiter
            everySuspend { mockWaiter.await<Response>() } returns failureResult

            val result = clearPushTokenOnDisableState.active()

            val emittedEvent = slot.get()
            (emittedEvent is PushEvent.ClearPushToken) shouldBe true
            result shouldBe Result.failure(testException)
        }

    @Test
    fun active_shouldNOTRegisterClearPushTokenEvent_whenNoToken_isStored() =
        runTest {
            everySuspend { mockStorage.get(LAST_SENT_PUSH_TOKEN_STORAGE_KEY) } returns null

            val result = clearPushTokenOnDisableState.active()

            result.isSuccess shouldBe true
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventDistributor.registerEvent(any()) }
        }
}