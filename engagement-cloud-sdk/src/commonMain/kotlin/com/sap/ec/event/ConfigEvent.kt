package com.sap.ec.event

import com.sap.ec.SdkConstants.CHANGE_APP_CODE_NAME
import com.sap.ec.SdkConstants.CHANGE_LANGUAGE_EVENT_NAME
import kotlinx.serialization.Serializable
import kotlin.time.Instant

sealed interface ConfigEvent : SdkEvent.Internal, OnlineSdkEvent {

    override val type: String get() = "internal"

    @Serializable
    data class ChangeLanguage(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val name: String = CHANGE_LANGUAGE_EVENT_NAME
    ) : ConfigEvent

    @Serializable
    data class ChangeAppCode(
        override val id: String,
        override val timestamp: Instant,
        override var nackCount: Int = 0,
        val applicationCode: String,
        val name: String = CHANGE_APP_CODE_NAME
    ) : ConfigEvent
}
