package com.mmk.ecotrackplus.ui.carbon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import com.mmk.ecotrackplus.design.component.ActivityTypeCard
import com.mmk.ecotrackplus.design.component.CO2DonutChart
import com.mmk.ecotrackplus.design.component.CategoryBreakdown
import com.mmk.ecotrackplus.design.component.EcoButton
import com.mmk.ecotrackplus.design.component.EcoCard
import com.mmk.ecotrackplus.design.component.EcoChip
import com.mmk.ecotrackplus.design.component.EcoEmptyState
import com.mmk.ecotrackplus.design.component.EcoErrorState
import com.mmk.ecotrackplus.design.component.EcoGradientCard
import com.mmk.ecotrackplus.design.component.EcoLoadingSpinner
import com.mmk.ecotrackplus.design.component.EcoTextField
import com.mmk.ecotrackplus.design.component.ImpactDashboard
import com.mmk.ecotrackplus.design.component.TrajectoryCard
import com.mmk.ecotrackplus.design.component.WeeklyBarChart
import com.mmk.ecotrackplus.design.theme.EcoTheme
import com.mmk.ecotrackplus.design.theme.footprintColor
import com.mmk.ecotrackplus.domain.carbon.ActivityType
import com.mmk.ecotrackplus.domain.carbon.EmissionInput
import com.mmk.ecotrackplus.domain.carbon.GetActivityTypesUseCase
import com.mmk.ecotrackplus.domain.carbon.GetCategoryBreakdownUseCase
import com.mmk.ecotrackplus.domain.carbon.GetDailyTotalUseCase
import com.mmk.ecotrackplus.domain.carbon.GetCarbonEntriesUseCase
import com.mmk.ecotrackplus.domain.carbon.GetWeeklyReportUseCase
import com.mmk.ecotrackplus.domain.carbon.LogCarbonActivityUseCase
import com.mmk.ecotrackplus.domain.carbon.DeleteCarbonEntryUseCase
import com.mmk.ecotrackplus.domain.model.DailyTotal
import com.mmk.ecotrackplus.domain.model.EmissionCategory
import com.mmk.ecotrackplus.domain.model.EmissionEntry
import com.mmk.ecotrackplus.domain.model.WeeklyReport
import com.mmk.ecotrackplus.navigation.FabCallbackHolder
import com.mmk.ecotrackplus.navigation.LocalUserId
import com.mmk.ecotrackplus.presentation.CarbonIntent
import com.mmk.ecotrackplus.presentation.CarbonState
import com.mmk.ecotrackplus.presentation.CarbonTab
import com.mmk.ecotrackplus.presentation.CarbonTrackerViewModel
import kotlinx.datetime.LocalDate
import androidx.compose.ui.tooling.preview.Preview
import org.koin.compose.koinInject
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.time.ExperimentalTime

/**
 * Voyager [Screen] representing the Carbon Tracking dashboard.
 *
 * FIX: We now read [LocalUserId] from the CompositionLocal set in EcoTrackApp,
 * which is resolved to the real Firebase UID BEFORE this screen is composed.
 * This guarantees the ViewModel always queries the same SQLDelight key
 * every launch — data can no longer be "lost" under a stale timestamp userId.
 */
object CarbonTrackerScreen : Screen {
    @Composable
    override fun Content() {
        val userId = LocalUserId.current

        val getEntries = koinInject<GetCarbonEntriesUseCase>()
        val logActivity = koinInject<LogCarbonActivityUseCase>()
        val deleteEntry = koinInject<DeleteCarbonEntryUseCase>()
        val getDailyTotal = koinInject<GetDailyTotalUseCase>()
        val getWeekly = koinInject<GetWeeklyReportUseCase>()
        val getCategoryBreakdown = koinInject<GetCategoryBreakdownUseCase>()
        val getActivityTypes = koinInject<GetActivityTypesUseCase>()
        val getEcoTips = koinInject<com.mmk.ecotrackplus.domain.ai.GetEcoTipsUseCase>()
        val refreshAiTips = koinInject<com.mmk.ecotrackplus.domain.ai.RefreshAiTipsUseCase>()
        val weatherService = koinInject<com.mmk.ecotrackplus.data.network.service.WeatherApiService>()
        val nominatimService = koinInject<com.mmk.ecotrackplus.data.network.service.NominatimService>()

        // Now use these values in rememberScreenModel
        val vm = rememberScreenModel(tag = userId) {
            CarbonTrackerViewModel(
                userId            = userId,
                getEntries        = getEntries,
                logActivity       = logActivity,
                deleteEntry       = deleteEntry,
                getDailyTotal     = getDailyTotal,
                getWeekly         = getWeekly,
                getCategoryBreakdown = getCategoryBreakdown,
                getActivityTypes  = getActivityTypes,
                getEcoTips        = getEcoTips,
                refreshAiTips     = refreshAiTips,
                weatherService    = weatherService,
                nominatimService  = nominatimService,
            )
        }

        val state by vm.state.collectAsState()

        DisposableEffect(Unit) {
            FabCallbackHolder.onFabClick = { vm.handleIntent(CarbonIntent.OpenLogSheet) }
            onDispose { FabCallbackHolder.onFabClick = null }
        }

        CarbonTrackerContent(state = state, onIntent = vm::handleIntent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarbonTrackerContent(
    state: CarbonState,
    onIntent: (CarbonIntent) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EcoTrack+ 🌍",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                state.currentAddress?.let {
                    Text(
                        text = "📍 " + it.split(",").firstOrNull().orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            
            state.weatherTemp?.let { temp ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🌡️", fontSize = 16.sp)
                        Spacer(Modifier.width(4.dp))
                        Text("${temp.roundToInt()}°C", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        when {
            state.isLoading && state.entries.isEmpty() -> EcoLoadingSpinner()
            else -> {
                TabRow(activeTab = state.activeTab, onTabChange = { onIntent(CarbonIntent.SwitchTab(it)) })
                when (state.activeTab) {
                    CarbonTab.TODAY  -> TodayContent(state, onIntent)
                    CarbonTab.WEEKLY -> WeeklyContent(state, onIntent)
                    CarbonTab.MONTHLY -> MonthlyContent(state, onIntent)
                    CarbonTab.YEARLY -> YearlyContent(state, onIntent)
                    CarbonTab.IMPACT -> ImpactContent(state, onIntent)
                }
            }
        }
    }

    if (state.isSheetOpen) {
        LogActivitySheet(
            sheetState           = sheetState,
            selected             = state.selectedCategory,
            selectedActivityType = state.selectedActivityType,
            availableActivityTypes = state.availableActivityTypes,
            onSelectCategory     = { onIntent(CarbonIntent.SelectCategory(it)) },
            onSelectActivityType = { onIntent(CarbonIntent.SelectActivityType(it)) },
            onDismiss            = { onIntent(CarbonIntent.DismissSheet) },
            onLog                = { input -> onIntent(CarbonIntent.LogActivity(input)) },
        )
    }
}

@Composable
private fun TabRow(activeTab: CarbonTab, onTabChange: (CarbonTab) -> Unit) {
    val tabs = listOf(
        CarbonTab.TODAY to "Today",
        CarbonTab.WEEKLY to "Weekly",
        CarbonTab.MONTHLY to "Monthly",
        CarbonTab.YEARLY to "Yearly",
        CarbonTab.IMPACT to "Impact"
    )
    ScrollableTabRow(selectedTabIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0), edgePadding = 16.dp) {
        tabs.forEach { (tab, title) ->
            Tab(selected = activeTab == tab, onClick = { onTabChange(tab) }, text = { Text(title) })
        }
    }
}

@Composable
private fun TodayContent(state: CarbonState, onIntent: (CarbonIntent) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            EcoGradientCard(modifier = Modifier.fillMaxWidth()) {
                Text("Today's Footprint", style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f))
                Spacer(Modifier.height(12.dp))
                CO2DonutChart(co2Kg = state.todayCO2Kg, maxKg = 20.0, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(8.dp))
                Text("${(state.todayCO2Kg * 10).roundToInt() / 10.0} kg CO₂",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    QuickStat(state.treesNeeded.format(1), "Trees needed")
                    QuickStat("${state.percentOfDailyBudget.format(0)}%", "of budget")
                }
            }
        }
        state.error?.let { err ->
            item { EcoErrorState(message = err, onRetry = { onIntent(CarbonIntent.DismissError) }) }
        }
        if (state.entries.isNotEmpty()) {
            item {
                Text("Recent Activities", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            }
        }
        if (state.entries.isEmpty()) {
            item { EcoEmptyState(emoji = "🌱", title = "No activities yet", subtitle = "Tap + to log your first carbon activity") }
        } else {
            items(state.entries.take(10), key = { it.id }) { entry ->
                EmissionEntryCard(entry = entry, onDelete = { onIntent(CarbonIntent.DeleteEntry(entry.id)) })
            }
        }
    }
}

@Composable
private fun WeeklyContent(state: CarbonState, onIntent: (CarbonIntent) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            EcoCard(modifier = Modifier.fillMaxWidth()) {
                Text("This Week", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.dailyTotals.isNotEmpty()) {
                    WeeklyBarChart(dailyTotals = state.dailyTotals, modifier = Modifier.fillMaxWidth())
                } else {
                    EcoEmptyState(emoji = "📊", title = "No weekly data", subtitle = "Start tracking to see your weekly trends")
                }
            }
        }
        item {
            EcoCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            state.weeklyTotalCO2.format(1), style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold, color = footprintColor(state.avgDailyCO2))
                        Text("kg total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            state.avgDailyCO2.format(1), style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold, color = footprintColor(state.avgDailyCO2))
                        Text("kg/day avg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${state.dailyTotals.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("days tracked", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { TrajectoryCard(projectedMonthlyKg = state.projectedMonthlyKg, projectedYearlyKg = state.projectedYearlyKg) }
    }
}


@Composable
private fun MonthlyContent(state: CarbonState, onIntent: (CarbonIntent) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            EcoCard(modifier = Modifier.fillMaxWidth()) {
                Text("Actual Monthly Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.currentMonthDailyTotals.isNotEmpty()) {
                    WeeklyBarChart(dailyTotals = state.currentMonthDailyTotals, modifier = Modifier.fillMaxWidth())
                } else {
                    EcoEmptyState(emoji = "📅", title = "No monthly data", subtitle = "Log activities to build your monthly chart")
                }
            }
        }
        item {
            EcoCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    QuickStat("${state.actualMonthlyKg.format(1)} kg", "actual month")
                    QuickStat("${state.projectedMonthlyKg.format(1)} kg", "projected month")
                }
            }
        }
    }
}

@Composable
private fun YearlyContent(state: CarbonState, onIntent: (CarbonIntent) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            EcoCard(modifier = Modifier.fillMaxWidth()) {
                Text("Actual Yearly Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.yearlyMonthlyTotals.isEmpty()) {
                    EcoEmptyState(emoji = "📈", title = "No yearly data", subtitle = "Monthly totals will appear after you log activities")
                } else {
                    state.yearlyMonthlyTotals.forEach { (month, total) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Month $month", style = MaterialTheme.typography.bodyMedium)
                            Text("${total.format(1)} kg CO₂", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            EcoCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    QuickStat("${state.actualYearlyKg.format(1)} kg", "actual year")
                    QuickStat("${state.projectedYearlyKg.format(1)} kg", "projected year")
                }
            }
        }
    }
}

@Composable
private fun ImpactContent(state: CarbonState, onIntent: (CarbonIntent) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ImpactDashboard(totalCO2Kg = state.todayCO2Kg, treesNeeded = state.treesNeeded,
                kWhEquivalent = state.kWhEquivalent, percentOfBudget = state.percentOfDailyBudget)
        }
        if (state.categoryBreakdown.isNotEmpty()) {
            item { CategoryBreakdown(breakdown = state.categoryBreakdown) }
        }
        item {
            EcoCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("💡", fontSize = 32.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduce Your Impact", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("AI-powered personalized recommendations", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { onIntent(CarbonIntent.RefreshImpact) }) {
                            Text("Refresh")
                        }
                    }
                    
                    if (state.ecoTips.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        state.ecoTips.forEach { tip ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(tip.category.emoji, fontSize = 16.sp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(tip.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(tip.body, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f))
    }
}

@Composable
fun EmissionEntryCard(entry: EmissionEntry, onDelete: () -> Unit) {
    EcoCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.category.emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.subType.replace("_", " ").replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.titleSmall)
                Text("${entry.quantity} ${entry.unit}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${(entry.co2Kg * 100).roundToInt() / 100.0} kg",
                    style = MaterialTheme.typography.labelLarge,
                    color = footprintColor(entry.co2Kg), fontWeight = FontWeight.Bold)
                TextButton(onClick = onDelete, contentPadding = PaddingValues(0.dp)) {
                    Text("Delete", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogActivitySheet(
    sheetState: SheetState,
    selected: EmissionCategory?,
    selectedActivityType: ActivityType?,
    availableActivityTypes: List<ActivityType>,
    onSelectCategory: (EmissionCategory) -> Unit,
    onSelectActivityType: (ActivityType) -> Unit,
    onDismiss: () -> Unit,
    onLog: (EmissionInput) -> Unit,
) {
    var quantity by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { Text("Log Activity", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            item {
                Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EmissionCategory.entries.toList()) { cat ->
                        EcoChip(label = "${cat.emoji} ${cat.label}", selected = selected == cat, onClick = { onSelectCategory(cat) })
                    }
                }
            }
            if (selected != null && availableActivityTypes.isNotEmpty()) {
                item { Text("Activity Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(availableActivityTypes) { activityType ->
                    ActivityTypeCard(emoji = activityType.icon, name = activityType.displayName,
                        description = activityType.description, factor = activityType.factor,
                        unit = activityType.unit, selected = selectedActivityType == activityType,
                        onClick = { onSelectActivityType(activityType) })
                }
            }
            if (selectedActivityType != null) {
                item {
                    EcoTextField(value = quantity, onValueChange = { quantity = it },
                        label = "Quantity (${selectedActivityType.unit})", modifier = Modifier.fillMaxWidth())
                    val qty = quantity.toDoubleOrNull() ?: 0.0
                    if (qty > 0) {
                        val estimatedCO2 = qty * selectedActivityType.factor
                        Spacer(Modifier.height(8.dp))
                        Text("≈ ${(estimatedCO2 * 100).roundToInt() / 100.0} kg CO₂",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            color = footprintColor(estimatedCO2))
                    }
                }
                item {
                    EcoButton(
                        text = "Log Activity",
                        onClick = {
                            val qty = quantity.toDoubleOrNull() ?: return@EcoButton
                            if (selected == null) return@EcoButton
                            onLog(EmissionInput(category = selected, subType = selectedActivityType.subType,
                                quantity = qty, unit = selectedActivityType.unit))
                        },
                        enabled = (quantity.toDoubleOrNull() ?: 0.0) > 0,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun Double.format(decimals: Int): String {
    val factor = 10.0.pow(decimals.toDouble())
    return ((this * factor).roundToInt() / factor).toString()
}

@Preview
@Composable
fun CarbonTrackerContentPreview() {
    val today = LocalDate(2025, 5, 20)
    val sampleState = CarbonState(
        entries = listOf(
            EmissionEntry(
                userId = "sample_user",
                category = EmissionCategory.TRANSPORT,
                subType = "car_petrol",
                quantity = 15.0,
                unit = "km",
                co2Kg = 3.15,
                date = today
            ),
            EmissionEntry(
                userId = "sample_user",
                category = EmissionCategory.DIET,
                subType = "beef_meal",
                quantity = 1.0,
                unit = "meal",
                co2Kg = 6.61,
                date = today
            )
        ),
        todayCO2Kg = 1.76,
        weeklyReport = WeeklyReport(
            userId = "sample_user",
            dailyTotals = listOf(
                DailyTotal(today, 1.76, 2)
            )
        ),
        categoryBreakdown = mapOf(
            EmissionCategory.TRANSPORT to 3.15,
            EmissionCategory.DIET to 6.61
        ),
        activeTab = CarbonTab.TODAY
    )

    EcoTheme {
        CarbonTrackerContent(
            state = sampleState,
            onIntent = {}
        )
    }
}
