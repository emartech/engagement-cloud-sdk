package com.sap.ec.recommendation.models.tracking

import com.sap.ec.event.RecommendationTrackEvent
import com.sap.ec.recommendation.models.CartItem
import kotlin.time.Instant

data class PurchaseEvent(val orderId: String, val items: List<CartItem>) : TrackedRecommendationEvent {
    override fun toSdkEvent(uuid: String, timestamp: Instant): Result<RecommendationTrackEvent> {
        return if (items.isNotEmpty()) {
            Result.success(
                RecommendationTrackEvent.Purchase(
                    orderId = orderId,
                    items = items,
                    id = uuid,
                    timestamp = timestamp
                )
            )
        } else {
            Result.failure(IllegalArgumentException("Cart items list cannot be empty!"))
        }
    }
}
