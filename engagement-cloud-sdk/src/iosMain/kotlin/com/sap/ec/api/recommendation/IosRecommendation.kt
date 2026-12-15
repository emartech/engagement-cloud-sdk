package com.sap.ec.api.recommendation

import com.sap.ec.recommendation.models.RecommendationResult
import com.sap.ec.recommendation.models.requestRecommendation.RecommendationOptions
import com.sap.ec.recommendation.models.tracking.TrackedRecommendationEvent

internal class IosRecommendation(private val recommendationApi: RecommendationApi) : IosRecommendationApi {
    override suspend fun requestRecommendation(
        recommendationOptions: RecommendationOptions,
        contextEvent: TrackedRecommendationEvent?,
    ): RecommendationResult = recommendationApi.requestRecommendation(recommendationOptions, contextEvent).getOrThrow()
}
