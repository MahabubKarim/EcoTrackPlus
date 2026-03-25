package com.mmk.ecotrackplus.domain.model

import com.benasher44.uuid.uuid4
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

// ─── User ─────────────────────────────────────────────────────────────────────
data class User(
    val id: String,
    val displayName: String,
    val email: String?,
    val photoUrl: String?,
    val isAnonymous: Boolean = false,
    val joinedAt: LocalDateTime,
)

// ─── Carbon / Emissions ───────────────────────────────────────────────────────
enum class EmissionCategory(val label: String, val emoji: String) {
    TRANSPORT("Transport", "🚗"),
    ENERGY("Energy",       "⚡"),
    DIET("Diet",           "🥗"),
    SHOPPING("Shopping",   "🛍️"),
    WASTE("Waste",         "♻️"),
}

data class EmissionEntry(
    val id: String               = uuid4().toString(),
    val userId: String,
    val category: EmissionCategory,
    val subType: String,
    val quantity: Double,
    val unit: String,
    val co2Kg: Double,
    val date: LocalDate,
    val note: String?            = null,
    val isSynced: Boolean        = false,
)

data class DailyTotal(val date: LocalDate, val co2Kg: Double, val entryCount: Int)

data class WeeklyReport(
    val userId: String,
    val dailyTotals: List<DailyTotal>,
    val totalCO2Kg: Double    = dailyTotals.sumOf { it.co2Kg },
    val avgDailyCO2Kg: Double = if (dailyTotals.isEmpty()) 0.0 else totalCO2Kg / dailyTotals.size,
)

data class EmissionResult(
    val co2Kg: Double,
    val treesNeeded: Double   = co2Kg / 21.77,
    val kWhEquivalent: Double = co2Kg / 0.233,
)

data class ImpactReport(
    val userId: String,
    val co2SavedKg: Double,
    val treesEquivalent: Double = co2SavedKg / 21.77,
    val habitsCompleted: Int,
    val challengesFinished: Int,
)

// ─── Habits ───────────────────────────────────────────────────────────────────
enum class ChallengeCategory { TRANSPORT, FOOD, ENERGY, WASTE, COMMUNITY }
enum class BadgeTier          { BRONZE, SILVER, GOLD, PLATINUM }

data class HabitChallenge(
    val id: String, val title: String, val description: String,
    val category: ChallengeCategory, val durationDays: Int,
    val co2SavedKgPerDay: Double, val iconEmoji: String,
)

data class UserChallenge(
    val id: String                        = uuid4().toString(),
    val userId: String,
    val challenge: HabitChallenge,
    val startDate: LocalDate,
    val currentStreakDays: Int            = 0,
    val longestStreakDays: Int            = 0,
    val completedDays: Set<LocalDate>     = emptySet(),
    val isCompleted: Boolean              = false,
    val badgeEarned: BadgeTier?           = null,
)

data class Badge(
    val id: String, val title: String, val description: String,
    val tier: BadgeTier, val iconEmoji: String, val earnedAt: LocalDateTime,
)

// ─── Community ────────────────────────────────────────────────────────────────
enum class EcoLocationType {
    RECYCLING_CENTER, TREE_PLANTING, CLEAN_UP, EV_STATION,
    COMMUNITY_GARDEN, SOLAR_PANEL_SITE, FARMERS_MARKET,
}

data class GeoPoint(val latitude: Double, val longitude: Double)

data class EcoLocation(
    val id: String                = uuid4().toString(),
    val title: String, val description: String, val type: EcoLocationType,
    val position: GeoPoint, val address: String?,
    val submittedByUserId: String, val submittedAt: LocalDateTime,
    val verifiedCount: Int        = 0,
)

data class CommunityEvent(
    val id: String             = uuid4().toString(),
    val title: String, val description: String, val location: EcoLocation,
    val eventDate: LocalDate, val organizer: String,
    val participantCount: Int  = 0, val isJoined: Boolean = false,
)

// ─── Education ────────────────────────────────────────────────────────────────
enum class ContentType { ARTICLE, QUIZ, VIDEO }
enum class SdgGoal(val number: Int, val label: String) {
    CLEAN_ENERGY(7,        "Affordable and Clean Energy"),
    SUSTAINABLE_CITIES(11, "Sustainable Cities"),
    CLIMATE_ACTION(13,     "Climate Action"),
    LIFE_ON_LAND(15,       "Life on Land"),
}

data class EduArticle(
    val id: String, val title: String, val summary: String,
    val contentUrl: String, val contentType: ContentType, val sdgGoal: SdgGoal,
    val readingTimeMinutes: Int, val rating: Float, val source: String, val publishedAt: LocalDate,
)

data class QuizQuestion(
    val id: String, val question: String, val options: List<String>,
    val correctIndex: Int, val explanation: String,
)

data class Quiz(val id: String, val title: String, val questions: List<QuizQuestion>, val sdgGoal: SdgGoal)

// ─── Marketplace ──────────────────────────────────────────────────────────────
enum class EcoScoreTier { A_PLUS, A, B, C }

data class GreenProduct(
    val id: String, val name: String, val description: String, val brand: String,
    val priceUsd: Double, val imageUrl: String?, val ecoScore: EcoScoreTier,
    val co2SavedKgPerYear: Double, val tags: List<String>, val rating: Float, val reviewCount: Int,
)

// ─── AI Tips ──────────────────────────────────────────────────────────────────
enum class TipPriority { HIGH, MEDIUM, LOW }
enum class TipSource    { ON_DEVICE_ML, GEMINI_API, RULE_BASED }

data class EcoTip(
    val id: String               = uuid4().toString(),
    val title: String, val body: String,
    val category: EmissionCategory,
    val estimatedCO2SaveKg: Double,
    val priority: TipPriority,
    val source: TipSource,
)
