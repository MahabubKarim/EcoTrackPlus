package com.mmk.ecotrackplus.data.carbon

import com.mmk.ecotrackplus.data.network.service.CarbonApiService
import com.mmk.ecotrackplus.domain.carbon.ActivityType
import com.mmk.ecotrackplus.domain.carbon.CarbonCalculator
import com.mmk.ecotrackplus.domain.carbon.CarbonCalculatorImpl
import com.mmk.ecotrackplus.domain.carbon.EmissionInput
import com.mmk.ecotrackplus.domain.model.EmissionCategory
import com.mmk.ecotrackplus.domain.model.EmissionResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Advanced implementation of [CarbonCalculator] that attempts to use real-time
 * data from the Carbon Interface API, falling back to static IPCC factors if needed.
 */
class AdvancedCarbonCalculator(
    private val apiService: CarbonApiService,
    private val fallback: CarbonCalculator = CarbonCalculatorImpl()
) : CarbonCalculator {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    override fun calculate(input: EmissionInput): EmissionResult {
        // Since the interface is synchronous but API is asynchronous,
        // we use the fallback for immediate UI feedback and could potentially
        // trigger an async update if we were to support it.
        // However, for simplicity in this architecture, we will use the API
        // in a separate async use case if real-time precision is needed.
        
        // For now, let's keep the synchronous calculation using fallback
        // but provide a way to "warm up" or cache API results.
        return fallback.calculate(input)
    }

    /**
     * Asynchronous calculation that actually uses the Carbon Interface API.
     */
    suspend fun calculatePrecise(input: EmissionInput): EmissionResult {
        return try {
            when (input.category) {
                EmissionCategory.TRANSPORT -> {
                    // Mapping subType to a dummy vehicle model ID for demonstration
                    // In a real app, this would be selected by the user
                    val estimate = apiService.getVehicleEmissions(
                        distanceValue = input.quantity,
                        vehicleModelId = "724d1033-d95c-4147-98e3-46aa1d6c8b98" 
                    )
                    EmissionResult(
                        co2Kg = estimate.data.attributes.carbonKg,
                        treesNeeded = estimate.data.attributes.carbonKg / CarbonCalculatorImpl.TREE_ABSORPTION_KG_PER_YEAR,
                        kWhEquivalent = estimate.data.attributes.carbonKg / CarbonCalculatorImpl.GRID_ELECTRICITY_FACTOR
                    )
                }
                EmissionCategory.ENERGY -> {
                    val estimate = apiService.getElectricityEmissions(
                        value = input.quantity,
                        country = "us"
                    )
                    EmissionResult(
                        co2Kg = estimate.data.attributes.carbonKg,
                        treesNeeded = estimate.data.attributes.carbonKg / CarbonCalculatorImpl.TREE_ABSORPTION_KG_PER_YEAR,
                        kWhEquivalent = estimate.data.attributes.carbonKg / CarbonCalculatorImpl.GRID_ELECTRICITY_FACTOR
                    )
                }
                else -> fallback.calculate(input)
            }
        } catch (e: Exception) {
            fallback.calculate(input)
        }
    }

    override fun getActivityTypes(category: EmissionCategory): List<ActivityType> =
        fallback.getActivityTypes(category)

    override fun getEmissionFactor(subType: String): Double? =
        fallback.getEmissionFactor(subType)
}
