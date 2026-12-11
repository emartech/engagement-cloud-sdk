package com.sap.ec.recommendation.models.tracking

import com.sap.ec.event.RecommendationTrackEvent
import com.sap.ec.recommendation.models.CartItem
import kotlin.time.Instant

data class CartEvent(val items: List<CartItem>) : TrackedRecommendationEvent {
    override fun toSdkEvent(uuid: String, timestamp: Instant): Result<RecommendationTrackEvent> =
        Result.success(
            RecommendationTrackEvent.Cart(
                items = items,
                id = uuid,
                timestamp = timestamp
            )
        )
}