package com.mmk.ecotrackplus.domain

import com.mmk.ecotrackplus.domain.carbon.*
import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Unit tests for Carbon domain use cases.
 * Uses fake implementations to test use case logic in isolation.
 */
class CarbonUseCaseTest {

    // ─── Test Doubles ────────────────────────────────────────────────────────────

    private class FakeCarbonRepository : CarbonRepository {
        val entries = MutableStateFlow<List<EmissionEntry>>(emptyList())
        var addedEntries = mutableListOf<EmissionEntry>()
        var deletedIds = mutableListOf<String>()
        var syncedIds = mutableListOf<String>()

        override fun observeEntries(userId: String): Flow<List<EmissionEntry>> = entries

        override suspend fun addEntry(entry: EmissionEntry): Result<Unit> {
            addedEntries.add(entry)
            entries.value = entries.value + entry
            return Result.success(Unit)
        }

        override suspend fun deleteEntry(id: String): Result<Unit> {
            deletedIds.add(id)
            entries.value = entries.value.filterNot { it.id == id }
            return Result.success(Unit)
        }

        override suspend fun getDailyTotal(date: LocalDate, userId: String): Double =
            entries.value.filter { it.date == date && it.userId == userId }.sumOf { it.co2Kg }

        override suspend fun getWeeklyReport(userId: String): WeeklyReport {
            val grouped = entries.value
                .filter { it.userId == userId }
                .groupBy { it.date }
            val dailyTotals = grouped.map { (date, list) ->
                DailyTotal(date, list.sumOf { it.co2Kg }, list.size)
            }.sortedBy { it.date }
            return WeeklyReport(userId, dailyTotals)
        }

        override suspend fun markSynced(ids: List<String>) {
            syncedIds.addAll(ids)
        }

        override suspend fun getUnsyncedEntries(userId: String): List<EmissionEntry> =
            entries.value.filter { it.userId == userId && !it.isSynced }

        override suspend fun getMonthlyTotal(userId: String, year: Int, month: Int): Double =
            entries.value.filter { 
                it.userId == userId && it.date.year == year && it.date.monthNumber == month 
            }.sumOf { it.co2Kg }

        override suspend fun getCategoryBreakdown(userId: String): Map<EmissionCategory, Double> =
            entries.value
                .filter { it.userId == userId }
                .groupBy { it.category }
                .mapValues { (_, list) -> list.sumOf { it.co2Kg } }
    }

    private val calculator = CarbonCalculatorImpl()
    private val repo = FakeCarbonRepository()
    private val userId = "test_user"

    // ═══════════════════════════════════════════════════════════════════════════
    // LogCarbonActivityUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `LogCarbonActivityUseCase creates entry with correct CO2 calculation`() = runTest {
        val useCase = LogCarbonActivityUseCase(calculator, repo)
        val input = EmissionInput(
            category = EmissionCategory.TRANSPORT,
            subType = "car_petrol",
            quantity = 100.0,
            unit = "km",
            userId = userId
        )

        val result = useCase(input)

        assertTrue(result.isSuccess)
        val entry = result.getOrNull()
        assertNotNull(entry)
        assertEquals(21.0, entry.co2Kg, 0.01) // 100km * 0.21 = 21 kg
        assertEquals("car_petrol", entry.subType)
        assertEquals(userId, entry.userId)
    }

    @Test
    fun `LogCarbonActivityUseCase adds entry to repository`() = runTest {
        val useCase = LogCarbonActivityUseCase(calculator, repo)
        val input = EmissionInput(
            category = EmissionCategory.DIET,
            subType = "beef_meal",
            quantity = 2.0,
            unit = "meal",
            userId = userId
        )

        useCase(input)

        assertEquals(1, repo.addedEntries.size)
        assertEquals("beef_meal", repo.addedEntries.first().subType)
    }

    @Test
    fun `LogCarbonActivityUseCase fails for invalid quantity`() = runTest {
        val useCase = LogCarbonActivityUseCase(calculator, repo)
        val input = EmissionInput(
            category = EmissionCategory.TRANSPORT,
            subType = "car_petrol",
            quantity = -5.0,
            unit = "km",
            userId = userId
        )

        val result = useCase(input)

        assertTrue(result.isFailure)
    }

    @Test
    fun `LogCarbonActivityUseCase fails for unknown subtype`() = runTest {
        val useCase = LogCarbonActivityUseCase(calculator, repo)
        val input = EmissionInput(
            category = EmissionCategory.TRANSPORT,
            subType = "hoverboard",
            quantity = 10.0,
            unit = "km",
            userId = userId
        )

        val result = useCase(input)

        assertTrue(result.isFailure)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GetCarbonEntriesUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `GetCarbonEntriesUseCase returns flow of entries`() = runTest {
        val entry = EmissionEntry(
            id = "1",
            userId = userId,
            category = EmissionCategory.TRANSPORT,
            subType = "car_petrol",
            quantity = 50.0,
            unit = "km",
            co2Kg = 10.5,
            date = LocalDate(2024, 1, 15)
        )
        repo.entries.value = listOf(entry)

        val useCase = GetCarbonEntriesUseCase(repo)
        val entries = useCase(userId).first()

        assertEquals(1, entries.size)
        assertEquals("car_petrol", entries.first().subType)
    }

    @Test
    fun `GetCarbonEntriesUseCase returns empty list for new user`() = runTest {
        val useCase = GetCarbonEntriesUseCase(repo)
        val entries = useCase("new_user").first()

        assertTrue(entries.isEmpty())
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // DeleteCarbonEntryUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `DeleteCarbonEntryUseCase removes entry from repository`() = runTest {
        val entryId = "entry_to_delete"
        repo.entries.value = listOf(
            EmissionEntry(
                id = entryId,
                userId = userId,
                category = EmissionCategory.TRANSPORT,
                subType = "bicycle",
                quantity = 10.0,
                unit = "km",
                co2Kg = 0.0,
                date = LocalDate(2024, 1, 15)
            )
        )

        val useCase = DeleteCarbonEntryUseCase(repo)
        val result = useCase(entryId)

        assertTrue(result.isSuccess)
        assertTrue(repo.deletedIds.contains(entryId))
        assertTrue(repo.entries.value.isEmpty())
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GetDailyTotalUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `GetDailyTotalUseCase sums CO2 for specific date`() = runTest {
        val today = LocalDate(2024, 1, 15)
        repo.entries.value = listOf(
            EmissionEntry("1", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 21.0, today),
            EmissionEntry("2", userId, EmissionCategory.DIET, "beef_meal", 1.0, "meal", 6.61, today),
            EmissionEntry("3", userId, EmissionCategory.TRANSPORT, "bicycle", 10.0, "km", 0.0, today),
        )

        val useCase = GetDailyTotalUseCase(repo)
        val total = useCase(userId, today)

        assertEquals(27.61, total, 0.01) // 21 + 6.61 + 0 = 27.61
    }

    @Test
    fun `GetDailyTotalUseCase returns zero for day with no entries`() = runTest {
        val useCase = GetDailyTotalUseCase(repo)
        val total = useCase(userId, LocalDate(2024, 1, 1))

        assertEquals(0.0, total)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GetWeeklyReportUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `GetWeeklyReportUseCase aggregates daily totals`() = runTest {
        repo.entries.value = listOf(
            EmissionEntry("1", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 21.0, LocalDate(2024, 1, 15)),
            EmissionEntry("2", userId, EmissionCategory.TRANSPORT, "bus", 50.0, "km", 4.45, LocalDate(2024, 1, 15)),
            EmissionEntry("3", userId, EmissionCategory.DIET, "vegan", 3.0, "meal", 0.87, LocalDate(2024, 1, 16)),
        )

        val useCase = GetWeeklyReportUseCase(repo)
        val report = useCase(userId)

        assertEquals(userId, report.userId)
        assertEquals(2, report.dailyTotals.size) // 2 different days
        
        val day15 = report.dailyTotals.find { it.date == LocalDate(2024, 1, 15) }
        assertNotNull(day15)
        assertEquals(25.45, day15.co2Kg, 0.01) // 21 + 4.45
        assertEquals(2, day15.entryCount)
        
        val day16 = report.dailyTotals.find { it.date == LocalDate(2024, 1, 16) }
        assertNotNull(day16)
        assertEquals(0.87, day16.co2Kg, 0.01)
        assertEquals(1, day16.entryCount)
    }

    @Test
    fun `WeeklyReport computes total and average correctly`() = runTest {
        repo.entries.value = listOf(
            EmissionEntry("1", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 10.0, LocalDate(2024, 1, 15)),
            EmissionEntry("2", userId, EmissionCategory.TRANSPORT, "bus", 50.0, "km", 5.0, LocalDate(2024, 1, 16)),
            EmissionEntry("3", userId, EmissionCategory.DIET, "vegan", 3.0, "meal", 15.0, LocalDate(2024, 1, 17)),
        )

        val useCase = GetWeeklyReportUseCase(repo)
        val report = useCase(userId)

        assertEquals(30.0, report.totalCO2Kg, 0.01) // 10 + 5 + 15
        assertEquals(10.0, report.avgDailyCO2Kg, 0.01) // 30 / 3 days
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GetCategoryBreakdownUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `GetCategoryBreakdownUseCase groups emissions by category`() = runTest {
        repo.entries.value = listOf(
            EmissionEntry("1", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 21.0, LocalDate(2024, 1, 15)),
            EmissionEntry("2", userId, EmissionCategory.TRANSPORT, "bus", 50.0, "km", 4.45, LocalDate(2024, 1, 15)),
            EmissionEntry("3", userId, EmissionCategory.DIET, "beef_meal", 1.0, "meal", 6.61, LocalDate(2024, 1, 15)),
            EmissionEntry("4", userId, EmissionCategory.ENERGY, "electricity_grid", 100.0, "kWh", 23.3, LocalDate(2024, 1, 15)),
        )

        val useCase = GetCategoryBreakdownUseCase(repo)
        val breakdown = useCase(userId)

        assertEquals(3, breakdown.size) // 3 categories
        assertEquals(25.45, breakdown[EmissionCategory.TRANSPORT]!!, 0.01) // 21 + 4.45
        assertEquals(6.61, breakdown[EmissionCategory.DIET]!!, 0.01)
        assertEquals(23.3, breakdown[EmissionCategory.ENERGY]!!, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GetMonthlyTotalUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `GetMonthlyTotalUseCase sums emissions for specific month`() = runTest {
        repo.entries.value = listOf(
            EmissionEntry("1", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 21.0, LocalDate(2024, 1, 15)),
            EmissionEntry("2", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 21.0, LocalDate(2024, 1, 20)),
            EmissionEntry("3", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 21.0, LocalDate(2024, 2, 1)), // Different month
        )

        val useCase = GetMonthlyTotalUseCase(repo)
        val januaryTotal = useCase(userId, 2024, 1)
        val februaryTotal = useCase(userId, 2024, 2)

        assertEquals(42.0, januaryTotal, 0.01) // 21 + 21
        assertEquals(21.0, februaryTotal, 0.01)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // MarkEntriesSyncedUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `MarkEntriesSyncedUseCase updates sync status`() = runTest {
        val ids = listOf("entry1", "entry2", "entry3")
        
        val useCase = MarkEntriesSyncedUseCase(repo)
        useCase(ids)

        assertEquals(3, repo.syncedIds.size)
        assertTrue(repo.syncedIds.containsAll(ids))
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GetUnsyncedEntriesUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `GetUnsyncedEntriesUseCase returns only unsynced entries`() = runTest {
        repo.entries.value = listOf(
            EmissionEntry("1", userId, EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", 21.0, LocalDate(2024, 1, 15), isSynced = false),
            EmissionEntry("2", userId, EmissionCategory.TRANSPORT, "bus", 50.0, "km", 4.45, LocalDate(2024, 1, 15), isSynced = true),
            EmissionEntry("3", userId, EmissionCategory.DIET, "vegan", 3.0, "meal", 0.87, LocalDate(2024, 1, 16), isSynced = false),
        )

        val useCase = GetUnsyncedEntriesUseCase(repo)
        val unsynced = useCase(userId)

        assertEquals(2, unsynced.size)
        assertTrue(unsynced.all { !it.isSynced })
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GetActivityTypesUseCase Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `GetActivityTypesUseCase returns activity types for category`() = runTest {
        val useCase = GetActivityTypesUseCase(calculator)
        
        val transportTypes = useCase(EmissionCategory.TRANSPORT)
        assertTrue(transportTypes.isNotEmpty())
        assertTrue(transportTypes.any { it.subType == "car_petrol" })
        assertTrue(transportTypes.any { it.subType == "bicycle" })

        val dietTypes = useCase(EmissionCategory.DIET)
        assertTrue(dietTypes.isNotEmpty())
        assertTrue(dietTypes.any { it.subType == "beef_meal" })
        assertTrue(dietTypes.any { it.subType == "vegan" })
    }

    @Test
    fun `ActivityType has all required fields`() = runTest {
        val useCase = GetActivityTypesUseCase(calculator)
        val types = useCase(EmissionCategory.TRANSPORT)
        
        val carType = types.find { it.subType == "car_petrol" }
        assertNotNull(carType)
        assertEquals("Petrol Car", carType.displayName)
        assertEquals("km", carType.unit)
        assertEquals(0.21, carType.factor, 0.001)
        assertTrue(carType.icon.isNotEmpty())
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ImpactSummary Tests
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `ImpactSummary computes derived values correctly`() {
        val summary = ImpactSummary(
            totalCO2Kg = 100.0,
            treesNeeded = 100.0 / 21.77,
            kWhEquivalent = 100.0 / 0.233,
            categoryBreakdown = mapOf(EmissionCategory.TRANSPORT to 100.0),
            percentOfDailyBudget = (100.0 / 11.0) * 100,
            daysTracked = 10
        )

        // milesDrivenEquivalent = totalCO2Kg / 0.404
        assertEquals(247.52, summary.milesDrivenEquivalent, 0.1)
        
        // gallonsGasEquivalent = totalCO2Kg / 8.887
        assertEquals(11.25, summary.gallonsGasEquivalent, 0.1)
        
        // projectedMonthlyKg = (totalCO2Kg / daysTracked) * 30
        assertEquals(300.0, summary.projectedMonthlyKg, 0.1)
        
        // projectedYearlyKg = projectedMonthlyKg * 12
        assertEquals(3600.0, summary.projectedYearlyKg, 0.1)
    }
}

// Helper for double comparison with tolerance
private fun assertEquals(expected: Double, actual: Double, tolerance: Double) {
    assertTrue(
        kotlin.math.abs(expected - actual) <= tolerance,
        "Expected $expected ± $tolerance but was $actual"
    )
}
