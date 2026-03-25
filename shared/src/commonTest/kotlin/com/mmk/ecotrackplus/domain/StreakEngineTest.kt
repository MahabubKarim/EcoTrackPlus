package com.mmk.ecotrackplus.domain

import com.mmk.ecotrackplus.domain.habit.StreakEngine
import com.mmk.ecotrackplus.domain.model.BadgeTier
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StreakEngineTest {

    private fun date(y: Int, m: Int, d: Int) = LocalDate(y, m, d)
    private val today = date(2026, 3, 13)

    // ── Streak calculation ────────────────────────────────────────────────────

    @Test
    fun `empty completed set returns 0 streak`() {
        assertEquals(0, StreakEngine.calculateStreak(emptySet(), today))
    }

    @Test
    fun `single day today returns streak of 1`() {
        assertEquals(1, StreakEngine.calculateStreak(setOf(today), today))
    }

    @Test
    fun `three consecutive days returns 3`() {
        val days = setOf(today, today.minusDays(1), today.minusDays(2))
        assertEquals(3, StreakEngine.calculateStreak(days, today))
    }

    @Test
    fun `gap in days breaks streak`() {
        // today and 3 days ago — gap on days -1 and -2
        val days = setOf(today, today.minusDays(3))
        assertEquals(1, StreakEngine.calculateStreak(days, today))
    }

    @Test
    fun `streak does not include today if not completed today`() {
        val days = setOf(today.minusDays(1), today.minusDays(2))
        assertEquals(0, StreakEngine.calculateStreak(days, today))
    }

    @Test
    fun `seven consecutive days returns 7`() {
        val days = (0..6).map { today.minusDays(it) }.toSet()
        assertEquals(7, StreakEngine.calculateStreak(days, today))
    }

    // ── Badge awarding ────────────────────────────────────────────────────────

    @Test
    fun `less than 7 days earns no badge`() {
        assertNull(StreakEngine.awardBadge(6))
    }

    @Test
    fun `7 days earns Bronze`() {
        assertEquals(BadgeTier.BRONZE, StreakEngine.awardBadge(7))
    }

    @Test
    fun `14 days earns Silver`() {
        assertEquals(BadgeTier.SILVER, StreakEngine.awardBadge(14))
    }

    @Test
    fun `21 days earns Gold`() {
        assertEquals(BadgeTier.GOLD, StreakEngine.awardBadge(21))
    }

    @Test
    fun `30 days earns Platinum`() {
        assertEquals(BadgeTier.PLATINUM, StreakEngine.awardBadge(30))
    }

    // Convenience: subtract n days from LocalDate using epoch arithmetic
    private fun LocalDate.minusDays(n: Int): LocalDate =
        LocalDate.fromEpochDays(toEpochDays() - n)
}
