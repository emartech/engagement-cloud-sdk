package com.sap.ec.recommendation.models.tracking

import com.sap.ec.event.RecommendationTrackEvent
import kotlin.time.Instant

data class SearchEvent(val searchTerm: String) : TrackedRecommendationEvent {

    override fun toSdkEvent(uuid: String, timestamp: Instant): Result<RecommendationTrackEvent> =
        Result.success(
            RecommendationTrackEvent.Search(
                searchTerm = searchTerm,
                id = uuid,
                timestamp = timestamp
            )
        )
}
