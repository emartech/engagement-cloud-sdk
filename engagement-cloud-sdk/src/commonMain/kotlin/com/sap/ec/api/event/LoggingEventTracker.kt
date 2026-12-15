package com.sap.ec.api.event

import com.sap.ec.api.event.model.TrackedEvent
import com.sap.ec.core.log.LogEntry
import com.sap.ec.core.log.Logger
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

internal class LoggingEventTracker(private val logger: Logger) : EventTrackerInstance {
    override suspend fun trackEvent(trackedEvent: TrackedEvent) {
        val entry = LogEntry.createMethodNotAllowed(
            this,
            this::trackEvent.name,
            buildJsonObject {
                put("event", JsonPrimitive(trackedEvent.toString()))
            },
        )
        logger.debug(entry)
    }

    override suspend fun activate() {
        logger.debug("${this::class.simpleName} activated")
    }
}
