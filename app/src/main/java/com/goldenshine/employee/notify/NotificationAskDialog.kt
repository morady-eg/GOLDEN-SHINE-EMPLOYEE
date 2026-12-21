package com.goldenshine.employee.notify

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.goldenshine.employee.ui.theme.Gs

/**
 * N1: the explanation shown before the system asks for the notification permission.
 *
 * It is a composable of its own so it can be rendered and looked at like any other screen: it used to
 * live inline in `MainActivity`, outside the theme and outside RTL, which meant nobody ever saw it in
 * the app's own clothes. It still reads only the app's palette and words.
 */
@Composable
fun NotificationAskDialog(
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Gs.Surface,
        title = { Text("تنبيهات التطبيق", color = Gs.Ink) },
        text = { Text(NotificationPermission.WHY, color = Gs.Ink) },
        confirmButton = {
            TextButton(onClick = onAllow) { Text("اسمح", color = Gs.GoldDeep) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("مش دلوقتي", color = Gs.Muted) }
        },
    )
}
