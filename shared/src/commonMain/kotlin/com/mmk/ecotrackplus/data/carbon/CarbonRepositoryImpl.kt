package com.mmk.ecotrackplus.data.carbon

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.mmk.ecotrackplus.core.NetworkMonitor
import com.mmk.ecotrackplus.data.local.db.CarbonEntry
import com.mmk.ecotrackplus.data.local.db.EcoTrackDb
import com.mmk.ecotrackplus.domain.carbon.CarbonRepository
import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn
import kotlin.time.ExperimentalTime

/**
 * Implementation of [CarbonRepository] using an offline-first strategy.
 * Data is persisted locally via SQLDelight first, then synchronized to the cloud.
 * 
 * @property db The local SQLDelight database instance.
 * @property remoteSource Remote data source for cloud synchronization.
 * @property networkMonitor Utility to check the device's internet connectivity status.
 */
class CarbonRepositoryImpl(
    private val db: EcoTrackDb,
    private val remoteSource: CarbonRemoteDataSource,
    private val networkMonitor: NetworkMonitor,
) : CarbonRepository {

    private val queries = db.carbonEntryQueries

    /**
     * Dedicated [CoroutineScope] for background tasks such as background sync.
     * Uses [SupervisorJob] to prevent failures in one task from affecting others.
     */
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    /**
     * Observes local carbon entries.
     * Uses [asFlow] and [mapToList] from SQLDelight Coroutines extensions for reactive data updates.
     * Triggers a remote sync attempt whenever the flow is started.
     */
    override fun observeEntries(userId: String): Flow<List<EmissionEntry>> =
        queries.selectAllForUser(userId)
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }
            .onStart { syncFromRemoteIfOnline(userId) }

    /**
     * Adds an emission entry to the local database.
     * If the device is online, it asynchronously pushes the entry to the remote source.
     * Uses [kotlin.time.Clock] from the Kotlin multiplatform library for timestamps.
     */
    @OptIn(ExperimentalTime::class)
    override suspend fun addEntry(entry: EmissionEntry): Result<Unit> = runCatching {
        queries.insertEntry(
            id = entry.id,
            userId = entry.userId,
            category = entry.category.name,
            subType = entry.subType,
            quantity = entry.quantity,
            unit = entry.unit,
            co2Kg = entry.co2Kg,
            dateIso = entry.date.toString(),
            note = entry.note,
            isSynced = 0L,
            createdAt = kotlin.time.Clock.System.now().toString(),
        )
        if (networkMonitor.isOnline()) {
            scope.launch {
                runCatching { remoteSource.pushEntry(entry) }
                    .onSuccess { queries.markSynced(listOf(entry.id)) }
            }
        }
    }

    /**
     * Deletes an emission entry from the local database.
     * If online, it also attempts to remove the entry from the remote source.
     */
    override suspend fun deleteEntry(id: String): Result<Unit> = runCatching {
        queries.deleteEntry(id)
        if (networkMonitor.isOnline()) {
            scope.launch { runCatching { remoteSource.deleteEntry(id) } }
        }
    }

    /**
     * Fetches the sum of emissions for a given date from the local database.
     * Uses [executeAsOne] for a single value result.
     */
    override suspend fun getDailyTotal(date: LocalDate, userId: String): Double =
        queries.dailyTotal(userId, date.toString()).executeAsOne() ?: 0.0

    /**
     * Aggregates emission data for the past 7 days.
     * Uses [kotlinx.datetime] for date manipulation and [executeAsList] for batch results.
     */
    @ExperimentalTime
    override suspend fun getWeeklyReport(userId: String): WeeklyReport {
        val today = kotlinx.datetime.Clock.System.todayIn(TimeZone.currentSystemDefault())
        val sevenAgo = today.minus(6, DateTimeUnit.DAY)
        val rows = queries.weeklyTotals(userId, sevenAgo.toString()).executeAsList()
        val dailies = rows.map {
            DailyTotal(LocalDate.parse(it.dateIso), it.total ?: 0.0, it.entryCount.toInt())
        }
        return WeeklyReport(userId, dailies)
    }

    /**
     * Updates the synchronization status for the specified entry IDs.
     */
    override suspend fun markSynced(ids: List<String>) {
        queries.markSynced(ids)
    }

    /**
     * Fetches all unsynced entries for background synchronization.
     */
    override suspend fun getUnsyncedEntries(userId: String): List<EmissionEntry> =
        queries.unsyncedEntries(userId).executeAsList().map { it.toDomain() }

    /**
     * Gets the monthly total emissions for trajectory analysis.
     */
    override suspend fun getMonthlyTotal(userId: String, year: Int, month: Int): Double {
        val startDate = LocalDate(year, month, 1)
        val endDate = if (month == 12) {
            LocalDate(year + 1, 1, 1)
        } else {
            LocalDate(year, month + 1, 1)
        }
        return queries.monthlyTotal(userId, startDate.toString(), endDate.toString()).executeAsOne() ?: 0.0
    }

    /**
     * Calculates the category breakdown for impact analysis.
     */
    override suspend fun getCategoryBreakdown(userId: String): Map<EmissionCategory, Double> {
        val rows = queries.categoryTotals(userId).executeAsList()
        return rows.associate { row ->
            EmissionCategory.valueOf(row.category) to (row.total ?: 0.0)
        }
    }

    /**
     * Synchronizes entries from the remote source if the device is online.
     * New entries are inserted into the local SQLDelight database.
     */
    @OptIn(ExperimentalTime::class)
    private fun syncFromRemoteIfOnline(userId: String) {
        if (!networkMonitor.isOnline()) return
        scope.launch {
            runCatching {
                val remote = remoteSource.fetchAll(userId)
                remote.forEach { entry ->
                    queries.insertEntry(
                        id = entry.id,
                        userId = entry.userId,
                        category = entry.category.name,
                        subType = entry.subType,
                        quantity = entry.quantity,
                        unit = entry.unit,
                        co2Kg = entry.co2Kg,
                        dateIso = entry.date.toString(),
                        note = entry.note,
                        isSynced = 1L,
                        createdAt = kotlin.time.Clock.System.now().toString(),
                    )
                }
            }
        }
    }
}

/**
 * Interface representing a remote data source for carbon emission entries.
 * Typically implemented by cloud services like Firebase Firestore.
 */
interface CarbonRemoteDataSource {
    /**
     * Fetches all emission entries for a specific user from the remote server.
     */
    suspend fun fetchAll(userId: String): List<EmissionEntry>

    /**
     * Pushes a new entry to the remote server.
     */
    suspend fun pushEntry(entry: EmissionEntry): Result<Unit>

    /**
     * Removes an entry from the remote server.
     */
    suspend fun deleteEntry(id: String): Result<Unit>

    /**
     * Pushes multiple entries in batch (for background sync).
     */
    suspend fun pushBatch(entries: List<EmissionEntry>): Result<Unit>
}

/**
 * A mock implementation of [CarbonRemoteDataSource] used for local development and testing.
 */
class CarbonRemoteDataSourceMock : CarbonRemoteDataSource {
    override suspend fun fetchAll(userId: String): List<EmissionEntry> = emptyList()
    override suspend fun pushEntry(entry: EmissionEntry): Result<Unit> = Result.success(Unit)
    override suspend fun deleteEntry(id: String): Result<Unit> = Result.success(Unit)
    override suspend fun pushBatch(entries: List<EmissionEntry>): Result<Unit> = Result.success(Unit)
}

/**
 * Extension function to map a SQLDelight [CarbonEntry] row
 * to the domain model [EmissionEntry].
 */
private fun CarbonEntry.toDomain() = EmissionEntry(
    id = id,
    userId = userId,
    category = EmissionCategory.valueOf(category),
    subType = subType,
    quantity = quantity,
    unit = unit,
    co2Kg = co2Kg,
    date = LocalDate.parse(dateIso),
    note = note,
    isSynced = isSynced == 1L,
)
