package com.mmk.ecotrackplus.domain.carbon

import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Contract for managing carbon footprint data persistence and synchronization.
 */
interface CarbonRepository {
    /**
     * Observes all carbon emission entries for a specific user.
     * Uses [Flow] from Kotlin Coroutines for reactive updates.
     */
    fun observeEntries(userId: String): Flow<List<EmissionEntry>>

    /**
     * Persists a new carbon emission entry.
     * Returns a [Result] containing [Unit] on success.
     */
    suspend fun addEntry(entry: EmissionEntry): Result<Unit>

    /**
     * Removes a carbon emission entry by its unique identifier.
     */
    suspend fun deleteEntry(id: String): Result<Unit>

    /**
     * Calculates the total CO2 emissions for a specific user on a given [LocalDate].
     */
    suspend fun getDailyTotal(date: LocalDate, userId: String): Double

    /**
     * Generates a weekly report of emissions for the specified user.
     */
    suspend fun getWeeklyReport(userId: String): WeeklyReport

    /**
     * Marks a list of entries as successfully synchronized with the remote source.
     */
    suspend fun markSynced(ids: List<String>)

    /**
     * Fetches all unsynced entries for background synchronization.
     */
    suspend fun getUnsyncedEntries(userId: String): List<EmissionEntry>

    /**
     * Gets the monthly total emissions for trajectory analysis.
     */
    suspend fun getMonthlyTotal(userId: String, year: Int, month: Int): Double

    /**
     * Calculates the category breakdown for impact analysis.
     */
    suspend fun getCategoryBreakdown(userId: String): Map<EmissionCategory, Double>
}

/**
 * Contract for calculating CO2 emissions based on activity input.
 */
interface CarbonCalculator {
    /**
     * Performs the emission calculation for the given [EmissionInput].
     */
    fun calculate(input: EmissionInput): EmissionResult

    /**
     * Returns all available activity types for a given category.
     */
    fun getActivityTypes(category: EmissionCategory): List<ActivityType>

    /**
     * Returns the emission factor for a specific activity subtype.
     */
    fun getEmissionFactor(subType: String): Double?
}

/**
 * Represents a selectable activity type with its metadata.
 * Used for type-safe activity selection in the UI.
 */
data class ActivityType(
    val subType: String,
    val displayName: String,
    val unit: String,
    val factor: Double,
    val icon: String,
    val description: String = "",
)

/**
 * Represents the raw input data required to log a carbon activity.
 */
data class EmissionInput(
    val category: EmissionCategory,
    val subType: String,
    val quantity: Double,
    val unit: String,
    val userId: String = "",
    val note: String? = null,
)

/**
 * Implementation of [CarbonCalculator] using IPCC AR6 GWP-100 emission factors.
 * All emission factors are sourced from IPCC AR6 (2021) and UK DEFRA (2023).
 *
 * Reference: https://www.ipcc.ch/report/ar6/wg1/
 */
class CarbonCalculatorImpl : CarbonCalculator {

    /**
     * Mapping of activity subtypes to their respective CO2e emission factors.
     * Factors are based on kg CO2e per unit (km, kWh, meal, item, kg).
     *
     * IPCC AR6 GWP-100 values used where applicable.
     */
    private val factors: Map<String, Double> = mapOf(
        // ─── Transport — kg CO₂e per km ─────────────────────────────────────────
        "car_petrol"         to 0.210,   // Average petrol car (DEFRA 2023)
        "car_diesel"         to 0.171,   // Average diesel car
        "car_hybrid"         to 0.120,   // Hybrid vehicle
        "car_electric"       to 0.053,   // EV (grid average)
        "bus"                to 0.089,   // Local bus (per passenger-km)
        "coach"              to 0.027,   // Long-distance coach
        "train_national"     to 0.041,   // National rail (UK average)
        "train_metro"        to 0.029,   // Underground/metro
        "train_high_speed"   to 0.006,   // High-speed rail (TGV, Shinkansen)
        "flight_domestic"    to 0.255,   // Domestic flight (with radiative forcing)
        "flight_short_haul"  to 0.156,   // Short-haul (<3h) economy
        "flight_long_haul"   to 0.195,   // Long-haul economy
        "flight_business"    to 0.585,   // Business class multiplier
        "motorcycle"         to 0.114,   // Average motorcycle
        "scooter_electric"   to 0.022,   // Electric scooter/moped
        "bicycle"            to 0.000,   // Zero emissions
        "walking"            to 0.000,   // Zero emissions
        "taxi"               to 0.210,   // Same as petrol car
        "rideshare"          to 0.140,   // Shared ride (1.5 passengers avg)
        "ferry"              to 0.019,   // Foot passenger ferry
        // Legacy aliases for backward compatibility
        "train"              to 0.041,
        
        // ─── Energy — kg CO₂e per kWh ───────────────────────────────────────────
        "electricity_grid"   to 0.233,   // World average grid mix
        "electricity_solar"  to 0.020,   // Solar PV (lifecycle)
        "electricity_wind"   to 0.011,   // Wind power (lifecycle)
        "electricity_hydro"  to 0.024,   // Hydroelectric (lifecycle)
        "electricity_nuclear" to 0.012,  // Nuclear (lifecycle)
        "electricity_coal"   to 0.820,   // Coal power plant
        "natural_gas"        to 0.202,   // Natural gas heating
        "heating_oil"        to 0.298,   // Oil central heating
        "lpg"                to 0.214,   // Liquefied petroleum gas
        "wood_burning"       to 0.016,   // Sustainable wood pellets
        "district_heating"   to 0.150,   // District heating average
        
        // ─── Diet — kg CO₂e per meal/serving ────────────────────────────────────
        "beef_meal"          to 6.610,   // Beef-based meal (150g portion)
        "lamb_meal"          to 5.840,   // Lamb-based meal
        "pork_meal"          to 1.240,   // Pork-based meal
        "chicken_meal"       to 0.690,   // Chicken-based meal
        "fish_meal"          to 0.860,   // Fish-based meal
        "seafood_meal"       to 1.480,   // Shellfish/seafood meal
        "eggs_meal"          to 0.420,   // Egg-based meal
        "dairy_meal"         to 0.640,   // Cheese/dairy heavy meal
        "vegetarian"         to 0.390,   // Vegetarian meal
        "vegan"              to 0.290,   // Fully plant-based meal
        "coffee_cup"         to 0.300,   // Cup of coffee (with milk)
        "coffee_black"       to 0.050,   // Black coffee only
        "bottled_water"      to 0.160,   // 500ml bottled water
        "soft_drink"         to 0.200,   // Carbonated soft drink
        "alcohol_beer"       to 0.300,   // Pint of beer
        "alcohol_wine"       to 0.250,   // Glass of wine
        
        // ─── Shopping — kg CO₂e per item ────────────────────────────────────────
        "clothing_new"       to 10.0,    // Average new garment
        "clothing_second"    to 0.5,     // Second-hand clothing
        "clothing_premium"   to 25.0,    // Designer/luxury clothing
        "electronics_phone"  to 70.0,    // Smartphone
        "electronics_tablet" to 100.0,   // Tablet device
        "electronics_laptop" to 400.0,   // Laptop computer
        "electronics_desktop" to 700.0,  // Desktop computer
        "electronics_tv"     to 300.0,   // Television
        "appliance_small"    to 50.0,    // Small appliance (kettle, etc.)
        "appliance_large"    to 200.0,   // Large appliance (fridge, etc.)
        "furniture_flat_pack" to 25.0,   // Flat-pack furniture
        "furniture_solid"    to 75.0,    // Solid wood furniture
        "books_new"          to 2.7,     // New book
        "books_ebook"        to 0.2,     // E-book (amortized device)
        "shoes_new"          to 14.0,    // New pair of shoes
        "bag_leather"        to 35.0,    // Leather bag
        "bag_synthetic"      to 5.0,     // Synthetic bag
        
        // ─── Waste — kg CO₂e per kg waste ───────────────────────────────────────
        "landfill"           to 0.572,   // Mixed waste to landfill
        "landfill_organic"   to 1.200,   // Organic waste to landfill (methane)
        "recycled"           to 0.021,   // Recycled materials average
        "recycled_paper"     to 0.015,   // Paper/cardboard recycling
        "recycled_plastic"   to 0.035,   // Plastic recycling
        "recycled_metal"     to 0.010,   // Metal recycling
        "recycled_glass"     to 0.008,   // Glass recycling
        "composted"          to 0.010,   // Home/industrial composting
        "incinerated"        to 0.300,   // Waste incineration
        "ewaste"             to 0.500,   // Electronic waste
    )

    /**
     * Activity type definitions with user-friendly metadata.
     * Organized by [EmissionCategory] for easy UI rendering.
     */
    private val activityTypes: Map<EmissionCategory, List<ActivityType>> = mapOf(
        EmissionCategory.TRANSPORT to listOf(
            ActivityType("car_petrol", "Petrol Car", "km", 0.210, "🚗", "Average petrol/gasoline car"),
            ActivityType("car_diesel", "Diesel Car", "km", 0.171, "🚙", "Average diesel car"),
            ActivityType("car_hybrid", "Hybrid Car", "km", 0.120, "🔋", "Petrol-electric hybrid"),
            ActivityType("car_electric", "Electric Car", "km", 0.053, "⚡", "Battery electric vehicle"),
            ActivityType("bus", "Local Bus", "km", 0.089, "🚌", "City/local bus"),
            ActivityType("coach", "Coach/Long Bus", "km", 0.027, "🚐", "Long-distance coach"),
            ActivityType("train_national", "Train", "km", 0.041, "🚆", "National rail"),
            ActivityType("train_metro", "Metro/Subway", "km", 0.029, "🚇", "Underground train"),
            ActivityType("flight_domestic", "Domestic Flight", "km", 0.255, "✈️", "Flight under 500km"),
            ActivityType("flight_short_haul", "Short Flight", "km", 0.156, "🛫", "Flight 500-1500km"),
            ActivityType("flight_long_haul", "Long Flight", "km", 0.195, "🌍", "Flight over 1500km"),
            ActivityType("motorcycle", "Motorcycle", "km", 0.114, "🏍️", "Petrol motorcycle"),
            ActivityType("scooter_electric", "E-Scooter", "km", 0.022, "🛴", "Electric scooter"),
            ActivityType("bicycle", "Bicycle", "km", 0.000, "🚲", "Zero emissions!"),
            ActivityType("walking", "Walking", "km", 0.000, "🚶", "Zero emissions!"),
            ActivityType("taxi", "Taxi", "km", 0.210, "🚕", "Taxi/cab ride"),
            ActivityType("rideshare", "Rideshare", "km", 0.140, "🚗", "Uber/Lyft shared"),
        ),
        EmissionCategory.ENERGY to listOf(
            ActivityType("electricity_grid", "Grid Electricity", "kWh", 0.233, "🔌", "Standard grid power"),
            ActivityType("electricity_solar", "Solar Power", "kWh", 0.020, "☀️", "Solar panels"),
            ActivityType("electricity_wind", "Wind Power", "kWh", 0.011, "💨", "Wind turbine"),
            ActivityType("natural_gas", "Natural Gas", "kWh", 0.202, "🔥", "Gas heating/cooking"),
            ActivityType("heating_oil", "Heating Oil", "kWh", 0.298, "🛢️", "Oil central heating"),
            ActivityType("lpg", "LPG", "kWh", 0.214, "🔥", "Propane/butane"),
            ActivityType("wood_burning", "Wood/Pellets", "kWh", 0.016, "🪵", "Sustainable biomass"),
        ),
        EmissionCategory.DIET to listOf(
            ActivityType("beef_meal", "Beef Meal", "meal", 6.610, "🥩", "Steak, burger, etc."),
            ActivityType("lamb_meal", "Lamb Meal", "meal", 5.840, "🐑", "Lamb chops, etc."),
            ActivityType("pork_meal", "Pork Meal", "meal", 1.240, "🐖", "Pork chops, bacon"),
            ActivityType("chicken_meal", "Chicken Meal", "meal", 0.690, "🍗", "Chicken dishes"),
            ActivityType("fish_meal", "Fish Meal", "meal", 0.860, "🐟", "Fish dishes"),
            ActivityType("eggs_meal", "Eggs Meal", "meal", 0.420, "🥚", "Egg-based dish"),
            ActivityType("dairy_meal", "Dairy Meal", "meal", 0.640, "🧀", "Cheese-heavy dish"),
            ActivityType("vegetarian", "Vegetarian", "meal", 0.390, "🥗", "No meat, may have dairy"),
            ActivityType("vegan", "Vegan", "meal", 0.290, "🌱", "Fully plant-based"),
            ActivityType("coffee_cup", "Coffee", "cup", 0.300, "☕", "With milk"),
            ActivityType("coffee_black", "Black Coffee", "cup", 0.050, "☕", "No milk"),
            ActivityType("bottled_water", "Bottled Water", "bottle", 0.160, "🍼", "Single-use plastic"),
        ),
        EmissionCategory.SHOPPING to listOf(
            ActivityType("clothing_new", "New Clothing", "item", 10.0, "👕", "Average new garment"),
            ActivityType("clothing_second", "Second-hand", "item", 0.5, "♻️", "Pre-owned clothing"),
            ActivityType("electronics_phone", "Smartphone", "item", 70.0, "📱", "New phone"),
            ActivityType("electronics_tablet", "Tablet", "item", 100.0, "📱", "New tablet"),
            ActivityType("electronics_laptop", "Laptop", "item", 400.0, "💻", "New laptop"),
            ActivityType("electronics_tv", "Television", "item", 300.0, "📺", "New TV"),
            ActivityType("appliance_small", "Small Appliance", "item", 50.0, "🔌", "Kettle, toaster, etc."),
            ActivityType("appliance_large", "Large Appliance", "item", 200.0, "🧊", "Fridge, washer, etc."),
            ActivityType("furniture_flat_pack", "Flat-pack Furniture", "item", 25.0, "📦", "IKEA-style"),
            ActivityType("furniture_solid", "Solid Furniture", "item", 75.0, "🪑", "Wood furniture"),
            ActivityType("books_new", "New Book", "item", 2.7, "📚", "Print book"),
            ActivityType("shoes_new", "New Shoes", "item", 14.0, "👟", "Pair of shoes"),
        ),
        EmissionCategory.WASTE to listOf(
            ActivityType("landfill", "Landfill", "kg", 0.572, "🗑️", "Mixed waste"),
            ActivityType("landfill_organic", "Organic to Landfill", "kg", 1.200, "🍌", "Food waste in landfill"),
            ActivityType("recycled", "Recycled", "kg", 0.021, "♻️", "Mixed recycling"),
            ActivityType("recycled_paper", "Paper Recycling", "kg", 0.015, "📄", "Paper/cardboard"),
            ActivityType("recycled_plastic", "Plastic Recycling", "kg", 0.035, "🥤", "Plastic items"),
            ActivityType("recycled_metal", "Metal Recycling", "kg", 0.010, "🥫", "Cans, metal"),
            ActivityType("recycled_glass", "Glass Recycling", "kg", 0.008, "🍾", "Glass bottles"),
            ActivityType("composted", "Composted", "kg", 0.010, "🌱", "Home/industrial compost"),
            ActivityType("ewaste", "E-Waste", "kg", 0.500, "💻", "Electronics disposal"),
        ),
    )

    /**
     * Calculates CO2 emissions by multiplying input quantity by its corresponding factor.
     * Uses [require] from Kotlin standard library for input validation.
     * @throws IllegalStateException if the subType is not recognized.
     */
    override fun calculate(input: EmissionInput): EmissionResult {
        require(input.quantity > 0) { "Quantity must be positive, got: ${input.quantity}" }
        val factor = factors[input.subType]
            ?: error("Unknown subType '${input.subType}' for category ${input.category}")
        val co2Kg = factor * input.quantity
        return EmissionResult(
            co2Kg = co2Kg,
            treesNeeded = co2Kg / TREE_ABSORPTION_KG_PER_YEAR,
            kWhEquivalent = co2Kg / GRID_ELECTRICITY_FACTOR,
        )
    }

    /**
     * Returns all available activity types for a given category.
     */
    override fun getActivityTypes(category: EmissionCategory): List<ActivityType> =
        activityTypes[category] ?: emptyList()

    /**
     * Returns the emission factor for a specific activity subtype.
     */
    override fun getEmissionFactor(subType: String): Double? = factors[subType]

    companion object {
        /** Average CO2 absorbed by one tree per year (kg) - IPCC estimate */
        const val TREE_ABSORPTION_KG_PER_YEAR = 21.77

        /** World average grid electricity emission factor (kg CO2/kWh) */
        const val GRID_ELECTRICITY_FACTOR = 0.233

        /** Average daily CO2 budget for 1.5°C target (kg per person) */
        const val DAILY_BUDGET_1_5C = 6.85

        /** Average daily CO2 budget for 2°C target (kg per person) */
        const val DAILY_BUDGET_2C = 11.0

        /** Current world average daily emissions per person (kg) */
        const val WORLD_AVERAGE_DAILY = 13.7
    }
}

/**
 * Use case for logging a new carbon activity.
 * Coordinates between [CarbonCalculator] and [CarbonRepository].
 */
class LogCarbonActivityUseCase(
    private val calculator: CarbonCalculator,
    private val repository: CarbonRepository,
) {
    /**
     * Executes the logging process: validates input, calculates CO2, and persists the entry.
     * Uses [kotlin.datetime.Clock] to capture the current date.
     */
    @OptIn(ExperimentalTime::class)
    suspend operator fun invoke(input: EmissionInput): Result<EmissionEntry> = runCatching {
        require(input.quantity > 0) { "Quantity must be positive" }
        
        val result = if (calculator is com.mmk.ecotrackplus.data.carbon.AdvancedCarbonCalculator) {
            calculator.calculatePrecise(input)
        } else {
            calculator.calculate(input)
        }

        val entry  = EmissionEntry(
            userId   = input.userId, category = input.category,
            subType  = input.subType, quantity = input.quantity,
            unit     = input.unit,  co2Kg    = result.co2Kg,
            date     = Clock.System.todayIn(kotlinx.datetime.TimeZone.currentSystemDefault()),
        )
        repository.addEntry(entry).getOrThrow()
        entry
    }
}

/**
 * Use case for retrieving an observable flow of carbon entries.
 */
class GetCarbonEntriesUseCase(private val repository: CarbonRepository) {
    /**
     * Returns a [Flow] that emits updates whenever the underlying repository data changes.
     */
    operator fun invoke(userId: String): Flow<List<EmissionEntry>> =
        repository.observeEntries(userId)
}

/**
 * Use case for generating a weekly emission report.
 */
class GetWeeklyReportUseCase(private val repository: CarbonRepository) {
    /**
     * Fetches the weekly report data from the repository.
     */
    suspend operator fun invoke(userId: String): WeeklyReport = repository.getWeeklyReport(userId)
}

/**
 * Use case for deleting a carbon entry.
 */
class DeleteCarbonEntryUseCase(private val repository: CarbonRepository) {
    /**
     * Removes the entry identified by [id].
     */
    suspend operator fun invoke(id: String): Result<Unit> = repository.deleteEntry(id)
}

/**
 * Use case for getting the total emission for a specific day.
 */
class GetDailyTotalUseCase(private val repository: CarbonRepository) {
    /**
     * Returns the sum of CO2 emissions for the user on the given date.
     */
    suspend operator fun invoke(userId: String, date: LocalDate): Double =
        repository.getDailyTotal(date, userId)
}

/**
 * Use case for marking local entries as synchronized with the cloud.
 */
class MarkEntriesSyncedUseCase(private val repository: CarbonRepository) {
    /**
     * Updates the sync status of the entries in the repository.
     */
    suspend operator fun invoke(ids: List<String>) = repository.markSynced(ids)
}

/**
 * Use case for getting unsynced entries for background sync.
 */
class GetUnsyncedEntriesUseCase(private val repository: CarbonRepository) {
    /**
     * Returns all entries that haven't been synced to the cloud.
     */
    suspend operator fun invoke(userId: String): List<EmissionEntry> =
        repository.getUnsyncedEntries(userId)
}

/**
 * Use case for getting the category breakdown for impact analysis.
 */
class GetCategoryBreakdownUseCase(private val repository: CarbonRepository) {
    /**
     * Returns emission totals grouped by [EmissionCategory].
     */
    suspend operator fun invoke(userId: String): Map<EmissionCategory, Double> =
        repository.getCategoryBreakdown(userId)
}

/**
 * Use case for getting monthly total for trajectory projection.
 */
class GetMonthlyTotalUseCase(private val repository: CarbonRepository) {
    /**
     * Returns total emissions for a specific month.
     */
    suspend operator fun invoke(userId: String, year: Int, month: Int): Double =
        repository.getMonthlyTotal(userId, year, month)
}

/**
 * Use case for calculating the impact report (trees offset, kWh equivalent, etc.)
 */
class GetImpactReportUseCase(private val repository: CarbonRepository) {
    /**
     * Generates an impact report showing environmental equivalents for total emissions.
     */
    suspend operator fun invoke(userId: String): ImpactSummary {
        val breakdown = repository.getCategoryBreakdown(userId)
        val totalCO2 = breakdown.values.sum()
        return ImpactSummary(
            totalCO2Kg = totalCO2,
            treesNeeded = totalCO2 / CarbonCalculatorImpl.TREE_ABSORPTION_KG_PER_YEAR,
            kWhEquivalent = totalCO2 / CarbonCalculatorImpl.GRID_ELECTRICITY_FACTOR,
            categoryBreakdown = breakdown,
            percentOfDailyBudget = (totalCO2 / CarbonCalculatorImpl.DAILY_BUDGET_2C) * 100,
            daysTracked = 1, // Will be calculated from actual data
        )
    }
}

/**
 * Represents a summary of environmental impact.
 */
data class ImpactSummary(
    val totalCO2Kg: Double,
    val treesNeeded: Double,
    val kWhEquivalent: Double,
    val categoryBreakdown: Map<EmissionCategory, Double>,
    val percentOfDailyBudget: Double,
    val daysTracked: Int,
) {
    /** CO2 equivalent in miles driven by average car */
    val milesDrivenEquivalent: Double get() = totalCO2Kg / 0.404

    /** CO2 equivalent in gallons of gasoline */
    val gallonsGasEquivalent: Double get() = totalCO2Kg / 8.887

    /** Trajectory: projected monthly emissions based on current average */
    val projectedMonthlyKg: Double get() = if (daysTracked > 0) (totalCO2Kg / daysTracked) * 30 else 0.0

    /** Trajectory: projected yearly emissions */
    val projectedYearlyKg: Double get() = projectedMonthlyKg * 12
}

/**
 * Use case for getting available activity types for a category.
 */
class GetActivityTypesUseCase(private val calculator: CarbonCalculator) {
    /**
     * Returns all available activity types for user selection.
     */
    operator fun invoke(category: EmissionCategory): List<ActivityType> =
        calculator.getActivityTypes(category)
}
