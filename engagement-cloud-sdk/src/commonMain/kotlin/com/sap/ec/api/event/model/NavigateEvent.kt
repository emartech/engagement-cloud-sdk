package com.sap.ec.api.event.model

import com.sap.ec.event.SdkEvent
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

data class NavigateEvent(
    val location: CharSequence
) : TrackedEvent {
    @OptIn(ExperimentalTime::class)
    override fun toSdkEvent(
        uuid: String,
        timestamp: Instant
    ): Result<SdkEvent> {
        return Result.success(
            SdkEvent.External.NavigateEvent(
                id = uuid,
                timestamp = timestamp,
                location = location.toString()
            )
        )
    }
}