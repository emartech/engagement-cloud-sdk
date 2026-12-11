package com.sap.ec.event

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

sealed interface TrackingEvent : SdkEvent, OnlineSdkEvent {

    @Serializable
    data class Custom(
        override val id: String,
        override val name: String,
        override val attributes: JsonObject? = null,
        override val timestamp: Instant,
        override var nackCount: Int = 0
    ) : TrackingEvent, SdkEvent.DeviceEventWithCustomAttributes {
        override val type: String = "custom"
    }

    @Serializable
    data class Navigate(
        override val id: String,
        override val timestamp: Instant,
        val location: String,
        override var nackCount: Int = 0
    ) : TrackingEvent, SdkEvent.DeviceEvent {
        override val type: String = "internal"
        override val name: String = "navigate"

        override fun createAttributesMap(): Map<String, String> = buildMap {
            put("location", location)
        }
    }
}
