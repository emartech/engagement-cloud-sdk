package com.sap.ec.api.push.model

import kotlinx.serialization.Serializable

@Serializable
internal sealed interface PushCall {

    @Serializable
    data class RegisterPushToken(val pushToken: String) : PushCall

    @Serializable
    data class HandleSilentMessageWithUserInfo(val userInfo: SilentPushUserInfo) : PushCall

    @Serializable
    data class ClearPushToken(val applicationCode: String?) : PushCall

    @Serializable
    data object Subscribe : PushCall

    @Serializable
    data object Unsubscribe : PushCall




}