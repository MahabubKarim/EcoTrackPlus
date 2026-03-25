package com.mmk.ecotrackplus.domain.ai

import com.mmk.ecotrackplus.domain.model.*

interface AiTipsRepository {
    suspend fun getPersonalisedTips(userId: String, context: TipContext): List<EcoTip>
    suspend fun refreshFromGemini(userId: String): Result<List<EcoTip>>
}

data class TipContext(
    val recentCategories: List<EmissionCategory>,
    val todayCO2Kg: Double,
    val topCategory: EmissionCategory?,
)

class GetEcoTipsUseCase(private val repository: AiTipsRepository) {
    suspend operator fun invoke(userId: String, context: TipContext): List<EcoTip> =
        repository.getPersonalisedTips(userId, context)
}

class RefreshAiTipsUseCase(private val repository: AiTipsRepository) {
    suspend operator fun invoke(userId: String): Result<List<EcoTip>> =
        repository.refreshFromGemini(userId)
}
