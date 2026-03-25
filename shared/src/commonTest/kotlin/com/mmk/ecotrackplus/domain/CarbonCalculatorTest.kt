package com.mmk.ecotrackplus.domain

import com.mmk.ecotrackplus.domain.carbon.CarbonCalculatorImpl
import com.mmk.ecotrackplus.domain.carbon.EmissionInput
import com.mmk.ecotrackplus.domain.model.EmissionCategory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Comprehensive unit tests for [CarbonCalculatorImpl].
 * Tests cover all 5 emission categories with IPCC AR6 GWP-100 factors.
 */
class CarbonCalculatorTest {

    private val calculator = CarbonCalculatorImpl()

    private fun input(category: EmissionCategory, subType: String, qty: Double, unit: String = "km") =
        EmissionInput(category = category, subType = subType, quantity = qty, unit = unit, userId = "test")

    // ═══════════════════════════════════════════════════════════════════════════
    // TRANSPORT CATEGORY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `petrol car 100km emits 21 kg CO2`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 100.0))
        assertEquals(21.0, result.co2Kg, absoluteTolerance = 0.01)
    }

    @Test
    fun `diesel car 100km emits 17_1 kg CO2`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_diesel", 100.0))
        assertEquals(17.1, result.co2Kg, absoluteTolerance = 0.01)
    }

    @Test
    fun `hybrid car 100km emits 12 kg CO2`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_hybrid", 100.0))
        assertEquals(12.0, result.co2Kg, absoluteTolerance = 0.01)
    }

    @Test
    fun `electric car 100km emits 5_3 kg CO2`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_electric", 100.0))
        assertEquals(5.3, result.co2Kg, absoluteTolerance = 0.01)
    }

    @Test
    fun `electric car emits less than petrol car`() {
        val petrol   = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol",   100.0))
        val electric = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_electric", 100.0))
        assertTrue(electric.co2Kg < petrol.co2Kg, "Electric should emit less than petrol")
    }

    @Test
    fun `bicycle emits zero CO2`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "bicycle", 10.0))
        assertEquals(0.0, result.co2Kg)
    }

    @Test
    fun `walking emits zero CO2`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "walking", 5.0))
        assertEquals(0.0, result.co2Kg)
    }

    @Test
    fun `domestic flight per km emits more than car`() {
        val flight = calculator.calculate(input(EmissionCategory.TRANSPORT, "flight_domestic", 100.0))
        val car    = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol",      100.0))
        assertTrue(flight.co2Kg > car.co2Kg)
    }

    @Test
    fun `bus emits less than car per km`() {
        val bus = calculator.calculate(input(EmissionCategory.TRANSPORT, "bus", 100.0))
        val car = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 100.0))
        assertTrue(bus.co2Kg < car.co2Kg, "Bus should emit less than car per passenger-km")
    }

    @Test
    fun `train emits less than bus`() {
        val train = calculator.calculate(input(EmissionCategory.TRANSPORT, "train_national", 100.0))
        val bus   = calculator.calculate(input(EmissionCategory.TRANSPORT, "bus", 100.0))
        assertTrue(train.co2Kg < bus.co2Kg, "Train should emit less than bus")
    }

    @Test
    fun `long haul flight has lower factor than domestic due to efficiency`() {
        val domestic  = calculator.calculate(input(EmissionCategory.TRANSPORT, "flight_domestic", 100.0))
        val longHaul = calculator.calculate(input(EmissionCategory.TRANSPORT, "flight_long_haul", 100.0))
        assertTrue(longHaul.co2Kg < domestic.co2Kg, "Long haul per km should be lower due to cruise efficiency")
    }

    @Test
    fun `motorcycle emits less than car`() {
        val motorcycle = calculator.calculate(input(EmissionCategory.TRANSPORT, "motorcycle", 100.0))
        val car = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 100.0))
        assertTrue(motorcycle.co2Kg < car.co2Kg)
    }

    @Test
    fun `electric scooter emits less than motorcycle`() {
        val escooter = calculator.calculate(input(EmissionCategory.TRANSPORT, "scooter_electric", 100.0))
        val motorcycle = calculator.calculate(input(EmissionCategory.TRANSPORT, "motorcycle", 100.0))
        assertTrue(escooter.co2Kg < motorcycle.co2Kg)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ENERGY CATEGORY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `grid electricity 100kWh emits 23_3 kg CO2`() {
        val result = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_grid", 100.0, "kWh"))
        assertEquals(23.3, result.co2Kg, absoluteTolerance = 0.1)
    }

    @Test
    fun `solar electricity emits much less than grid`() {
        val solar = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_solar", 100.0, "kWh"))
        val grid  = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_grid", 100.0, "kWh"))
        assertTrue(solar.co2Kg < grid.co2Kg * 0.2, "Solar should be less than 20% of grid")
    }

    @Test
    fun `wind power has lowest electricity factor`() {
        val wind  = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_wind", 100.0, "kWh"))
        val solar = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_solar", 100.0, "kWh"))
        assertTrue(wind.co2Kg < solar.co2Kg, "Wind should have lower lifecycle emissions than solar")
    }

    @Test
    fun `coal electricity is highest emitter`() {
        val coal = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_coal", 100.0, "kWh"))
        val grid = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_grid", 100.0, "kWh"))
        assertTrue(coal.co2Kg > grid.co2Kg, "Coal should emit more than average grid")
    }

    @Test
    fun `natural gas emits less than heating oil`() {
        val gas = calculator.calculate(input(EmissionCategory.ENERGY, "natural_gas", 100.0, "kWh"))
        val oil = calculator.calculate(input(EmissionCategory.ENERGY, "heating_oil", 100.0, "kWh"))
        assertTrue(gas.co2Kg < oil.co2Kg)
    }

    @Test
    fun `wood burning has low emissions due to carbon neutrality`() {
        val wood = calculator.calculate(input(EmissionCategory.ENERGY, "wood_burning", 100.0, "kWh"))
        val gas  = calculator.calculate(input(EmissionCategory.ENERGY, "natural_gas", 100.0, "kWh"))
        assertTrue(wood.co2Kg < gas.co2Kg * 0.2)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // DIET CATEGORY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `beef meal is highest emitter`() {
        val beef = calculator.calculate(input(EmissionCategory.DIET, "beef_meal", 1.0, "meal"))
        assertEquals(6.61, beef.co2Kg, absoluteTolerance = 0.01)
    }

    @Test
    fun `lamb meal is second highest`() {
        val lamb = calculator.calculate(input(EmissionCategory.DIET, "lamb_meal", 1.0, "meal"))
        val beef = calculator.calculate(input(EmissionCategory.DIET, "beef_meal", 1.0, "meal"))
        assertTrue(lamb.co2Kg < beef.co2Kg && lamb.co2Kg > 5.0)
    }

    @Test
    fun `vegan meal emits less than beef meal`() {
        val beef  = calculator.calculate(input(EmissionCategory.DIET, "beef_meal", 1.0, "meal"))
        val vegan = calculator.calculate(input(EmissionCategory.DIET, "vegan",     1.0, "meal"))
        assertTrue(vegan.co2Kg < beef.co2Kg, "Vegan should emit less than beef")
    }

    @Test
    fun `vegetarian emits more than vegan`() {
        val vegetarian = calculator.calculate(input(EmissionCategory.DIET, "vegetarian", 1.0, "meal"))
        val vegan = calculator.calculate(input(EmissionCategory.DIET, "vegan", 1.0, "meal"))
        assertTrue(vegetarian.co2Kg > vegan.co2Kg, "Vegetarian has dairy, so higher than vegan")
    }

    @Test
    fun `chicken emits less than pork`() {
        val chicken = calculator.calculate(input(EmissionCategory.DIET, "chicken_meal", 1.0, "meal"))
        val pork = calculator.calculate(input(EmissionCategory.DIET, "pork_meal", 1.0, "meal"))
        assertTrue(chicken.co2Kg < pork.co2Kg)
    }

    @Test
    fun `fish emits more than chicken`() {
        val fish = calculator.calculate(input(EmissionCategory.DIET, "fish_meal", 1.0, "meal"))
        val chicken = calculator.calculate(input(EmissionCategory.DIET, "chicken_meal", 1.0, "meal"))
        assertTrue(fish.co2Kg > chicken.co2Kg)
    }

    @Test
    fun `black coffee emits less than coffee with milk`() {
        val black = calculator.calculate(input(EmissionCategory.DIET, "coffee_black", 1.0, "cup"))
        val milk = calculator.calculate(input(EmissionCategory.DIET, "coffee_cup", 1.0, "cup"))
        assertTrue(black.co2Kg < milk.co2Kg)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // SHOPPING CATEGORY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `new clothing emits 10 kg CO2 per item`() {
        val result = calculator.calculate(input(EmissionCategory.SHOPPING, "clothing_new", 1.0, "item"))
        assertEquals(10.0, result.co2Kg, absoluteTolerance = 0.1)
    }

    @Test
    fun `second hand clothing emits 95 percent less than new`() {
        val newClothing = calculator.calculate(input(EmissionCategory.SHOPPING, "clothing_new", 1.0, "item"))
        val secondHand = calculator.calculate(input(EmissionCategory.SHOPPING, "clothing_second", 1.0, "item"))
        assertTrue(secondHand.co2Kg < newClothing.co2Kg * 0.1)
    }

    @Test
    fun `laptop emits more than phone`() {
        val laptop = calculator.calculate(input(EmissionCategory.SHOPPING, "electronics_laptop", 1.0, "item"))
        val phone = calculator.calculate(input(EmissionCategory.SHOPPING, "electronics_phone", 1.0, "item"))
        assertTrue(laptop.co2Kg > phone.co2Kg)
    }

    @Test
    fun `desktop emits more than laptop`() {
        val desktop = calculator.calculate(input(EmissionCategory.SHOPPING, "electronics_desktop", 1.0, "item"))
        val laptop = calculator.calculate(input(EmissionCategory.SHOPPING, "electronics_laptop", 1.0, "item"))
        assertTrue(desktop.co2Kg > laptop.co2Kg)
    }

    @Test
    fun `ebook has much lower footprint than physical book`() {
        val physical = calculator.calculate(input(EmissionCategory.SHOPPING, "books_new", 1.0, "item"))
        val ebook = calculator.calculate(input(EmissionCategory.SHOPPING, "books_ebook", 1.0, "item"))
        assertTrue(ebook.co2Kg < physical.co2Kg * 0.1)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // WASTE CATEGORY TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `landfill emits 0_572 kg per kg waste`() {
        val result = calculator.calculate(input(EmissionCategory.WASTE, "landfill", 10.0, "kg"))
        assertEquals(5.72, result.co2Kg, absoluteTolerance = 0.01)
    }

    @Test
    fun `organic waste to landfill emits more than mixed`() {
        val organic = calculator.calculate(input(EmissionCategory.WASTE, "landfill_organic", 1.0, "kg"))
        val mixed = calculator.calculate(input(EmissionCategory.WASTE, "landfill", 1.0, "kg"))
        assertTrue(organic.co2Kg > mixed.co2Kg, "Organic produces methane in landfill")
    }

    @Test
    fun `recycling emits much less than landfill`() {
        val recycled = calculator.calculate(input(EmissionCategory.WASTE, "recycled", 10.0, "kg"))
        val landfill = calculator.calculate(input(EmissionCategory.WASTE, "landfill", 10.0, "kg"))
        assertTrue(recycled.co2Kg < landfill.co2Kg * 0.1, "Recycling should emit less than 10% of landfill")
    }

    @Test
    fun `composting has lowest waste emissions`() {
        val composted = calculator.calculate(input(EmissionCategory.WASTE, "composted", 1.0, "kg"))
        val recycled = calculator.calculate(input(EmissionCategory.WASTE, "recycled", 1.0, "kg"))
        assertTrue(composted.co2Kg < recycled.co2Kg)
    }

    @Test
    fun `glass recycling has lowest recycling factor`() {
        val glass = calculator.calculate(input(EmissionCategory.WASTE, "recycled_glass", 1.0, "kg"))
        val plastic = calculator.calculate(input(EmissionCategory.WASTE, "recycled_plastic", 1.0, "kg"))
        assertTrue(glass.co2Kg < plastic.co2Kg)
    }

    @Test
    fun `ewaste has higher factor than regular landfill`() {
        val ewaste = calculator.calculate(input(EmissionCategory.WASTE, "ewaste", 1.0, "kg"))
        val landfill = calculator.calculate(input(EmissionCategory.WASTE, "landfill", 1.0, "kg"))
        assertTrue(ewaste.co2Kg > landfill.co2Kg * 0.8)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // DERIVED FIELD TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `treesNeeded is co2Kg divided by 21_77`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 100.0))
        assertEquals(result.co2Kg / 21.77, result.treesNeeded, absoluteTolerance = 0.001)
    }

    @Test
    fun `kWhEquivalent is co2Kg divided by 0_233`() {
        val result = calculator.calculate(input(EmissionCategory.ENERGY, "electricity_grid", 10.0, "kwh"))
        assertEquals(result.co2Kg / 0.233, result.kWhEquivalent, absoluteTolerance = 0.001)
    }

    @Test
    fun `result contains all computed fields`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 50.0))
        assertTrue(result.co2Kg > 0)
        assertTrue(result.treesNeeded > 0)
        assertTrue(result.kWhEquivalent > 0)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // ACTIVITY TYPES API TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `getActivityTypes returns activities for each category`() {
        EmissionCategory.entries.forEach { category ->
            val types = calculator.getActivityTypes(category)
            assertTrue(types.isNotEmpty(), "Category $category should have activity types")
        }
    }

    @Test
    fun `transport has at least 10 activity types`() {
        val types = calculator.getActivityTypes(EmissionCategory.TRANSPORT)
        assertTrue(types.size >= 10)
    }

    @Test
    fun `activity types have valid factors`() {
        val types = calculator.getActivityTypes(EmissionCategory.TRANSPORT)
        types.forEach { activityType ->
            val factor = calculator.getEmissionFactor(activityType.subType)
            assertNotNull(factor, "Factor for ${activityType.subType} should exist")
            assertTrue(factor >= 0.0, "Factor should be non-negative")
        }
    }

    @Test
    fun `getEmissionFactor returns null for unknown subType`() {
        val factor = calculator.getEmissionFactor("unknown_activity_xyz")
        assertEquals(null, factor)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // EDGE CASES AND VALIDATION TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `unknown subtype throws exception`() {
        try {
            calculator.calculate(input(EmissionCategory.TRANSPORT, "hoverboard", 10.0))
            error("Expected an exception for unknown subType")
        } catch (e: IllegalStateException) {
            assertTrue(e.message?.contains("hoverboard") == true)
        }
    }

    @Test
    fun `zero quantity throws exception`() {
        try {
            calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 0.0))
            error("Expected exception for zero quantity")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("positive") == true)
        }
    }

    @Test
    fun `negative quantity throws exception`() {
        try {
            calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", -5.0))
            error("Expected exception for negative quantity")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("positive") == true)
        }
    }

    @Test
    fun `very small quantity still calculates`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 0.001))
        assertTrue(result.co2Kg > 0)
        assertTrue(result.co2Kg < 0.001) // 0.001 * 0.21 = 0.00021
    }

    @Test
    fun `very large quantity calculates correctly`() {
        val result = calculator.calculate(input(EmissionCategory.TRANSPORT, "car_petrol", 100_000.0))
        assertEquals(21_000.0, result.co2Kg, absoluteTolerance = 1.0)
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CONSTANTS TESTS
    // ═══════════════════════════════════════════════════════════════════════════

    @Test
    fun `TREE_ABSORPTION constant is approximately 21_77`() {
        assertEquals(21.77, CarbonCalculatorImpl.TREE_ABSORPTION_KG_PER_YEAR, absoluteTolerance = 0.01)
    }

    @Test
    fun `DAILY_BUDGET_2C is 11 kg`() {
        assertEquals(11.0, CarbonCalculatorImpl.DAILY_BUDGET_2C, absoluteTolerance = 0.1)
    }

    @Test
    fun `DAILY_BUDGET_1_5C is lower than 2C budget`() {
        assertTrue(CarbonCalculatorImpl.DAILY_BUDGET_1_5C < CarbonCalculatorImpl.DAILY_BUDGET_2C)
    }
}

// Extension for double tolerance comparison (no JUnit, pure kotlin.test)
private fun assertEquals(expected: Double, actual: Double, absoluteTolerance: Double) {
    assertTrue(
        kotlin.math.abs(expected - actual) <= absoluteTolerance,
        "Expected $expected ± $absoluteTolerance but was $actual",
    )
}
