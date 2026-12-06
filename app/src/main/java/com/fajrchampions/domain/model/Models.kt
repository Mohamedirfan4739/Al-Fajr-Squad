package com.fajrchampions.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class UserRole {
    OWNER,
    STUDENT
}

enum class PrayerType {
    FAJR
}

enum class AttendanceStatus {
    PRESENT,
    ABSENT,
    APPROVED_LEAVE
}

enum class SessionStatus {
    OPEN,
    CLOSED
}

enum class RewardStatus {
    LOCKED,
    UNLOCKED,
    DELIVERED
}

enum class AppLanguage(val tag: String) {
    TAMIL("ta"),
    ENGLISH("en");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            if (tag == "en") ENGLISH else TAMIL
    }
}

@Serializable
data class Profile(
    val id: String,
    val role: String,
    @SerialName("full_name") val fullName: String,
    val email: String? = null,
    @SerialName("preferred_language") val preferredLanguage: String = "ta",
    @SerialName("fcm_token") val fcmToken: String? = null,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("created_by") val createdBy: String? = null
) {
    val userRole: UserRole
        get() = if (role == "OWNER") UserRole.OWNER else UserRole.STUDENT

    val safeFullName: String
        get() {
            val trimmed = fullName.trim()
            return if (trimmed.isEmpty() || trimmed.equals("undefined", ignoreCase = true) || trimmed.equals("null", ignoreCase = true)) {
                ""
            } else {
                trimmed
            }
        }
}

@Serializable
data class Student(
    val id: String,
    @SerialName("profile_id") val profileId: String,
    @SerialName("student_code") val studentCode: String,
    @SerialName("full_name") val fullName: String,
    val age: Int,
    @SerialName("guardian_name") val guardianName: String,
    @SerialName("guardian_phone") val guardianPhone: String,
    @SerialName("guardian_consent") val guardianConsent: Boolean,
    val gmail: String? = null,
    @SerialName("coin_balance") val coinBalance: Int = 0,
    @SerialName("current_streak") val currentStreak: Int = 0,
    @SerialName("best_streak") val bestStreak: Int = 0,
    @SerialName("total_present") val totalPresent: Int = 0,
    @SerialName("total_absent") val totalAbsent: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null
) {
    val safeFullName: String
        get() {
            val trimmed = fullName.trim()
            return if (trimmed.isEmpty() || trimmed.equals("undefined", ignoreCase = true) || trimmed.equals("null", ignoreCase = true)) {
                ""
            } else {
                trimmed
            }
        }
}

@Serializable
data class AppSettings(
    val id: Int = 1,
    @SerialName("mosque_name_en") val mosqueNameEn: String = "Masjid Al-Fajr",
    @SerialName("mosque_name_ta") val mosqueNameTa: String = "மஸ்ஜித் அல்-பஜ்ர்",
    val timezone: String = "Asia/Kolkata",
    @SerialName("fajr_start_time") val fajrStartTime: String = "05:00",
    @SerialName("fajr_end_time") val fajrEndTime: String = "06:15",
    @SerialName("auto_close_note") val autoCloseNote: String = "",
    @SerialName("present_coins") val presentCoins: Int = 20,
    @SerialName("absent_coins") val absentCoins: Int = -10,
    @SerialName("approved_leave_coins") val approvedLeaveCoins: Int = -10
)

@Serializable
data class PrayerSession(
    val id: String,
    @SerialName("session_date") val sessionDate: String,
    @SerialName("prayer_type") val prayerType: String = "FAJR",
    val status: String = "OPEN",
    @SerialName("opened_at") val openedAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null
) {
    val sessionStatus: SessionStatus
        get() = if (status == "CLOSED") SessionStatus.CLOSED else SessionStatus.OPEN
}

@Serializable
data class AttendanceRecord(
    val id: String,
    @SerialName("session_id") val sessionId: String,
    @SerialName("student_id") val studentId: String,
    @SerialName("session_date") val sessionDate: String,
    val status: String,
    @SerialName("marked_at") val markedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
) {
    val attendanceStatus: AttendanceStatus
        get() = when (status) {
            "PRESENT" -> AttendanceStatus.PRESENT
            "APPROVED_LEAVE" -> AttendanceStatus.APPROVED_LEAVE
            else -> AttendanceStatus.ABSENT
        }
}

@Serializable
data class CoinTransaction(
    val id: String,
    @SerialName("student_id") val studentId: String,
    @SerialName("attendance_id") val attendanceId: String,
    @SerialName("session_date") val sessionDate: String,
    val amount: Int,
    @SerialName("reason_type") val reasonType: String,
    @SerialName("is_voided") val isVoided: Boolean = false,
    @SerialName("voided_reason") val voidedReason: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class StreakInfo(
    @SerialName("student_id") val studentId: String,
    @SerialName("current_streak") val currentStreak: Int = 0,
    @SerialName("best_streak") val bestStreak: Int = 0,
    @SerialName("streak_start_date") val streakStartDate: String? = null,
    @SerialName("last_present_date") val lastPresentDate: String? = null,
    @SerialName("completed_30_day_cycles") val completed30DayCycles: Int = 0
)

@Serializable
data class SweaterReward(
    val id: String,
    @SerialName("student_id") val studentId: String,
    @SerialName("reward_type") val rewardType: String = "SWEATER",
    @SerialName("milestone_cycle") val milestoneCycle: Int,
    @SerialName("streak_days_achieved") val streakDaysAchieved: Int = 30,
    @SerialName("achieved_start_date") val achievedStartDate: String,
    @SerialName("achieved_end_date") val achievedEndDate: String,
    val status: String = "UNLOCKED",
    @SerialName("unlocked_at") val unlockedAt: String? = null,
    @SerialName("delivered_at") val deliveredAt: String? = null,
    @SerialName("delivery_notes") val deliveryNotes: String? = null
) {
    val rewardStatus: RewardStatus
        get() = when (status) {
            "DELIVERED" -> RewardStatus.DELIVERED
            "UNLOCKED" -> RewardStatus.UNLOCKED
            else -> RewardStatus.LOCKED
        }
}

@Serializable
data class AuditLog(
    val id: String,
    @SerialName("attendance_id") val attendanceId: String,
    @SerialName("student_id") val studentId: String,
    @SerialName("session_date") val sessionDate: String,
    @SerialName("action_type") val actionType: String,
    @SerialName("previous_status") val previousStatus: String,
    @SerialName("new_status") val newStatus: String,
    @SerialName("previous_coin_amount") val previousCoinAmount: Int,
    @SerialName("new_coin_amount") val newCoinAmount: Int,
    val reason: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class AppNotification(
    val id: String,
    @SerialName("recipient_user_id") val recipientUserId: String,
    @SerialName("student_id") val studentId: String? = null,
    val type: String,
    @SerialName("title_en") val titleEn: String,
    @SerialName("title_ta") val titleTa: String,
    @SerialName("body_en") val bodyEn: String,
    @SerialName("body_ta") val bodyTa: String,
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class StudentCredentials(
    @SerialName("studentCode") val studentCode: String,
    @SerialName("loginEmail") val loginEmail: String,
    @SerialName("temporaryPassword") val temporaryPassword: String
)

@Serializable
@SerialName("com.fajrchampions.domain.model.CreateStudentDTO")
data class CreateStudentResult(
    @SerialName("student") val student: Student,
    @SerialName("credentials") val credentials: StudentCredentials
)

typealias CreateStudentDTO = CreateStudentResult

@Serializable
data class OwnerCredentials(
    @SerialName("fullName") val fullName: String,
    @SerialName("email") val email: String,
    @SerialName("temporaryPassword") val temporaryPassword: String
)

@Serializable
data class CreateOwnerResult(
    @SerialName("owner") val owner: Profile,
    @SerialName("credentials") val credentials: OwnerCredentials
)

@Serializable
data class AdminAuditLog(
    val id: String,
    @SerialName("actor_user_id") val actorUserId: String,
    @SerialName("action_type") val actionType: String,
    @SerialName("target_id") val targetId: String? = null,
    val summary: String,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class TempPasswordResult(
    @SerialName("success") val success: Boolean,
    @SerialName("temporaryPassword") val temporaryPassword: String,
    @SerialName("studentCode") val studentCode: String,
    @SerialName("fullName") val fullName: String
)
