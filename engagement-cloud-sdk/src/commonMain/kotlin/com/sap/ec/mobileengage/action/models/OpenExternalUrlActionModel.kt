package com.sap.ec.mobileengage.action.models

import com.sap.ec.core.providers.UUIDProvider
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

internal interface OpenExternalUrlActionModel {
    val url: String
    val target: HtmlTarget?
}

@Serializable
@SerialName("OpenExternalUrl")
internal data class PresentableOpenExternalUrlActionModel(
    override val id: String = UUIDProvider().provide(),
    override val reporting: String,
    override val title: String,
    override val url: String,
    override val target: HtmlTarget? = null,
) : PresentableActionModel(),
    OpenExternalUrlActionModel


@Serializable
@SerialName("OpenExternalUrl")
internal data class BasicOpenExternalUrlActionModel(
    override val reporting: String = "",
    override val url: String,
    override val target: HtmlTarget? = null,
) : BasicActionModel(),
    OpenExternalUrlActionModel

@Serializable
internal enum class HtmlTarget(val raw: String) {
    @SerialName("_blank")
    BLANK("_blank"),

    @SerialName("_top")
    TOP("_top"),

    @SerialName("_parent")
    PARENT("_parent"),

    @SerialName("_self")
    SELF("_self"),
}
