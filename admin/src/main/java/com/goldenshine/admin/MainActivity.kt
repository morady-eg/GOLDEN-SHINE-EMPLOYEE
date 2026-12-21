package com.goldenshine.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = AdminRepository.fromBuild()
        setContent { AdminTheme { AdminRoot(repository) } }
    }
}

private sealed interface AdminScreen {
    data object Login : AdminScreen
    data class Home(val profile: AdminProfile) : AdminScreen
    data object Approvals : AdminScreen
    data object Inbox : AdminScreen
    data object Attendance : AdminScreen
    data object Employees : AdminScreen
    data class EmployeeFile(val person: EmployeeRow) : AdminScreen
    data object Account : AdminScreen
    data object More : AdminScreen
    data object Sections : AdminScreen
    data object Materials : AdminScreen
    data object MachineReports : AdminScreen
}

@Composable
private fun AdminRoot(repository: AdminRepository) {
    var screen by remember { mutableStateOf<AdminScreen>(AdminScreen.Login) }
    // Kept so the back arrow from a module returns to the home screen instead of throwing
    // the person back to the sign-in screen.
    var signedIn by remember { mutableStateOf<AdminProfile?>(null) }
    var pending by remember { mutableStateOf(0) }
    var gaps by remember { mutableStateOf(0) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    when (val current = screen) {
        AdminScreen.Login -> AdminLoginScreen(repository) { profile ->
            signedIn = profile
            screen = AdminScreen.Home(profile)
            scope.launch {
                // Counts come from the same tables the approvals screen reads; a failure leaves them
                // at zero and says nothing, because a wrong number is worse than no number.
                pending = runCatching { repository.pendingApprovals().size }.getOrDefault(0)
            }
        }

        is AdminScreen.Home -> {
            val modules = adminModules(current.profile, pending, gaps)
            AdminHomeScreen(
                profile = current.profile,
                modules = modules,
                onOpen = { module ->
                    when {
                        module.title == "الموافقات" || module.title == "طلبات المصاريف" -> screen = AdminScreen.Approvals
                        module.title == "الإشعارات" -> screen = AdminScreen.Inbox
                        module.title == "تسجيل الحضور" -> screen = AdminScreen.Attendance
                        module.title == "الموظفون" -> screen = AdminScreen.Employees
                        module.ready -> Unit
                        else -> note = "«${module.title}» مش في النسخة دي لسه"
                    }
                },
                onSignOut = {
                    signedIn = null
                    screen = AdminScreen.Login
                },
                onAccount = { screen = AdminScreen.Account },
                onMore = { screen = AdminScreen.More },
            )
            val shown = note
            if (shown != null) {
                androidx.compose.material3.Text(shown, color = GsAdmin.Muted)
                note = null
            }
        }

        AdminScreen.Approvals -> AdminApprovalsScreen(
            load = { repository.pendingApprovals() },
            decide = { id, approve -> repository.decide(id, approve) },
            onBack = {
                screen = signedIn?.let { AdminScreen.Home(it) } ?: AdminScreen.Login
            },
        )

        AdminScreen.Attendance -> AdminAttendanceScreen(
            load = { repository.attendanceToday() },
            onBack = { screen = signedIn?.let { AdminScreen.Home(it) } ?: AdminScreen.Login },
            unread = pending,
            onAccount = { screen = AdminScreen.Account },
            onInbox = { screen = AdminScreen.Inbox },
            onMore = { screen = AdminScreen.More },
        )

        AdminScreen.Employees -> AdminEmployeesScreen(
            load = { offset, limit -> repository.employeesPage(offset, limit) },
            onOpen = { person -> screen = AdminScreen.EmployeeFile(person) },
            onBack = { screen = signedIn?.let { AdminScreen.Home(it) } ?: AdminScreen.Login },
            unread = pending,
            onAccount = { screen = AdminScreen.Account },
            onInbox = { screen = AdminScreen.Inbox },
            onMore = { screen = AdminScreen.More },
        )

        is AdminScreen.EmployeeFile -> AdminEmployeeFileScreen(
            person = current.person,
            onBack = { screen = AdminScreen.Employees },
        )

        AdminScreen.Inbox -> AdminInboxScreen(
            load = { repository.inbox() },
            markRead = { id -> repository.markInboxRead(id) },
            onBack = {
                screen = signedIn?.let { AdminScreen.Home(it) } ?: AdminScreen.Login
            },
            unread = pending,
            onAccount = { screen = AdminScreen.Account },
            onMore = { screen = AdminScreen.More },
        )

        AdminScreen.Account -> {
            val who = signedIn
            if (who == null) {
                screen = AdminScreen.Login
            } else {
                AdminAccountScreen(
                    profile = who,
                    version = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    onSignOut = { signedIn = null; screen = AdminScreen.Login },
                    onBack = { screen = AdminScreen.Home(who) },
                    unread = pending,
                    onInbox = { screen = AdminScreen.Inbox },
                    onMore = { screen = AdminScreen.More },
                )
            }
        }

        AdminScreen.More -> {
            val who = signedIn
            if (who == null) {
                screen = AdminScreen.Login
            } else {
                AdminMoreScreen(
                    profile = who,
                    onOpen = { key ->
                        screen = when (key) {
                            "sections" -> AdminScreen.Sections
                            "employees" -> AdminScreen.Employees
                            "attendance" -> AdminScreen.Attendance
                            "inbox" -> AdminScreen.Inbox
                            "materials" -> AdminScreen.Materials
                            "machines" -> AdminScreen.MachineReports
                            "account" -> AdminScreen.Account
                            else -> AdminScreen.More
                        }
                    },
                    onBack = { screen = AdminScreen.Home(who) },
                    unread = pending,
                    onAccount = { screen = AdminScreen.Account },
                    onInbox = { screen = AdminScreen.Inbox },
                )
            }
        }

        AdminScreen.Materials -> AdminRequestsScreen(
            title = "طلبات الخامات",
            isMaterials = true,
            load = { repository.materialRequests() },
            decide = { id, approve, _ -> repository.decideMaterial(id, approve) },
            onBack = { screen = signedIn?.let { AdminScreen.Home(it) } ?: AdminScreen.Login },
            unread = pending,
            onAccount = { screen = AdminScreen.Account },
            onInbox = { screen = AdminScreen.Inbox },
            onMore = { screen = AdminScreen.More },
        )

        AdminScreen.MachineReports -> AdminRequestsScreen(
            title = "إبلاغ عن ماكينة معطلة",
            isMaterials = false,
            load = { repository.machineReports() },
            decide = { id, approve, reason -> repository.decideMachineReport(id, approve, reason) },
            onBack = { screen = signedIn?.let { AdminScreen.Home(it) } ?: AdminScreen.Login },
            unread = pending,
            onAccount = { screen = AdminScreen.Account },
            onInbox = { screen = AdminScreen.Inbox },
            onMore = { screen = AdminScreen.More },
        )

        AdminScreen.Sections -> {
            val who = signedIn
            if (who == null) {
                screen = AdminScreen.Login
            } else {
                val groups = adminEmployeesGroups()
                AdminSectionsScreen(
                    title = "الموظفون",
                    itemCount = groups.sumOf { it.rows.size },
                    groups = groups,
                    onBack = { screen = AdminScreen.Home(who) },
                    onRow = { row ->
                        screen = when (row.title) {
                            "طلبات الخامات" -> AdminScreen.Materials
                            "إبلاغ عن ماكينة معطلة" -> AdminScreen.MachineReports
                            "المستخدمون والصلاحيات" -> AdminScreen.Employees
                            else -> AdminScreen.Sections
                        }
                    },
                    unread = pending,
                    onAccount = { screen = AdminScreen.Account },
                    onInbox = { screen = AdminScreen.Inbox },
                    onMore = { screen = AdminScreen.More },
                )
            }
        }
    }
}
