package com.sap.ec.remoteConfig

import com.sap.ec.core.log.LogLevel
import kotlinx.serialization.Serializable

@Serializable
internal data class RemoteConfigResponse(
    val serviceUrls: ServiceUrls? = null,
    val logLevel: LogLevel? = null,
    val luckyLogger: LuckyLogger? = null,
    val features: RemoteConfigFeatures? = null,
    val embeddedMessagingConfig: EmbeddedMessagingConfig? = null,
    val overrides: Map<String, RemoteConfig>? = null,
    val globalRemoteConfigApplicationCodeValidationRegex: String? = null,
    val disabled: Boolean? = false,
)
