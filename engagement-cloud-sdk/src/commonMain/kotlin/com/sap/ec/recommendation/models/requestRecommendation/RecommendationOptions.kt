package com.sap.ec.recommendation.models.requestRecommendation

data class RecommendationOptions(
    val logic: RecommendationLogic,
    val variants: List<String>? = null,
    val limit: Int = 10,
    val offset: Int = 0,
    val filters: List<RecommendationFilter>? = null,
    val availabilityZone: String? = null,
    val language: String? = null,
    val displayCurrency: String? = null,
    val debug: Boolean = false
)