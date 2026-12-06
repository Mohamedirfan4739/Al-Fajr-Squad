package com.fajrchampions.data.repository

import com.fajrchampions.data.remote.SupabaseClientProvider
import com.fajrchampions.domain.model.AdminAuditLog
import com.fajrchampions.domain.model.AppLanguage
import com.fajrchampions.domain.model.AppNotification
import com.fajrchampions.domain.model.AppSettings
import com.fajrchampions.domain.model.AttendanceRecord
import com.fajrchampions.domain.model.AttendanceStatus
import com.fajrchampions.domain.model.AuditLog
import com.fajrchampions.domain.model.CoinTransaction
import com.fajrchampions.domain.model.CreateOwnerResult
import com.fajrchampions.domain.model.CreateStudentResult
import com.fajrchampions.domain.model.PrayerSession
import com.fajrchampions.domain.model.Profile
import com.fajrchampions.domain.model.StreakInfo
import com.fajrchampions.domain.model.Student
import com.fajrchampions.domain.model.SweaterReward
import com.fajrchampions.domain.model.TempPasswordResult
import com.fajrchampions.domain.model.UserRole
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

class FajrRepository {

    private val client get() = SupabaseClientProvider.client

    fun isConfigured(): Boolean = SupabaseClientProvider.isConfigured

    private suspend fun ensureSessionLoaded() {
        runCatching { client.auth.loadFromStorage() }
    }

    suspend fun currentSessionUserId(): String? {
        ensureSessionLoaded()
        return client.auth.currentUserOrNull()?.id
    }

    suspend fun bootstrapSession(): Profile? {
        if (!isConfigured()) return null
        ensureSessionLoaded()
        val userId = currentSessionUserId() ?: return null
        return client.postgrest
            .from("profiles")
            .select {
                filter { eq("id", userId) }
            }
            .decodeSingleOrNull<Profile>()
    }

    suspend fun signIn(emailOrStudentId: String, password: String): Profile {
        val trimmed = emailOrStudentId.trim().lowercase()
        if (trimmed.contains("@")) {
            client.auth.signInWith(Email) {
                email = trimmed
                this.password = password
            }
        } else {
            val primaryEmail = "$trimmed@students.fajrsquad.local"
            val legacyEmail = "$trimmed@students.fajrchampions.local"
            try {
                client.auth.signInWith(Email) {
                    email = primaryEmail
                    this.password = password
                }
            } catch (primaryErr: RestException) {
                // Backward compatibility for existing students using @students.fajrchampions.local
                try {
                    client.auth.signInWith(Email) {
                        email = legacyEmail
                        this.password = password
                    }
                } catch (_: RestException) {
                    throw primaryErr
                }
            }
        }

        return fetchCurrentProfile()
            ?: throw IllegalStateException("Profile not found for authenticated account.")
    }

    suspend fun signOut() {
        runCatching { client.auth.signOut() }
    }



    suspend fun fetchCurrentProfile(): Profile? {
        ensureSessionLoaded()
        val userId = currentSessionUserId() ?: return null
        return client.postgrest
            .from("profiles")
            .select {
                filter { eq("id", userId) }
            }
            .decodeSingleOrNull<Profile>()
    }

    suspend fun updateMyPreferences(language: AppLanguage? = null, fcmToken: String? = null) {
        ensureSessionLoaded()
        if (currentSessionUserId() == null) return
        val params = buildJsonObject {
            if (language != null) put("p_preferred_language", language.tag)
            if (fcmToken != null) put("p_fcm_token", fcmToken)
        }
        client.postgrest.rpc("update_my_profile_preferences", params)
    }

    suspend fun fetchAppSettings(): AppSettings {
        return client.postgrest
            .from("app_settings")
            .select {
                filter { eq("id", 1) }
            }
            .decodeSingleOrNull<AppSettings>() ?: AppSettings()
    }

    suspend fun updateAppSettings(
        mosqueNameEn: String,
        mosqueNameTa: String,
        timezone: String,
        fajrStartTime: String,
        fajrEndTime: String
    ): AppSettings {
        requireOwnerRole()
        val params = buildJsonObject {
            put("p_mosque_name_en", mosqueNameEn.trim())
            put("p_mosque_name_ta", mosqueNameTa.trim())
            put("p_timezone", timezone.trim())
            put("p_fajr_start_time", fajrStartTime.trim())
            put("p_fajr_end_time", fajrEndTime.trim())
        }
        return client.postgrest
            .rpc("update_mosque_settings", params)
            .decodeAs<AppSettings>()
    }

    suspend fun updateCoinSettings(
        presentCoins: Int,
        absentCoins: Int,
        approvedLeaveCoins: Int
    ): AppSettings {
        requireOwnerRole()
        val params = buildJsonObject {
            put("p_present_coins", presentCoins)
            put("p_absent_coins", absentCoins)
            put("p_approved_leave_coins", approvedLeaveCoins)
        }
        return client.postgrest
            .rpc("update_coin_settings", params)
            .decodeAs<AppSettings>()
    }

    // ==================== OWNERS ====================

    @Serializable
    private data class CreateOwnerRequest(
        @SerialName("fullName") val fullName: String,
        @SerialName("email") val email: String,
        @SerialName("preferredLanguage") val preferredLanguage: String
    )

    suspend fun fetchAllOwners(): List<Profile> {
        requireOwnerRole()
        return client.postgrest
            .from("profiles")
            .select {
                filter { eq("role", "OWNER") }
                order("created_at", Order.ASCENDING)
            }
            .decodeList<Profile>()
    }

    suspend fun createOwner(
        fullName: String,
        email: String,
        preferredLanguage: AppLanguage
    ): CreateOwnerResult {
        requireOwnerRole()
        val trimmedName = fullName.trim()
        val trimmedEmail = email.trim().lowercase()
        require(trimmedName.length >= 2 && !trimmedName.equals("undefined", ignoreCase = true)) {
            "Owner full name is required."
        }
        require(
            trimmedEmail.contains("@") &&
                trimmedEmail.contains(".") &&
                !trimmedEmail.endsWith(".local")
        ) {
            "A valid email address is required."
        }

        val response = try {
            client.functions.invoke(
                function = "create-owner",
                body = CreateOwnerRequest(
                    fullName = trimmedName,
                    email = trimmedEmail,
                    preferredLanguage = preferredLanguage.tag
                ),
                headers = Headers.build {
                    append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                }
            )
        } catch (ex: RestException) {
            val serverMessage = extractEdgeFunctionError(ex.message)
            val friendly = when (ex.statusCode) {
                404 -> "Edge Function 'create-owner' is not deployed on Supabase. Deploy it first."
                else -> serverMessage.takeIf { !it.isNullOrBlank() } ?: "Owner creation failed (HTTP ${ex.statusCode})."
            }
            throw IllegalStateException(friendly, ex)
        } catch (ex: Exception) {
            throw IllegalStateException(ex.message ?: "Failed to invoke create-owner function.", ex)
        }

        val rawBody = response.bodyAsText()

        if (response.status.value !in 200..299) {
            val serverMessage = extractEdgeFunctionError(rawBody)
            val friendly = when (response.status.value) {
                404 -> "Edge Function 'create-owner' is not deployed on Supabase. Deploy it first."
                else -> serverMessage.takeIf { !it.isNullOrBlank() } ?: "Owner creation failed (HTTP ${response.status.value})."
            }
            throw IllegalStateException(friendly)
        }

        return try {
            SupabaseClientProvider.json.decodeFromString<CreateOwnerResult>(rawBody)
        } catch (ex: SerializationException) {
            val serverMessage = extractEdgeFunctionError(rawBody)
            if (!serverMessage.isNullOrBlank()) {
                throw IllegalStateException(serverMessage, ex)
            } else {
                throw IllegalStateException("Failed to parse create-owner response.", ex)
            }
        }
    }

    suspend fun fetchAdminAuditLogs(): List<AdminAuditLog> {
        requireOwnerRole()
        return client.postgrest
            .from("admin_audit_logs")
            .select {
                order("created_at", Order.DESCENDING)
                limit(50)
            }
            .decodeList<AdminAuditLog>()
    }

    // ==================== STUDENTS ====================

    suspend fun fetchAllStudents(): List<Student> {
        return client.postgrest
            .from("students")
            .select {
                order("full_name", Order.ASCENDING)
            }
            .decodeList<Student>()
    }

    suspend fun fetchMyStudentProfile(): Student? {
        val userId = currentSessionUserId() ?: return null
        return client.postgrest
            .from("students")
            .select {
                filter { eq("profile_id", userId) }
            }
            .decodeSingleOrNull<Student>()
    }

    suspend fun fetchStudentById(studentId: String): Student? {
        return client.postgrest
            .from("students")
            .select {
                filter { eq("id", studentId) }
            }
            .decodeSingleOrNull<Student>()
    }

    @Serializable
    private data class CreateStudentRequest(
        @SerialName("fullName") val fullName: String,
        @SerialName("age") val age: Int,
        @SerialName("guardianName") val guardianName: String,
        @SerialName("guardianPhone") val guardianPhone: String,
        @SerialName("guardianConsent") val guardianConsent: Boolean,
        @SerialName("preferredLanguage") val preferredLanguage: String
    )

    suspend fun createStudentManual(
        fullName: String,
        age: Int,
        guardianName: String,
        guardianPhone: String,
        guardianConsent: Boolean,
        preferredLanguage: AppLanguage
    ): CreateStudentResult {
        requireOwnerRole()
        require(guardianConsent) { "Guardian consent is required." }
        val trimmedName = fullName.trim()
        require(trimmedName.isNotBlank() && !trimmedName.equals("undefined", ignoreCase = true)) {
            "Student full name is required."
        }
        val trimmedGuardian = guardianName.trim()
        require(trimmedGuardian.isNotBlank() && !trimmedGuardian.equals("undefined", ignoreCase = true)) {
            "Parent / Guardian name is required."
        }
        val trimmedPhone = guardianPhone.trim()
        require(trimmedPhone.isNotBlank() && !trimmedPhone.equals("undefined", ignoreCase = true)) {
            "Guardian phone number is required."
        }

        val response = try {
            client.functions.invoke(
                function = "create-student",
                body = CreateStudentRequest(
                    fullName = trimmedName,
                    age = age,
                    guardianName = trimmedGuardian,
                    guardianPhone = trimmedPhone,
                    guardianConsent = guardianConsent,
                    preferredLanguage = preferredLanguage.tag
                ),
                headers = Headers.build {
                    append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                }
            )
        } catch (ex: RestException) {
            val serverMessage = extractEdgeFunctionError(ex.message)
            val friendly = when (ex.statusCode) {
                404 -> "Edge Function 'create-student' is not deployed on Supabase. Deploy it first."
                else -> serverMessage.takeIf { !it.isNullOrBlank() } ?: "Student registration failed (HTTP ${ex.statusCode})."
            }
            throw IllegalStateException(friendly, ex)
        } catch (ex: Exception) {
            throw IllegalStateException(ex.message ?: "Failed to invoke student registration function.", ex)
        }

        val rawBody = response.bodyAsText()

        if (response.status.value !in 200..299) {
            val serverMessage = extractEdgeFunctionError(rawBody)
            val friendly = when (response.status.value) {
                404 -> "Edge Function 'create-student' is not deployed on Supabase. Deploy it first."
                else -> serverMessage.takeIf { !it.isNullOrBlank() } ?: "Student registration failed (HTTP ${response.status.value})."
            }
            throw IllegalStateException(friendly)
        }

        return try {
            SupabaseClientProvider.json.decodeFromString<CreateStudentResult>(rawBody)
        } catch (ex: SerializationException) {
            val serverMessage = extractEdgeFunctionError(rawBody)
            if (!serverMessage.isNullOrBlank()) {
                throw IllegalStateException(serverMessage, ex)
            } else {
                throw IllegalStateException("Failed to parse student registration response.", ex)
            }
        }
    }

    private fun extractEdgeFunctionError(rawBody: String?): String? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            val obj = SupabaseClientProvider.json.parseToJsonElement(rawBody.trim()).jsonObject
            obj["error"]?.jsonPrimitive?.content
                ?: obj["message"]?.jsonPrimitive?.content
                ?: obj["msg"]?.jsonPrimitive?.content
        }.getOrNull() ?: rawBody.trim()
    }

    suspend fun updateStudentDetails(
        studentId: String,
        fullName: String,
        age: Int,
        guardianName: String,
        guardianPhone: String,
        isActive: Boolean
    ) {
        requireOwnerRole()
        client.postgrest.from("students").update(
            buildJsonObject {
                put("full_name", fullName.trim())
                put("age", age)
                put("guardian_name", guardianName.trim())
                put("guardian_phone", guardianPhone.trim())
                put("is_active", isActive)
            }
        ) {
            filter { eq("id", studentId) }
        }
    }

    @Serializable
    private data class ResetStudentPasswordRequest(
        @SerialName("studentId") val studentId: String
    )

    suspend fun generateStudentTempPassword(studentId: String): TempPasswordResult {
        requireOwnerRole()
        require(studentId.isNotBlank()) { "Student ID is required." }

        val response = try {
            client.functions.invoke(
                function = "reset-password",
                body = ResetStudentPasswordRequest(studentId = studentId),
                headers = Headers.build {
                    append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                }
            )
        } catch (ex: RestException) {
            val serverMessage = extractEdgeFunctionError(ex.message)
            val friendly = serverMessage.takeIf { !it.isNullOrBlank() }
                ?: if (ex.statusCode == 404) "Edge Function 'reset-password' is not deployed on Supabase. Deploy it first."
                else "Password generation failed (HTTP ${ex.statusCode})."
            throw IllegalStateException(friendly, ex)
        } catch (ex: Exception) {
            throw IllegalStateException(ex.message ?: "Failed to invoke password generation function.", ex)
        }

        val rawBody = response.bodyAsText()

        if (response.status.value !in 200..299) {
            val serverMessage = extractEdgeFunctionError(rawBody)
            val friendly = serverMessage.takeIf { !it.isNullOrBlank() }
                ?: if (response.status.value == 404) "Edge Function 'reset-password' is not deployed on Supabase. Deploy it first."
                else "Password generation failed (HTTP ${response.status.value})."
            throw IllegalStateException(friendly)
        }

        return try {
            SupabaseClientProvider.json.decodeFromString<TempPasswordResult>(rawBody)
        } catch (ex: SerializationException) {
            val serverMessage = extractEdgeFunctionError(rawBody)
            if (!serverMessage.isNullOrBlank()) {
                throw IllegalStateException(serverMessage, ex)
            } else {
                throw IllegalStateException("Failed to parse password generation response.", ex)
            }
        }
    }

    // ==================== SESSIONS & ATTENDANCE ====================

    suspend fun fetchLatestSession(): PrayerSession? {
        return client.postgrest
            .from("prayer_sessions")
            .select {
                order("session_date", Order.DESCENDING)
                limit(1)
            }
            .decodeSingleOrNull<PrayerSession>()
    }

    suspend fun fetchSessionByDate(sessionDate: String): PrayerSession? {
        return client.postgrest
            .from("prayer_sessions")
            .select {
                filter { eq("session_date", sessionDate) }
            }
            .decodeSingleOrNull<PrayerSession>()
    }

    suspend fun openOrGetFajrSession(sessionDate: String): PrayerSession {
        requireOwnerRole()
        val parsedDate = runCatching { java.time.LocalDate.parse(sessionDate) }
            .getOrElse { throw IllegalArgumentException("Attendance date must use YYYY-MM-DD.", it) }
        require(parsedDate.toString() == sessionDate) { "Attendance date must use YYYY-MM-DD." }
        val params = buildJsonObject {
            put("p_session_date", parsedDate.toString())
        }
        return try {
            client.postgrest
                .rpc("get_or_open_fajr_session", params)
                .decodeAs<PrayerSession>()
        } catch (error: RestException) {
            val message = if (error.message.orEmpty().contains("Could not find the function", ignoreCase = true)) {
                "Attendance setup is missing on Supabase. Apply migration 007_get_or_open_fajr_session_schema_cache.sql, then retry."
            } else {
                "Could not open the attendance date. Please retry or contact the mosque Owner."
            }
            // RestException.message includes request headers in this client version; never show or log it.
            throw IllegalStateException(message)
        }
    }

    suspend fun openOrGetTodayFajrSession(): PrayerSession {
        requireOwnerRole()
        val timezone = fetchAppSettings().timezone
        val today = runCatching { java.time.LocalDate.now(java.time.ZoneId.of(timezone)) }
            .getOrElse { java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")) }
        return openOrGetFajrSession(today.toString())
    }

    suspend fun fetchAttendanceForSession(sessionId: String): List<AttendanceRecord> {
        return client.postgrest
            .from("attendance")
            .select {
                filter { eq("session_id", sessionId) }
            }
            .decodeList<AttendanceRecord>()
    }

    suspend fun fetchAttendanceForMonth(studentId: String, month: String): List<AttendanceRecord> {
        require(studentId.isNotBlank())
        val start = java.time.YearMonth.parse(month).atDay(1).toString()
        val end = java.time.YearMonth.parse(month).atEndOfMonth().toString()
        return client.postgrest.from("attendance").select {
            filter {
                eq("student_id", studentId)
                gte("session_date", start)
                lte("session_date", end)
            }
            order("session_date", Order.ASCENDING)
        }.decodeList<AttendanceRecord>()
    }

    suspend fun fetchAttendanceHistory(studentId: String? = null, limitCount: Long = 200): List<AttendanceRecord> {
        return client.postgrest
            .from("attendance")
            .select {
                if (studentId != null) {
                    filter { eq("student_id", studentId) }
                }
                order("session_date", Order.DESCENDING)
                limit(limitCount)
            }
            .decodeList<AttendanceRecord>()
    }

    suspend fun markBatchAttendance(
        sessionId: String,
        marks: Map<String, AttendanceStatus>
    ): Int {
        requireOwnerRole()
        if (marks.isEmpty()) return 0
        val entriesJson = JsonArray(
            marks.entries.map { (studentId, status) ->
                buildJsonObject {
                    put("student_id", studentId)
                    put("status", status.name)
                }
            }
        )
        val params = buildJsonObject {
            put("p_session_id", sessionId)
            put("p_entries", entriesJson)
        }
        return client.postgrest
            .rpc("mark_batch_fajr_attendance", params)
            .decodeAs<Int>()
    }

    suspend fun closeFajrSession(sessionId: String): Int {
        requireOwnerRole()
        val params = buildJsonObject {
            put("p_session_id", sessionId)
        }
        return client.postgrest
            .rpc("close_fajr_session", params)
            .decodeAs<Int>()
    }

    suspend fun correctAttendance(
        attendanceId: String,
        newStatus: AttendanceStatus,
        reason: String
    ): AttendanceRecord {
        requireOwnerRole()
        require(reason.trim().length >= 3) { "Correction reason is mandatory (minimum 3 characters)." }
        val params = buildJsonObject {
            put("p_attendance_id", attendanceId)
            put("p_new_status", newStatus.name)
            put("p_reason", reason.trim())
        }
        return client.postgrest
            .rpc("correct_fajr_attendance", params)
            .decodeAs<AttendanceRecord>()
    }

    suspend fun fetchAuditLogs(studentId: String? = null): List<AuditLog> {
        return client.postgrest
            .from("audit_logs")
            .select {
                if (studentId != null) {
                    filter { eq("student_id", studentId) }
                }
                order("created_at", Order.DESCENDING)
                limit(100)
            }
            .decodeList<AuditLog>()
    }

    // ==================== COINS, STREAKS & SWEATER REWARDS ====================

    suspend fun fetchCoinTransactionsForMonth(studentId: String, month: String): List<CoinTransaction> {
        require(studentId.isNotBlank())
        val range = java.time.YearMonth.parse(month)
        return client.postgrest.from("coin_transactions").select {
            filter {
                eq("student_id", studentId)
                gte("session_date", range.atDay(1).toString())
                lte("session_date", range.atEndOfMonth().toString())
            }
            order("created_at", Order.ASCENDING)
        }.decodeList<CoinTransaction>()
    }

    suspend fun fetchCoinTransactions(studentId: String? = null): List<CoinTransaction> {
        return client.postgrest
            .from("coin_transactions")
            .select {
                if (studentId != null) {
                    filter { eq("student_id", studentId) }
                }
                order("session_date", Order.DESCENDING)
                order("created_at", Order.DESCENDING)
                limit(200)
            }
            .decodeList<CoinTransaction>()
    }

    suspend fun fetchStreakInfo(studentId: String): StreakInfo? {
        return client.postgrest
            .from("streaks")
            .select {
                filter { eq("student_id", studentId) }
            }
            .decodeSingleOrNull<StreakInfo>()
    }

    suspend fun fetchSweaterRewards(studentId: String? = null): List<SweaterReward> {
        return client.postgrest
            .from("rewards")
            .select {
                if (studentId != null) {
                    filter { eq("student_id", studentId) }
                }
                order("unlocked_at", Order.DESCENDING)
            }
            .decodeList<SweaterReward>()
    }

    suspend fun markSweaterDelivered(rewardId: String, notes: String?): SweaterReward {
        requireOwnerRole()
        val params = buildJsonObject {
            put("p_reward_id", rewardId)
            if (!notes.isNullOrBlank()) put("p_notes", notes.trim())
        }
        return client.postgrest
            .rpc("mark_sweater_delivered", params)
            .decodeAs<SweaterReward>()
    }

    // ==================== NOTIFICATIONS ====================

    suspend fun fetchMyNotifications(): List<AppNotification> {
        val userId = currentSessionUserId() ?: return emptyList()
        return client.postgrest
            .from("notifications")
            .select {
                filter { eq("recipient_user_id", userId) }
                order("created_at", Order.DESCENDING)
                limit(100)
            }
            .decodeList<AppNotification>()
    }

    suspend fun markNotificationRead(notificationId: String) {
        val params = buildJsonObject {
            put("p_notification_id", notificationId)
        }
        client.postgrest.rpc("mark_notification_read", params)
    }

    private suspend fun requireOwnerRole() {
        val profile = fetchCurrentProfile()
        if (profile?.userRole != UserRole.OWNER || !profile.isActive) {
            throw SecurityException("Only the authorized Mosque Owner can perform this action.")
        }
    }
}
