package com.sap.ec.recommendation.models.tracking

import com.sap.ec.event.RecommendationTrackEvent
import kotlin.time.Instant

data class CategoryViewEvent(val categoryPath: String) : TrackedRecommendationEvent {
    override fun toSdkEvent(uuid: String, timestamp: Instant): Result<RecommendationTrackEvent> =
        Result.success(
            RecommendationTrackEvent.CategoryView(
                categoryPath = categoryPath,
                id = uuid,
                timestamp = timestamp
            )
        )
}
