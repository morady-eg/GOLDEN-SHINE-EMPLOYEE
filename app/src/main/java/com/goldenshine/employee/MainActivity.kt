package com.goldenshine.employee

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.goldenshine.employee.notify.NotificationAskDialog
import com.goldenshine.employee.notify.NotificationPermission
import com.goldenshine.employee.ui.GsRoot
import com.goldenshine.employee.ui.theme.GsTheme

/**
 * The whole app is Arabic and right-to-left, like the Flutter build. The direction is fixed at the
 * root rather than left to the device language, because a phone set to English must still show the
 * app the way the staff already know it.
 */
class MainActivity : ComponentActivity() {
    /**
     * Back from the background: push anything the queue is holding and pull the current state, the
     * same moment the Flutter app reloads. Without it a check-in made offline waits for a tap.
     */
    override fun onResume() {
        super.onResume()
        (application as GsApp).container.repository.onResume()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemBars()
        val container = (application as GsApp).container
        // #21: gs://notify/... lands on الإشعارات instead of the home screen.
        val openedFromNotice = intent?.data?.scheme == "gs" && intent?.data?.host == "notify"
        // 20 Dec 2026: نوع الإشعار اللي فتح التطبيق، عشان الشاشة الصح تفتح مش الإشعارات دايمًا.
        val noticeKind = intent?.data?.getQueryParameter("kind")
        // 7.4: the window itself follows the in-app choice, so the surface behind a transition or a
        // rotation matches the app instead of the phone's night setting.
        val prefs = getSharedPreferences("gs_ui", MODE_PRIVATE)
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(
                if (prefs.getBoolean("dark", false)) {
                    android.graphics.Color.parseColor("#12101B")
                } else {
                    android.graphics.Color.parseColor("#F6F4FE")
                },
            ),
        )
        setContent {
            // N1: Android 13 and later drop a notification unless the user grants POST_NOTIFICATIONS.
            // Ask once, with a reason, and never again after a refusal — the app works either way.
            val uiPrefs = remember { getSharedPreferences("gs_ui", MODE_PRIVATE) }
            var askNotify by remember {
                mutableStateOf(
                    NotificationPermission.shouldAsk(
                        sdkInt = Build.VERSION.SDK_INT,
                        granted =
                            ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED,
                        askedBefore = uiPrefs.getBoolean(NotificationPermission.ASKED_KEY, false),
                    ),
                )
            }
            val notifyLauncher =
                rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) {
                    // Granted or refused, this phone has been asked. A refusal is an answer, not an error.
                    uiPrefs.edit().putBoolean(NotificationPermission.ASKED_KEY, true).apply()
                    askNotify = false
                }

            fun closeAsk() {
                uiPrefs.edit().putBoolean(NotificationPermission.ASKED_KEY, true).apply()
                askNotify = false
            }
            // The explanation lives inside the app's own theme and direction. It was outside both
            // before, so it wore the platform's typography and, on an English phone, its direction.
            GsTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    GsRoot(container, startOnNotifications = openedFromNotice, startKind = noticeKind, onDarkChanged = { dark ->
                        window.setBackgroundDrawable(
                            android.graphics.drawable.ColorDrawable(
                                if (dark) android.graphics.Color.parseColor("#12101B") else android.graphics.Color.parseColor("#F6F4FE"),
                            ),
                        )
                    })
                    if (askNotify) {
                        NotificationAskDialog(
                            onAllow = { notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            onDismiss = { closeAsk() },
                        )
                    }
                }
            }
        }
    }

    /*
     * «عاوز شريط الاشعارات يفضل مختفي لحد ما اسحبه» - Mohammed, 11 December 2026.
     *
     * A deliberate departure from the Flutter app, which never hides the system bars: the status bar
     * stays hidden and a swipe from the top edge brings it back for a moment (BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE).
     * One place only, so it is one line to undo. It does not call setDecorFitsSystemWindows(false):
     * drawing edge to edge would put content under the transient bars and would need imePadding on
     * every form, and the keyboard, the back gesture and the check-in card must keep behaving exactly
     * as they do now.
     */

    /** The bars come back by themselves after a dialog or the keyboard; hide them again on focus. */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
