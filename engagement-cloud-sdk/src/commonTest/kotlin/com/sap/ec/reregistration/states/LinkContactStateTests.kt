package com.sap.ec.reregistration.states

import kotlin.time.Instant
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.event.ContactEvent
import com.sap.ec.config.LinkContactData
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.channel.SdkEventWaiterApi
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.networking.model.UrlRequest
import com.sap.ec.event.SdkEvent
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.matcher.capture.Capture.Companion.slot
import dev.mokkery.matcher.capture.SlotCapture
import dev.mokkery.matcher.capture.capture
import dev.mokkery.matcher.capture.get
import dev.mokkery.matcher.capture.isAbsent
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LinkContactStateTests {

    private companion object {
        const val TEST_CONTACT_FIELD_VALUE = "testContactFieldValue"
        const val TEST_OPEN_ID_TOKEN = "testOpenIdToken"
        val testException = Exception("failed")
        val successResponse = SdkEvent.Internal.Sdk.Answer.Response(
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
        val failedResponse = successResponse.copy(result = Result.failure(testException))
        val testIllegalArgumentException = IllegalArgumentException("Input parameter is blank!")
    }

    private lateinit var mockSdkContext: SdkContextApi
    private lateinit var mockSdkEventDistributor: SdkEventDistributorApi
    private lateinit var eventSlot: SlotCapture<SdkEvent>
    private lateinit var linkContactState: LinkContactState
    private lateinit var mockSdkEventWaiter: SdkEventWaiterApi
    private lateinit var mockSdkLogger: Logger
    private lateinit var mockUuidProvider: UuidProviderApi
    private lateinit var mockTimestampProvider: InstantProvider

    @BeforeTest
    fun setUp() {
        eventSlot = slot()
        mockSdkEventWaiter = mock()
        mockSdkContext = mock(MockMode.autofill)
        mockSdkEventDistributor = mock(MockMode.autofill)
        mockSdkLogger = mock(MockMode.autofill)
        mockUuidProvider = mock(MockMode.autofill)
        mockTimestampProvider = mock(MockMode.autofill)
        every { mockUuidProvider.provide() } returns "testId"
        every { mockTimestampProvider.provide() } returns Instant.fromEpochMilliseconds(0)
        everySuspend { mockSdkEventDistributor.registerEvent(capture(eventSlot)) } returns mockSdkEventWaiter

        linkContactState =
            LinkContactState(
                mockSdkContext,
                mockSdkEventDistributor,
                mockUuidProvider,
                mockTimestampProvider,
                sdkLogger = mockSdkLogger
            )
    }

    @Test
    fun active_shouldNotRegisterAnyEvent_whenOnContactLinkingFailedCallback_isNull() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns null

            val result = linkContactState.active()

            result shouldBe Result.success(Unit)
            verifySuspend(VerifyMode.exactly(0)) {
                mockSdkEventDistributor.registerEvent(any())
            }
        }

    @Test
    fun active_shouldRegisterLinkContactEvent_throughSdkEventDistributor_whenOnContactLinking_returnsContactFieldValue() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns {
                LinkContactData.ContactFieldValueData(
                    contactFieldValue = TEST_CONTACT_FIELD_VALUE,
                )
            }
            everySuspend { mockSdkEventWaiter.await<Response>() } returns successResponse

            val result = linkContactState.active()

            result shouldBe Result.success(Unit)
            val registeredEvent = eventSlot.get()
            (registeredEvent is ContactEvent.LinkContact) shouldBe true
            (registeredEvent as ContactEvent.LinkContact).contactFieldValue shouldBe TEST_CONTACT_FIELD_VALUE
        }

    @Test
    fun active_shouldNotRegisterLinkContactEvent_whenOnContactLinking_returns_blankContactFieldValue() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns { LinkContactData.ContactFieldValueData(contactFieldValue = "") }

            val result = linkContactState.active()

            result.isFailure shouldBe true
            result.exceptionOrNull() shouldBe testIllegalArgumentException
            eventSlot.isAbsent shouldBe true
        }

    @Test
    fun active_shouldNotRegisterLinkContactEvent_whenOnContactLinking_returns_ContactFieldValue_withWitheSpaces() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns { LinkContactData.ContactFieldValueData(contactFieldValue = "     ") }

            val result = linkContactState.active()

            result.isFailure shouldBe true
            result.exceptionOrNull() shouldBe testIllegalArgumentException
            eventSlot.isAbsent shouldBe true
        }

    @Test
    fun active_shouldRegisterLinkAuthenticatedContactEvent_throughSdkEventDistributor_whenOnContactLinking_returnsOpenIdToken() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns {
                LinkContactData.OpenIdTokenData(
                    openIdToken = TEST_OPEN_ID_TOKEN,
                )
            }
            everySuspend { mockSdkEventWaiter.await<Response>() } returns successResponse

            val result = linkContactState.active()

            result shouldBe Result.success(Unit)
            val registeredEvent = eventSlot.get()
            (registeredEvent is ContactEvent.LinkAuthenticatedContact) shouldBe true
            (registeredEvent as ContactEvent.LinkAuthenticatedContact).openIdToken shouldBe TEST_OPEN_ID_TOKEN
        }

    @Test
    fun active_shouldNotRegisterLinkAuthenticatedContactEvent_whenOnContactLinking_returns_BlankOpenIdToken() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns { LinkContactData.OpenIdTokenData(openIdToken = "") }

            val result = linkContactState.active()

            result.isFailure shouldBe true
            result.exceptionOrNull() shouldBe testIllegalArgumentException
            eventSlot.isAbsent shouldBe true
        }

    @Test
    fun active_shouldNotRegisterLinkAuthenticatedContactEvent_whenOnContactLinking_returns_OpenIdToken_withWitheSpaces() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns { LinkContactData.OpenIdTokenData(openIdToken = "        ") }

            val result = linkContactState.active()

            result.isFailure shouldBe true
            result.exceptionOrNull() shouldBe testIllegalArgumentException
            eventSlot.isAbsent shouldBe true
        }

    @Test
    fun active_shouldReturnFailure_whenRegisteringEvent_returnsError() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns {
                LinkContactData.ContactFieldValueData(
                    contactFieldValue = TEST_CONTACT_FIELD_VALUE,
                )
            }
            everySuspend { mockSdkEventWaiter.await<Response>() } returns failedResponse

            val result = linkContactState.active()

            result shouldBe Result.failure(testException)
            val registeredEvent = eventSlot.get()
            (registeredEvent is ContactEvent.LinkContact) shouldBe true
            (registeredEvent as ContactEvent.LinkContact).contactFieldValue shouldBe TEST_CONTACT_FIELD_VALUE
        }

    @Test
    fun active_shouldReturnFailure_whenOnContactLinkingFailedCallback_ThrowsException() =
        runTest {
            every {
                mockSdkContext.onContactLinkingFailed
            } returns { throw testException }

            val result = linkContactState.active()

            result shouldBe Result.failure(testException)
            verifySuspend(VerifyMode.exactly(0)) {
                mockSdkEventDistributor.registerEvent(any())
            }
        }

    @Test
    fun active_shouldPropagateCancellationException_whenCoroutineIsCancelledDuringCallback() =
        runTest {
            val testJob = Job()
            val testScope = CoroutineScope(StandardTestDispatcher(testScheduler) + testJob)

            every {
                mockSdkContext.onContactLinkingFailed
            } returns {
                testJob.cancel()
                throw CancellationException("Job was cancelled")
            }

            testScope.launch {
                linkContactState.active()
            }
            advanceUntilIdle()

            verifySuspend(VerifyMode.exactly(0)) {
                mockSdkLogger.debug(
                    "Error invoking onContactLinkingFailed callback: Job was cancelled",
                    any<Throwable>()
                )
            }
        }

}