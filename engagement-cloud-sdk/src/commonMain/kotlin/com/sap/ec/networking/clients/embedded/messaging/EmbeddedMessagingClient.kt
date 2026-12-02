package com.sap.ec.networking.clients.embedded.messaging

import com.sap.ec.context.Features
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.channel.SdkEventManagerApi
import com.sap.ec.core.channel.batched
import com.sap.ec.core.db.events.EventsDaoApi
import com.sap.ec.core.exceptions.SdkException.NetworkIOException
import com.sap.ec.core.exceptions.SdkException.PreconditionFailedException
import com.sap.ec.core.log.Logger
import com.sap.ec.core.networking.clients.NetworkClientApi
import com.sap.ec.core.networking.model.Response
import com.sap.ec.core.networking.model.body
import com.sap.ec.event.OnlineSdkEvent
import com.sap.ec.event.SdkEvent
import com.sap.ec.mobileengage.embeddedmessaging.EmbeddedMessagingContextApi
import com.sap.ec.mobileengage.embeddedmessaging.networking.EmbeddedMessagingRequestFactoryApi
import com.sap.ec.networking.clients.EventBasedClientApi
import com.sap.ec.networking.clients.embedded.messaging.model.MetaData
import com.sap.ec.networking.clients.error.ClientExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
internal class EmbeddedMessagingClient(
    private val sdkLogger: Logger,
    private val sdkEventManager: SdkEventManagerApi,
    private val applicationScope: CoroutineScope,
    private val embeddedMessagingRequestFactory: EmbeddedMessagingRequestFactoryApi,
    private val ecNetworkClient: NetworkClientApi,
    private val eventsDao: EventsDaoApi,
    private val clientExceptionHandler: ClientExceptionHandler,
    private val embeddedMessagingContext: EmbeddedMessagingContextApi,
    private val sdkContext: SdkContextApi,
) : EventBasedClientApi {

    override suspend fun register() {
        sdkLogger.debug("register EmbeddedMessagingClient")
        startEventConsumer()
        startBatchEventConsumer()
    }

    @OptIn(ExperimentalTime::class)
    private fun startEventConsumer() {
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            sdkEventManager.onlineSdkEvents
                .filter {
                    it is SdkEvent.Internal.EmbeddedMessaging.FetchBadgeCount
                            || it is SdkEvent.Internal.EmbeddedMessaging.FetchMessages
                            || it is SdkEvent.Internal.EmbeddedMessaging.FetchMeta
                            || it is SdkEvent.Internal.EmbeddedMessaging.FetchNextPage
                }
                .collect {
                    try {
                        sdkLogger.debug("consume EmbeddedMessaging events")
                        if (!isEmbeddedMessagingEnabled()) {
                            settleFeatureDisabled(it)
                            return@collect
                        }
                        val request =
                            embeddedMessagingRequestFactory.create(it as SdkEvent.Internal.EmbeddedMessaging)
                        when (it) {
                            is SdkEvent.Internal.EmbeddedMessaging.FetchMeta -> {
                                ecNetworkClient.send(request)
                                    .onSuccess { response ->
                                        val metaData = response.body<MetaData>()
                                        embeddedMessagingContext.setMetaData(metaData)
                                        sdkLogger.debug("Meta data fetched and stored in EmbeddedMessagingContext")
                                        handleSuccess(it, response)
                                    }.onFailure { exception ->
                                        sdkLogger.error(
                                            "Error happened while fetching Embedded Messaging Meta data",
                                            exception
                                        )
                                        settleFailure(it, exception)
                                    }
                            }

                            else -> {
                                ecNetworkClient.send(request)
                                    .onSuccess { response ->
                                        handleSuccess(it, response)
                                    }.onFailure { exception ->
                                        handleException(exception, it)
                                    }
                            }
                        }
                    } catch (e: Exception) {
                        handleException(e, it)
                    }
                }
        }
    }

    @OptIn(ExperimentalTime::class)
    private fun startBatchEventConsumer() {
        applicationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            sdkEventManager.onlineSdkEvents
                .filterIsInstance<SdkEvent.Internal.EmbeddedMessaging.UpdateTagsForMessages>()
                .batched(
                    embeddedMessagingContext.tagUpdateBatchSize,
                    embeddedMessagingContext.tagUpdateFrequencyCapSeconds * 1000L
                )
                .collect { tagEvents ->
                    @Suppress("UNCHECKED_CAST")
                    val batch =
                        tagEvents as List<SdkEvent.Internal.EmbeddedMessaging.UpdateTagsForMessages>
                    try {
                        sdkLogger.debug("consume batched UpdateTagsForMessages events")
                        if (!isEmbeddedMessagingEnabled()) {
                            batch.forEach { settleFeatureDisabled(it) }
                            return@collect
                        }
                        val request = embeddedMessagingRequestFactory.createBatched(batch)
                        ecNetworkClient.send(request)
                            .onSuccess { response ->
                                batch.forEach { event ->
                                    handleSuccess(event, response)
                                }
                            }.onFailure { exception ->
                                batch.forEach { handleException(exception, it) }
                            }
                    } catch (e: Exception) {
                        batch.forEach { handleException(e, it) }
                    }
                }
        }
    }

    private fun isEmbeddedMessagingEnabled() =
        sdkContext.features.contains(Features.EmbeddedMessaging)

    private suspend fun settleFeatureDisabled(event: OnlineSdkEvent) {
        sdkLogger.debug("Embedded Messaging feature is disabled, skipping request")
        settleFailure(event, PreconditionFailedException("Embedded Messaging feature is disabled"))
    }

    private suspend fun settleFailure(event: OnlineSdkEvent, exception: Throwable) {
        currentCoroutineContext().ensureActive()
        sdkEventManager.emitEvent(
            SdkEvent.Internal.Sdk.Answer.Response(
                event.id,
                Result.failure<Response>(exception)
            )
        )
        event.ack(eventsDao, sdkLogger)
    }

    private suspend fun handleSuccess(
        event: OnlineSdkEvent,
        response: Response
    ) {
        sdkEventManager.emitEvent(
            SdkEvent.Internal.Sdk.Answer.Response(
                event.id,
                Result.success(response)
            )
        )
        event.ack(eventsDao, sdkLogger)
    }

    private suspend fun handleException(
        exception: Throwable,
        sdkEvent: OnlineSdkEvent
    ) {
        currentCoroutineContext().ensureActive()
        if (exception is NetworkIOException) {
            sdkEventManager.emitEvent(sdkEvent)
        } else {
            sdkEventManager.emitEvent(
                SdkEvent.Internal.Sdk.Answer.Response(
                    sdkEvent.id,
                    Result.failure<Response>(exception)
                )
            )
            clientExceptionHandler.handleException(
                exception,
                "exception while consuming EmbeddedMessaging events",
                sdkEvent
            )
        }
    }
}
