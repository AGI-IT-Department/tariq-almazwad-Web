package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.EditMyProfileDialog
import com.example.ui.components.NativityAppHeader
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.DailyTasksScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MyLogScreen
import com.example.ui.screens.MyRankScreen
import com.example.ui.screens.ReadingPlanScreen
import com.example.ui.screens.RemindersDialog
import com.example.ui.state.ChallengeViewModel
import com.example.ui.state.YouthTab
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.MidnightTeal
import com.example.ui.theme.NativityBurgundy
import com.example.ui.theme.NativityFastTheme
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldContainer
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NativityFastTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TariqAlMazwadApp()
                }
            }
        }
    }
}

@Composable
fun TariqAlMazwadApp(
    viewModel: ChallengeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showRemindersDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    val view = LocalView.current
    val isDarkTheme = isSystemInDarkTheme()
    val hasDarkTopBar = !uiState.isLoading && (
        (uiState.isAdminOpen && uiState.isAdminUnlocked) ||
            !uiState.isAdminOpen
        )
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
            !hasDarkTopBar && !isDarkTheme
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = msg,
                duration = if (msg.length > 80) SnackbarDuration.Long else SnackbarDuration.Short
            )
        }
    }

    if (showRemindersDialog) {
        RemindersDialog(
            settings = uiState.reminderSettings,
            onUpdateSettings = viewModel::updateReminders,
            onSendTestBible = viewModel::sendTestBibleReminder,
            onSendTest = viewModel::sendTestEncouragement,
            onDismiss = { showRemindersDialog = false }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("تسجيل الخروج") },
            text = {
                Text(
                    "هل تريد تسجيل الخروج من حساب «${uiState.activeUser?.fullName.orEmpty()}»؟ يمكنك تسجيل الدخول مرة أخرى في أي وقت بنفس الاسم والرقم السري."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logoutYouth()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NativityBurgundy),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text("تسجيل الخروج", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    val currentUserForProfile = uiState.activeUser
    if (showEditProfileDialog && currentUserForProfile != null) {
        EditMyProfileDialog(
            user = currentUserForProfile,
            onSave = viewModel::updateOwnProfile,
            onDismiss = { showEditProfileDialog = false }
        )
    }

    when {
        uiState.isLoading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = WarmGold)
            }
        }

        uiState.isAdminOpen -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                AdminDashboardScreen(
                    uiState = uiState,
                    onUnlock = viewModel::unlockAdmin,
                    onClose = viewModel::closeAdmin,
                    onLock = viewModel::lockAdmin,
                    onRefresh = viewModel::refreshNow,
                    onReviewSubmission = { id, approve, note, overridePoints, attemptNum ->
                        viewModel.reviewSubmission(id, approve, note, overridePoints, attemptNum)
                    },
                    onUpdateSubmissionStatus = { id, status, note, overridePoints, attemptNum ->
                        viewModel.updateSubmissionStatus(id, status, note, overridePoints, attemptNum)
                    },
                    onApproveAllPending = viewModel::approveAllPending,
                    onApproveSelectedPending = viewModel::approveSelectedPending,
                    onAdjustBonus = viewModel::adjustUserBonus,
                    onUpdateBonusRecord = viewModel::updateBonusRecord,
                    onDeleteBonusRecord = viewModel::deleteBonusRecord,
                    onAdminAddUser = viewModel::adminAddUser,
                    onAdminUpdateUser = viewModel::adminUpdateUser,
                    onAdminDeleteUser = viewModel::adminDeleteUser,
                    onUpdateTask = viewModel::updateTask,
                    onUpdateConfig = viewModel::updateAppConfig,
                    onToggleQuizWeek = viewModel::toggleQuizWeek,
                    onApproveQuizRetry = { userId, weekNumber, reason, submissionId, targetAttempt, onDone ->
                        viewModel.approveQuizRetry(
                            userId = userId,
                            weekNumber = weekNumber,
                            reason = reason,
                            submissionId = submissionId,
                            targetAttempt = targetAttempt,
                            onComplete = onDone
                        )
                    },
                    onSetQuizReviewVisibility = { subId, allowed ->
                        viewModel.setQuizReviewVisibility(subId, allowed)
                    },
                    onSendAdminReminder = viewModel::sendAdminReminder,
                    onExportCsv = viewModel::exportLeaderboardCsv,
                    onExportDeletedUsers = viewModel::exportDeletedUsersExcel,
                    onRestoreDeletedUser = { record, overridePin, onDone ->
                        viewModel.adminRestoreDeletedUser(
                            record = record,
                            overridePin = overridePin,
                            onComplete = onDone
                        )
                    },
                    onChangeAdminPin = viewModel::changeAdminPin,
                    onAdminUnlinkReferral = viewModel::adminUnlinkReferral,
                    onFeedback = { msg ->
                        coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                )
            }
        }

        uiState.activeUser == null -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                LoginScreen(
                    isSyncing = uiState.isSyncing,
                    isSupabaseLive = uiState.isSupabaseLive,
                    allUsers = uiState.allUsers,
                    onLoginOrRegister = viewModel::loginOrRegister,
                    onOpenAdmin = viewModel::openAdmin,
                    modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                )
            }
        }

        else -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    NativityAppHeader(
                        isSupabaseLive = uiState.isSupabaseLive,
                        pendingAdminCount = if (uiState.isAdminUnlocked) uiState.pendingSubmissions.size else 0,
                        onOpenAdmin = viewModel::openAdmin,
                        onOpenReminders = { showRemindersDialog = true },
                        onLogout = { showLogoutDialog = true }
                    )
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        YouthTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            val (selectedIcon, unselectedIcon) = when (tab) {
                                YouthTab.DAILY -> Icons.Filled.TaskAlt to Icons.Outlined.TaskAlt
                                YouthTab.READING_PLAN -> Icons.Filled.MenuBook to Icons.Outlined.MenuBook
                                YouthTab.MY_LOG -> Icons.Filled.History to Icons.Outlined.History
                                YouthTab.MY_RANK -> Icons.Filled.EmojiEvents to Icons.Outlined.EmojiEvents
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) selectedIcon else unselectedIcon,
                                        contentDescription = tab.titleAr
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.titleAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MidnightTeal,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = WarmGoldContainer
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Crossfade(
                        targetState = uiState.selectedTab,
                        label = "youth_tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            YouthTab.DAILY -> DailyTasksScreen(
                                uiState = uiState,
                                onSubmitTask = viewModel::submitTask,
                                onSubmitAutoQuiz = { week, correct, total, points, attemptNumber, timedOut, taskId, onDone ->
                                    viewModel.submitAutoQuizResult(
                                        weekNumber = week,
                                        correctCount = correct,
                                        totalItems = total,
                                        earnedPoints = points,
                                        attemptNumber = attemptNumber,
                                        timedOut = timedOut,
                                        preferredTaskId = taskId,
                                        onComplete = onDone
                                    )
                                },
                                onRequestQuizRetry = { week, reason, taskId, onDone ->
                                    viewModel.requestQuizRetry(
                                        weekNumber = week,
                                        reason = reason,
                                        preferredTaskId = taskId,
                                        onComplete = onDone
                                    )
                                },
                                onOpenReadingPlan = { viewModel.selectTab(YouthTab.READING_PLAN) },
                                onOpenMyRank = { viewModel.selectTab(YouthTab.MY_RANK) },
                                onOpenReminders = { showRemindersDialog = true },
                                onLogout = { showLogoutDialog = true },
                                onDismissAdminReminder = viewModel::dismissAdminReminder,
                                onFeedback = { msg ->
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(
                                            message = msg,
                                            duration = if (msg.length > 80) SnackbarDuration.Long else SnackbarDuration.Short
                                        )
                                    }
                                }
                            )
                            YouthTab.READING_PLAN -> ReadingPlanScreen(
                                uiState = uiState,
                                onSubmitTask = viewModel::submitTask,
                                onSubmitAutoQuiz = { week, correct, total, points, attemptNumber, timedOut, taskId, onDone ->
                                    viewModel.submitAutoQuizResult(
                                        weekNumber = week,
                                        correctCount = correct,
                                        totalItems = total,
                                        earnedPoints = points,
                                        attemptNumber = attemptNumber,
                                        timedOut = timedOut,
                                        preferredTaskId = taskId,
                                        onComplete = onDone
                                    )
                                },
                                onRequestQuizRetry = { week, reason, taskId, onDone ->
                                    viewModel.requestQuizRetry(
                                        weekNumber = week,
                                        reason = reason,
                                        preferredTaskId = taskId,
                                        onComplete = onDone
                                    )
                                },
                                onFeedback = { msg ->
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(
                                            message = msg,
                                            duration = if (msg.length > 80) SnackbarDuration.Long else SnackbarDuration.Short
                                        )
                                    }
                                }
                            )
                            YouthTab.MY_LOG -> MyLogScreen(
                                uiState = uiState
                            )
                            YouthTab.MY_RANK -> MyRankScreen(
                                uiState = uiState,
                                onOpenEditProfile = { showEditProfileDialog = true },
                                onLinkReferralCode = viewModel::linkReferralCode,
                                onFeedback = { msg ->
                                    coroutineScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        snackbarHostState.showSnackbar(
                                            message = msg,
                                            duration = if (msg.length > 80) SnackbarDuration.Long else SnackbarDuration.Short
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
