package com.goldenshine.employee.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.goldenshine.employee.AppContainer
import com.goldenshine.employee.BuildConfig
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.DeviceRow
import com.goldenshine.employee.domain.forcedUpdateFor
import com.goldenshine.employee.ui.components.GsComingSoon
import com.goldenshine.employee.ui.components.GsSignOutDialog
import com.goldenshine.employee.ui.design.D
import com.goldenshine.employee.ui.design.DsAckDialog
import com.goldenshine.employee.ui.design.DsAwaitingScreen
import com.goldenshine.employee.ui.design.DsChangePasswordScreen
import com.goldenshine.employee.ui.design.DsMyObjectionsScreen
import com.goldenshine.employee.ui.design.DsDevicePendingScreen
import com.goldenshine.employee.ui.design.DsDevicesScreen
import com.goldenshine.employee.ui.design.DsDrawerBody
import com.goldenshine.employee.ui.design.DsExpenseScreen
import com.goldenshine.employee.ui.design.DsExpensesListScreen
import com.goldenshine.employee.ui.design.DsForceUpdateScreen
import com.goldenshine.employee.ui.design.DsHomeScreen
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.design.DsNotificationsScreen
import com.goldenshine.employee.ui.design.DsPenaltiesScreen
import com.goldenshine.employee.ui.design.DsProfileScreen
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.design.DsUpdateScreen
import com.goldenshine.employee.ui.design.DsWeeklyLeaveScreen
import com.goldenshine.employee.ui.design.NoticeTarget
import com.goldenshine.employee.ui.screens.ForgotPasswordScreen
import com.goldenshine.employee.ui.screens.LoginScreen
import com.goldenshine.employee.ui.screens.PayslipScreen
import com.goldenshine.employee.ui.theme.GsTheme
import kotlinx.coroutines.launch

enum class Route { HOME, ATTENDANCE, EXPENSES, EXPENSE_LIST, LEAVES, ACCOUNT, PAYSLIP, NOTIFICATIONS, CHANGE_PASSWORD, AWAITING, DEVICES, PENALTIES, UPDATE, OBJECTIONS }

/**
 * 17 Dec 2026, his order: no screenshots on the screens that carry money. السجل (كل تاباته), راتبي,
 * المصاريف وطلب مصاريف, وكشف الحساب — and nothing else: الحضور والبروفايل والإشعارات تفضل عادية.
 */
/**
 * 20 Dec 2026, قرار محمد: الإشعار يفتح الشاشة اللي هو عنها. الأسماء دي هي اللي السيرفر بيحطها في
 * `data["kind"]`: attendance · leave · expense · penalty · bonus · extra · device · objection ·
 * password_reset · announcement. وأي اسم تاني بيرجع لشاشة الإشعارات.
 */
private fun notificationStart(
    kind: String?,
    openedFromNotice: Boolean,
): Pair<Route, Int> {
    // 23 Dec 2026 — محمد: خريطة صريحة واحدة، مش مطابقة احتواء. نفس الخريطة اللي قائمة الإشعارات بتستخدمها.
    val k = kind?.trim()?.lowercase().orEmpty()
    if (k.isBlank()) return (if (openedFromNotice) Route.NOTIFICATIONS else Route.HOME) to 0
    val route = com.goldenshine.employee.ui.design.noticeRoute(k)
    return when (route.target) {
        com.goldenshine.employee.ui.design.NoticeTarget.LEAVES -> Route.LEAVES to 0
        com.goldenshine.employee.ui.design.NoticeTarget.EXPENSES -> Route.ATTENDANCE to 5
        com.goldenshine.employee.ui.design.NoticeTarget.LOG -> Route.ATTENDANCE to route.logTab
        com.goldenshine.employee.ui.design.NoticeTarget.PAYSLIP -> Route.PAYSLIP to 0
        com.goldenshine.employee.ui.design.NoticeTarget.PROFILE -> Route.ACCOUNT to 0
        com.goldenshine.employee.ui.design.NoticeTarget.HOME -> Route.HOME to 0
        com.goldenshine.employee.ui.design.NoticeTarget.MESSAGE -> Route.NOTIFICATIONS to 0
    }
}

internal fun Route.carriesMoney(): Boolean =
    when (this) {
        Route.ATTENDANCE, Route.EXPENSES, Route.EXPENSE_LIST, Route.PAYSLIP -> true
        else -> false
    }

/**
 * The app's only navigation. Five destinations, one back stack of one: every screen below home
 * returns home, which is what the Flutter drawer does. Keeping it this small is deliberate, because
 * a navigation library's generated routes would be another thing that cannot be checked here.
 */
@Composable
fun GsRoot(
    container: AppContainer,
    startOnNotifications: Boolean = false,
    /** 20 Dec 2026: `data["kind"]` من الإشعار اللي فتح التطبيق — بيحدد الشاشة اللي تفتح. */
    startKind: String? = null,
    /** 7.4: the window background follows the in-app choice, so the surface behind the app matches it. */
    onDarkChanged: (Boolean) -> Unit = {},
) {
    val vm: AppViewModel =
        viewModel(
            factory = viewModelFactory { initializer { AppViewModel(container.repository) } },
        )
    val state by vm.state.collectAsStateWithLifecycle()
    // 22 Dec 2026 — لو آخر مرة التطبيق قفل، الأثر بيتعرض مرة واحدة قبل أي شاشة تانية.
    val appContextForCrash = androidx.compose.ui.platform.LocalContext.current
    var showCrash by remember {
        mutableStateOf(java.io.File(appContextForCrash.filesDir, com.goldenshine.employee.GsApp.CRASH_FILE).exists())
    }
    if (showCrash) {
        com.goldenshine.employee.ui.CrashScreen(onDismiss = { showCrash = false })
        return
    }
    // #20: the installer needs a Context, and the composable scope is the only place that has one.
    val appContext = androidx.compose.ui.platform.LocalContext.current
    // 20 Dec 2026: الشاشة اللي الإشعار عنها. أي نوع مش معروف بيرجع لشاشة الإشعارات.
    val noticeStart = remember { notificationStart(startKind, startOnNotifications) }
    var routeName by rememberSaveable { mutableStateOf(noticeStart.first.name) }
    // #21: one reminder for the shift start, set while he has not checked in and cancelled the moment
    // he has. It is recomputed on every state change, so a check-in made offline cancels it too.
    androidx.compose.runtime.LaunchedEffect(state.profile?.id, state.attendance, state.rules) {
        // Signed out: no reminder belongs to anyone on this phone, so nothing is left scheduled.
        val me = state.profile
        if (me == null) {
            com.goldenshine.employee.notify.Reminders
                .cancelCheckIn(appContext)
            return@LaunchedEffect
        }
        val today =
            com.goldenshine.employee.core.GsClock
                .now()
                .toLocalDate()
        val day = today.toString()
        val monthKey = day.take(7)
        val checkedIn = state.attendance.any { it.employeeId == me.id && it.day == day }
        val rules = state.rulesFor(monthKey)
        val shift = rules.shiftNameFor(me.id, me.shift, day, me.siteId ?: "")
        val at =
            com.goldenshine.employee.domain.CheckInReminder.atMillis(
                day = today,
                shiftStart = shift?.let { rules.startOf(it) },
                checkedIn = checkedIn,
                now =
                    com.goldenshine.employee.core.GsClock
                        .nowInstant(),
                // The shift start is a Cairo wall-clock time, so the alarm is computed in Cairo rather than
                // in whatever zone the handset believes it is in.
                zone = com.goldenshine.employee.core.GsClock.CAIRO,
            )
        if (at == null) {
            com.goldenshine.employee.notify.Reminders
                .cancelCheckIn(appContext)
        } else {
            com.goldenshine.employee.notify.Reminders
                .scheduleCheckIn(appContext, at, day, me.id)
        }
    }

    var forgot by rememberSaveable { mutableStateOf(false) }
    // Which tab سجل الحضور opens on: حسابي's extra-shift row opens the same list, on its own tab.
    var attendanceTab by rememberSaveable { mutableStateOf(noticeStart.second) }
    // The host's version.json is asked for on start: the update is the app's own, with no store and
    // no external page. The server's app_updates row still wins when it exists.
    // ---- profile photo: pick, crop, upload. Nothing leaves the phone until the crop is saved. ----
    var photoSheet by remember { mutableStateOf(false) }
    var cropSource by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var photoBusy by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var avatarBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    // The photo is fetched once per (path, stamp): the stamp changes only when the person saves a new
    // one, so opening the screen again reuses the disk copy instead of downloading it again.
    androidx.compose.runtime.LaunchedEffect(state.profile?.avatarPath, state.profile?.avatarUpdatedAt) {
        val bytes = container.repository.avatarBytes()
        avatarBitmap = bytes?.let { runCatching { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
    }
    val photoFile = remember { java.io.File(appContext.cacheDir, "photos").apply { mkdirs() } }
    var cameraUri by remember { mutableStateOf<android.net.Uri?>(null) }

    fun readPicked(uri: android.net.Uri) {
        runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()?.let { bytes ->
            val bmp =
                com.goldenshine.employee.ui.components
                    .decodePicked(bytes)
            if (bmp == null) photoError = "الصورة دي مش مقروءة. جرّب صورة تانية" else cropSource = bmp
        } ?: run { photoError = "الصورة دي مش مقروءة. جرّب صورة تانية" }
    }
    val galleryPicker =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .GetContent(),
        ) { uri -> if (uri != null) readPicked(uri) }
    val cameraPicker =
        androidx.activity.compose.rememberLauncherForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts
                .TakePicture(),
        ) { ok -> if (ok) cameraUri?.let { readPicked(it) } }
    // 23 Dec 2026, محمد: مصدر واحد للتحديث. الكارت والشاشة بيقروا نفس `state.update` اللي جاي من
    // `GET /app/version`. قراءة `version.json` من المضيف اتشالت — كانت بتعرض رقم قديم (2.28.30)
    // بينما شاشة التحديث بتقول «إنت على أحدث نسخة»، وده تناقض بين مصدرين.
    val currentUpdate = state.update
    // «بعدين» بيخفي الكارت للجلسة دي بس؛ الإجباري مش بيعدّي من هنا أصلاً.
    var updateDismissed by remember { mutableStateOf(false) }
    // The material request whose timeline is open, by id: the row itself lives in the state.
    val route = remember(routeName) { runCatching { Route.valueOf(routeName) }.getOrDefault(Route.HOME) }

    // 17 Dec 2026: the screen decides the flag, on every route change — a money screen blocks screen
    // capture and screen recording, and every other screen clears it again the moment it opens.
    androidx.compose.runtime.LaunchedEffect(route) {
        val window = (appContext as? android.app.Activity)?.window ?: return@LaunchedEffect
        // 17 Dec 2026: the block belongs to the release build only (BuildConfig.SECURE_SCREENS); a
        // preview or demo build leaves every screen capturable, and the release build clears the flag
        // again the moment he leaves a money screen.
        if (ScreenshotBlock.ENABLED && com.goldenshine.employee.BuildConfig.SECURE_SCREENS && route.carriesMoney()) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(Unit) { vm.boot() }

    // A fresh session always starts on home, never on the screen that was open before signing out.
    LaunchedEffect(state.phase) {
        if (state.phase == Phase.SIGNED_IN) {
            routeName = Route.HOME.name
            forgot = false
        }
    }

    BackHandler(enabled = state.phase == Phase.SIGNED_IN && route != Route.HOME) {
        routeName = Route.HOME.name
    }

    when (state.phase) {
        // 18 Dec 2026, the owner's rule: the waiting screen is gone. The app opens on the login screen
        // and restores the session behind it — a good session moves on to the app by itself, and a
        // missing, expired or unapproved one leaves him here. The restore never skips the login screen
        // on a bad session, and its failure shows its reason in the notice box that is already here.
        Phase.BOOTING, Phase.SIGNED_OUT ->
            if (forgot) {
                ForgotPasswordScreen(
                    initialPhone = "",
                    onRequest = { phone -> vm.requestPasswordReset(phone) },
                    onFinish = { phone, code, next -> vm.completePasswordReset(phone, code, next) },
                    onBack = { forgot = false },
                )
            } else {
                LoginScreen(
                    state = state,
                    booting = state.phase == Phase.BOOTING,
                    onSignIn = { phone, password -> vm.signIn(phone, password) },
                    onChangeFirstPassword = { phone, newPassword -> vm.changeFirstPassword(phone, newPassword) },
                    onForgot = { forgot = true },
                )
            }

        Phase.SIGNED_IN ->
            if (state.devicePending) {
                // Approved render 85 (16 Dec 2026): the Ds gate, not the old centered paragraph.
                DsDevicePendingScreen(
                    deviceName = deviceModelName(),
                    employeeNo = state.profile?.employeeNo.orEmpty(),
                    onRefresh = { vm.retryDeviceApproval() },
                    onSignOut = { vm.signOut() },
                )
            } else {
                // 7.5: the choice survives a cold start. It was a saveable flag, so it survived rotation and
                // died with the process — a technician who prefers the dark screen had to set it again every
                // time the app was closed.
                val prefs = appContext.getSharedPreferences("gs_ui", android.content.Context.MODE_PRIVATE)
                var dark by rememberSaveable { mutableStateOf(prefs.getBoolean("dark", false)) }
                androidx.compose.runtime.LaunchedEffect(dark) {
                    prefs.edit().putBoolean("dark", dark).apply()
                    onDarkChanged(dark)
                }
                val scope = rememberCoroutineScope()
                var soon by rememberSaveable { mutableStateOf<String?>(null) }
                var askSignOut by rememberSaveable { mutableStateOf(false) }
                var updateUrl by rememberSaveable { mutableStateOf("") }
                // 4.4: the attendance tab and the update link are per session. Keying them on the signed-in
                // id means a second account on the same phone starts on the first tab with no update link
                // inherited from the account before it.
                val sessionKey = state.profile?.id.orEmpty()
                var updateLabel by rememberSaveable { mutableStateOf("") }
                // 4.4: both are per session. A second account on the same phone must not open the
                // attendance screen on the previous account's tab, nor inherit its update link.
                LaunchedEffect(sessionKey) {
                    attendanceTab = 0
                    updateUrl = ""
                    updateLabel = ""
                }
                // The design's bar has four destinations: the punch, the log, the leaves, the expenses.
                // Everything else (profile, penalties, notifications) is reached from the header.
                // 22 Dec 2026 — التاب بيتحدد للمسارات اللي هي فعلاً تاب. أي شاشة تانية (الملف
                // الشخصي، الكشف، الجزاءات، الأجهزة، التحديث) مابتدِيش تاب، فمفيش تاب بيتضيّأ غلط.
                val dsTab: DsTab? =
                    when (route) {
                        Route.HOME -> DsTab.FINGER
                        Route.EXPENSES -> DsTab.EXPENSE
                        Route.LEAVES -> DsTab.LEAVES
                        Route.ATTENDANCE -> DsTab.LOG
                        else -> null
                    }
                // 119: a required build above the installed one locks the whole app — no check-in, no
                // drawer, no routes. The Flutter app behaved this way (deleting the required row brought
                // it back on the next open); the Kotlin rebuild had reduced it to a line of text.
                val forcedUpdate = forcedUpdateFor(currentUpdate, com.goldenshine.employee.BuildConfig.VERSION_CODE)
                if (forcedUpdate != null) {
                    GsTheme(dark = dark) {
                        // Back does nothing here: the only way on is installing the update.
                        BackHandler(enabled = true) { }
                        // Approved render 86 (16 Dec 2026).
                        DsForceUpdateScreen(
                            update = forcedUpdate,
                            installedBuild = com.goldenshine.employee.BuildConfig.VERSION_CODE,
                            installedVersion = com.goldenshine.employee.BuildConfig.VERSION_NAME,
                        )
                    }
                    return
                }

                GsTheme(dark = dark) {
                    DsShell(
                        current = dsTab,
                        onSelect = { tab ->
                            routeName =
                                when (tab) {
                                    DsTab.FINGER -> Route.HOME.name
                                    DsTab.LOG -> {
                                        attendanceTab = 0
                                        Route.ATTENDANCE.name
                                    }
                                    DsTab.LEAVES -> Route.LEAVES.name
                                    DsTab.EXPENSE -> Route.EXPENSES.name
                                }
                        },
                        drawerContent = { closeDrawer ->
                            ModalDrawerSheet(
                                drawerContainerColor = D.appBar,
                                drawerShape =
                                    androidx.compose.foundation.shape
                                        .RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp),
                            ) {
                                DsDrawerBody(
                                    state = state,
                                    dark = dark,
                                    onToggleDark = { dark = !dark },
                                    onProfile = {
                                        closeDrawer()
                                        routeName = Route.ACCOUNT.name
                                    },
                                    onChangePassword = {
                                        closeDrawer()
                                        routeName = Route.CHANGE_PASSWORD.name
                                    },
                                    onPenalties = {
                                        closeDrawer()
                                        routeName = Route.PENALTIES.name
                                    },
                                    onObjections = {
                                        routeName = Route.OBJECTIONS.name
                                        scope.launch { vm.loadMyObjections() }
                                    },
                                    onLeaves = {
                                        closeDrawer()
                                        routeName = Route.LEAVES.name
                                    },
                                    onPayslip = {
                                        closeDrawer()
                                        routeName = Route.PAYSLIP.name
                                    },
                                    onSignOut = {
                                        closeDrawer()
                                        askSignOut = true
                                    },
                                )
                            }
                        },
                    ) { openDrawer ->
                        when (route) {
                            Route.HOME ->
                                DsHomeScreen(
                                    state = state,
                                    unread = state.unreadCount,
                                    update = if (updateDismissed) null else currentUpdate,
                                    onUpdateNow = { routeName = Route.UPDATE.name },
                                    onUpdateLater = { updateDismissed = true },
                                    // 17 Dec 2026, his note: the photo on today's card is the same photo as the profile —
                                    // tapping it there opens the same sheet, so the picture can be changed from either place.
                                    photo = avatarBitmap,
                                    onTapPhoto = {
                                        photoError = null
                                        photoSheet = true
                                    },
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    onOpenLog = {
                                        attendanceTab = 0
                                        routeName = Route.ATTENDANCE.name
                                    },
                                    onRefresh = { vm.refreshNow() },
                                    onCheckIn = { fix, site -> vm.checkIn(fix, site) },
                                    onCheckInPreflight = { vm.checkInPreflight() },
                                    onSiteHere = { fix -> vm.siteHere(fix.lat, fix.lon, fix.accuracyMeters) },
                                    onRetrySync = { vm.retrySync() },
                                    onDismissError = { vm.clearLastError() },
                                    onLoadMonth = { m -> vm.ensureMonth(m) },
                                )

                            Route.ATTENDANCE ->
                                DsLogScreen(
                                    state = state,
                                    unread = state.unreadCount,
                                    onRefresh = { vm.refreshNow() },
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    onLoadMonth = { m -> vm.ensureMonth(m) },
                                    onExport = { m, tabIndex ->
                                        // 20 Dec 2026 — كل تاب له تقريره: الكل/الحضور = كشف الشهر،
                                        // والمصاريف/المكافآت/الجزاءات = تقرير النوع من غير تقويم.
                                        scope.launch {
                                            runCatching {
                                                val dir = java.io.File(appContext.cacheDir, "exports").apply { mkdirs() }
                                                val simple =
                                                    when (tabIndex) {
                                                        4 -> Triple("تقرير الجزاءات", "الجزاءات", state.serverPay[m]?.penalties)
                                                        3 -> Triple("تقرير المكافآت", "المكافآت", state.serverPay[m]?.bonuses)
                                                        5 -> Triple("تقرير المصاريف", "المصاريف", state.serverPay[m]?.expenses)
                                                        else -> null
                                                    }
                                                val label =
                                                    simple?.let { it.first } ?: "كشف"
                                                val name =
                                                    label + "-" + com.goldenshine.employee.core.GsClock.monthTitle(m).replace(' ', '-') + ".pdf"
                                                val file = java.io.File(dir, name)
                                                val html =
                                                    if (simple == null) {
                                                        com.goldenshine.employee.data.StatementPdf.html(state, m)
                                                    } else {
                                                        val kind = simple.second
                                                        val moves =
                                                            state.monthCalc[m]?.movements.orEmpty()
                                                                .filter { it.kind.contains(kind) }
                                                        com.goldenshine.employee.data.StatementPdf.simpleHtml(
                                                            state = state,
                                                            month = m,
                                                            title = simple.first,
                                                            totals = listOf(kind to simple.third),
                                                            headers = listOf("التاريخ", "البيان", "المبلغ"),
                                                            rows =
                                                                moves.map { mv ->
                                                                    listOf(
                                                                        mv.day,
                                                                        mv.reason ?: mv.statusLabel ?: "—",
                                                                        com.goldenshine.employee.core.GsText.money(mv.value),
                                                                    )
                                                                },
                                                            totalLabel = "الإجمالي",
                                                            totalValue = simple.third,
                                                        )
                                                    }
                                                val ok =
                                                    com.goldenshine.employee.data.StatementPdf.write(
                                                        appContext,
                                                        file,
                                                        html,
                                                    )
                                                if (!ok) {
                                                    // فشل التصدير مايبقاش صامت.
                                                    vm.note("مقدرتش أعمل الكشف، جرّب تاني")
                                                    return@launch
                                                }
                                                val uri =
                                                    androidx.core.content.FileProvider.getUriForFile(
                                                        appContext,
                                                        BuildConfig.APPLICATION_ID + ".fileprovider",
                                                        file,
                                                    )
                                                val send =
                                                    android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                        type = "application/pdf"
                                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                                        putExtra(android.content.Intent.EXTRA_SUBJECT, name)
                                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                appContext.startActivity(
                                                    android.content.Intent
                                                        .createChooser(send, "كشف الشهر")
                                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                                )
                                            }.onFailure {
                                                // 20 Dec 2026 — أي استثناء في التصدير بيطلع رسالة، مفيش بلع.
                                                vm.note("مقدرتش أعمل الكشف، جرّب تاني")
                                            }
                                        }
                                    },
                                    initialTab = attendanceTab,
                                    onObjection = { draft -> vm.submitObjection(draft) },
                                )

                            // 17 Dec 2026, the design he approved: the weekly day off only — no types, dates, reason.
                            Route.LEAVES -> {
                                androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadWeeklyDayOff() }
                                DsWeeklyLeaveScreen(
                                    state = state,
                                    unread = state.unreadCount,
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    onConfirm = { day -> vm.confirmWeeklyDayOff(day) },
                                )
                            }

                            // 22 Dec 2026 — السيرفر الجديد بقى فيه `GET /me/devices` و`GET /app/version`،
                            // فالشاشتين رجعوا للشغل: الأجهزة عرض بس (الموظف مابيعتمدش جهاز)،
                            // والتحديث بيقرا آخر إصدار من السيرفر.
                            Route.DEVICES ->
                                DsDevicesScreen(
                                    thisDeviceId = vm.deviceId,
                                    onLoad = {
                                        vm.myDevices()?.map {
                                            DeviceRow(
                                                rowId = it.id,
                                                deviceId = it.deviceId,
                                                label = it.name.ifBlank { it.platform }.ifBlank { "جهاز" },
                                                // 23 Dec 2026 — `status` من السيرفر نفسه، مش مستنتجة من علمين.
                                                status =
                                                    it.status.ifBlank {
                                                        if (it.blocked) "blocked" else if (it.approved) "approved" else "pending"
                                                    },
                                                createdAt = it.firstSeenAt.ifBlank { null },
                                                lastSeenAt = it.lastSeenAt.ifBlank { null },
                                            )
                                        }
                                    },
                                    // 23 Dec 2026 — `DELETE /me/devices/:id`: الموظف بيحذف جهازه هو بس.
                                    onRemove = { row -> vm.deleteDevice(row.rowId) },
                                    onRemoveAll = { null },
                                    onBack = { routeName = Route.ACCOUNT.name },
                                )

                            Route.UPDATE ->
                                DsUpdateScreen(
                                    update = state.update,
                                    installedBuild = com.goldenshine.employee.BuildConfig.VERSION_CODE,
                                    onBack = { routeName = Route.ACCOUNT.name },
                                )

                            // 17 Dec 2026, his note: the tab opens the request form itself, not the list.
                            Route.EXPENSES ->
                                DsExpenseScreen(
                                    onRefresh = { vm.refreshNow() },
                                    state = state,
                                    unread = state.unreadCount,
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    onRequest = { amount -> vm.requestAdvance(amount) },
                                    onEdit = { id, amount -> vm.editAdvance(id, amount) },
                                    onCancel = { id -> vm.cancelAdvance(id) },
                                    onOpenList = { routeName = Route.EXPENSE_LIST.name },
                                )

                            Route.EXPENSE_LIST ->
                                DsExpensesListScreen(
                                    state = state,
                                    unread = state.unreadCount,
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    onNewRequest = { routeName = Route.EXPENSES.name },
                                    onRefresh = { vm.refreshNow() },
                                )

                            Route.ACCOUNT ->
                                DsProfileScreen(
                                    onRefresh = { vm.refreshNow() },
                                    state = state,
                                    photo = avatarBitmap,
                                    onTapPhoto = {
                                        photoError = null
                                        photoSheet = true
                                    },
                                    unread = state.unreadCount,
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    onOpenPayslip = { routeName = Route.PAYSLIP.name },
                                    onOpenAttendance = {
                                        attendanceTab = 1
                                        routeName = Route.ATTENDANCE.name
                                    },
                                    onOpenExpenses = {
                                        attendanceTab = 5
                                        routeName = Route.ATTENDANCE.name
                                    },
                                    // Absences are not rows in the log, so this lands on الكل rather than a tab that
                                    // would show nothing of the kind.
                                    onOpenAbsences = {
                                        attendanceTab = 0
                                        routeName = Route.ATTENDANCE.name
                                    },
                                    onOpenLeaves = { routeName = Route.LEAVES.name },
                                    onOpenPenalties = { routeName = Route.PENALTIES.name },
                                )

                            // راتبي: the same screen the Flutter app opens from حسابي, reading the month from the server.
                            Route.PAYSLIP ->
                                PayslipScreen(
                                    onExport = { m ->
                                        scope.launch {
                                            runCatching {
                                                val dir = java.io.File(appContext.cacheDir, "exports").apply { mkdirs() }
                                                val name =
                                                    "كشف-" + com.goldenshine.employee.core.GsClock.monthTitle(m).replace(' ', '-') + ".pdf"
                                                val file = java.io.File(dir, name)
                                                val ok =
                                                    com.goldenshine.employee.data.StatementPdf.write(
                                                        appContext,
                                                        file,
                                                        com.goldenshine.employee.data.StatementPdf.html(state, m),
                                                    )
                                                if (!ok) {
                                                    vm.note("مقدرتش أعمل الكشف، جرّب تاني")
                                                    return@launch
                                                }
                                                val uri =
                                                    androidx.core.content.FileProvider.getUriForFile(
                                                        appContext,
                                                        BuildConfig.APPLICATION_ID + ".fileprovider",
                                                        file,
                                                    )
                                                val send =
                                                    android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                        type = "application/pdf"
                                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                                        putExtra(android.content.Intent.EXTRA_SUBJECT, name)
                                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                appContext.startActivity(
                                                    android.content.Intent
                                                        .createChooser(send, "كشف الشهر")
                                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                                )
                                            }.onFailure { vm.note("مقدرتش أعمل الكشف، جرّب تاني") }
                                        }
                                    },
                                    state = state,
                                    onLoadMonth = { month -> vm.loadPayroll(month) },
                                    onRefresh = { vm.refreshNow() },
                                    onBack = { routeName = Route.ACCOUNT.name },
                                )

                            Route.PENALTIES -> {
                                LaunchedEffect(Unit) { vm.loadPenalties() }
                                DsPenaltiesScreen(
                                    // 20 Dec 2026, قاعدة محمد: أي تعديل في بنود الجزاءات يظهر من غير
                                    // بناء جديد — الشاشة بتجيب اللائحة كل مرة تتفتح، ومع السحب للتحديث.
                                    onRefresh = {
                                        vm.loadPenalties()
                                        vm.refreshNow()
                                    },
                                    catalog = state.penaltyCatalog,
                                    loading = state.penaltyCatalogLoading,
                                    error = state.penaltyCatalogError,
                                    onRetry = { vm.loadPenalties() },
                                    unread = state.unreadCount,
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onBack = { routeName = Route.ACCOUNT.name },
                                )
                            }

                            // Approved render 91 (16 Dec 2026): the Ds gate for a request management has not acted on.
                            Route.AWAITING -> {
                                androidx.compose.runtime.LaunchedEffect(Unit) { vm.loadPendingObjections() }
                                DsAwaitingScreen(
                                    rows = state.chain.filter { it.open && it.receivedAt == null },
                                    objections = state.objectionPending,
                                    onRefresh = {
                                        vm.refreshNow()
                                        null
                                    },
                                    onCancel = { id -> vm.cancelAdvance(id) },
                                    onBack = { routeName = Route.HOME.name },
                                )
                            }

                            Route.NOTIFICATIONS ->
                                DsNotificationsScreen(
                                    state = state,
                                    unread = state.unreadCount,
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    onBack = { routeName = Route.HOME.name },
                                    onMarkRead = { id -> vm.markRead(id) },
                                    onMarkAllRead = { vm.markAllRead() },
                                    onLoadLocalRejections = vm::loadLocalRejections,
                                    onOpen = { target ->
                                        when (target) {
                                            NoticeTarget.LEAVES -> routeName = Route.LEAVES.name
                                            NoticeTarget.EXPENSES -> {
                                                attendanceTab = 5
                                                routeName = Route.ATTENDANCE.name
                                            }
                                            NoticeTarget.LOG -> {
                                                attendanceTab = 1
                                                routeName = Route.ATTENDANCE.name
                                            }
                                            NoticeTarget.HOME -> routeName = Route.HOME.name
                                            NoticeTarget.PAYSLIP -> routeName = Route.PAYSLIP.name
                                            NoticeTarget.PROFILE -> routeName = Route.ACCOUNT.name
                                            NoticeTarget.MESSAGE -> Unit
                                        }
                                    },
                                )

                            Route.OBJECTIONS ->
                                DsMyObjectionsScreen(
                                    unread = state.unreadCount,
                                    onBell = { routeName = Route.NOTIFICATIONS.name },
                                    onMenu = openDrawer,
                                    rows = state.myObjections,
                                    monthLabel = com.goldenshine.employee.core.GsClock.monthTitle(GsClock.monthKey()),
                                )

                            Route.CHANGE_PASSWORD -> {
                                val phone = state.profile?.phone ?: ""
                                // Approved render 84 (16 Dec 2026).
                                DsChangePasswordScreen(
                                    onChange = { current, next -> vm.changeOwnPassword(phone, current, next) },
                                    onDone = { routeName = Route.ACCOUNT.name },
                                    onBack = { routeName = Route.ACCOUNT.name },
                                )
                            }
                        }
                    }
                }
                val crop = cropSource
                if (photoSheet) {
                    com.goldenshine.employee.ui.components.PhotoSheet(
                        hasPhoto = avatarBitmap != null,
                        onCamera = {
                            photoSheet = false
                            runCatching {
                                val file = java.io.File(photoFile, "camera.jpg")
                                val uri =
                                    androidx.core.content.FileProvider.getUriForFile(
                                        appContext,
                                        appContext.packageName + ".fileprovider",
                                        file,
                                    )
                                cameraUri = uri
                                cameraPicker.launch(uri)
                            }.onFailure { photoError = "الكاميرا مش متاحة على الجهاز ده" }
                        },
                        onGallery = {
                            photoSheet = false
                            runCatching { galleryPicker.launch("image/*") }
                                .onFailure { photoError = "المعرض مش متاح على الجهاز ده" }
                        },
                        onRemove = {
                            photoSheet = false
                            photoBusy = true
                            vm.removeAvatar { err ->
                                photoBusy = false
                                if (err != null) photoError = err
                            }
                        },
                        onDismiss = { photoSheet = false },
                    )
                }
                if (crop != null) {
                    androidx.compose.material3.Surface(color = com.goldenshine.employee.ui.design.D.page) {
                        com.goldenshine.employee.ui.components.CropScreen(
                            bitmap = crop,
                            onCancel = { cropSource = null },
                            onSave = { bytes ->
                                cropSource = null
                                photoBusy = true
                                vm.uploadAvatar(bytes) { err ->
                                    photoBusy = false
                                    if (err != null) photoError = err
                                }
                            },
                        )
                    }
                }
                if (photoBusy) {
                    androidx.compose.material3.Surface(
                        color =
                            androidx.compose.ui.graphics.Color.Black
                                .copy(alpha = 0.35f),
                    ) {
                        androidx.compose.foundation.layout.Box(
                            modifier =
                                androidx.compose.ui.Modifier
                                    .fillMaxSize(),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(color = com.goldenshine.employee.ui.design.D.green)
                        }
                    }
                }
                val pErr = photoError
                if (pErr != null) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { photoError = null },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { photoError = null }) {
                                androidx.compose.material3.Text("تمام")
                            }
                        },
                        title = { androidx.compose.material3.Text("صورة الملف الشخصي") },
                        text = { androidx.compose.material3.Text(pErr) },
                    )
                }
                if (askSignOut) {
                    GsSignOutDialog(
                        onDismiss = { askSignOut = false },
                        onConfirm = {
                            askSignOut = false
                            vm.signOut()
                        },
                    )
                }

                // 17 Dec 2026, his decision: an approved advance stays unconfirmed until the employee says
                // otherwise. The window covers the screen, has one green button and no way out; it comes back
                // after a restart because the server row — stage 2 with received_at empty — decides it, and it
                // disappears by itself when the receipt is confirmed (by hand or automatically after 30 hours).
                val acks = vm.pendingReceipts
                if (acks.isNotEmpty()) {
                    val ackScope = androidx.compose.runtime.rememberCoroutineScope()
                    var ackBusy by remember { mutableStateOf(false) }
                    var ackError by remember { mutableStateOf<String?>(null) }
                    val ackRow = acks.first()
                    androidx.compose.runtime.LaunchedEffect(ackRow.id) { ackError = null }
                    DsAckDialog(
                        row = ackRow,
                        index = 1,
                        total = acks.size,
                        busy = ackBusy,
                        error = ackError,
                        onConfirm = {
                            if (!ackBusy) {
                                ackBusy = true
                                ackScope.launch {
                                    ackError = vm.confirmReceipt(ackRow.id)
                                    ackBusy = false
                                }
                            }
                        },
                    )
                }

                val note = soon
                if (note != null) {
                    GsComingSoon(
                        title = note,
                        note = "",
                        onDismiss = { soon = null },
                    )
                }
            }
    }
}

/** The phone's own model, as the device row prints it. */
private fun deviceModelName(): String =
    (android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL)
        .replaceFirstChar { it.uppercase() }
        .trim()

/**
 * 18 Dec 2026, 21:59 — his decision, while we chase the month-read failure: screen capture stays ON for
 * every screen so he can send a picture of what he sees. This is temporary and it is the only switch.
 *
 * OPEN ITEM, must be flipped back to `true` before the final release: F10 gate condition.
 * `false` here disables FLAG_SECURE on every money screen (السجل، راتبي، المصاريف، كشف الحساب).
 */
object ScreenshotBlock {
    // 20 Dec 2026 — مراجعة السمكة: منع تصوير الشاشة على شاشات الفلوس قبل النزول. اتفتح تاني.
    const val ENABLED: Boolean = true
}
