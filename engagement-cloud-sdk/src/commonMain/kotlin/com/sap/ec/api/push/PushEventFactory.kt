package com.sap.ec.api.push

import com.sap.ec.api.push.model.PushApiEvent
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.exceptions.SdkException.MissingApplicationCodeException
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.core.url.ECUrlType
import com.sap.ec.core.url.UrlFactoryApi
import com.sap.ec.event.PushEvent

internal class PushEventFactory(
    private val urlFactory: UrlFactoryApi,
    private val sdkContext: SdkContextApi,
    private val uuidProvider: UuidProviderApi,
    private val timestampProvider: InstantProvider
) : PushEventFactoryApi {

    override suspend fun create(event: PushApiEvent): Result<PushEvent> =
        when (event) {
            is PushApiEvent.RegisterPushToken -> createRegisterPushToken(event)
            is PushApiEvent.ClearPushToken -> createClearPushToken()
        }

    private fun createRegisterPushToken(event: PushApiEvent.RegisterPushToken): Result<PushEvent> =
        Result.success(
            PushEvent.RegisterPushToken(
                id = uuidProvider.provide(),
                timestamp = timestampProvider.provide(),
                pushToken = event.pushToken
            )
        )

    private suspend fun createClearPushToken(): Result<PushEvent> {
        val appCode = sdkContext.getSdkConfig()?.applicationCode
            ?: return Result.failure(MissingApplicationCodeException())
        val url = urlFactory.create(ECUrlType.ClearPushToken(appCode))
        return Result.success(
            PushEvent.ClearPushToken(
                id = uuidProvider.provide(),
                timestamp = timestampProvider.provide(),
                applicationCode = appCode,
                targetUrl = url
            )
        )
    }
}
