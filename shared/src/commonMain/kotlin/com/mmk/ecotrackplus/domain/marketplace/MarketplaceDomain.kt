package com.mmk.ecotrackplus.domain.marketplace

import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.Flow

interface MarketplaceRepository {
    fun observeProducts(): Flow<List<GreenProduct>>
    suspend fun searchProducts(query: String): List<GreenProduct>
    suspend fun getProductById(id: String): GreenProduct?
}

class GetProductsUseCase(private val repository: MarketplaceRepository) {
    operator fun invoke(): Flow<List<GreenProduct>> = repository.observeProducts()
}

class SearchProductsUseCase(private val repository: MarketplaceRepository) {
    suspend operator fun invoke(query: String): List<GreenProduct> = repository.searchProducts(query)
}
