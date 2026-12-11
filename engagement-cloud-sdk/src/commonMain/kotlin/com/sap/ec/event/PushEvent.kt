package com.sap.ec.event

import com.sap.ec.SdkConstants.CLEAR_PUSH_TOKEN_EVENT_NAME
import com.sap.ec.SdkConstants.REGISTER_PUSH_TOKEN_EVENT_NAME
import io.ktor.http.Url
import kotlinx.serialization.Serializable
import kotlin.time.Instant

sealed interface PushEvent : SdkEvent.Internal, OnlineSdkEvent {

    override val type: String get() = "internal"

    @Serializable
    data class RegisterPushToken(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val pushToken: String,
        val name: String = REGISTER_PUSH_TOKEN_EVENT_NAME
    ) : PushEvent, SdkEvent.Internal.SetupFlowEvent

    @Serializable
    data class ClearPushToken(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val name: String = CLEAR_PUSH_TOKEN_EVENT_NAME,
        override val applicationCode: String?,
        override val targetUrl: Url? = null
    ) : PushEvent, SdkEvent.Internal.OperationalEvent {
        override fun withUrl(url: Url): SdkEvent.Internal.OperationalEvent = copy(targetUrl = url)
    }
}
