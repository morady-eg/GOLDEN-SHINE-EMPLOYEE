package com.goldenshine.employee

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.WeeklyLeaveRow
import com.goldenshine.employee.ui.design.DsWeeklyLeaveScreen
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/**
 * 17 Dec 2026: the «الأجازات» screen drawn with the values the server returned minutes earlier
 * (LiveWeeklyScreenRenderTest wrote them to GS_OUT). No made-up state: the words on the picture are the
 * server's own status, counter and history.
 */
class WeeklyFromLiveFileRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    @Test
    fun leavesScreenFromLiveFile() {
        val file = File(System.getenv("GS_OUT") ?: "/tmp/live-week.json")
        assumeTrue("no captured live state", file.isFile && file.length() > 0)
        val o = Json.parseToJsonElement(file.readText()).jsonObject

        fun s(k: String): String {
            val e = o[k]
            return if (e == null || e is kotlinx.serialization.json.JsonNull) "" else e.jsonPrimitive.content
        }
        val history =
            (o["history"] as? kotlinx.serialization.json.JsonArray)
                ?.map { e ->
                    val row = e.jsonObject
                    WeeklyLeaveRow(
                        weekStart = "",
                        leaveDate = row["leave"]?.jsonPrimitive?.content.orEmpty(),
                        day = 0,
                        status = row["status"]?.jsonPrimitive?.content.orEmpty(),
                        decidedAt = null,
                        note = row["note"]?.jsonPrimitive?.content?.ifBlank { null },
                    )
                }.orEmpty()
        val state =
            AppState(
                weeklyDayOff = s("day").toIntOrNull() ?: 0,
                weeklyDayOffFixed = s("fixed").toIntOrNull() ?: 0,
                weeklyDaysUsed = s("used").toIntOrNull() ?: 0,
                weeklyDaysLimit = s("limit").toIntOrNull() ?: 4,
                weeklyDayOffRead = true,
                weeklyStatus = s("status").ifBlank { null },
                weeklyDecisionNote = s("note").ifBlank { null },
                weeklyHistory = history,
            )
        paparazzi.snapshot(System.getenv("GS_SHOT") ?: "live-leaves") {
            DsWeeklyLeaveScreen(state = state, unread = 0, onBell = {}, onMenu = {}, onConfirm = { null })
        }
    }
}
