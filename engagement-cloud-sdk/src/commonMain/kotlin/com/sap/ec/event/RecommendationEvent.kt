package com.sap.ec.event

import com.sap.ec.recommendation.models.requestRecommendation.RecommendationOptions
import kotlin.time.Instant

sealed interface RecommendationEvent {
    val id: String

    data class RequestRecommendation(
        override val id: String,
        override val type: String = "internal",
        override val timestamp: Instant,
        val options: RecommendationOptions,
        val contextEvent: SdkEvent.External.RecommendationTrackEvent? = null
    ) : SdkEvent.Internal, RecommendationEvent
}
