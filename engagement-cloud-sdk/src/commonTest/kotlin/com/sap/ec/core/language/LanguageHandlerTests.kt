package com.sap.ec.core.language

import kotlin.time.Instant
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.event.ConfigEvent
import com.sap.ec.SdkConstants.LANGUAGE_STORAGE_KEY
import com.sap.ec.context.Features.EmbeddedMessaging
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.channel.SdkEventManagerApi
import com.sap.ec.core.channel.SdkEventWaiterApi
import com.sap.ec.core.exceptions.SdkException.PreconditionFailedException
import com.sap.ec.core.log.Logger
import com.sap.ec.core.storage.StringStorageApi
import com.sap.ec.event.SdkEvent
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.matcher.capture.Capture.Companion.slot
import dev.mokkery.matcher.capture.capture
import dev.mokkery.mock
import dev.mokkery.verify.VerifyMode
import dev.mokkery.verifySuspend
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class LanguageHandlerTests {

    private lateinit var mockLanguageTagValidator: LanguageTagValidatorApi
    private lateinit var mockStringStorage: StringStorageApi
    private lateinit var mockSdkEventManager: SdkEventManagerApi
    private lateinit var mockLogger: Logger
    private lateinit var mockSdkContext: SdkContextApi
    private lateinit var mockEventWaiter: SdkEventWaiterApi
    private lateinit var mockUuidProvider: UuidProviderApi
    private lateinit var mockTimestampProvider: InstantProvider

    private lateinit var languageHandler: LanguageHandlerApi

    @BeforeTest
    fun setUp() = runTest {
        mockLanguageTagValidator = mock()
        mockStringStorage = mock()
        mockSdkEventManager = mock()
        mockLogger = mock()
        everySuspend {
            mockLogger.debug(any<String>())
        } returns Unit
        mockSdkContext = mock()
        mockEventWaiter = mock()
        mockUuidProvider = mock()
        every { mockUuidProvider.provide() } returns "testId"
        mockTimestampProvider = mock()
        every { mockTimestampProvider.provide() } returns Instant.fromEpochMilliseconds(0)

        languageHandler = LanguageHandler(
            mockLanguageTagValidator,
            mockStringStorage,
            mockSdkEventManager,
            mockLogger,
            mockSdkContext,
            mockUuidProvider,
            mockTimestampProvider
        )
    }

    @Test
    fun testHandleLanguage_should_throw_exception_when_language_is_not_supported() = runTest {
        everySuspend { mockLanguageTagValidator.isValid("not-real-language-code") } returns false
        everySuspend { mockLogger.error(any<String>()) } returns Unit

        shouldThrow<PreconditionFailedException> {
            languageHandler.handleLanguage("not-real-language-code")
        }
    }

    @Test
    fun testHandleLanguage_shouldClearStorage_andEmitRegisterDeviceInfoEvent_whenLanguageIsNull_andRegisterFetchMetaEvent_onSuccessResult() =
        runTest {
            val successDeviceEventResponse = SdkEvent.Internal.Sdk.Answer.Response(
                originId = "any",
                Result.success(Unit)
            )
            everySuspend { mockEventWaiter.await<Unit>() } returns successDeviceEventResponse
            everySuspend { mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>()) } returns mockEventWaiter
            val fetchMetaSlot = slot<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>()
            everySuspend { mockSdkEventManager.registerEvent(capture(fetchMetaSlot)) } returns mockEventWaiter
            everySuspend { mockSdkEventManager.emitEvent(any()) } returns Unit
            everySuspend { mockStringStorage.put(any(), any()) } returns Unit
            everySuspend { mockSdkContext.features } returns mutableSetOf(EmbeddedMessaging)

            languageHandler.handleLanguage(null)

            verifySuspend {
                mockStringStorage.put(LANGUAGE_STORAGE_KEY, null)
                mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>())
                mockSdkEventManager.registerEvent(any<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>())
                mockSdkEventManager.emitEvent(any<SdkEvent.Internal.EmbeddedMessaging.TriggerRefresh>())
            }
            fetchMetaSlot.values.first().type shouldBe "fetchMeta"
        }

    @Test
    fun testHandleLanguage_shouldClearStorage_andEmitRegisterDeviceInfoEvent_whenLanguageIsNull_andNotRegisterFetchMetaEvent_onFailureResult() =
        runTest {
            val failureDeviceEventResponse = SdkEvent.Internal.Sdk.Answer.Response<Exception>(
                originId = "any",
                Result.failure(RuntimeException("any"))
            )
            everySuspend { mockEventWaiter.await<Exception>() } returns failureDeviceEventResponse
            everySuspend { mockSdkEventManager.registerEvent(any()) } returns mockEventWaiter
            everySuspend { mockStringStorage.put(any(), any()) } returns Unit
            everySuspend { mockSdkContext.features } returns mutableSetOf(EmbeddedMessaging)
            everySuspend { mockLogger.error(any(), any<Throwable>()) } returns Unit

            languageHandler.handleLanguage(null)

            verifySuspend {
                mockStringStorage.put(LANGUAGE_STORAGE_KEY, null)
                mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>())
            }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.registerEvent(any<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>()) }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.emitEvent(any<SdkEvent.Internal.EmbeddedMessaging.TriggerRefresh>()) }
        }

    @Test
    fun testHandleLanguage_shouldUpdateStorage_andEmitRegisterDeviceInfoEvent_whenLanguageIsNotNull_andRegisterFetchMetaEvent_onSuccessResult() =
        runTest {
            val successDeviceEventResponse = SdkEvent.Internal.Sdk.Answer.Response(
                originId = "any",
                Result.success(Unit)
            )
            everySuspend { mockEventWaiter.await<Unit>() } returns successDeviceEventResponse
            everySuspend { mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>()) } returns mockEventWaiter
            val fetchMetaSlot = slot<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>()
            everySuspend { mockSdkEventManager.registerEvent(capture(fetchMetaSlot)) } returns mockEventWaiter
            everySuspend { mockSdkEventManager.emitEvent(any()) } returns Unit
            everySuspend { mockStringStorage.put(any(), any()) } returns Unit
            everySuspend { mockSdkContext.features } returns mutableSetOf(EmbeddedMessaging)
            everySuspend { mockLanguageTagValidator.isValid("zh-Hans-CN") } returns true

            languageHandler.handleLanguage("zh-Hans-CN")

            verifySuspend {
                mockStringStorage.put(LANGUAGE_STORAGE_KEY, "zh-Hans-CN")
                mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>())
                mockSdkEventManager.registerEvent(any<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>())
                mockSdkEventManager.emitEvent(any<SdkEvent.Internal.EmbeddedMessaging.TriggerRefresh>())
            }
            fetchMetaSlot.values.first().type shouldBe "fetchMeta"
        }

    @Test
    fun testHandleLanguage_shouldUpdateStorage_andEmitRegisterDeviceInfoEvent_whenLanguageIsNotNull_andNotRegisterFetchMetaEvent_onFailureResult() =
        runTest {
            val failureDeviceEventResponse = SdkEvent.Internal.Sdk.Answer.Response<Exception>(
                originId = "any",
                Result.failure(RuntimeException("any"))
            )
            everySuspend { mockEventWaiter.await<Exception>() } returns failureDeviceEventResponse
            everySuspend { mockSdkEventManager.registerEvent(any()) } returns mockEventWaiter
            everySuspend { mockStringStorage.put(any(), any()) } returns Unit
            everySuspend { mockSdkContext.features } returns mutableSetOf(EmbeddedMessaging)
            everySuspend { mockLanguageTagValidator.isValid("zh-Hans-CN") } returns true
            everySuspend { mockLogger.error(any(), any<Throwable>()) } returns Unit

            languageHandler.handleLanguage("zh-Hans-CN")

            verifySuspend {
                mockStringStorage.put(LANGUAGE_STORAGE_KEY, "zh-Hans-CN")
                mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>())
            }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.registerEvent(any<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>()) }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.emitEvent(any<SdkEvent.Internal.EmbeddedMessaging.TriggerRefresh>()) }
        }

    @Test
    fun testHandleLanguage_shouldUpdateStorage_andEmitRegisterDeviceInfoEvent_whenLanguageIsNotNull_andNotRegisterFetchMetaEvent_onSuccessResult_whenSdkContextDoesntContainEMFeature() =
        runTest {
            val successDeviceEventResponse = SdkEvent.Internal.Sdk.Answer.Response(
                originId = "any",
                Result.success(Unit)
            )
            everySuspend { mockEventWaiter.await<Unit>() } returns successDeviceEventResponse
            everySuspend { mockSdkEventManager.registerEvent(any()) } returns mockEventWaiter
            everySuspend { mockStringStorage.put(any(), any()) } returns Unit
            everySuspend { mockSdkContext.features } returns mutableSetOf()
            everySuspend { mockLanguageTagValidator.isValid("zh-Hans-CN") } returns true
            everySuspend { mockLogger.debug(any<String>()) } returns Unit

            languageHandler.handleLanguage("zh-Hans-CN")

            verifySuspend {
                mockStringStorage.put(LANGUAGE_STORAGE_KEY, "zh-Hans-CN")
                mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>())
            }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.registerEvent(any<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>()) }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.emitEvent(any<SdkEvent.Internal.EmbeddedMessaging.TriggerRefresh>()) }
        }

    @Test
    fun testHandleLanguage_shouldClearStorage_andEmitRegisterDeviceInfoEvent_whenLanguageIsNull_andNotRegisterFetchMetaEvent_onSuccessResult_whenSdkContextDoesntContainEMFeature() =
        runTest {
            val successDeviceEventResponse = SdkEvent.Internal.Sdk.Answer.Response(
                originId = "any",
                Result.success(Unit)
            )
            everySuspend { mockEventWaiter.await<Unit>() } returns successDeviceEventResponse
            everySuspend { mockSdkEventManager.registerEvent(any()) } returns mockEventWaiter
            everySuspend { mockStringStorage.put(any(), any()) } returns Unit
            everySuspend { mockSdkContext.features } returns mutableSetOf()
            everySuspend { mockLogger.debug(any<String>()) } returns Unit

            languageHandler.handleLanguage(null)

            verifySuspend {
                mockStringStorage.put(LANGUAGE_STORAGE_KEY, null)
                mockSdkEventManager.registerEvent(any<ConfigEvent.ChangeLanguage>())
            }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.registerEvent(any<SdkEvent.Internal.EmbeddedMessaging.FetchMeta>()) }
            verifySuspend(VerifyMode.exactly(0)) { mockSdkEventManager.emitEvent(any<SdkEvent.Internal.EmbeddedMessaging.TriggerRefresh>()) }
        }
}