package com.goldenshine.employee.ui.design

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.accuracyRefusal
import com.goldenshine.employee.domain.Fix
import com.goldenshine.employee.domain.Permissions
import com.goldenshine.employee.domain.SiteHere
import com.goldenshine.employee.domain.SiteHereSite
import com.goldenshine.employee.location.LocationFixer
import com.goldenshine.employee.ui.components.GsPullRefreshScreen
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * البصمات: the design's home.
 *
 * The check-in keeps every rule the old card had — permission, one GPS burst with a ceiling, the
 * server's own decision on day off, clock, site and distance, and the write to the phone's queue
 * before anything is sent. What changed is the frame: today's card, the employee, where he is, which
 * shift the site runs, and one green button.
 */
@Composable
fun DsHomeScreen(
    state: AppState,
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    onOpenLog: () -> Unit,
    onCheckIn: suspend (Fix, String?) -> String?,
    onCheckInPreflight: () -> String?,
    onSiteHere: suspend (Fix) -> SiteHere?,
    onRetrySync: () -> Unit,
    onDismissError: () -> Unit,
    /** 23 Dec 2026 — للرسم فقط: كارت «فعّل الموقع» من غير جهاز حقيقي. */
    renderLocationDenied: Boolean = false,
    onLoadMonth: suspend (String) -> Unit = {},
    onRefresh: suspend () -> Unit = {},
    /**
     * 23 Dec 2026 — كارت التحديث اللي السيرفر قال عليه. اختياري = «حدّث الآن» و«بعدين»؛
     * الإجباري بيتقفل على شاشة لوحده مش هنا. مفيش صف = مفيش كارت.
     */
    update: com.goldenshine.employee.domain.AppUpdateRow? = null,
    onUpdateNow: () -> Unit = {},
    onUpdateLater: () -> Unit = {},
    /**
     * The person's own photo, already decoded, and the tap that opens the photo sheet.
     *
     * 17 Dec 2026, his note: the photo on today's card is changeable from there too, so the same
     * bitmap and the same sheet are handed down from the root — one photo, one upload path, and the
     * new picture shows on the card, in the profile and in the drawer at once.
     */
    photo: android.graphics.Bitmap? = null,
    onTapPhoto: (() -> Unit)? = null,
    /** Screenshot hook: the site probe's answer, so the card can be drawn in its own states. */
    initialHere: SiteHere? = null,
    /** Screenshot hook: the sites the chooser offers, when the render has no real probe. */
    initialChoices: List<SiteHereSite> = emptyList(),
) {
    var calMonth by remember { mutableStateOf(YearMonth.from(GsClock.now().toLocalDate())) }
    LaunchedEffect(calMonth) { onLoadMonth(calMonth.toString()) }

    GsPullRefreshScreen(
        onRefresh = onRefresh,
        failure = { state.lastError },
    ) {
        Column(modifier = Modifier.fillMaxSize().background(D.page)) {
            DsTopBar(onBell = onBell, onMenu = onMenu, unread = unread)
            // 17 Dec 2026, his note: the calendar card owns the space left under it, so this column does
            // not scroll — the check-in card takes what it needs and the month takes the rest.
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
            ) {
                Spacer(Modifier.height(10.dp))
                if (state.approvalUnchecked) {
                    DsNotice("بنعرض بيانات محفوظة — لسه متأكدنا من اعتماد الجهاز. هيتأكد أول ما النت يرجع.")
                    Spacer(Modifier.height(8.dp))
                }
                // 23 Dec 2026 — كارت «فيه تحديث» الاختياري: الأرقام والملاحظات من السيرفر زي ما هي.
                update?.takeIf { !it.required }?.let { row ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        DsNotice(
                            "فيه تحديث جديد (${row.version}). " + row.notes,
                            amber = true,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(modifier = Modifier.pressable(), onClick = onUpdateLater) {
                                Text("بعدين", color = D.amberInk, fontFamily = CairoFamily, fontSize = 12.sp, fontWeight = FontWeight.Normal)
                            }
                            TextButton(modifier = Modifier.pressable(), onClick = onUpdateNow) {
                                Text("حدّث الآن", color = D.amberInk, fontFamily = CairoFamily, fontSize = 12.sp, fontWeight = FontWeight.Normal)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val notice = state.lastError
                if (notice != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) { DsNotice(notice, amber = true) }
                        TextButton(modifier = Modifier.pressable(), onClick = onDismissError) {
                            Text("تمام", color = D.amberInk, fontFamily = CairoFamily, fontSize = 12.sp, fontWeight = FontWeight.Normal)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                DsCheckInCard(
                    initialHere = initialHere,
                    initialChoices = initialChoices,
                    photo = photo,
                    onTapPhoto = onTapPhoto,
                    state = state,
                    onCheckIn = onCheckIn,
                    preflight = onCheckInPreflight,
                    onSiteHere = onSiteHere,
                    onRetrySync = onRetrySync,
                    onDismissError = onDismissError,
                    renderLocationDenied = renderLocationDenied,
                )
                Spacer(Modifier.height(12.dp))
                DsHomeMonth(
                    state = state,
                    month = calMonth,
                    onPrev = { calMonth = calMonth.minusMonths(1) },
                    onNext = { if (calMonth < YearMonth.from(GsClock.now().toLocalDate())) calMonth = calMonth.plusMonths(1) },
                    onClick = onOpenLog,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

/**
 * 17 Dec 2026, his note: the result of a punch is always answered with a sheet, not with a pill.
 *
 * Three outcomes, one shape: a recorded punch (clean or flagged for review), a refusal, and a phone
 * that could not place him. Each carries its own icon, its own sentence and its own buttons — «تمام»
 * always, «حاول تاني» when trying again can help, and «بلّغ مدير النظام» whenever the person is stuck.
 */
internal sealed interface CheckInResult {
    /** A row was written. `review` is the server's reason when it flagged the punch. */
    data class Done(
        val time: String,
        val shift: String,
        val review: String?,
    ) : CheckInResult

    /** The server refused: today that is only "outside every site's radius". */
    data class Refused(
        val reason: String,
    ) : CheckInResult

    /** No usable reading arrived in the time allowed. */
    data class NoFix(
        val message: String,
    ) : CheckInResult
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun DsCheckInResultSheet(
    result: CheckInResult,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        DsCheckInResultBody(
            result = result,
            onDismiss = onDismiss,
            onRetry = onRetry,
        )
    }
}

/**
 * The sheet's own body, outside the sheet, so the same pixels can be rendered and looked at. The app
 * draws this inside the bottom sheet; the render tests draw it directly, because a ModalBottomSheet
 * is a window of its own and does not appear in a Paparazzi snapshot.
 */
@Composable
internal fun DsCheckInResultBody(
    result: CheckInResult,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val done = result is CheckInResult.Done
        val review = (result as? CheckInResult.Done)?.review
        Box(
            modifier = Modifier.size(96.dp).clip(CircleShape).background(if (done) D.okBg else D.amberBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (done) Icons.Filled.Check else Icons.Outlined.Place,
                contentDescription = null,
                tint = if (done) D.okInk else D.amberInk,
                modifier = Modifier.size(46.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        val title =
            when (result) {
                is CheckInResult.Done ->
                    if (review == null) "تم تسجيل حضورك" else "تم تسجيل حضورك — في انتظار مراجعة مدير النظام"
                is CheckInResult.Refused -> "مش جوه نطاق أي موقع"
                is CheckInResult.NoFix -> "معرفناش نحدد موقعك"
            }
        Text(
            text = title,
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = if (review == null) 20.sp else 17.sp,
            fontWeight = FontWeight.Normal,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        val detail =
            when (result) {
                is CheckInResult.Done -> review
                is CheckInResult.Refused -> result.reason
                is CheckInResult.NoFix -> result.message
            }
        if (!detail.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = detail,
                color = if (done) D.amberInk else D.muted,
                fontFamily = CairoFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        val time = (result as? CheckInResult.Done)?.time.orEmpty()
        val shift = (result as? CheckInResult.Done)?.shift.orEmpty()
        if (time.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            SheetLine(Icons.Outlined.Schedule, time)
        }
        if (shift.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            SheetLine(Icons.Outlined.Schedule, shift)
        }
        Spacer(Modifier.height(20.dp))
        // 23 Dec 2026, قرار المستخدم: زر «بلّغ مدير النظام» اتشال من التطبيق خالص.
        // «تمام» دايماً، و«حاول تاني» عند الفشل.
        DsPrimaryButton(text = "تمام", enabled = true) { onDismiss() }
        if (result !is CheckInResult.Done) {
            Spacer(Modifier.height(8.dp))
            TextButton(modifier = Modifier.fillMaxWidth().pressable(), onClick = { onRetry() }) {
                Text("حاول تاني", color = D.okInk, fontFamily = CairoFamily, fontSize = 14.sp, fontWeight = FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun SheetLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                // 20 Dec 2026 — اعتماد محمد (صف C): تعبئة خضراء فاتحة #EDF6EF، بدون حدود.
                .background(Color(0xFFEDF6EF))
                .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(text, color = D.ink, fontFamily = CairoFamily, fontSize = 15.sp, fontWeight = FontWeight.Normal)
        Spacer(Modifier.width(8.dp))
        Icon(icon, contentDescription = null, tint = D.okInk, modifier = Modifier.size(18.dp))
    }
}

/** The approved check-in button's green, sampled from his render (72). */
private val CheckInGreen = Color(0xFF2DB35C)

/** A thin line of text in the design's own voice, for the states the design has no card for. */
@Composable
fun DsNotice(
    text: String,
    amber: Boolean = false,
) {
    Text(
        text = text,
        color = if (amber) D.amberInk else D.muted,
        fontFamily = CairoFamily,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        // 23 Dec 2026, محمد: السطر كان بيتقص. النص بيلف على أكتر من سطر ومحاذي لليمين.
        textAlign = androidx.compose.ui.text.style.TextAlign.Right,
        maxLines = 3,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                // 20 Dec 2026, قراره: الصناديق الفاضية أخضر فاتح خفيف من لون البراند، مش كريمي.
                .background(if (amber) D.amberBg else D.okBg.copy(alpha = 0.45f))
                .padding(horizontal = 12.dp, vertical = 9.dp),
    )
}

@Composable
private fun DsCheckInCard(
    state: AppState,
    onCheckIn: suspend (Fix, String?) -> String?,
    preflight: () -> String?,
    onSiteHere: suspend (Fix) -> SiteHere?,
    onRetrySync: () -> Unit,
    onDismissError: () -> Unit = {},
    initialHere: SiteHere? = null,
    initialChoices: List<SiteHereSite> = emptyList(),
    photo: android.graphics.Bitmap? = null,
    onTapPhoto: (() -> Unit)? = null,
    /** 23 Dec 2026 — للرسم فقط: إظهار حالة «الموقع مرفوض» من غير جهاز حقيقي. */
    renderLocationDenied: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fixer = remember { LocationFixer(context) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var needsSettings by remember { mutableStateOf(false) }
    // 23 Dec 2026 — «الموظف مش هيعرف يعمل ده» (محمد): التطبيق يفتح الإعدادات بنفسه، ولما يرجع
    // يعيد قراءة الموقع فورًا بدل ما يحتاج يقفل ويفتح.
    var resumeTick by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        resumeTick++
    }

    val today = state.checkInRowForCard()
    val liveRules = state.rulesFor(GsClock.monthKey())
    val siteToday =
        state
            .sitesToday()
            .firstOrNull()
            ?.id
            .orEmpty()
    val pricedShift =
        state.profile?.let { me ->
            liveRules.pricedShiftFor(today?.shiftId, me.id, me.shift, GsClock.nowDate(), siteToday)
        }
    // 18 Dec 2026, his rule: the minutes late and the review flag are the server's own. The minutes come
    // from the day row `gs_my_month_days` returned; the flag is the one the server put on the punch. No
    // start time is subtracted on the phone any more, so the card cannot print a number the payslip
    // never charged.
    val todayServerDay =
        today?.let { row ->
            state.monthCalc[GsClock.monthKey()]?.days?.firstOrNull { it.day == row.day }
        }
    // 20 Dec 2026 — من غير 0 افتراضي: السيرفر مابعتش دقايق = «—».
    val late = todayServerDay?.lateMinutes ?: today?.lateMinutes
    val needsReview = today?.needsReview == true
    val now = GsClock.now()

    var fixState by remember { mutableStateOf<Fix?>(null) }
    var picked by remember { mutableStateOf<String?>(null) }
    var here by remember { mutableStateOf(initialHere) }
    var locating by remember { mutableStateOf(false) }

    fun choicesNow(): List<SiteHereSite> {
        if (initialChoices.isNotEmpty()) return initialChoices
        val at = here ?: return emptyList()
        if (!at.ok) return emptyList()
        val mine = state.sitesToday().map { it.id }.toSet()
        val allowed = at.inRangeSites.filter { it.siteId in mine }
        val narrowed =
            if (at.ownSiteOnly && !at.ownSiteId.isNullOrBlank()) {
                allowed.filter { it.siteId == at.ownSiteId }
            } else {
                allowed
            }
        return narrowed.sortedBy { it.distanceM }
    }

    // 17 Dec 2026, his note: every punch attempt is answered with a sheet — recorded, refused, or a
    // phone that could not place him — instead of a line that changes in the status pill.
    var result by remember { mutableStateOf<CheckInResult?>(null) }

    fun start() {
        error = null
        if (!fixer.isLocationEnabled()) {
            error = "خدمة الموقع مقفولة. افتحها من إعدادات الموبايل وجرّب تاني — ولو مش عارف، كلّم المشرف"
            return
        }
        busy = true
        scope.launch {
            // The busy state is the check-in's only animation: the button swaps the fingerprint for a
            // spinner and the label turns to «جاري تحديد موقعك بدقة...». A punch that resolves in a
            // few hundred milliseconds used to flash past unread, so it is held for a beat.
            val shown = System.currentTimeMillis()
            try {
                // 17 Dec 2026, his note: a reading the phone already has, younger than two minutes,
                // is the place he is standing in — use it at once instead of hunting for a new one.
                val fix =
                    try {
                        fixer.lastKnown() ?: fixer.bestFix()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                if (fix == null) {
                    error = null
                    result =
                        CheckInResult.NoFix(
                            "مش لاقي موقعك. جرّب في مكان مفتوح وجرّب تاني",
                        )
                } else {
                    val refusal =
                        try {
                            // 20 Dec 2026: البصمة بالإحداثيات بس — مفيش أي باراميتر موقع.
                            onCheckIn(fix, null)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            "حصلت مشكلة في التسجيل، جرّب تاني — ولو بتتكرر كلّم المشرف"
                        }
                    if (refusal != null && refusal.isNotEmpty()) {
                        // The refusal is the sheet's own answer now, not a pill that outlives it.
                        error = null
                        result = CheckInResult.Refused(refusal)
                    } else if (refusal == null) {
                        val punch =
                            com.goldenshine.employee.core.GsClock
                                .clockText(java.time.LocalDateTime.now())
                        onDismissError()
                        result =
                            CheckInResult.Done(
                                time = punch,
                                shift = pricedShift?.name.orEmpty().trim(),
                                review = state.checkInReview,
                            )
                    }
                }
            } finally {
                val spent = System.currentTimeMillis() - shown
                if (spent < 1400) kotlinx.coroutines.delay(1400 - spent)
                busy = false
            }
        }
    }

    val permission =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { granted ->
            if (granted.values.any { it }) {
                start()
            } else {
                val activity = context as? android.app.Activity
                val canAsk =
                    activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) == true ||
                        activity?.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION) == true
                if (canAsk) {
                    error = "يلزم السماح بالوصول للموقع لتسجيل الحضور"
                } else {
                    needsSettings = true
                    error = "الموقع مرفوض للتطبيق. فعّله من إعدادات الموبايل — ولو محتاج مساعدة كلّم المشرف"
                }
            }
        }

    fun request() {
        // 18 Dec 2026, his rule: a note beside the button is information, never a gate. Whatever the
        // phone knows about the day or the clock, the punch goes up and the server answers.
        error = preflight()
        if (fixer.hasPermission()) {
            start()
        } else {
            permission.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        }
    }

    val shift =
        pricedShift
            ?.name
            .orEmpty()
            .trim()
            .removePrefix("وردية")
            .trim()
    val shiftStart = pricedShift?.start?.takeIf { it.isNotBlank() }
    // 20 Dec 2026 — مفيش id وردية كنص على الكارت.
    val safeShift = shift.takeIf { it.isNotBlank() && !it.contains("_") }.orEmpty()
    val siteLine =
        buildString {
            append(
                state
                    .sitesToday()
                    .firstOrNull()
                    ?.name
                    ?.takeIf { it.isNotBlank() }
                    // 23 Dec 2026 — لو قايمة المواقع مش محمّلة بس الموظف مربوط بموقع على `/me`،
                    // الكارت مايقولش «مفيش موقع مجدول» بالغلط.
                    ?: if (!state.profile?.siteId.isNullOrBlank()) "موقع الشركة" else "مفيش موقع مجدول",
            )
            // 20 Dec 2026 — سطر الموقع باسم الموقع بس؛ الوردية ليها سطرها في الكارت.
        }
    // 20 Dec 2026: «تم البصم» و«النهاردة إجازتك» من checkin_preview نفسه، مش حساب في التطبيق.
    // 23 Dec 2026 — الحكم للسيرفر: `today_status` الأول، وبعدها صف النهاردة/رد المعاينة.
    val done = state.checkInDoneToday(today, here?.alreadyPunched == true)
    val dayOff = here?.isDayOff == true || state.profile?.todayStatus == "rest"

    // 16 Dec 2026, his approved confirmation: the sheet is part of the check-in card, so it shows
    // over the screen the punch happened on.
    val shown = result
    if (shown != null) {
        DsCheckInResultSheet(
            result = shown,
            onDismiss = { result = null },
            onRetry = {
                result = null
                start()
            },
        )
    }

    LaunchedEffect(done, today?.time, resumeTick) {
        if (done) return@LaunchedEffect
        if (initialHere != null) return@LaunchedEffect
        here = null
        picked = null
        if (!fixer.hasPermission()) return@LaunchedEffect
        locating = true
        try {
            val fix = runCatching { fixer.bestFix() }.getOrNull()
            fixState = fix
            if (fix != null) here = runCatching { onSiteHere(fix) }.getOrNull()
        } finally {
            locating = false
        }
    }

    val accuracyProblem: String? = accuracyRefusal(fixState?.accuracyMeters)
    val choices: List<SiteHereSite> = choicesNow()
    val chosenSiteId: String? = picked ?: choices.singleOrNull()?.siteId

    // 20 Dec 2026 — رفض السيرفر بيتقال في الشيت بس. الكارت بيسكت عنه وهو مفتوح، عشان الرسالة
    // («خارج نطاق كل المواقع») ما تتكررش مرتين في نفس اللحظة.
    val refusalLine = error ?: state.checkInRefusal.takeIf { result == null }
    val hereLine: String =
        when {
            done ->
                buildString {
                    val recordedSite =
                        today
                            ?.siteId
                            ?.takeIf { it.isNotBlank() }
                            ?.let { state.siteNameOf(it) }
                            ?.takeIf { it.isNotBlank() } ?: "موقع البصمة"
                    append(recordedSite)
                    // 20 Dec 2026 — الاسم من السيرفر (`shift_name`)، ومفيش id بيتعرض كنص.
                    // 20 Dec 2026 — قرار محمد: سطر الموقع فيه اسم الموقع بس؛ الوردية ليها سطرها.
                }
            // A refusal reads in the status pill, not as an explanation line under the button.
            refusalLine != null -> refusalLine
            // Only a fix that actually arrived can be judged weak: with no fix at all the card keeps
            // naming the site instead of blaming the accuracy.
            accuracyProblem != null && fixState != null -> accuracyProblem
            here?.ok != true -> if (locating) "بنحدد موقعك..." else siteLine
            else -> {
                // 20 Dec 2026, قرار محمد: يظهر دايماً — اسم الموقع اللي هو فيه، أو أقرب موقع والمسافة.
                // مفيش تحذير زيادة ولا شرط.
                val at = here!!
                if (at.inRange) at.siteName else "أقرب موقع بعيد عنك ${at.distanceM.roundToInt()} م — ${at.siteName}"
            }
        }

    // Mohammed, 16 Dec: the line names the shift's start only — the end time was never in the data and
    // a made-up one would be a promise the app cannot keep.
    val serverShiftName = today?.shiftName?.trim().orEmpty()
    val serverShiftStart = today?.shiftStart?.trim().orEmpty()
    val lineName = safeShift.ifBlank { serverShiftName.takeIf { !it.contains("_") }.orEmpty() }
    val lineStart = shiftStart ?: serverShiftStart.takeIf { it.isNotBlank() }
    val shiftLine =
        when {
            // 20 Dec 2026, قراره: اسم الوردية زي ما هو من السيرفر من غير كلمة «وردية» قدامه.
            !lineStart.isNullOrBlank() && lineName.isNotBlank() -> "$lineName " + GsText.t12(lineStart)
            !lineStart.isNullOrBlank() -> GsText.t12(lineStart)
            lineName.isNotBlank() -> lineName
            else -> "مفيش وردية محددة"
        }

    // 22 Dec 2026 — القرار من قيمة السيرفر الإنجليزية، والعربي للعرض بس.
    val serverStatus = today?.statusCode?.trim()?.lowercase().orEmpty()
    val serverStatusAr = today?.statusAr?.trim().orEmpty()
    // 23 Dec 2026 — حالة اليوم وسببها من السيرفر (`/me`): مفيش حساب محلي للحالة.
    val todayStatus = state.profile?.todayStatus?.trim()?.lowercase().orEmpty()
    val canCheckIn = state.profile?.canCheckIn
    val statusText =
        when {
            state.attendanceWaiting -> "بانتظار الحفظ"
            needsReview || serverStatus == "review" -> "مراجعة"
            serverStatus == "absent" -> "غائب"
            serverStatus == "rest_paid" || serverStatus == "leave_paid" || serverStatus == "leave" -> "راحة"
            late != null && late > 0 -> "تأخير $late د"
            serverStatus == "accepted" && serverStatusAr.isNotBlank() -> serverStatusAr
            serverStatus.isNotBlank() -> "مراجعة"
            // 23 Dec 2026 — مفيش حركة لليوم: الحالة من `today_status` بتاع السيرفر، مش استنتاج.
            todayStatus == "present" -> "حاضر"
            todayStatus == "not_checked_in" -> "لم تبصم بعد"
            todayStatus == "leave_pending" -> "طلب إجازة معلّق"
            todayStatus == "leave" -> "إجازة"
            todayStatus == "rest" -> "راحة"
            todayStatus == "before_hire" -> "قبل التعيين"
            todayStatus == "suspended" -> "موقوف"
            todayStatus == "left" -> "منتهي"
            today == null -> "لم تبصم بعد"
            late == null -> "—"
            else -> "بدون تأخير"
        }
    // 23 Dec 2026, محمد: الحالة من السيرفر بس — `today_status` و`can_check_in` في `/me`.
    // شيلنا حساب «قبل الوردية» من ساعة الجهاز: التطبيق مابيستنتجش حالة اليوم.
    val statusKind =
        when {
            needsReview || serverStatus == "review" -> ChipKind.AMBER
            serverStatus == "absent" -> ChipKind.RED
            state.attendanceWaiting -> ChipKind.AMBER
            todayStatus == "present" -> ChipKind.OK
            todayStatus == "leave_pending" -> ChipKind.AMBER
            todayStatus == "leave" || todayStatus == "rest" || todayStatus == "before_hire" -> ChipKind.GREY
            todayStatus == "suspended" || todayStatus == "left" -> ChipKind.RED
            todayStatus == "not_checked_in" -> if (canCheckIn == true) ChipKind.AMBER else ChipKind.GREY
            (late ?: 0) > 0 -> ChipKind.AMBER
            today != null -> ChipKind.OK
            canCheckIn == false -> ChipKind.GREY
            else -> ChipKind.AMBER
        }

    DsCard {
        Text(
            text = "حضور اليوم",
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        // The date on the right, the clock on the left, inside the one lavender line.
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEDF6EF))
                    .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = D.pillInk, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = GsClock.dayTitle(GsClock.nowDate()),
                color = D.pillInk,
                fontFamily = CairoFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.weight(1f))
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = D.pillInk, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            val clock = GsText.clockLabel(now)
            Text(
                text = "${clock.first} ${clock.second}",
                color = D.pillInk,
                fontFamily = CairoFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 17 Dec 2026, his note: the same avatar as the profile, with the camera badge, so the
            // picture is changeable from today's card as well.
            com.goldenshine.employee.ui.components.ProfileAvatar(
                name = state.profile?.name.orEmpty(),
                bitmap = photo,
                size = 62.dp,
                onTap = onTapPhoto,
            )
            Spacer(Modifier.width(10.dp))
            DsChip(state.profile?.name.orEmpty(), ChipKind.NAME, fontSize = 13)
            Spacer(Modifier.width(6.dp))
            DsChip(statusText, statusKind, fontSize = 12)
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        DsPill(Icons.Outlined.Place, hereLine)
        Spacer(Modifier.height(8.dp))
        DsPill(Icons.Outlined.AccessTime, shiftLine)
        Spacer(Modifier.height(14.dp))

        // 20 Dec 2026, قرار محمد: مفيش نافذة «اختار موقعك». الكارت بيوري الموقع اللي إنت واقف فيه
        // من `checkin_preview`، والبصمة بتتبعت بالإحداثيات بس.
        if (done) {
            // 16 Dec 2026, the approved screen: after a punch the button stays in place, reads «مسجّل»
            // and cannot be pressed, at half the green. The confirmation arrives as a sheet below.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CheckInGreen.copy(alpha = 0.5f)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "مسجّل",
                    color = Color.White.copy(alpha = 0.9f),
                    fontFamily = CairoFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                )
                Spacer(Modifier.width(10.dp))
                Icon(
                    Icons.Filled.Fingerprint,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(26.dp),
                )
            }
        } else {
            // 23 Dec 2026 — «النهاردة إجازتك» من `today_status` / `can_check_in_reason`، مش من
            // `day_off` ولا من تبديلات محسوبة في التطبيق.
            val dayOff =
                state.profile?.let {
                    it.todayStatus == "rest" ||
                        (it.canCheckIn == false && it.canCheckInReason == "day_off")
                } == true
            // 16 Dec 2026, the approved screen: one solid green button, 72dp tall, 18sp, the
            // fingerprint at 26dp on its right, corners 16.
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (dayOff) D.muted.copy(alpha = 0.45f) else CheckInGreen)
                        .pressable()
                        .clickable(enabled = !busy) { request() },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        when {
                            busy -> "جاري تحديد موقعك بدقة..."
                            dayOff -> "النهاردة إجازتك — سجّل لو اشتغلت"
                            else -> "سجّل حضوري"
                        },
                    color = Color.White,
                    fontFamily = CairoFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                )
                Spacer(Modifier.width(10.dp))
                if (busy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                } else {
                    Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        }

        // 23 Dec 2026 — محمد: الصلاح من التطبيق نفسه، مش من إعدادات يظبطها الموظف بنفسه.
        // مرفوض نهائيًا أو GPS مقفول → سطر واحد بسيط وزرار كبير «فعّل الموقع» يفتح المكان الصح.
        // في بيئة الرسم (Paparazzi) خدمات الموقع مش موجودة — بنعتبرها متاحة هناك.
        val locationReady =
            runCatching { fixer.hasPermission() && fixer.isLocationEnabled() }.getOrDefault(true)
        if (needsSettings || renderLocationDenied || !locationReady) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "محتاجين موقعك عشان تسجل حضورك",
                color = D.muted,
                fontFamily = CairoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            DsPrimaryButton(
                text = "فعّل الموقع",
                enabled = true,
                height = 52.dp,
                fontSize = 18.sp,
                radius = 16.dp,
            ) {
                needsSettings = false
                error = null
                val denied = runCatching { !fixer.hasPermission() }.getOrDefault(true)
                val intent =
                    if (denied) {
                        android.content.Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:" + context.packageName),
                        )
                    } else {
                        android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    }
                runCatching { context.startActivity(intent) }
                if (!denied) request()
            }
        }
    }
}

/**
 * The month as the design's calendar: the two arrows on its header walk the months, exactly as the
 * design draws them. Tapping a day opens السجل, where the same days are itemised.
 */
@Composable
private fun DsHomeMonth(
    state: AppState,
    month: YearMonth,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = GsClock.now().toLocalDate()
    // 22 Dec 2026 — الكالندر بيقرأ من `calendar` بتاع السيرفر (كل أيام الشهر)، ولو مش موجود
    // بيرجع لصفوف البصمة. الحالة من الكود الإنجليزي مش من النص العربي.
    // 23 Dec 2026 — التقويم من `calendar` بتاع السيرفر بس: كل أيام الشهر بحالتها. مفيش رجوع
    // لصفوف البصمة ومفيش توليد أيام؛ الشهر اللي مالهوش أيام من السيرفر بيتعرض من غير علامات.
    val calendarRows = state.calendar.filter { it.day.take(7) == month.toString() }
    val rows = calendarRows
    val futureDays =
        calendarRows
            .filter { it.statusCode.trim().lowercase() == "future" }
            .mapNotNull { runCatching { LocalDate.parse(it.day.take(10)).dayOfMonth }.getOrNull() }
            .toSet()
    // 17 Dec 2026, his rule: the calendar's own verdict on a day — absence or paid rest — is the
    // server's, from `gs_my_month` / `gs_my_month_days`. The phone draws the days it was given and
    // works out nothing; a month the server has not answered yet simply has no marked days.
    val calc = state.monthCalc[month.toString()]
    // 20 Dec 2026 — ألوان التقويم من حالة السيرفر نفسها (`supervisor_attendance.status`):
    // حاضر/مراجعة = حضور، راحة = إجازة، غياب = غياب. مفيش حساب أيام هنا.
    val codeOf: (com.goldenshine.employee.domain.AttendanceRow) -> String = { it.statusCode.trim().lowercase() }
    // 22 Dec 2026 — محمد: `review` و`rest_pending` مش حضور، دول «محتاج مراجعة» بكهرماني.
    val serverPresent = rows.filter { codeOf(it) == "accepted" || codeOf(it).isBlank() }.map { it.day.take(10) }
    val serverReview = rows.filter { codeOf(it) in setOf("review", "rest_pending") }.map { it.day.take(10) }
    val serverOff = rows.filter { codeOf(it) in setOf("rest", "rest_paid", "leave", "leave_paid") }.map { it.day.take(10) }
    val serverAbsent = rows.filter { codeOf(it) == "absent" }.map { it.day.take(10) }
    // 23 Dec 2026, محمد: الشاشة تعرض اللي السيرفر بيقوله بالحرف. شيلنا الرجوع لـ`calc` القديم —
    // كان استنتاج من مصدر تاني، وخلّى أيام مالهاش حالة من السيرفر تطلع «راحة» رمادي.
    // غياب أحمر = السيرفر قال `absent`. راحة رمادي = السيرفر قال `rest`/`leave`. مفيش حالة = مفيش لون.
    val absent = serverAbsent
    val offDays = serverOff
    Column(modifier = modifier.fillMaxWidth().clickable { onClick() }) {
        DsMonthCalendar(
            modifier = Modifier.weight(1f),
            fillHeight = true,
            month = month,
            today = today,
            // 20 Dec 2026, مراجعة: لما مفيش صفوف «حاضر» كانت كل الصفوف بتتعامل كأنها حضور.
            presentDays =
                serverPresent
                    .mapNotNull { runCatching { LocalDate.parse(it.take(10)).dayOfMonth }.getOrNull() }
                    .toSet(),
            absentDays = absent.mapNotNull { runCatching { LocalDate.parse(it.take(10)).dayOfMonth }.getOrNull() }.toSet(),
            offDays = offDays.mapNotNull { runCatching { LocalDate.parse(it.take(10)).dayOfMonth }.getOrNull() }.toSet(),
            futureDays = futureDays,
            reviewDays = serverReview.mapNotNull { runCatching { LocalDate.parse(it.take(10)).dayOfMonth }.getOrNull() }.toSet(),
            showArrows = true,
            canGoForward = month < YearMonth.from(today),
            onPrev = onPrev,
            onNext = onNext,
        )
    }
}
