package com.fajrchampions.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.fajrchampions.domain.model.UserRole
import com.fajrchampions.ui.screens.AddOwnerScreen
import com.fajrchampions.ui.screens.AttendanceHistoryScreen
import com.fajrchampions.ui.screens.AttendanceCalendarScreen
import com.fajrchampions.ui.screens.CoinSettingsScreen
import com.fajrchampions.ui.screens.CoinsHistoryScreen
import com.fajrchampions.ui.screens.DailyAttendanceScreen
import com.fajrchampions.ui.screens.LanguageSelectionScreen
import com.fajrchampions.ui.screens.LoginScreen
import com.fajrchampions.ui.screens.ManualRegistrationScreen
import com.fajrchampions.ui.screens.NotificationsScreen
import com.fajrchampions.ui.screens.OwnerDashboardScreen
import com.fajrchampions.ui.screens.SettingsScreen
import com.fajrchampions.ui.screens.SplashScreen
import com.fajrchampions.ui.screens.StreakProgressScreen
import com.fajrchampions.ui.screens.StudentDashboardScreen
import com.fajrchampions.ui.screens.StudentListScreen
import com.fajrchampions.ui.screens.StudentProfileScreen
import com.fajrchampions.ui.screens.SweaterRewardsScreen
import com.fajrchampions.ui.viewmodel.FajrViewModel

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val OWNER_DASHBOARD = "owner_dashboard"
    const val STUDENT_DASHBOARD = "student_dashboard"
    const val MANUAL_REGISTRATION = "manual_registration"
    const val STUDENT_LIST = "student_list"
    const val STUDENT_PROFILE = "student_profile"
    const val DAILY_ATTENDANCE = "daily_attendance"
    const val ATTENDANCE_HISTORY = "attendance_history"
    const val ATTENDANCE_CALENDAR = "attendance_calendar"
    const val COINS_HISTORY = "coins_history"
    const val STREAK_PROGRESS = "streak_progress"
    const val SWEATER_REWARDS = "sweater_rewards"
    const val NOTIFICATIONS = "notifications"
    const val SETTINGS = "settings"
    const val COIN_SETTINGS = "coin_settings"
    const val ADD_OWNER = "add_owner"
    const val LANGUAGE_SELECTION = "language_selection"
}

@Composable
fun FajrNavGraph(
    viewModel: FajrViewModel,
    isCheckingUpdates: Boolean,
    isLatestVersion: Boolean,
    updateCheckFailed: Boolean,
    onCheckForUpdates: () -> Unit,
    navController: NavHostController = rememberNavController()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val role = state.currentProfile?.userRole ?: UserRole.STUDENT

    LaunchedEffect(state.currentProfile) {
        val currentRoute = navController.currentDestination?.route
        val profile = state.currentProfile
        if (profile != null && currentRoute == Routes.LOGIN) {
            val target = if (profile.userRole == UserRole.OWNER) {
                Routes.OWNER_DASHBOARD
            } else {
                Routes.STUDENT_DASHBOARD
            }
            navController.navigate(target) {
                popUpTo(Routes.LOGIN) { inclusive = true }
            }
        } else if (profile == null &&
            currentRoute != null &&
            currentRoute != Routes.SPLASH &&
            currentRoute != Routes.LOGIN &&
            currentRoute != Routes.LANGUAGE_SELECTION
        ) {
            navController.navigate(Routes.LOGIN) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        // 1. Splash Screen
        composable(Routes.SPLASH) {
            SplashScreen(
                isBootstrapping = state.isBootstrapping,
                currentProfile = state.currentProfile,
                onNavigateToLogin = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToOwner = {
                    navController.navigate(Routes.OWNER_DASHBOARD) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
                onNavigateToStudent = {
                    navController.navigate(Routes.STUDENT_DASHBOARD) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        // 2. Login Screen
        composable(Routes.LOGIN) {
            LoginScreen(
                isLoading = state.isLoading,
                isConfigured = state.isConfigured,
                errorMessage = state.errorMessage,
                onSignIn = viewModel::signIn,
                onOpenLanguage = { navController.navigate(Routes.LANGUAGE_SELECTION) },
                onClearError = viewModel::clearMessages
            )
        }

        // 3. Owner Dashboard
        composable(Routes.OWNER_DASHBOARD) {
            OwnerDashboardScreen(
                state = state,
                onRefresh = viewModel::refreshAll,
                onOpenDailyAttendance = { navController.navigate(Routes.DAILY_ATTENDANCE) },
                onOpenRegisterStudent = { navController.navigate(Routes.MANUAL_REGISTRATION) },
                onOpenStudentList = { navController.navigate(Routes.STUDENT_LIST) },
                onOpenAttendanceHistory = {
                    viewModel.refreshAll()
                    navController.navigate(Routes.ATTENDANCE_HISTORY)
                },
                onOpenSweaterRewards = { navController.navigate(Routes.SWEATER_REWARDS) },
                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                onOpenCoinSettings = {
                    viewModel.clearMessages()
                    navController.navigate(Routes.COIN_SETTINGS)
                },
                onOpenAddOwner = {
                    viewModel.clearMessages()
                    navController.navigate(Routes.ADD_OWNER)
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        // 4. Student Dashboard
        composable(Routes.STUDENT_DASHBOARD) {
            StudentDashboardScreen(
                state = state,
                onRefresh = viewModel::refreshAll,
                onOpenProfile = {
                    state.myStudent?.let { viewModel.selectStudent(it.id) }
                    navController.navigate(Routes.STUDENT_PROFILE)
                },
                onOpenCoinsHistory = { navController.navigate(Routes.COINS_HISTORY) },
                onOpenAttendanceHistory = { navController.navigate(Routes.ATTENDANCE_HISTORY) },
                onOpenAttendanceCalendar = { navController.navigate(Routes.ATTENDANCE_CALENDAR) },
                onOpenStreakProgress = { navController.navigate(Routes.STREAK_PROGRESS) },
                onOpenSweaterRewards = { navController.navigate(Routes.SWEATER_REWARDS) },
                onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        // 5. Manual Student Registration (Owner only)
        composable(Routes.MANUAL_REGISTRATION) {
            if (role == UserRole.OWNER) {
                ManualRegistrationScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onCreateStudent = viewModel::createStudentManual,
                    onClearResult = viewModel::clearCreatedStudent,
                    onClearMessages = viewModel::clearMessages
                )
            }
        }

        // 6. Student List (Owner only)
        composable(Routes.STUDENT_LIST) {
            if (role == UserRole.OWNER) {
                StudentListScreen(
                    students = state.students,
                    onBack = { navController.popBackStack() },
                    onRefresh = viewModel::refreshAll,
                    onSelectStudent = { student ->
                        viewModel.selectStudent(student.id)
                        navController.navigate(Routes.STUDENT_PROFILE)
                    },
                    onAddStudent = { navController.navigate(Routes.MANUAL_REGISTRATION) }
                )
            }
        }

        // 7. Student Profile
        composable(Routes.STUDENT_PROFILE) {
            val targetStudent = state.selectedStudent ?: state.myStudent
            StudentProfileScreen(
                student = targetStudent,
                viewerRole = role,
                errorMessage = state.errorMessage,
                infoMessage = state.infoMessage,
                lastGeneratedTempPassword = state.lastGeneratedTempPassword,
                onBack = { navController.popBackStack() },
                onUpdateStudent = viewModel::updateStudentDetails,
                onGenerateTempPassword = viewModel::generateStudentTempPassword,
                onClearTempPasswordResult = viewModel::clearTempPasswordResult,
                onOpenAttendanceHistory = { navController.navigate(Routes.ATTENDANCE_HISTORY) },
                onOpenAttendanceCalendar = { navController.navigate(Routes.ATTENDANCE_CALENDAR) },
                onOpenCoinsHistory = { navController.navigate(Routes.COINS_HISTORY) },
                onOpenStreakProgress = { navController.navigate(Routes.STREAK_PROGRESS) },
                onOpenSweaterRewards = { navController.navigate(Routes.SWEATER_REWARDS) },
                onClearMessages = viewModel::clearMessages
            )
        }

        // 8. Daily Fajr Attendance (Owner only)
        composable(Routes.DAILY_ATTENDANCE) {
            if (role == UserRole.OWNER) {
                DailyAttendanceScreen(
                    students = state.students,
                    selectedDate = state.selectedAttendanceDate,
                    selectedSession = state.selectedSession,
                    selectedSessionAttendance = state.selectedSessionAttendance,
                    appSettings = state.appSettings,
                    isLoading = state.isLoading,
                    errorMessage = state.errorMessage,
                    infoMessage = state.infoMessage,
                    onBack = { navController.popBackStack() },
                    onSelectDate = viewModel::selectAttendanceDate,
                    onOpenSessionForDate = viewModel::openSessionForSelectedDate,
                    onSaveAttendance = viewModel::saveBatchAttendance,
                    onCloseSession = viewModel::closeFajrSession,
                    onClearMessages = viewModel::clearMessages
                )
            }
        }

        // Student and Owner read-only attendance calendar
        composable(Routes.ATTENDANCE_CALENDAR) {
            val activeStudent = state.selectedStudent ?: state.myStudent
            if (activeStudent != null && (role == UserRole.OWNER || activeStudent.id == state.myStudent?.id)) {
                AttendanceCalendarScreen(
                    records = state.calendarAttendance.filter { it.studentId == activeStudent.id },
                    transactions = state.calendarCoinTransactions.filter { it.studentId == activeStudent.id },
                    languageTag = state.language.tag,
                    timezone = state.appSettings.timezone,
                    onMonthChanged = { month -> viewModel.loadAttendanceCalendarMonth(activeStudent.id, month) },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        // 9. Attendance History
        composable(Routes.ATTENDANCE_HISTORY) {
            AttendanceHistoryScreen(
                records = state.attendanceHistory,
                students = state.students,
                auditLogs = state.auditLogs,
                appSettings = state.appSettings,
                viewerRole = role,
                errorMessage = state.errorMessage,
                infoMessage = state.infoMessage,
                onBack = { navController.popBackStack() },
                onCorrectAttendance = viewModel::correctAttendance,
                onClearMessages = viewModel::clearMessages
            )
        }

        // 10. Fajr Coins History
        composable(Routes.COINS_HISTORY) {
            val activeStudent = state.selectedStudent ?: state.myStudent
            CoinsHistoryScreen(
                transactions = state.coinTransactions,
                currentBalance = activeStudent?.coinBalance ?: 0,
                student = activeStudent,
                appSettings = state.appSettings,
                viewerRole = role,
                onRefresh = {
                    if (role == UserRole.OWNER && activeStudent != null) {
                        viewModel.selectStudent(activeStudent.id)
                    } else {
                        viewModel.refreshAll()
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        // 11. 30-Day Streak Progress
        composable(Routes.STREAK_PROGRESS) {
            val activeStudent = state.selectedStudent ?: state.myStudent
            StreakProgressScreen(
                student = activeStudent,
                streakInfo = state.streakInfo,
                onBack = { navController.popBackStack() }
            )
        }

        // 12. Sweater Rewards
        composable(Routes.SWEATER_REWARDS) {
            SweaterRewardsScreen(
                rewards = state.rewards,
                students = state.students,
                viewerRole = role,
                errorMessage = state.errorMessage,
                infoMessage = state.infoMessage,
                onBack = { navController.popBackStack() },
                onMarkDelivered = viewModel::markSweaterDelivered,
                onClearMessages = viewModel::clearMessages
            )
        }

        // 13. Notifications
        composable(Routes.NOTIFICATIONS) {
            NotificationsScreen(
                notifications = state.notifications,
                language = state.language,
                onBack = { navController.popBackStack() },
                onMarkRead = viewModel::markNotificationRead
            )
        }

        // 14. Settings
        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = state.appSettings,
                viewerRole = role,
                language = state.language,
                appTheme = state.appTheme,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                infoMessage = state.infoMessage,
                onBack = { navController.popBackStack() },
                onSaveSettings = viewModel::saveSettings,
                onOpenCoinSettings = {
                    if (role == UserRole.OWNER) {
                        viewModel.clearMessages()
                        navController.navigate(Routes.COIN_SETTINGS)
                    }
                },
                onOpenAddOwner = {
                    if (role == UserRole.OWNER) {
                        viewModel.clearMessages()
                        navController.navigate(Routes.ADD_OWNER)
                    }
                },
                onOpenLanguage = { navController.navigate(Routes.LANGUAGE_SELECTION) },
                onSelectTheme = viewModel::setAppTheme,
                isCheckingUpdates = isCheckingUpdates,
                isLatestVersion = isLatestVersion,
                updateCheckFailed = updateCheckFailed,
                onCheckForUpdates = onCheckForUpdates,
                onLogout = { viewModel.signOut() },
                onClearMessages = viewModel::clearMessages
            )
        }

        // 14b. Coin Settings (Owner only)
        composable(Routes.COIN_SETTINGS) {
            if (role == UserRole.OWNER) {
                CoinSettingsScreen(
                    settings = state.appSettings,
                    isLoading = state.isLoading,
                    errorMessage = state.errorMessage,
                    infoMessage = state.infoMessage,
                    onBack = {
                        viewModel.clearMessages()
                        navController.popBackStack()
                    },
                    onSaveCoinSettings = viewModel::saveCoinSettings,
                    onClearMessages = viewModel::clearMessages
                )
            }
        }

        // 14c. Add Owner (Owner only)
        composable(Routes.ADD_OWNER) {
            if (role == UserRole.OWNER) {
                AddOwnerScreen(
                    state = state,
                    onBack = {
                        viewModel.clearMessages()
                        navController.popBackStack()
                    },
                    onCreateOwner = viewModel::createOwner,
                    onClearResult = viewModel::clearCreatedOwner,
                    onClearMessages = viewModel::clearMessages
                )
            }
        }

        // 15. Language Selection
        composable(Routes.LANGUAGE_SELECTION) {
            LanguageSelectionScreen(
                selectedLanguage = state.language,
                onSelectLanguage = viewModel::setLanguage,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
