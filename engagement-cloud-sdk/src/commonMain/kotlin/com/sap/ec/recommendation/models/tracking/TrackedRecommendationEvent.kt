package com.sap.ec.recommendation.models.tracking

import com.sap.ec.api.event.model.TrackedEvent
import com.sap.ec.event.RecommendationTrackEvent
import kotlin.time.Instant

interface TrackedRecommendationEvent : TrackedEvent {

    override fun toSdkEvent(uuid: String, timestamp: Instant): Result<RecommendationTrackEvent>
}
