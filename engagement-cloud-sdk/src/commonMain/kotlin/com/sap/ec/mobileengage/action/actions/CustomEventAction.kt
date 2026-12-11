package com.sap.ec.mobileengage.action.actions

import com.sap.ec.core.channel.SdkEventDistributorApi
import com.sap.ec.core.providers.InstantProvider
import com.sap.ec.core.providers.UuidProviderApi
import com.sap.ec.event.TrackingEvent
import com.sap.ec.mobileengage.action.models.CustomEventActionModel
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

internal class CustomEventAction(
    private val action: CustomEventActionModel,
    private val sdkEventDistributor: SdkEventDistributorApi,
    private val uuidProvider: UuidProviderApi,
    private val timestampProvider: InstantProvider
) : Action<Unit> {
    override suspend fun invoke(value: Unit?) {
        sdkEventDistributor.registerEvent(
            TrackingEvent.Custom(
                id = uuidProvider.provide(),
                timestamp = timestampProvider.provide(),
                name = action.name,
                attributes = action.payload?.let {
                    buildJsonObject {
                        it.forEach { (key, value) ->
                            put(
                                key,
                                JsonPrimitive(value)
                            )
                        }
                    }
                })
        )
    }
}
