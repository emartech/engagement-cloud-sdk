package com.sap.ec.mobileengage.action.models

import com.sap.ec.networking.clients.embedded.messaging.model.EmbeddedMessageAnimation
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("RichContentDisplay")
internal data class BasicRichContentDisplayActionModel(
    override val reporting: String = "{}",
    val url: String,
    val animation: EmbeddedMessageAnimation,
) : BasicActionModel()
