package com.sap.ec.recommendation.store

import com.sap.ec.event.RecommendationEvent
import com.sap.ec.event.RecommendationTrackEvent

internal interface RecommendationCartStorageUpdaterApi {
    suspend fun updateFromEvent(event: RecommendationEvent.RequestRecommendation)
    suspend fun updateFromEvent(event: RecommendationTrackEvent)
}