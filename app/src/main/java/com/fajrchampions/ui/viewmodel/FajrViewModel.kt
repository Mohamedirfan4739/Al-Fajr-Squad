package com.fajrchampions.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fajrchampions.data.local.LanguagePreferences
import com.fajrchampions.data.repository.FajrRepository
import com.fajrchampions.domain.model.AdminAuditLog
import com.fajrchampions.domain.model.AppLanguage
import com.fajrchampions.domain.model.AppNotification
import com.fajrchampions.domain.model.AppSettings
import com.fajrchampions.domain.model.AppTheme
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
import com.fajrchampions.domain.rules.FajrRulesEngine
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

data class FajrUiState(
    val isBootstrapping: Boolean = true,
    val isLoading: Boolean = false,
    val isConfigured: Boolean = true,
    val language: AppLanguage = AppLanguage.TAMIL,
    val appTheme: AppTheme = AppTheme.SYSTEM,
    val currentProfile: Profile? = null,
    val appSettings: AppSettings = AppSettings(),
    val students: List<Student> = emptyList(),
    val myStudent: Student? = null,
    val selectedStudent: Student? = null,
    val selectedAttendanceDate: String = LocalDate.now().toString(),
    val selectedSession: PrayerSession? = null,
    val selectedSessionAttendance: List<AttendanceRecord> = emptyList(),
    val latestSession: PrayerSession? = null,
    val sessionAttendance: List<AttendanceRecord> = emptyList(),
    val attendanceHistory: List<AttendanceRecord> = emptyList(),
    val calendarAttendance: List<AttendanceRecord> = emptyList(),
    val calendarCoinTransactions: List<CoinTransaction> = emptyList(),
    val coinTransactions: List<CoinTransaction> = emptyList(),
    val streakInfo: StreakInfo? = null,
    val rewards: List<SweaterReward> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val adminAuditLogs: List<AdminAuditLog> = emptyList(),
    val owners: List<Profile> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val lastCreatedStudent: CreateStudentResult? = null,
    val lastCreatedOwner: CreateOwnerResult? = null,
    val lastGeneratedTempPassword: TempPasswordResult? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class FajrViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = FajrRepository()
    private val languagePrefs = LanguagePreferences(application.applicationContext)

    private val _uiState = MutableStateFlow(
        FajrUiState(isConfigured = repository.isConfigured())
    )
    val uiState: StateFlow<FajrUiState> = _uiState.asStateFlow()

    private var hasCustomSelectedDate: Boolean = false

    init {
        viewModelScope.launch {
            languagePrefs.languageFlow.collect { lang ->
                _uiState.update { it.copy(language = lang) }
            }
        }
        viewModelScope.launch {
            languagePrefs.themeFlow.collect { theme ->
                _uiState.update { it.copy(appTheme = theme) }
            }
        }
        bootstrapSession()
    }

    fun bootstrapSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBootstrapping = true, errorMessage = null) }
            if (!repository.isConfigured()) {
                _uiState.update { it.copy(isBootstrapping = false, isConfigured = false) }
                return@launch
            }
            runCatching {
                val profile = repository.bootstrapSession()
                if (profile != null) {
                    syncFcmTokenSafely()
                    loadDashboardForProfile(profile)
                } else {
                    _uiState.update { it.copy(currentProfile = null, isBootstrapping = false) }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBootstrapping = false,
                        currentProfile = null,
                        errorMessage = err.message
                    )
                }
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            languagePrefs.setLanguage(language)
            _uiState.update { it.copy(language = language) }
            runCatching { repository.updateMyPreferences(language = language) }
        }
    }

    fun setAppTheme(theme: AppTheme) {
        viewModelScope.launch {
            languagePrefs.setTheme(theme)
            _uiState.update { it.copy(appTheme = theme) }
        }
    }

    fun signIn(emailOrStudentId: String, password: String) {
        if (!repository.isConfigured()) {
            _uiState.update { it.copy(errorMessage = "Supabase URL / Anon Key missing in local.properties") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            runCatching {
                val profile = repository.signIn(emailOrStudentId, password)
                syncFcmTokenSafely()
                loadDashboardForProfile(profile)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.localizedMessage ?: "Login failed"
                    )
                }
            }
        }
    }



    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            hasCustomSelectedDate = false
            _uiState.update {
                FajrUiState(
                    isBootstrapping = false,
                    isConfigured = repository.isConfigured(),
                    language = it.language
                )
            }
        }
    }

    fun refreshAll() {
        val profile = _uiState.value.currentProfile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                loadDashboardForProfile(profile)
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    private suspend fun loadDashboardForProfile(profile: Profile) {
        val settings = runCatching { repository.fetchAppSettings() }.getOrDefault(AppSettings())
        val notifications = runCatching { repository.fetchMyNotifications() }.getOrDefault(emptyList())

        if (profile.userRole == UserRole.OWNER) {
            val students = repository.fetchAllStudents()
            val latestSession = repository.fetchLatestSession()
            val sessionAttendance = if (latestSession != null) {
                repository.fetchAttendanceForSession(latestSession.id)
            } else {
                emptyList()
            }
            val activeDate = if (hasCustomSelectedDate && _uiState.value.selectedAttendanceDate.isNotBlank()) {
                _uiState.value.selectedAttendanceDate
            } else {
                mosqueTodayString(settings.timezone)
            }
            val selectedSession = if (latestSession?.sessionDate == activeDate) {
                latestSession
            } else {
                runCatching { repository.fetchSessionByDate(activeDate) }.getOrNull()
            }
            val selectedSessionAttendance = when {
                selectedSession == null -> emptyList()
                selectedSession.id == latestSession?.id -> sessionAttendance
                else -> repository.fetchAttendanceForSession(selectedSession.id)
            }
            val history = repository.fetchAttendanceHistory(limitCount = 200)
            val rewards = repository.fetchSweaterRewards()
            val auditLogs = repository.fetchAuditLogs()
            val owners = runCatching { repository.fetchAllOwners() }.getOrDefault(emptyList())
            val adminAuditLogs = runCatching { repository.fetchAdminAuditLogs() }.getOrDefault(emptyList())

            val activeSelectedId = _uiState.value.selectedStudent?.id
            val refreshedSelected = if (activeSelectedId != null) {
                students.firstOrNull { it.id == activeSelectedId }
                    ?: runCatching { repository.fetchStudentById(activeSelectedId) }.getOrNull()
            } else {
                null
            }
            val refreshedSelectedCoins = if (refreshedSelected != null) {
                runCatching { repository.fetchCoinTransactions(refreshedSelected.id) }
                    .getOrDefault(_uiState.value.coinTransactions)
            } else {
                _uiState.value.coinTransactions
            }

            _uiState.update {
                it.copy(
                    isBootstrapping = false,
                    isLoading = false,
                    currentProfile = profile,
                    appSettings = settings,
                    students = students,
                    selectedStudent = refreshedSelected ?: it.selectedStudent,
                    coinTransactions = refreshedSelectedCoins,
                    selectedAttendanceDate = activeDate,
                    selectedSession = selectedSession,
                    selectedSessionAttendance = selectedSessionAttendance,
                    latestSession = latestSession,
                    sessionAttendance = sessionAttendance,
                    attendanceHistory = history,
                    rewards = rewards,
                    auditLogs = auditLogs,
                    adminAuditLogs = adminAuditLogs,
                    owners = owners,
                    notifications = notifications
                )
            }
        } else {
            val myStudent = repository.fetchMyStudentProfile()
            val studentId = myStudent?.id
            val history = if (studentId != null) repository.fetchAttendanceHistory(studentId) else emptyList()
            val coins = if (studentId != null) repository.fetchCoinTransactions(studentId) else emptyList()
            val streak = if (studentId != null) repository.fetchStreakInfo(studentId) else null
            val rewards = if (studentId != null) repository.fetchSweaterRewards(studentId) else emptyList()
            val latestSession = repository.fetchLatestSession()

            _uiState.update {
                it.copy(
                    isBootstrapping = false,
                    isLoading = false,
                    currentProfile = profile,
                    appSettings = settings,
                    myStudent = myStudent,
                    selectedStudent = myStudent,
                    latestSession = latestSession,
                    attendanceHistory = history,
                    coinTransactions = coins,
                    streakInfo = streak,
                    rewards = rewards,
                    notifications = notifications
                )
            }
        }
    }

    fun loadAttendanceCalendarMonth(studentId: String, month: String) {
        viewModelScope.launch {
            runCatching {
                val records = repository.fetchAttendanceForMonth(studentId, month)
                val transactions = repository.fetchCoinTransactionsForMonth(studentId, month)
                _uiState.update {
                    it.copy(calendarAttendance = records, calendarCoinTransactions = transactions)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun selectStudent(studentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val student = repository.fetchStudentById(studentId)
                val history = repository.fetchAttendanceHistory(studentId)
                val coins = repository.fetchCoinTransactions(studentId)
                val streak = repository.fetchStreakInfo(studentId)
                val rewards = repository.fetchSweaterRewards(studentId)
                val audits = if (_uiState.value.currentProfile?.userRole == UserRole.OWNER) {
                    repository.fetchAuditLogs(studentId)
                } else {
                    emptyList()
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        selectedStudent = student,
                        attendanceHistory = history,
                        coinTransactions = coins,
                        streakInfo = streak,
                        rewards = rewards,
                        auditLogs = audits
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun createStudentManual(
        fullName: String,
        age: Int,
        guardianName: String,
        guardianPhone: String,
        guardianConsent: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, lastCreatedStudent = null)
            }
            runCatching {
                val result = repository.createStudentManual(
                    fullName = fullName,
                    age = age,
                    guardianName = guardianName,
                    guardianPhone = guardianPhone,
                    guardianConsent = guardianConsent,
                    preferredLanguage = _uiState.value.language
                )
                val students = repository.fetchAllStudents()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        students = students,
                        lastCreatedStudent = result
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun clearCreatedStudent() {
        _uiState.update { it.copy(lastCreatedStudent = null) }
    }

    fun updateStudentDetails(
        studentId: String,
        fullName: String,
        age: Int,
        guardianName: String,
        guardianPhone: String,
        isActive: Boolean
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.updateStudentDetails(
                    studentId = studentId,
                    fullName = fullName,
                    age = age,
                    guardianName = guardianName,
                    guardianPhone = guardianPhone,
                    isActive = isActive
                )
                val updated = repository.fetchStudentById(studentId)
                val all = repository.fetchAllStudents()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        selectedStudent = updated,
                        students = all,
                        infoMessage = "Student details updated."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun generateStudentTempPassword(studentId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null, lastGeneratedTempPassword = null) }
            runCatching {
                val result = repository.generateStudentTempPassword(studentId)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        lastGeneratedTempPassword = result
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun clearTempPasswordResult() {
        _uiState.update { it.copy(lastGeneratedTempPassword = null) }
    }

    private fun mosqueTodayString(timezone: String): String {
        return runCatching {
            LocalDate.now(ZoneId.of(timezone)).toString()
        }.getOrElse {
            LocalDate.now().toString()
        }
    }

    fun selectAttendanceDate(date: String) {
        hasCustomSelectedDate = true
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedAttendanceDate = date,
                    isLoading = true,
                    errorMessage = null,
                    infoMessage = null
                )
            }
            runCatching {
                val session = repository.fetchSessionByDate(date)
                val attendance = if (session != null) {
                    repository.fetchAttendanceForSession(session.id)
                } else {
                    emptyList()
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        selectedAttendanceDate = date,
                        selectedSession = session,
                        selectedSessionAttendance = attendance
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun openSessionForSelectedDate(date: String = _uiState.value.selectedAttendanceDate) {
        hasCustomSelectedDate = true
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            runCatching {
                val session = repository.openOrGetFajrSession(date)
                val attendance = repository.fetchAttendanceForSession(session.id)
                val latest = _uiState.value.latestSession
                val shouldUpdateLatest = latest == null || session.sessionDate >= latest.sessionDate
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        selectedAttendanceDate = session.sessionDate,
                        selectedSession = session,
                        selectedSessionAttendance = attendance,
                        latestSession = if (shouldUpdateLatest) session else it.latestSession,
                        sessionAttendance = if (shouldUpdateLatest) attendance else it.sessionAttendance
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun openTodaySession() {
        openSessionForSelectedDate(mosqueTodayString(_uiState.value.appSettings.timezone))
    }

    fun saveBatchAttendance(sessionId: String, marks: Map<String, AttendanceStatus>) {
        if (marks.isEmpty() || _uiState.value.isLoading) return
        val alreadySavedIds = _uiState.value.selectedSessionAttendance
            .filter { it.sessionId == sessionId }
            .map { it.studentId }
            .toSet()
        val filteredMarks = FajrRulesEngine.filterUnmarkedBatchMarks(marks, alreadySavedIds)
        if (filteredMarks.isEmpty()) {
            _uiState.update {
                it.copy(infoMessage = "Attendance already saved for the selected students.")
            }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            runCatching {
                val targetDate = _uiState.value.selectedSession?.sessionDate
                    ?: throw IllegalStateException("Select an attendance date first.")
                val reopenedSession = repository.openOrGetFajrSession(targetDate)
                val count = repository.markBatchAttendance(reopenedSession.id, filteredMarks)
                val profile = _uiState.value.currentProfile
                if (profile != null) {
                    loadDashboardForProfile(profile)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Saved $count Fajr attendance records."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun closeFajrSession(sessionId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val autoMarked = repository.closeFajrSession(sessionId)
                val profile = _uiState.value.currentProfile
                if (profile != null) {
                    loadDashboardForProfile(profile)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Fajr session closed. No attendance or coin transactions were created automatically."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun correctAttendance(attendanceId: String, newStatus: AttendanceStatus, reason: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.correctAttendance(attendanceId, newStatus, reason)
                val profile = _uiState.value.currentProfile
                if (profile != null) {
                    loadDashboardForProfile(profile)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Attendance corrected and audit log recorded."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun markSweaterDelivered(rewardId: String, notes: String?) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repository.markSweaterDelivered(rewardId, notes)
                val profile = _uiState.value.currentProfile
                if (profile != null) {
                    loadDashboardForProfile(profile)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Sweater reward marked as Delivered."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            runCatching {
                repository.markNotificationRead(notificationId)
                val list = repository.fetchMyNotifications()
                _uiState.update { it.copy(notifications = list) }
            }
        }
    }

    fun saveSettings(
        mosqueNameEn: String,
        mosqueNameTa: String,
        timezone: String,
        fajrStart: String,
        fajrEnd: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                val updated = repository.updateAppSettings(mosqueNameEn, mosqueNameTa, timezone, fajrStart, fajrEnd)
                val adminLogs = runCatching { repository.fetchAdminAuditLogs() }.getOrDefault(_uiState.value.adminAuditLogs)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        appSettings = updated,
                        adminAuditLogs = adminLogs,
                        infoMessage = "Mosque settings saved."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun saveCoinSettings(
        presentCoins: Int,
        absentCoins: Int,
        approvedLeaveCoins: Int
    ) {
        if (!FajrRulesEngine.validateCoinSettings(presentCoins, absentCoins, approvedLeaveCoins)) {
            _uiState.update {
                it.copy(errorMessage = "Invalid coin values. Present: 1..1000, Absent/Leave: -1000..0.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            runCatching {
                val updated = repository.updateCoinSettings(
                    presentCoins = presentCoins,
                    absentCoins = absentCoins,
                    approvedLeaveCoins = approvedLeaveCoins
                )
                val adminLogs = runCatching { repository.fetchAdminAuditLogs() }.getOrDefault(_uiState.value.adminAuditLogs)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        appSettings = updated,
                        adminAuditLogs = adminLogs,
                        infoMessage = "Coin settings updated for future attendance."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun createOwner(fullName: String, email: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, lastCreatedOwner = null)
            }
            runCatching {
                val result = repository.createOwner(
                    fullName = fullName,
                    email = email,
                    preferredLanguage = _uiState.value.language
                )
                val owners = runCatching { repository.fetchAllOwners() }.getOrDefault(_uiState.value.owners)
                val adminLogs = runCatching { repository.fetchAdminAuditLogs() }.getOrDefault(_uiState.value.adminAuditLogs)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        owners = owners,
                        adminAuditLogs = adminLogs,
                        lastCreatedOwner = result
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.message) }
            }
        }
    }

    fun clearCreatedOwner() {
        _uiState.update { it.copy(lastCreatedOwner = null) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    private fun syncFcmTokenSafely() {
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    viewModelScope.launch {
                        runCatching { repository.updateMyPreferences(fcmToken = token) }
                    }
                }
            }
        }
    }
}
