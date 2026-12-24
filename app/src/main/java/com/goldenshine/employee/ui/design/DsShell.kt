package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * The frame every signed-in screen sits in: the drawer behind the menu button, the screen in the
 * middle, the four-item bar at the foot.
 *
 * The drawer is opened by the screens' own menu button, so the content lambda is handed the opener
 * instead of the shell guessing who wants it.
 */
@Composable
fun DsShell(
    current: DsTab?,
    onSelect: (DsTab) -> Unit,
    drawerContent: @Composable (close: () -> Unit) -> Unit,
    content: @Composable (openDrawer: () -> Unit) -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    androidx.compose.material3.ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = { drawerContent { scope.launch { drawerState.close() } } },
    ) {
        // 16 Dec 2026, his rule: the content stops at the bar's own height plus the system's safe
        // area, so nothing he can scroll to ever sits under the bar or under the phone's gesture
        // strip. The bar grows by that inset, and the content box above it ends where the bar starts.
        val safeBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Column(modifier = Modifier.fillMaxWidth().background(D.page)) {
            Box(modifier = Modifier.weight(1f)) {
                content { scope.launch { drawerState.open() } }
            }
            DsBottomBar(
                current = current,
                onSelect = onSelect,
                bottomInset = safeBottom.value.roundToInt(),
            )
        }
    }
}
