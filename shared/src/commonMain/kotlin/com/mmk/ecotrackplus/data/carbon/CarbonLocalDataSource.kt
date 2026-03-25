package com.mmk.ecotrackplus.data.carbon
import com.mmk.ecotrackplus.domain.model.EmissionCategory
import com.mmk.ecotrackplus.domain.model.EmissionEntry
import kotlinx.coroutines.flow.Flow

interface CarbonLocalDataSource {
    fun observeEntries(userId: String): Flow<List<EmissionEntry>>
    suspend fun insert(entry: EmissionEntry)
    suspend fun delete(id: String)
    suspend fun getByDateRange(userId: String, startDate: String, endDate: String): List<EmissionEntry>
    suspend fun getDailyTotal(userId: String, dateIso: String): Double
    suspend fun getMonthlyTotal(userId: String, startDate: String, endDate: String): Double
    suspend fun getCategoryTotals(userId: String): Map<EmissionCategory, Double>
    suspend fun markSynced(ids: List<String>)
    suspend fun getUnsynced(userId: String): List<EmissionEntry>
}