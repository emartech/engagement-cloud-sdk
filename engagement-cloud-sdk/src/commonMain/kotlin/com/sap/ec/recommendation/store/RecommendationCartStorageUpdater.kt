package com.sap.ec.recommendation.store

import com.sap.ec.core.collections.ThreadSafePersistentStoreApi
import com.sap.ec.event.RecommendationEvent
import com.sap.ec.event.RecommendationTrackEvent
import com.sap.ec.recommendation.models.CartItem

internal class RecommendationCartStorageUpdater(
    private val cartItemStorage: ThreadSafePersistentStoreApi<CartItem>
) : RecommendationCartStorageUpdaterApi {
    override suspend fun updateFromEvent(event: RecommendationEvent.RequestRecommendation) {
        event.contextEvent?.let {
            updateFromEvent(it)
        }
    }

    override suspend fun updateFromEvent(event: RecommendationTrackEvent) {
        if (event is RecommendationTrackEvent.Cart) {
            cartItemStorage.setAll(event.items)
        }
        if (event is RecommendationTrackEvent.Purchase) {
            cartItemStorage.clear()
        }
    }
}
