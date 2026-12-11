package com.sap.ec.recommendation.models.tracking

import com.sap.ec.event.RecommendationTrackEvent
import kotlin.time.Instant

data class ItemViewEvent(val itemId: String) : TrackedRecommendationEvent {
    override fun toSdkEvent(uuid: String, timestamp: Instant): Result<RecommendationTrackEvent> =
        Result.success(
            RecommendationTrackEvent.ItemView(
                itemId = itemId,
                id = uuid,
                timestamp = timestamp
            )
        )
}
