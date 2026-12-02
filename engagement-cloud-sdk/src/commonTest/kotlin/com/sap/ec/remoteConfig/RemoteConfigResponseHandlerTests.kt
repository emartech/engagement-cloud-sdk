package com.sap.ec.remoteConfig

import com.sap.ec.context.DefaultUrls
import com.sap.ec.context.DefaultUrlsApi
import com.sap.ec.context.Features.EmbeddedMessaging
import com.sap.ec.context.Features.JsBridgeSignatureCheck
import com.sap.ec.context.Features.MobileEngage
import com.sap.ec.context.Features.Recommendation
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.device.DeviceInfoCollectorApi
import com.sap.ec.core.exceptions.SdkException
import com.sap.ec.core.log.LogConfigHolderApi
import com.sap.ec.core.log.LogLevel
import com.sap.ec.core.log.SdkLogger
import com.sap.ec.core.providers.DoubleProvider
import com.sap.ec.mobileengage.embeddedmessaging.EmbeddedMessagingContextApi
import dev.mokkery.MockMode
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.matcher.capture.Capture.Companion.slot
import dev.mokkery.matcher.capture.capture
import dev.mokkery.matcher.capture.get
import dev.mokkery.mock
import dev.mokkery.verify
import dev.mokkery.verify.VerifyMode
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFailsWith

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class RemoteConfigResponseHandlerTests {
    private lateinit var mockSdkContext: SdkContextApi
    private lateinit var mockLogConfigHolder: LogConfigHolderApi
    private lateinit var defaultUrls: DefaultUrlsApi
    private lateinit var mockDeviceInfoCollector: DeviceInfoCollectorApi
    private lateinit var mockRandomProvider: DoubleProvider
    private lateinit var mockEmbeddedMessagingContext: EmbeddedMessagingContextApi
    private lateinit var remoteConfigResponseHandler: RemoteConfigResponseHandler

    @BeforeTest
    fun setUp() {
        mockSdkContext = mock(MockMode.autofill)
        defaultUrls = DefaultUrls("", "", "", "", "", "", "", "", "")
        every { mockSdkContext.defaultUrls } returns defaultUrls

        mockLogConfigHolder = mock(MockMode.autofill)

        everySuspend { mockSdkContext.sdkDispatcher } returns StandardTestDispatcher()
        every { mockSdkContext.features } returns mutableSetOf(JsBridgeSignatureCheck)

        mockDeviceInfoCollector = mock(MockMode.autofill)
        mockRandomProvider = mock(MockMode.autofill)
        mockEmbeddedMessagingContext = mock(MockMode.autofill)
        every { mockRandomProvider.provide() } returns 0.5

        remoteConfigResponseHandler = RemoteConfigResponseHandler(
            mockDeviceInfoCollector,
            mockLogConfigHolder,
            mockSdkContext,
            mockRandomProvider,
            mockEmbeddedMessagingContext,
            SdkLogger(
                "TestLoggerName",
                mock(MockMode.autofill),
                logConfigHolder = mock(MockMode.autofill)
            )
        )
    }

    @Test
    fun testHandleAppCodeBasedConfigs() = runTest {
        val defaultUrlSlot = slot<DefaultUrlsApi>()
        val clientServiceUrl = "https://testClientServiceUrl"
        val eventServiceUrl = "https://testEventServiceUrl"
        val deeplinkServiceUrl = "https://testDeepLinkServiceUrl"
        val jsBridgeUrl = "https://testJsBridgeUrl"
        val embeddedMessagingServiceUrl = "https://testEmbeddedMessagingServiceUrl"
        val recommendationServiceUrl = "https://testRecommendationServiceUrl"
        val clientId = "testClientId"
        val configResponse = RemoteConfigResponse(
            ServiceUrls(
                clientService = clientServiceUrl,
                eventService = eventServiceUrl,
                deepLinkService = deeplinkServiceUrl,
                embeddedMessagingService = embeddedMessagingServiceUrl,
                jsBridgeUrl = jsBridgeUrl,
                recommendationService = recommendationServiceUrl
            ), LogLevel.Debug,
            LuckyLogger(LogLevel.Error, 1.0),
            RemoteConfigFeatures(
                mobileEngage = true,
                embeddedMessaging = true,
                jsBridgeSignatureCheck = true
            ),
            overrides = mapOf(
                "differentClientId" to RemoteConfig(
                    ServiceUrls(clientService = "differentClientServiceUrl")
                )
            )
        )
        everySuspend { mockDeviceInfoCollector.getClientId() } returns clientId
        every { mockSdkContext.defaultUrls = capture(defaultUrlSlot) } returns Unit


        remoteConfigResponseHandler.handle(configResponse)

        defaultUrlSlot.get().clientServiceBaseUrl shouldBe clientServiceUrl
        defaultUrlSlot.get().eventServiceBaseUrl shouldBe eventServiceUrl
        defaultUrlSlot.get().deepLinkBaseUrl shouldBe deeplinkServiceUrl
        defaultUrlSlot.get().embeddedMessagingBaseUrl shouldBe embeddedMessagingServiceUrl
        defaultUrlSlot.get().jsBridgeUrl shouldBe jsBridgeUrl
        defaultUrlSlot.get().recommendationBaseUrl shouldBe recommendationServiceUrl
        verify { mockLogConfigHolder.remoteLogLevel = LogLevel.Error }
        mockSdkContext.features.size shouldBe 3
        mockSdkContext.features shouldContainAll listOf(
            MobileEngage,
            EmbeddedMessaging,
            JsBridgeSignatureCheck
        )
    }

    @Test
    fun testHandleAppCodeBasedConfigs_shouldFallbackToJsBridgeSignatureCheck_evenIfJsBridgeIsNotDefined() =
        runTest {
            val defaultUrlSlot = slot<DefaultUrlsApi>()

            val configResponse = RemoteConfigResponse(
                ServiceUrls(

                ),
                LogLevel.Debug,
                LuckyLogger(LogLevel.Error, 1.0),
                RemoteConfigFeatures(),
            )
            every { mockSdkContext.defaultUrls = capture(defaultUrlSlot) } returns Unit

            remoteConfigResponseHandler.handle(configResponse)

            verify { mockLogConfigHolder.remoteLogLevel = LogLevel.Error }
            mockSdkContext.features shouldBe listOf(
                JsBridgeSignatureCheck
            )
        }

    @Test
    fun testHandleGlobalConfig() = runTest {
        val defaultUrlSlot = slot<DefaultUrlsApi>()
        val clientServiceUrl = "https://testClientServiceUrl"
        val clientId = "testClientId"
        val configResponse = RemoteConfigResponse(
            ServiceUrls(
                clientService = clientServiceUrl
            ), LogLevel.Debug,
            LuckyLogger(LogLevel.Error, 1.0),
            RemoteConfigFeatures(
                mobileEngage = true,
                jsBridgeSignatureCheck = false
            ),
            overrides = mapOf(
                "differentClientId" to RemoteConfig(
                    ServiceUrls(clientService = "differentClientServiceUrl")
                )
            )
        )
        every { mockSdkContext.defaultUrls = capture(defaultUrlSlot) } returns Unit
        everySuspend { mockDeviceInfoCollector.getClientId() } returns clientId

        remoteConfigResponseHandler.handle(configResponse)

        defaultUrlSlot.get().clientServiceBaseUrl shouldBe clientServiceUrl
        verify { mockLogConfigHolder.remoteLogLevel = LogLevel.Error }
        mockSdkContext.features shouldBe listOf(MobileEngage)
    }

    @Test
    fun testHandle_shouldNormalizeMalformedServiceUrls() = runTest {
        val defaultUrlSlot = slot<DefaultUrlsApi>()
        val configResponse = RemoteConfigResponse(
            ServiceUrls(
                clientService = "https://https://me-client.emarsys.com",
                embeddedMessagingService = "https://https://us1-01.embedded-messaging.emarsys.com",
                eventService = "us1-01.me-device-event.emarsys.com"
            )
        )
        every { mockSdkContext.defaultUrls = capture(defaultUrlSlot) } returns Unit

        remoteConfigResponseHandler.handle(configResponse)

        defaultUrlSlot.get().clientServiceBaseUrl shouldBe "https://me-client.emarsys.com"
        defaultUrlSlot.get().embeddedMessagingBaseUrl shouldBe "https://us1-01.embedded-messaging.emarsys.com"
        defaultUrlSlot.get().eventServiceBaseUrl shouldBe "https://us1-01.me-device-event.emarsys.com"
    }

    @Test
    fun testHandleEmbeddedMessagingConfig_shouldApplyBothProperties() = runTest {
        val batchSize = 20
        val frequencyCap = 10
        val configResponse = RemoteConfigResponse(
            embeddedMessagingConfig = EmbeddedMessagingConfig(
                tagUpdateBatchSize = batchSize,
                tagUpdateFrequencyCapSeconds = frequencyCap
            )
        )

        remoteConfigResponseHandler.handle(configResponse)

        verify { mockEmbeddedMessagingContext.tagUpdateBatchSize = batchSize }
        verify { mockEmbeddedMessagingContext.tagUpdateFrequencyCapSeconds = frequencyCap }
    }

    @Test
    fun testHandleEmbeddedMessagingConfig_shouldApplyOnlyBatchSize() = runTest {
        val batchSize = 15
        val configResponse = RemoteConfigResponse(
            embeddedMessagingConfig = EmbeddedMessagingConfig(
                tagUpdateBatchSize = batchSize,
                tagUpdateFrequencyCapSeconds = null
            )
        )

        remoteConfigResponseHandler.handle(configResponse)

        verify { mockEmbeddedMessagingContext.tagUpdateBatchSize = batchSize }
    }

    @Test
    fun testHandleEmbeddedMessagingConfig_shouldApplyOnlyFrequencyCap() = runTest {
        val frequencyCap = 30
        val configResponse = RemoteConfigResponse(
            embeddedMessagingConfig = EmbeddedMessagingConfig(
                tagUpdateBatchSize = null,
                tagUpdateFrequencyCapSeconds = frequencyCap
            )
        )

        remoteConfigResponseHandler.handle(configResponse)

        verify { mockEmbeddedMessagingContext.tagUpdateFrequencyCapSeconds = frequencyCap }
    }

    @Test
    fun testHandleEmbeddedMessagingConfig_shouldNotApplyWhenConfigIsNull() = runTest {
        val configResponse = RemoteConfigResponse(
            embeddedMessagingConfig = null
        )

        remoteConfigResponseHandler.handle(configResponse)

        verify(VerifyMode.exactly(0)) {
            mockEmbeddedMessagingContext.tagUpdateBatchSize = any()
            mockEmbeddedMessagingContext.tagUpdateFrequencyCapSeconds = any()
        }
    }

    @Test
    fun testHandleEmbeddedMessagingConfig_shouldApplyOverride() = runTest {
        val globalBatchSize = 10
        val globalFrequencyCap = 5
        val overrideBatchSize = 25
        val overrideFrequencyCap = 15
        val clientId = "testClientId"
        val configResponse = RemoteConfigResponse(
            embeddedMessagingConfig = EmbeddedMessagingConfig(
                tagUpdateBatchSize = globalBatchSize,
                tagUpdateFrequencyCapSeconds = globalFrequencyCap
            ),
            overrides = mapOf(
                clientId to RemoteConfig(
                    embeddedMessagingConfig = EmbeddedMessagingConfig(
                        tagUpdateBatchSize = overrideBatchSize,
                        tagUpdateFrequencyCapSeconds = overrideFrequencyCap
                    )
                )
            )
        )
        everySuspend { mockDeviceInfoCollector.getClientId() } returns clientId

        remoteConfigResponseHandler.handle(configResponse)

        verify { mockEmbeddedMessagingContext.tagUpdateBatchSize = globalBatchSize }
        verify { mockEmbeddedMessagingContext.tagUpdateFrequencyCapSeconds = globalFrequencyCap }
        verify { mockEmbeddedMessagingContext.tagUpdateBatchSize = overrideBatchSize }
        verify { mockEmbeddedMessagingContext.tagUpdateFrequencyCapSeconds = overrideFrequencyCap }
    }

    @Test
    fun testHandleEmbeddedMessagingConfig_shouldApplyOnlyOverrideBatchSize() = runTest {
        val globalBatchSize = 10
        val globalFrequencyCap = 5
        val overrideBatchSize = 25
        val clientId = "testClientId"
        val configResponse = RemoteConfigResponse(
            embeddedMessagingConfig = EmbeddedMessagingConfig(
                tagUpdateBatchSize = globalBatchSize,
                tagUpdateFrequencyCapSeconds = globalFrequencyCap
            ),
            overrides = mapOf(
                clientId to RemoteConfig(
                    embeddedMessagingConfig = EmbeddedMessagingConfig(
                        tagUpdateBatchSize = overrideBatchSize,
                        tagUpdateFrequencyCapSeconds = null
                    )
                )
            )
        )
        everySuspend { mockDeviceInfoCollector.getClientId() } returns clientId

        remoteConfigResponseHandler.handle(configResponse)

        verify { mockEmbeddedMessagingContext.tagUpdateBatchSize = globalBatchSize }
        verify { mockEmbeddedMessagingContext.tagUpdateFrequencyCapSeconds = globalFrequencyCap }
        verify { mockEmbeddedMessagingContext.tagUpdateBatchSize = overrideBatchSize }
    }

    @Test
    fun testHandle_shouldAssignSdkManagementApplicationCodeValidationRegex_toSdkContext() =
        runTest {
            val expectedRegex = "^CUSTOM-[A-Z0-9]+$"
            val regexSlot = slot<Regex?>()
            val configResponse = RemoteConfigResponse(
                globalRemoteConfigApplicationCodeValidationRegex = expectedRegex
            )
            every {
                mockSdkContext.globalRemoteConfigApplicationCodeValidationRegex = capture(regexSlot)
            } returns Unit

            remoteConfigResponseHandler.handle(configResponse)

            regexSlot.get()!!.pattern shouldBe expectedRegex
        }

    @Test
    fun testHandle_shouldDiscardInvalidRegex_andAssignNull() = runTest {
        val invalidRegex = "[invalid("
        val configResponse = RemoteConfigResponse(
            globalRemoteConfigApplicationCodeValidationRegex = invalidRegex
        )

        remoteConfigResponseHandler.handle(configResponse)

        verify { mockSdkContext.globalRemoteConfigApplicationCodeValidationRegex = null }
    }

    @Test
    fun testHandle_shouldNotResetRegex_whenFieldIsAbsentFromResponse() = runTest {
        val configResponse = RemoteConfigResponse()

        remoteConfigResponseHandler.handle(configResponse)

        verify(VerifyMode.exactly(0)) {
            mockSdkContext.globalRemoteConfigApplicationCodeValidationRegex = any()
        }
    }

    @Test
    fun testApplyFeatures_shouldFail_whenSdkDisabledIsTrue() = runTest {
        val configResponse = RemoteConfigResponse(
            features = RemoteConfigFeatures(
                mobileEngage = true,
                recommendation = true,
                embeddedMessaging = true,
                jsBridgeSignatureCheck = true
            ),
            disabled = true
        )

        assertFailsWith<SdkException.SdkDisabledException> {
            remoteConfigResponseHandler.handle(configResponse)
        }
    }

    @Test
    fun testApplyFeatures_shouldApplyingFeatures_whenSdkDisabledIsFalse() = runTest {
        val configResponse = RemoteConfigResponse(
            features = RemoteConfigFeatures(
                mobileEngage = true,
                recommendation = true,
                embeddedMessaging = true,
                jsBridgeSignatureCheck = true
            ),
            disabled = false
        )

        remoteConfigResponseHandler.handle(configResponse)

        mockSdkContext.features shouldBe listOf(JsBridgeSignatureCheck, MobileEngage, Recommendation, EmbeddedMessaging)
    }

    @Test
    fun testApplyFeatures_shouldNotApplyFeature_whenRecommendationIsNull() = runTest {
        val configResponse = RemoteConfigResponse(
            features = RemoteConfigFeatures(recommendation = null),
            disabled = false
        )

        remoteConfigResponseHandler.handle(configResponse)

        mockSdkContext.features shouldNotContain Recommendation
    }

    @Test
    fun testApplyFeatures_shouldApplyingFeatures_whenSdkDisabledIsNull() = runTest {
        val configResponse = RemoteConfigResponse(
            features = RemoteConfigFeatures(
                mobileEngage = true,
                recommendation = true,
                embeddedMessaging = true,
                jsBridgeSignatureCheck = true
            ),
            disabled = null
        )

        remoteConfigResponseHandler.handle(configResponse)

        mockSdkContext.features shouldBe listOf(JsBridgeSignatureCheck, MobileEngage, Recommendation, EmbeddedMessaging)
    }
}