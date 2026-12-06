package com.fajrchampions.domain.rules

import com.fajrchampions.domain.model.AppSettings
import com.fajrchampions.domain.model.AttendanceStatus
import com.fajrchampions.domain.model.CoinTransaction
import com.fajrchampions.domain.model.PrayerType
import com.fajrchampions.domain.model.RewardStatus
import com.fajrchampions.domain.model.SweaterReward
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pure domain rules for Al-Fajr Squad.
 *
 * STRICT RULES:
 * 1. Track ONLY Fajr prayer.
 * 2. Default Present = +20, Absent = -10, Approved Leave = -10 (Owner-configurable in Supabase).
 * 3. NO bonus points/coins under any circumstances.
 * 4. 30 consecutive Present days = ONE Sweater reward only (zero bonus coins).
 */
object FajrRulesEngine {

    const val PRESENT_COINS: Int = 20
    const val ABSENT_COINS: Int = -10
    const val APPROVED_LEAVE_COINS: Int = -10
    const val SWEATER_STREAK_TARGET_DAYS: Int = 30

    private val VALID_COIN_REASON_TYPES = setOf(
        "FAJR_PRESENT",
        "FAJR_ABSENT",
        "FAJR_APPROVED_LEAVE"
    )

    val supportedPrayers: Set<PrayerType> = setOf(PrayerType.FAJR)

    fun coinsForStatus(
        status: AttendanceStatus,
        settings: AppSettings = AppSettings()
    ): Int = when (status) {
        AttendanceStatus.PRESENT -> settings.presentCoins
        AttendanceStatus.ABSENT -> settings.absentCoins
        AttendanceStatus.APPROVED_LEAVE -> settings.approvedLeaveCoins
    }

    fun validateCoinSettings(
        presentCoins: Int,
        absentCoins: Int,
        approvedLeaveCoins: Int
    ): Boolean {
        return presentCoins in 1..1000 &&
            absentCoins in -1000..0 &&
            approvedLeaveCoins in -1000..0
    }

    fun formatCoinDelta(amount: Int): String =
        if (amount > 0) "+$amount" else "$amount"

    fun formatSubmissionTimestamp(
        isoTimestamp: String?,
        timezone: String = "Asia/Kolkata"
    ): String {
        if (isoTimestamp.isNullOrBlank()) return ""
        return runCatching {
            val odt = OffsetDateTime.parse(isoTimestamp.trim())
            val zone = runCatching { ZoneId.of(timezone) }.getOrDefault(ZoneId.systemDefault())
            odt.atZoneSameInstant(zone).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        }.getOrElse {
            isoTimestamp.trim().take(16).replace("T", " ")
        }
    }

    fun filterUnmarkedBatchMarks(
        marks: Map<String, AttendanceStatus>,
        alreadySavedStudentIds: Set<String>
    ): Map<String, AttendanceStatus> =
        marks.filterKeys { studentId -> studentId !in alreadySavedStudentIds }

    fun calculateNetCoins(transactions: List<CoinTransaction>): Int =
        transactions
            .filter { !it.isVoided }
            .sumOf { tx ->
                require(tx.reasonType in VALID_COIN_REASON_TYPES && tx.amount in -1000..1000) {
                    "Only official Fajr attendance coin transactions are permitted, found ${tx.reasonType} (${tx.amount})"
                }
                tx.amount
            }

    data class DailyAttendanceEntry(
        val date: LocalDate,
        val status: AttendanceStatus
    )

    data class StreakMilestoneBlock(
        val milestoneCycle: Int,
        val startDate: LocalDate,
        val endDate: LocalDate
    )

    data class StreakCalculationResult(
        val currentStreak: Int,
        val bestStreak: Int,
        val progressOutOf30: Int,
        val daysRemainingForSweater: Int,
        val unlockedBlocks: List<StreakMilestoneBlock>
    )

    /**
     * Deterministically computes consecutive Fajr Present streak and 30-day sweater milestones.
     * Prevents duplicate milestones for identical 30-day blocks.
     */
    fun calculateStreak(
        entries: List<DailyAttendanceEntry>,
        mosqueToday: LocalDate
    ): StreakCalculationResult {
        val sortedUnique = entries
            .associateBy { it.date }
            .toSortedMap()

        var runLength = 0
        var prevDate: LocalDate? = null
        var bestStreak = 0
        val milestones = mutableListOf<StreakMilestoneBlock>()

        for ((date, entry) in sortedUnique) {
            if (entry.status == AttendanceStatus.PRESENT) {
                runLength = if (prevDate != null && date == prevDate.plusDays(1)) {
                    runLength + 1
                } else {
                    1
                }
                prevDate = date
                if (runLength > bestStreak) {
                    bestStreak = runLength
                }

                if (runLength > 0 && runLength % SWEATER_STREAK_TARGET_DAYS == 0) {
                    val blockEnd = date
                    val blockStart = date.minusDays((SWEATER_STREAK_TARGET_DAYS - 1).toLong())
                    if (milestones.none { it.endDate == blockEnd }) {
                        milestones += StreakMilestoneBlock(
                            milestoneCycle = milestones.size + 1,
                            startDate = blockStart,
                            endDate = blockEnd
                        )
                    }
                }
            } else {
                // ABSENT or APPROVED_LEAVE breaks consecutive Present streak
                runLength = 0
                prevDate = null
            }
        }

        // If latest Present was before yesterday, consecutive streak has lapsed
        if (prevDate != null && prevDate.isBefore(mosqueToday.minusDays(1))) {
            runLength = 0
        }

        val progress = when {
            runLength <= 0 -> 0
            runLength % SWEATER_STREAK_TARGET_DAYS == 0 -> SWEATER_STREAK_TARGET_DAYS
            else -> runLength % SWEATER_STREAK_TARGET_DAYS
        }

        val remaining = if (progress == SWEATER_STREAK_TARGET_DAYS) {
            0
        } else {
            SWEATER_STREAK_TARGET_DAYS - progress
        }

        return StreakCalculationResult(
            currentStreak = runLength,
            bestStreak = bestStreak,
            progressOutOf30 = progress,
            daysRemainingForSweater = remaining,
            unlockedBlocks = milestones
        )
    }

    fun resolveStudentRewardStatus(rewards: List<SweaterReward>): RewardStatus {
        if (rewards.any { it.rewardStatus == RewardStatus.UNLOCKED }) {
            return RewardStatus.UNLOCKED
        }
        if (rewards.any { it.rewardStatus == RewardStatus.DELIVERED }) {
            return RewardStatus.DELIVERED
        }
        return RewardStatus.LOCKED
    }
}
