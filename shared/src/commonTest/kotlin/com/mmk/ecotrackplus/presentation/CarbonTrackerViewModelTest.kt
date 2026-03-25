package com.mmk.ecotrackplus.presentation

import app.cash.turbine.test
import com.mmk.ecotrackplus.domain.carbon.*
import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// ─── Fake repository (LSP-compliant) ─────────────────────────────────────────
private class FakeCarbonRepository : CarbonRepository {
    val entriesFlow = MutableStateFlow<List<EmissionEntry>>(emptyList())
    var shouldFail  = false
    private val categoryTotals = mutableMapOf<EmissionCategory, Double>()

    override fun observeEntries(userId: String): Flow<List<EmissionEntry>> = entriesFlow

    override suspend fun addEntry(entry: EmissionEntry): Result<Unit> {
        if (shouldFail) return Result.failure(Exception("Simulated network error"))
        entriesFlow.value = entriesFlow.value + entry
        // Update category totals
        categoryTotals[entry.category] = (categoryTotals[entry.category] ?: 0.0) + entry.co2Kg
        return Result.success(Unit)
    }

    override suspend fun deleteEntry(id: String): Result<Unit> {
        val entry = entriesFlow.value.find { it.id == id }
        entriesFlow.value = entriesFlow.value.filterNot { it.id == id }
        // Update category totals
        entry?.let {
            categoryTotals[it.category] = (categoryTotals[it.category] ?: 0.0) - it.co2Kg
        }
        return Result.success(Unit)
    }

    override suspend fun getDailyTotal(date: LocalDate, userId: String): Double =
        entriesFlow.value.filter { it.date == date }.sumOf { it.co2Kg }

    override suspend fun getWeeklyReport(userId: String): WeeklyReport =
        WeeklyReport(
            userId = userId,
            dailyTotals = listOf(
                DailyTotal(LocalDate(2024, 1, 1), 5.0, 2),
                DailyTotal(LocalDate(2024, 1, 2), 8.0, 3),
                DailyTotal(LocalDate(2024, 1, 3), 3.0, 1),
            )
        )

    override suspend fun markSynced(ids: List<String>) { /* no-op */ }

    override suspend fun getUnsyncedEntries(userId: String): List<EmissionEntry> =
        entriesFlow.value.filter { !it.isSynced }

    override suspend fun getMonthlyTotal(userId: String, year: Int, month: Int): Double =
        entriesFlow.value.sumOf { it.co2Kg }

    override suspend fun getCategoryBreakdown(userId: String): Map<EmissionCategory, Double> =
        categoryTotals.toMap()
}

// ─── Fake Calculator ─────────────────────────────────────────────────────────
private class FakeCarbonCalculator : CarbonCalculator {
    override fun calculate(input: EmissionInput): EmissionResult {
        val factor = when (input.subType) {
            "car_petrol" -> 0.21
            "beef_meal" -> 6.61
            "bicycle" -> 0.0
            else -> 0.1
        }
        val co2 = factor * input.quantity
        return EmissionResult(
            co2Kg = co2,
            treesNeeded = co2 / 21.77,
            kWhEquivalent = co2 / 0.233
        )
    }

    override fun getActivityTypes(category: EmissionCategory): List<ActivityType> = when (category) {
        EmissionCategory.TRANSPORT -> listOf(
            ActivityType("car_petrol", "Petrol Car", "km", 0.21, "🚗", "Test car"),
            ActivityType("bicycle", "Bicycle", "km", 0.0, "🚲", "Zero emissions"),
        )
        EmissionCategory.DIET -> listOf(
            ActivityType("beef_meal", "Beef Meal", "meal", 6.61, "🥩", "Test beef"),
            ActivityType("vegan", "Vegan", "meal", 0.29, "🌱", "Test vegan"),
        )
        else -> emptyList()
    }

    override fun getEmissionFactor(subType: String): Double? = when (subType) {
        "car_petrol" -> 0.21
        "beef_meal" -> 6.61
        "bicycle" -> 0.0
        else -> null
    }
}

// ─── Tests ────────────────────────────────────────────────────────────────────
class CarbonTrackerViewModelTest {

    private val repo = FakeCarbonRepository()
    private val calculator = FakeCarbonCalculator()
    private val userId = "user_test_123"

    private fun buildVm() = CarbonTrackerViewModel(
        userId = userId,
        getEntries = GetCarbonEntriesUseCase(repo),
        logActivity = LogCarbonActivityUseCase(calculator, repo),
        deleteEntry = DeleteCarbonEntryUseCase(repo),
        getDailyTotal = GetDailyTotalUseCase(repo),
        getWeekly = GetWeeklyReportUseCase(repo),
        getCategoryBreakdown = GetCategoryBreakdownUseCase(repo),
        getActivityTypes = GetActivityTypesUseCase(calculator),
    )

    // ═══════════════════════════════════════════════════════════════════════════
    // INITIAL STATE TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `initial state has empty entries and zero CO2`() = runTest {
        val vm = buildVm()
        vm.state.test {
            val s = awaitItem()
            assertEquals(emptyList(), s.entries)
            assertEquals(0.0, s.todayCO2Kg)
            assertEquals(CarbonTab.TODAY, s.activeTab)
            assertFalse(s.isSheetOpen)
            assertNull(s.selectedCategory)
            assertNull(s.selectedActivityType)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `initial state loads weekly report`() = runTest {
        val vm = buildVm()
        vm.state.test {
            val s = awaitItem()
            // Weekly report should be loaded
            assertNotNull(s.weeklyReport)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // LOGGING ACTIVITY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `logging activity adds entry to state`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem() // initial state

            vm.handleIntent(CarbonIntent.LogActivity(
                EmissionInput(EmissionCategory.TRANSPORT, "car_petrol", 50.0, "km", userId)
            ))

            val updated = awaitItem()
            assertTrue(updated.entries.isNotEmpty(), "Expected at least one entry")
            assertEquals("car_petrol", updated.entries.first().subType)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `logging activity calculates correct CO2`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem() // initial

            vm.handleIntent(CarbonIntent.LogActivity(
                EmissionInput(EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", userId)
            ))

            val updated = awaitItem()
            val entry = updated.entries.first()
            // 100km * 0.21 = 21 kg CO2
            assertEquals(21.0, entry.co2Kg, "Expected 21 kg CO2 for 100km petrol car")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `logging zero emission activity works`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            vm.handleIntent(CarbonIntent.LogActivity(
                EmissionInput(EmissionCategory.TRANSPORT, "bicycle", 10.0, "km", userId)
            ))

            val updated = awaitItem()
            assertEquals(0.0, updated.entries.first().co2Kg)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `logging activity closes sheet and resets selection`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            // Open sheet and select category
            vm.handleIntent(CarbonIntent.OpenLogSheet)
            val openState = awaitItem()
            assertTrue(openState.isSheetOpen)

            vm.handleIntent(CarbonIntent.SelectCategory(EmissionCategory.TRANSPORT))
            val selectedState = awaitItem()
            assertNotNull(selectedState.selectedCategory)

            // Log activity
            vm.handleIntent(CarbonIntent.LogActivity(
                EmissionInput(EmissionCategory.TRANSPORT, "car_petrol", 10.0, "km", userId)
            ))

            val afterLog = awaitItem()
            assertFalse(afterLog.isSheetOpen)
            assertNull(afterLog.selectedCategory)
            assertNull(afterLog.selectedActivityType)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // DELETE ENTRY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `deleting entry removes it from state`() = runTest {
        val vm = buildVm()
        // Pre-populate
        vm.handleIntent(CarbonIntent.LogActivity(
            EmissionInput(EmissionCategory.DIET, "beef_meal", 1.0, "meal", userId)
        ))
        vm.state.test {
            val withEntry = awaitItem()
            if (withEntry.entries.isEmpty()) {
                val next = awaitItem()
                assertTrue(next.entries.isNotEmpty())
                vm.handleIntent(CarbonIntent.DeleteEntry(next.entries.first().id))
                val afterDelete = awaitItem()
                assertTrue(afterDelete.entries.isEmpty())
            } else {
                vm.handleIntent(CarbonIntent.DeleteEntry(withEntry.entries.first().id))
                val afterDelete = awaitItem()
                assertTrue(afterDelete.entries.isEmpty())
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ERROR HANDLING TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `error surfaces in state on failure`() = runTest {
        repo.shouldFail = true
        val vm = buildVm()
        vm.handleIntent(CarbonIntent.LogActivity(
            EmissionInput(EmissionCategory.TRANSPORT, "car_petrol", 10.0, "km", userId)
        ))
        vm.state.test {
            val state = awaitItem()
            if (state.error == null) {
                val next = awaitItem()
                assertNotNull(next.error)
            } else {
                assertNotNull(state.error)
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `DismissError clears error from state`() = runTest {
        repo.shouldFail = true
        val vm = buildVm()
        vm.handleIntent(CarbonIntent.LogActivity(
            EmissionInput(EmissionCategory.TRANSPORT, "car_petrol", 10.0, "km", userId)
        ))
        // Wait for error to appear then dismiss
        vm.state.test {
            skipItems(1) // consume initial
            vm.handleIntent(CarbonIntent.DismissError)
            // After dismiss, error should be null
            val s = awaitItem()
            assertNull(s.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // SHEET STATE TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `OpenLogSheet and DismissSheet toggle sheet state`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem() // initial

            vm.handleIntent(CarbonIntent.OpenLogSheet)
            val open = awaitItem()
            assertTrue(open.isSheetOpen)

            vm.handleIntent(CarbonIntent.DismissSheet)
            val closed = awaitItem()
            assertFalse(closed.isSheetOpen)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `DismissSheet resets all selection state`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            // Open and select category
            vm.handleIntent(CarbonIntent.OpenLogSheet)
            awaitItem()
            
            vm.handleIntent(CarbonIntent.SelectCategory(EmissionCategory.TRANSPORT))
            val selected = awaitItem()
            assertNotNull(selected.selectedCategory)
            assertTrue(selected.availableActivityTypes.isNotEmpty())

            // Dismiss
            vm.handleIntent(CarbonIntent.DismissSheet)
            val dismissed = awaitItem()
            assertFalse(dismissed.isSheetOpen)
            assertNull(dismissed.selectedCategory)
            assertNull(dismissed.selectedActivityType)
            assertTrue(dismissed.availableActivityTypes.isEmpty())

            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CATEGORY SELECTION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `SelectCategory updates selected category and loads activity types`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            vm.handleIntent(CarbonIntent.SelectCategory(EmissionCategory.TRANSPORT))
            val selected = awaitItem()

            assertEquals(EmissionCategory.TRANSPORT, selected.selectedCategory)
            assertTrue(selected.availableActivityTypes.isNotEmpty())
            // Should have car_petrol and bicycle from fake calculator
            assertTrue(selected.availableActivityTypes.any { it.subType == "car_petrol" })
            assertTrue(selected.availableActivityTypes.any { it.subType == "bicycle" })

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing category resets activity type selection`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            // Select transport and an activity type
            vm.handleIntent(CarbonIntent.SelectCategory(EmissionCategory.TRANSPORT))
            val transportSelected = awaitItem()
            
            val carActivity = transportSelected.availableActivityTypes.first()
            vm.handleIntent(CarbonIntent.SelectActivityType(carActivity))
            val activitySelected = awaitItem()
            assertNotNull(activitySelected.selectedActivityType)

            // Change category to DIET
            vm.handleIntent(CarbonIntent.SelectCategory(EmissionCategory.DIET))
            val dietSelected = awaitItem()
            
            assertEquals(EmissionCategory.DIET, dietSelected.selectedCategory)
            assertNull(dietSelected.selectedActivityType) // Should be reset
            assertTrue(dietSelected.availableActivityTypes.any { it.subType == "beef_meal" })

            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ACTIVITY TYPE SELECTION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `SelectActivityType updates selected activity type`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            vm.handleIntent(CarbonIntent.SelectCategory(EmissionCategory.TRANSPORT))
            val categorySelected = awaitItem()

            val carActivity = categorySelected.availableActivityTypes.first { it.subType == "car_petrol" }
            vm.handleIntent(CarbonIntent.SelectActivityType(carActivity))
            val activitySelected = awaitItem()

            assertEquals(carActivity, activitySelected.selectedActivityType)
            assertEquals("car_petrol", activitySelected.selectedActivityType?.subType)
            assertEquals(0.21, activitySelected.selectedActivityType?.factor)

            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // TAB SWITCHING TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `SwitchTab changes active tab`() = runTest {
        val vm = buildVm()
        vm.state.test {
            val initial = awaitItem()
            assertEquals(CarbonTab.TODAY, initial.activeTab)

            vm.handleIntent(CarbonIntent.SwitchTab(CarbonTab.WEEKLY))
            val weekly = awaitItem()
            assertEquals(CarbonTab.WEEKLY, weekly.activeTab)

            vm.handleIntent(CarbonIntent.SwitchTab(CarbonTab.IMPACT))
            val impact = awaitItem()
            assertEquals(CarbonTab.IMPACT, impact.activeTab)

            vm.handleIntent(CarbonIntent.SwitchTab(CarbonTab.TODAY))
            val today = awaitItem()
            assertEquals(CarbonTab.TODAY, today.activeTab)

            cancelAndIgnoreRemainingEvents()
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // COMPUTED PROPERTIES TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `state computes treesNeeded correctly`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            // Add an entry that produces 21 kg CO2
            vm.handleIntent(CarbonIntent.LogActivity(
                EmissionInput(EmissionCategory.TRANSPORT, "car_petrol", 100.0, "km", userId)
            ))

            val updated = awaitItem()
            // treesNeeded = todayCO2Kg / 21.77
            val expectedTrees = updated.todayCO2Kg / 21.77
            assertEquals(expectedTrees, updated.treesNeeded, 0.01)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `state computes percentOfDailyBudget correctly`() = runTest {
        val vm = buildVm()
        vm.state.test {
            awaitItem()

            // Add 11 kg CO2 (equal to daily budget)
            // 11 / 0.21 ≈ 52.38 km
            vm.handleIntent(CarbonIntent.LogActivity(
                EmissionInput(EmissionCategory.TRANSPORT, "car_petrol", 52.38, "km", userId)
            ))

            val updated = awaitItem()
            // Should be approximately 100% of daily budget (11 kg)
            assertTrue(updated.percentOfDailyBudget > 95 && updated.percentOfDailyBudget < 105)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `weekly report provides daily totals for chart`() = runTest {
        val vm = buildVm()
        vm.state.test {
            val state = awaitItem()
            
            // Weekly report from fake repo has 3 daily totals
            assertEquals(3, state.dailyTotals.size)
            assertEquals(16.0, state.weeklyTotalCO2, 0.01) // 5 + 8 + 3
            
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `projected emissions calculated from weekly average`() = runTest {
        val vm = buildVm()
        vm.state.test {
            val state = awaitItem()
            
            // avgDailyCO2 from fake = 16/3 ≈ 5.33
            val expectedMonthly = state.avgDailyCO2 * 30
            val expectedYearly = expectedMonthly * 12
            
            assertEquals(expectedMonthly, state.projectedMonthlyKg, 0.1)
            assertEquals(expectedYearly, state.projectedYearlyKg, 1.0)
            
            cancelAndIgnoreRemainingEvents()
        }
    }
}

// Helper for double comparison
private fun assertEquals(expected: Double, actual: Double, message: String) {
    assertTrue(kotlin.math.abs(expected - actual) < 0.01, message)
}

private fun assertEquals(expected: Double, actual: Double, tolerance: Double) {
    assertTrue(
        kotlin.math.abs(expected - actual) <= tolerance,
        "Expected $expected ± $tolerance but was $actual"
    )
}
