package com.mmk.ecotrackplus.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.mmk.ecotrackplus.domain.carbon.*
import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.ExperimentalTime

/**
 * Represents the immutable UI state for the Carbon Tracker screen.
 * Follows the MVI (Model-View-Intent) pattern.
 */
data class CarbonState(
    val isLoading: Boolean = false,
    val entries: List<EmissionEntry> = emptyList(),
    val todayCO2Kg: Double = 0.0,
    val weeklyReport: WeeklyReport? = null,
    val categoryBreakdown: Map<EmissionCategory, Double> = emptyMap(),
    val impactSummary: ImpactSummary? = null,
    val error: String? = null,

    // UI state
    val isSheetOpen: Boolean = false,
    val selectedCategory: EmissionCategory? = null,
    val selectedActivityType: ActivityType? = null,
    val availableActivityTypes: List<ActivityType> = emptyList(),

    // Tab state for dashboard views
    val activeTab: CarbonTab = CarbonTab.TODAY,
) {
    /** Helper computed properties for the UI */
    val treesNeeded: Double get() = todayCO2Kg / CarbonCalculatorImpl.TREE_ABSORPTION_KG_PER_YEAR
    val kWhEquivalent: Double get() = todayCO2Kg / CarbonCalculatorImpl.GRID_ELECTRICITY_FACTOR
    val percentOfDailyBudget: Double get() = (todayCO2Kg / CarbonCalculatorImpl.DAILY_BUDGET_2C) * 100

    /** Weekly totals for the bar chart */
    val dailyTotals: List<DailyTotal> get() = weeklyReport?.dailyTotals ?: emptyList()
    val weeklyTotalCO2: Double get() = weeklyReport?.totalCO2Kg ?: 0.0
    val avgDailyCO2: Double get() = weeklyReport?.avgDailyCO2Kg ?: 0.0

    /** Projected emissions */
    val projectedMonthlyKg: Double get() = avgDailyCO2 * 30
    val projectedYearlyKg: Double get() = projectedMonthlyKg * 12
}

/**
 * Tab options for the carbon tracker dashboard.
 */
enum class CarbonTab {
    TODAY,
    WEEKLY,
    IMPACT,
}

/**
 * Represents user intentions or actions that can be performed on the Carbon Tracker screen.
 */
sealed interface CarbonIntent {
    /** Triggers a fresh load of all carbon entries from the repository. */
    data object LoadEntries : CarbonIntent

    /** Requests to log a new activity with the provided [input]. */
    data class LogActivity(val input: EmissionInput) : CarbonIntent

    /** Requests deletion of a specific entry identified by [id]. */
    data class DeleteEntry(val id: String) : CarbonIntent

    /** Updates the currently selected emission category in the UI. */
    data class SelectCategory(val category: EmissionCategory) : CarbonIntent

    /** Selects a specific activity type within the chosen category. */
    data class SelectActivityType(val activityType: ActivityType) : CarbonIntent

    /** Switches between dashboard tabs. */
    data class SwitchTab(val tab: CarbonTab) : CarbonIntent

    /** Opens the bottom sheet for logging a new activity. */
    data object OpenLogSheet : CarbonIntent

    /** Closes the logging bottom sheet and resets selection. */
    data object DismissSheet : CarbonIntent

    /** Clears the current error message from the UI. */
    data object DismissError : CarbonIntent

    /** Refreshes impact summary and category breakdown. */
    data object RefreshImpact : CarbonIntent
}

/**
 * [ScreenModel] (Voyager's version of a ViewModel) for the Carbon Tracker screen.
 * Manages the UI state and processes user intents.
 */
class CarbonTrackerViewModel(
    private val userId: String,
    private val getEntries: GetCarbonEntriesUseCase,
    private val logActivity: LogCarbonActivityUseCase,
    private val deleteEntry: DeleteCarbonEntryUseCase,
    private val getDailyTotal: GetDailyTotalUseCase,
    private val getWeekly: GetWeeklyReportUseCase,
    private val getCategoryBreakdown: GetCategoryBreakdownUseCase? = null,
    private val getActivityTypes: GetActivityTypesUseCase? = null,
) : ScreenModel {

    /** Internal mutable state stream using [MutableStateFlow]. */
    private val _state = MutableStateFlow(CarbonState())
    /** Public read-only state stream for the UI to observe. */
    val state: StateFlow<CarbonState> = _state.asStateFlow()

    init {
        // Automatically start loading entries when the ViewModel is initialized.
        handleIntent(CarbonIntent.LoadEntries)
    }

    /**
     * Entry point for all user interactions.
     * Maps each [CarbonIntent] to its corresponding private action.
     */
    fun handleIntent(intent: CarbonIntent) {
        when (intent) {
            is CarbonIntent.LoadEntries -> loadEntries()
            is CarbonIntent.LogActivity -> logActivity(intent.input)
            is CarbonIntent.DeleteEntry -> deleteEntry(intent.id)
            is CarbonIntent.SelectCategory -> selectCategory(intent.category)
            is CarbonIntent.SelectActivityType -> _state.update {
                it.copy(selectedActivityType = intent.activityType)
            }
            is CarbonIntent.SwitchTab -> _state.update { it.copy(activeTab = intent.tab) }
            is CarbonIntent.OpenLogSheet -> _state.update { it.copy(isSheetOpen = true) }
            is CarbonIntent.DismissSheet -> _state.update {
                it.copy(
                    isSheetOpen = false,
                    selectedCategory = null,
                    selectedActivityType = null,
                    availableActivityTypes = emptyList()
                )
            }
            is CarbonIntent.DismissError -> _state.update { it.copy(error = null) }
            is CarbonIntent.RefreshImpact -> refreshImpact()
        }
    }

    /**
     * Selects a category and loads available activity types.
     */
    private fun selectCategory(category: EmissionCategory) {
        val activityTypes = getActivityTypes?.invoke(category) ?: emptyList()
        _state.update {
            it.copy(
                selectedCategory = category,
                availableActivityTypes = activityTypes,
                selectedActivityType = null // Reset activity type when category changes
            )
        }
    }

    /**
     * Launches a coroutine in [screenModelScope] to collect emission entries.
     * Aggregates daily and weekly data for a comprehensive view.
     */
    @OptIn(ExperimentalTime::class)
    private fun loadEntries() {
        screenModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            try {
                // Collect reactive updates from the domain layer.
                getEntries(userId).collect { list ->
                    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
                    val daily = getDailyTotal(userId, today)
                    val weekly = getWeekly(userId)
                    val breakdown = getCategoryBreakdown?.invoke(userId) ?: emptyMap()

                    _state.update {
                        it.copy(
                            isLoading = false,
                            entries = list,
                            todayCO2Kg = daily,
                            weeklyReport = weekly,
                            categoryBreakdown = breakdown,
                            error = null,
                        )
                    }
                }
            } catch (e: Exception) {
                // Capture and propagate any errors to the UI state.
                _state.update { it.copy(isLoading = false, error = e.message ?: "Unknown error") }
            }
        }
    }

    /**
     * Refreshes the impact summary and category breakdown.
     */
    private fun refreshImpact() {
        screenModelScope.launch {
            try {
                val breakdown = getCategoryBreakdown?.invoke(userId) ?: emptyMap()
                _state.update { it.copy(categoryBreakdown = breakdown) }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message) }
            }
        }
    }

    /**
     * Executes the [LogCarbonActivityUseCase] and handles success/failure results.
     */
    private fun logActivity(input: EmissionInput) {
        screenModelScope.launch {
            _state.update { it.copy(isLoading = true, isSheetOpen = false) }
            logActivity.invoke(input.copy(userId = userId))
                .onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
                .onSuccess {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            selectedCategory = null,
                            selectedActivityType = null,
                            availableActivityTypes = emptyList()
                        )
                    }
                }
        }
    }

    /**
     * Executes the [DeleteCarbonEntryUseCase] and handles potential failures.
     */
    private fun deleteEntry(id: String) {
        screenModelScope.launch {
            deleteEntry.invoke(id)
                .onFailure { e -> _state.update { it.copy(error = e.message) } }
        }
    }
}
