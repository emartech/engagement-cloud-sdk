package com.sap.ec.api.recommendation

import com.sap.ec.recommendation.models.RecommendationResult
import com.sap.ec.recommendation.models.requestRecommendation.RecommendationOptions
import com.sap.ec.recommendation.models.tracking.TrackedRecommendationEvent

internal interface RecommendationInternalApi {
    suspend fun requestRecommendation(
        recommendationOptions: RecommendationOptions,
        contextEvent: TrackedRecommendationEvent? = null,
    ): RecommendationResult
}
