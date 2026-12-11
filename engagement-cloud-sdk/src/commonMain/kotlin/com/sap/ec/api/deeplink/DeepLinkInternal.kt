package com.sap.ec.api.deeplink

import com.sap.ec.event.DeepLinkEvent
import com.sap.ec.context.SdkContextApi
import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.UuidProviderApi
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

internal class DeepLinkInternal(
    private val sdkContext: SdkContextApi,
    private val sdkEventDistributor: SdkEventDistributorApi,
    private val uuidProvider: UuidProviderApi,
    private val timestampProvider: InstantProvider
) : DeepLinkApi {
    private companion object {
        const val TRACKING_ID_KEY = "ems_dl"
    }

    override fun track(url: Url): Result<Boolean> = runCatching {
        return@runCatching url.parameters[TRACKING_ID_KEY]?.let {
            CoroutineScope(sdkContext.sdkDispatcher).launch(start = CoroutineStart.UNDISPATCHED) {
                sdkEventDistributor.registerEvent(
                    DeepLinkEvent.TrackDeepLink(
                        id = uuidProvider.provide(),
                        timestamp = timestampProvider.provide(),
                        trackingId = it
                    )
                )
            }
            true
        } ?: false
    }
}
