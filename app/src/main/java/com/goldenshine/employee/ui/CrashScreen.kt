package com.goldenshine.employee.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.GsApp
import java.io.File

/**
 * 22 Dec 2026 — آخر كراش، على الشاشة.
 *
 * التطبيق كان بيقفل على رد سيرفر، ومحمد مالوش طريقة يبعتلنا الأثر. الشاشة دي بتعرضه نصًا كامل
 * (سكرين شوت واحد بيوصّل السبب)، وبعد ما تتقري بتتمسح.
 */
@Composable
fun CrashScreen(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val file = File(context.filesDir, GsApp.CRASH_FILE)
    val text = runCatching { file.readText() }.getOrDefault("")
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFFF7F7F5))
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
    ) {
        Text("آخر مرة التطبيق قفل — الأثر", fontSize = 16.sp, color = Color(0xFFB3261E))
        Spacer(Modifier.height(10.dp))
        Text(
            text = text.take(6000),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF222222),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = {
                runCatching { file.delete() }
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("تم — امسح الأثر وكمّل") }
    }
}
