package com.mmk.ecotrackplus.domain.habit

import com.mmk.ecotrackplus.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDate.Companion.fromEpochDays

interface HabitRepository {
    fun observeUserChallenges(userId: String): Flow<List<UserChallenge>>
    fun observeBadges(userId: String): Flow<List<Badge>>
    suspend fun joinChallenge(userId: String, challenge: HabitChallenge): Result<UserChallenge>
    suspend fun checkInDay(userChallengeId: String, date: LocalDate): Result<UserChallenge>
    suspend fun getAvailableChallenges(): List<HabitChallenge>
    suspend fun getCompletedCount(userId: String): Int
}

class JoinChallengeUseCase(private val repository: HabitRepository) {
    suspend operator fun invoke(userId: String, challenge: HabitChallenge) =
        repository.joinChallenge(userId, challenge)
}

class CheckInDayUseCase(private val repository: HabitRepository) {
    suspend operator fun invoke(userChallengeId: String, date: LocalDate) =
        repository.checkInDay(userChallengeId, date)
}

class GetActiveChallengesUseCase(private val repository: HabitRepository) {
    operator fun invoke(userId: String): Flow<List<UserChallenge>> =
        repository.observeUserChallenges(userId)
}

class GetAvailableChallengesUseCase(private val repository: HabitRepository) {
    suspend operator fun invoke() = repository.getAvailableChallenges()
}

class GetBadgesUseCase(private val repository: HabitRepository) {
    operator fun invoke(userId: String): Flow<List<Badge>> = repository.observeBadges(userId)
}

// ─── Pure domain streak logic (zero I/O) ──────────────────────────────────────
object StreakEngine {
    fun calculateStreak(completedDays: Set<LocalDate>, today: LocalDate): Int {
        if (completedDays.isEmpty()) return 0
        val sorted = completedDays.sortedDescending()
        var streak = 0
        var current = today
        for (day in sorted) {
            if (day == current) { streak++; current = current.minusDays(1) }
            else break
        }
        return streak
    }

    fun awardBadge(streakDays: Int): BadgeTier? = when {
        streakDays >= 30 -> BadgeTier.PLATINUM
        streakDays >= 21 -> BadgeTier.GOLD
        streakDays >= 14 -> BadgeTier.SILVER
        streakDays >= 7  -> BadgeTier.BRONZE
        else             -> null
    }

    private fun LocalDate.minusDays(n: Int): LocalDate =
        fromEpochDays(toEpochDays() - n)
}
