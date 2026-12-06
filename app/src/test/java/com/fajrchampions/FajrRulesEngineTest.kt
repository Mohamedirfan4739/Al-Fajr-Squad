package com.fajrchampions

import com.fajrchampions.domain.model.AppSettings
import com.fajrchampions.domain.model.AttendanceStatus
import com.fajrchampions.domain.model.CoinTransaction
import com.fajrchampions.domain.model.PrayerType
import com.fajrchampions.domain.model.RewardStatus
import com.fajrchampions.domain.model.SweaterReward
import com.fajrchampions.domain.rules.FajrRulesEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FajrRulesEngineTest {

    @Test
    fun presentAwardsDefault20Coins() {
        assertEquals(20, FajrRulesEngine.coinsForStatus(AttendanceStatus.PRESENT))
    }

    @Test
    fun absentDeductsDefault10Coins() {
        assertEquals(-10, FajrRulesEngine.coinsForStatus(AttendanceStatus.ABSENT))
    }

    @Test
    fun approvedLeaveDeductsDefault10Coins() {
        assertEquals(-10, FajrRulesEngine.coinsForStatus(AttendanceStatus.APPROVED_LEAVE))
    }

    @Test
    fun customOwnerCoinSettingsApplyToFutureStatusEvaluation() {
        val custom = AppSettings(
            presentCoins = 35,
            absentCoins = -15,
            approvedLeaveCoins = -5
        )
        assertEquals(35, FajrRulesEngine.coinsForStatus(AttendanceStatus.PRESENT, custom))
        assertEquals(-15, FajrRulesEngine.coinsForStatus(AttendanceStatus.ABSENT, custom))
        assertEquals(-5, FajrRulesEngine.coinsForStatus(AttendanceStatus.APPROVED_LEAVE, custom))
    }

    @Test
    fun validateCoinSettingsEnforcesBounds() {
        assertTrue(FajrRulesEngine.validateCoinSettings(20, -10, -10))
        assertTrue(FajrRulesEngine.validateCoinSettings(1, 0, 0))
        assertTrue(FajrRulesEngine.validateCoinSettings(1000, -1000, -1000))
        assertFalse(FajrRulesEngine.validateCoinSettings(0, -10, -10))
        assertFalse(FajrRulesEngine.validateCoinSettings(-5, -10, -10))
        assertFalse(FajrRulesEngine.validateCoinSettings(20, 5, -10))
        assertFalse(FajrRulesEngine.validateCoinSettings(20, -10, 5))
        assertFalse(FajrRulesEngine.validateCoinSettings(1001, -10, -10))
        assertFalse(FajrRulesEngine.validateCoinSettings(20, -1001, -10))
    }

    @Test
    fun calculateNetCoinsSupportsMixedHistoricalAndUpdatedSettings() {
        val txs = listOf(
            CoinTransaction(
                id = "tx-1",
                studentId = "stu-1",
                attendanceId = "att-1",
                sessionDate = "2026-01-01",
                amount = 20,
                reasonType = "FAJR_PRESENT",
                isVoided = false
            ),
            CoinTransaction(
                id = "tx-2",
                studentId = "stu-1",
                attendanceId = "att-2",
                sessionDate = "2026-01-02",
                amount = 30,
                reasonType = "FAJR_PRESENT",
                isVoided = false
            ),
            CoinTransaction(
                id = "tx-3",
                studentId = "stu-1",
                attendanceId = "att-3",
                sessionDate = "2026-01-03",
                amount = -5,
                reasonType = "FAJR_APPROVED_LEAVE",
                isVoided = false
            )
        )
        assertEquals(45, FajrRulesEngine.calculateNetCoins(txs))
    }

    @Test
    fun onlyFajrPrayerIsSupported() {
        assertEquals(setOf(PrayerType.FAJR), FajrRulesEngine.supportedPrayers)
    }

    @Test
    fun noBonusCoinsAwardedOn7Or30ConsecutiveDays() {
        val start = LocalDate.of(2026, 1, 1)
        val transactions = (0 until 30).map { day ->
            CoinTransaction(
                id = "tx-$day",
                studentId = "stu-1",
                attendanceId = "att-$day",
                sessionDate = start.plusDays(day.toLong()).toString(),
                amount = FajrRulesEngine.coinsForStatus(AttendanceStatus.PRESENT),
                reasonType = "FAJR_PRESENT",
                isVoided = false
            )
        }
        // Strictly 30 * 20 = 600 coins. Zero 7-day, weekly, monthly, +50, or +200 bonuses.
        assertEquals(600, FajrRulesEngine.calculateNetCoins(transactions))
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonStandardBonusCoinTransactionIsRejected() {
        val invalidBonusTx = CoinTransaction(
            id = "tx-bonus",
            studentId = "stu-1",
            attendanceId = "att-1",
            sessionDate = "2026-01-07",
            amount = 50,
            reasonType = "BONUS",
            isVoided = false
        )
        FajrRulesEngine.calculateNetCoins(listOf(invalidBonusTx))
    }

    @Test
    fun thirtyConsecutivePresentDaysUnlocksExactlyOneSweater() {
        val start = LocalDate.of(2026, 1, 1)
        val entries = (0 until 30).map { day ->
            FajrRulesEngine.DailyAttendanceEntry(
                date = start.plusDays(day.toLong()),
                status = AttendanceStatus.PRESENT
            )
        }

        val result = FajrRulesEngine.calculateStreak(
            entries = entries,
            mosqueToday = start.plusDays(29)
        )

        assertEquals(30, result.currentStreak)
        assertEquals(30, result.bestStreak)
        assertEquals(30, result.progressOutOf30)
        assertEquals(0, result.daysRemainingForSweater)
        assertEquals(1, result.unlockedBlocks.size)
        assertEquals(1, result.unlockedBlocks.first().milestoneCycle)
        assertEquals(start, result.unlockedBlocks.first().startDate)
        assertEquals(start.plusDays(29), result.unlockedBlocks.first().endDate)
    }

    @Test
    fun duplicateAttendanceOnSameDateDoesNotCreateDuplicateReward() {
        val start = LocalDate.of(2026, 1, 1)
        val entries = (0 until 30).flatMap { day ->
            val entry = FajrRulesEngine.DailyAttendanceEntry(
                date = start.plusDays(day.toLong()),
                status = AttendanceStatus.PRESENT
            )
            listOf(entry, entry) // duplicate entries for each date
        }

        val result = FajrRulesEngine.calculateStreak(
            entries = entries,
            mosqueToday = start.plusDays(29)
        )

        assertEquals(30, result.currentStreak)
        assertEquals(1, result.unlockedBlocks.size)
    }

    @Test
    fun sevenConsecutiveDaysDoesNotUnlockAnyReward() {
        val start = LocalDate.of(2026, 1, 1)
        val entries = (0 until 7).map { day ->
            FajrRulesEngine.DailyAttendanceEntry(
                date = start.plusDays(day.toLong()),
                status = AttendanceStatus.PRESENT
            )
        }

        val result = FajrRulesEngine.calculateStreak(
            entries = entries,
            mosqueToday = start.plusDays(6)
        )

        assertEquals(7, result.currentStreak)
        assertEquals(7, result.progressOutOf30)
        assertEquals(23, result.daysRemainingForSweater)
        assertTrue(result.unlockedBlocks.isEmpty())
    }

    @Test
    fun approvedLeaveBreaksConsecutivePresentStreak() {
        val start = LocalDate.of(2026, 1, 1)
        val entries = (0 until 10).map { day ->
            FajrRulesEngine.DailyAttendanceEntry(
                date = start.plusDays(day.toLong()),
                status = if (day == 7) AttendanceStatus.APPROVED_LEAVE else AttendanceStatus.PRESENT
            )
        }

        val result = FajrRulesEngine.calculateStreak(
            entries = entries,
            mosqueToday = start.plusDays(9)
        )

        assertEquals(2, result.currentStreak)
        assertEquals(7, result.bestStreak)
        assertTrue(result.unlockedBlocks.isEmpty())
    }

    @Test
    fun voidedTransactionIsExcludedAfterOwnerCorrection() {
        val txs = listOf(
            CoinTransaction(
                id = "tx-1",
                studentId = "stu-1",
                attendanceId = "att-1",
                sessionDate = "2026-01-01",
                amount = 20,
                reasonType = "FAJR_PRESENT",
                isVoided = true,
                voidedReason = "Marked wrong student"
            ),
            CoinTransaction(
                id = "tx-2",
                studentId = "stu-1",
                attendanceId = "att-1",
                sessionDate = "2026-01-01",
                amount = -10,
                reasonType = "FAJR_ABSENT",
                isVoided = false
            )
        )

        assertEquals(-10, FajrRulesEngine.calculateNetCoins(txs))
    }

    @Test
    fun rewardStatusReflectsLockedUnlockedDelivered() {
        assertEquals(RewardStatus.LOCKED, FajrRulesEngine.resolveStudentRewardStatus(emptyList()))

        val unlocked = SweaterReward(
            id = "rw-1",
            studentId = "stu-1",
            milestoneCycle = 1,
            achievedStartDate = "2026-01-01",
            achievedEndDate = "2026-01-30",
            status = "UNLOCKED"
        )
        assertEquals(RewardStatus.UNLOCKED, FajrRulesEngine.resolveStudentRewardStatus(listOf(unlocked)))

        val delivered = unlocked.copy(status = "DELIVERED")
        assertEquals(RewardStatus.DELIVERED, FajrRulesEngine.resolveStudentRewardStatus(listOf(delivered)))
    }
}
