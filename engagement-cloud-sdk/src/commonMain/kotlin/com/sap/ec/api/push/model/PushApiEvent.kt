package com.sap.ec.api.push.model

internal sealed interface PushApiEvent {

    data class RegisterPushToken(val pushToken: String) : PushApiEvent

    data object ClearPushToken : PushApiEvent
}
