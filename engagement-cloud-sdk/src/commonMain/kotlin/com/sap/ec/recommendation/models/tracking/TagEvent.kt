package com.sap.ec.recommendation.models.tracking

import com.sap.ec.event.RecommendationTrackEvent
import kotlin.time.Instant

data class TagEvent(val tag: String, val attributes: Map<String, String>? = null) : TrackedRecommendationEvent {

    override fun toSdkEvent(uuid: String, timestamp: Instant): Result<RecommendationTrackEvent> =
        Result.success(
            RecommendationTrackEvent.Tag(
                tag = tag,
                attributes = attributes,
                id = uuid,
                timestamp = timestamp
            )
        )
}
