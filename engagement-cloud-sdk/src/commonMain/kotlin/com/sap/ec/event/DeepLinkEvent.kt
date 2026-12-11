package com.sap.ec.event

import com.sap.ec.SdkConstants.TRACK_DEEPLINK_NAME
import kotlinx.serialization.Serializable
import kotlin.time.Instant

sealed interface DeepLinkEvent : SdkEvent.Internal, OnlineSdkEvent {

    override val type: String get() = "internal"

    @Serializable
    data class TrackDeepLink(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val trackingId: String,
        val name: String = TRACK_DEEPLINK_NAME
    ) : DeepLinkEvent
}
