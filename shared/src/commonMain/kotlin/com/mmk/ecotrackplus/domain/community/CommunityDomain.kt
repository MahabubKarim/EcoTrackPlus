package com.mmk.ecotrackplus.domain.community

import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.Flow

interface CommunityRepository {
    fun observeLocations(): Flow<List<EcoLocation>>
    fun observeEvents(): Flow<List<CommunityEvent>>
    suspend fun submitLocation(location: EcoLocation): Result<EcoLocation>
    suspend fun joinEvent(userId: String, eventId: String): Result<Unit>
    suspend fun verifyLocation(userId: String, locationId: String): Result<Unit>
    suspend fun searchNearby(center: GeoPoint, radiusKm: Double): List<EcoLocation>
}

class GetEcoLocationsUseCase(private val repository: CommunityRepository) {
    operator fun invoke(): Flow<List<EcoLocation>> = repository.observeLocations()
}

class GetCommunityEventsUseCase(private val repository: CommunityRepository) {
    operator fun invoke(): Flow<List<CommunityEvent>> = repository.observeEvents()
}

class SubmitEcoLocationUseCase(private val repository: CommunityRepository) {
    suspend operator fun invoke(location: EcoLocation): Result<EcoLocation> =
        repository.submitLocation(location)
}

class SearchNearbyLocationsUseCase(private val repository: CommunityRepository) {
    suspend operator fun invoke(center: GeoPoint, radiusKm: Double = 5.0) =
        repository.searchNearby(center, radiusKm)
}
