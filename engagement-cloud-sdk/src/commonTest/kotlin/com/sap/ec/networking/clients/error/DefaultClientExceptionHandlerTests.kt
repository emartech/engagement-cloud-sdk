package com.sap.ec.networking.clients.error

import com.sap.ec.core.db.events.EventsDaoApi
import com.sap.ec.core.exceptions.SdkException.FailedRequestException
import com.sap.ec.core.exceptions.SdkException.InvalidApplicationCodeException
import com.sap.ec.core.exceptions.SdkException.MissingApplicationCodeException
import com.sap.ec.core.exceptions.SdkException.RetryLimitReachedException
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.networking.model.UrlRequest
import com.sap.ec.event.SdkEvent
import dev.mokkery.MockMode
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import io.kotest.data.forAll
import io.kotest.data.headers
import io.kotest.data.row
import io.kotest.data.table
import io.kotest.matchers.shouldBe
import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)
class DefaultClientExceptionHandlerTests {
    private lateinit var mockEventsDao: EventsDaoApi
    private lateinit var mockSdkLogger: Logger
    private lateinit var exceptionHandler: ClientExceptionHandler

    private companion object {
        val RESPONSE = Response(
            UrlRequest(
                Url("testUrl"),
                HttpMethod.Post,
            ),
            HttpStatusCode.Unauthorized,
            Headers.Empty,
            bodyAsText = "testBody",
        )
    }

    @BeforeTest
    fun setUp() {
        mockEventsDao = mock(MockMode.autofill)
        mockSdkLogger = mock(MockMode.autofill)

        exceptionHandler = DefaultClientExceptionHandler(mockEventsDao, mockSdkLogger)
    }

    @Test
    fun transformException_shouldTransformException_forPredefinedErrorCodes() = forAll(
        table(
            headers("errorCode", "errorDetailsMessage"),
            listOf(
                row("1002", "invalid app-code"),
            ),
        ),
    ) { errorCode, errorDetailsMessage ->
        runTest {
            val testException = FailedRequestException(
                Response(
                    UrlRequest(Url("testUrl"), HttpMethod.Get),
                    HttpStatusCode.NotFound,
                    Headers.Empty,
                    bodyAsText = buildJsonObject {
                        put(
                            "error",
                            buildJsonObject {
                                put("code", errorCode)
                                put("message", "invalid app-code")
                                put("target", "/ABC-123")
                                put(
                                    "details",
                                    buildJsonArray {
                                        add(
                                            buildJsonObject {
                                                put("code", "ERROR")
                                                put("message", errorDetailsMessage)
                                            },
                                        )
                                    },
                                )
                            },
                        )
                    }.toString(),
                ),
            )
            val expectedException = InvalidApplicationCodeException("Invalid application code")

            val resultException = exceptionHandler.transformException(
                throwable = testException,
            )

            resultException shouldBe expectedException
        }
    }

    @Test
    fun transformException_shouldNotTransformException_forErrorCode_1000_UnknowError() = runTest {
        val testException = FailedRequestException(
            Response(
                UrlRequest(Url("testUrl"), HttpMethod.Get),
                HttpStatusCode.NotFound,
                Headers.Empty,
                bodyAsText = buildJsonObject {
                    put(
                        "error",
                        buildJsonObject {
                            put("code", 1000)
                            put("message", "Target app not found")
                            put("target", "/ABC-123")
                            put(
                                "details",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put("code", "ERROR")
                                            put("message", "Target app not found")
                                        },
                                    )
                                },
                            )
                        },
                    )
                }.toString(),
            ),
        )

        val resultException = exceptionHandler.transformException(testException)

        resultException shouldBe testException
    }

    @Test
    fun transformException_shouldNotTransformException_forUnknownError() = forAll(
        table(
            headers("exception"),
            listOf(
                row(FailedRequestException(RESPONSE)),
                row(Exception("Unknown error")),
            ),
        ),
    ) { testException ->
        runTest {
            val resultException = exceptionHandler.transformException(
                throwable = testException,
            )

            resultException shouldBe testException
        }
    }

    @Test
    fun handleException_shouldAckEvent_onKnownError() = forAll(
        table(
            headers("exception"),
            listOf(
                row(FailedRequestException(RESPONSE)),
                row(
                    RetryLimitReachedException(
                        "Retry limit reached",
                        RESPONSE,
                    ),
                ),
                row(MissingApplicationCodeException("Missing app code")),
            ),
        ),
    ) { testException ->
        runTest {
            val trackDeepLinkEvent = SdkEvent.Internal.Sdk.TrackDeepLink(
                id = "testId",
                trackingId = "testTrackingId",
                nackCount = 0,
            )

            exceptionHandler.handleException(
                throwable = testException,
                errorMessage = "Test error message",
                trackDeepLinkEvent,
            )
            advanceUntilIdle()

            verifySuspend { mockEventsDao.removeEvent(trackDeepLinkEvent) }
        }
    }

    @Test
    fun handleException_shouldNackEvent_onUnknownException() = runTest {
        val trackDeepLinkEvent = SdkEvent.Internal.Sdk.TrackDeepLink(
            id = "testId",
            trackingId = "testTrackingId",
            nackCount = 1,
        )
        val expectedErrorMessage = "Test error message"

        val testException = Exception("Unknown error")

        exceptionHandler.handleException(
            throwable = testException,
            errorMessage = expectedErrorMessage,
            trackDeepLinkEvent,
        )
        advanceUntilIdle()

        verifySuspend { mockEventsDao.upsertEvent(trackDeepLinkEvent) }
        verifySuspend { mockSdkLogger.error(expectedErrorMessage, testException) }
    }

    @Test
    fun handleException_shouldNackEvent_onUnknownException_whenCalledWithMultipleEvents() = runTest {
        val trackDeepLinkEvent = SdkEvent.Internal.Sdk.TrackDeepLink(
            id = "testId",
            trackingId = "testTrackingId",
            nackCount = 1,
        )
        val trackDeepLinkEvent2 = SdkEvent.Internal.Sdk.TrackDeepLink(
            id = "testId2",
            trackingId = "testTrackingId2",
            nackCount = 1,
        )
        val expectedErrorMessage = "Test error message"

        val testException = Exception("Unknown error")

        exceptionHandler.handleException(
            throwable = testException,
            errorMessage = expectedErrorMessage,
            *arrayOf(trackDeepLinkEvent, trackDeepLinkEvent2),
        )
        advanceUntilIdle()

        verifySuspend { mockEventsDao.upsertEvent(trackDeepLinkEvent) }
        verifySuspend { mockEventsDao.upsertEvent(trackDeepLinkEvent2) }
        verifySuspend { mockSdkLogger.error(expectedErrorMessage, testException) }
    }

    @Test
    fun handleException_shouldLogLocally_whenThrowableIsKnownError_andNoEventPassed() = runTest {
        val expectedErrorMessage = "Test error message"

        val testException = FailedRequestException(RESPONSE)

        exceptionHandler.handleException(
            throwable = testException,
            errorMessage = expectedErrorMessage,
        )
        advanceUntilIdle()

        verifySuspend { mockSdkLogger.error(expectedErrorMessage, testException, isRemoteLog = false) }
    }

    @Test
    fun handleException_shouldLogLocally_whenThrowableIsUnknownError_andNoEventPassed() = runTest {
        val expectedErrorMessage = "Test error message"

        val testException = Exception("Unknown error")

        exceptionHandler.handleException(
            throwable = testException,
            errorMessage = expectedErrorMessage,
        )
        advanceUntilIdle()

        verifySuspend { mockSdkLogger.error(expectedErrorMessage, testException) }
    }
}
