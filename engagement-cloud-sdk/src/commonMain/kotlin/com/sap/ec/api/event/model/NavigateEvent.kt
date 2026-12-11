package com.sap.ec.api.event.model

import com.sap.ec.event.SdkEvent
import com.sap.ec.event.TrackingEvent
import kotlin.time.Instant

data class NavigateEvent(
    val location: String
) : TrackedEvent {
    override fun toSdkEvent(
        uuid: String,
        timestamp: Instant
    ): Result<SdkEvent> {
        return Result.success(
            TrackingEvent.Navigate(
                id = uuid,
                timestamp = timestamp,
                location = location
            )
        )
    }
}