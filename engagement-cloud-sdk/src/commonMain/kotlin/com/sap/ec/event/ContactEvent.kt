package com.sap.ec.event

import com.sap.ec.SdkConstants.LINK_AUTHENTICATED_CONTACT_NAME
import com.sap.ec.SdkConstants.LINK_CONTACT_NAME
import com.sap.ec.SdkConstants.UNLINK_CONTACT_NAME
import io.ktor.http.Url
import kotlinx.serialization.Serializable
import kotlin.time.Instant

sealed interface ContactEvent : SdkEvent.Internal, OnlineSdkEvent {

    override val type: String get() = "internal"

    sealed interface Link : ContactEvent, SdkEvent.Internal.SetupFlowEvent

    @Serializable
    data class LinkContact(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val contactFieldValue: String,
        val name: String = LINK_CONTACT_NAME
    ) : Link

    @Serializable
    data class LinkAuthenticatedContact(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val openIdToken: String,
        val name: String = LINK_AUTHENTICATED_CONTACT_NAME
    ) : Link

    @Serializable
    data class UnlinkContact(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val name: String = UNLINK_CONTACT_NAME,
        override val applicationCode: String?,
        override val targetUrl: Url? = null
    ) : ContactEvent, SdkEvent.Internal.OperationalEvent {
        override fun withUrl(url: Url): SdkEvent.Internal.OperationalEvent = copy(targetUrl = url)
    }
}
