package com.goldenshine.employee

import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.Postgrest
import com.goldenshine.employee.data.profileQuery
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.WeeklyLeaveRow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * 17 Dec 2026, his instruction: «اعمل تجربة حقيقية كاملة على حساب الاختبار». This half reads the live
 * server — profile, `my_weekly_day_off()`, `my_weekly_history()` — and writes exactly what came back to
 * GS_OUT. WeeklyFromLiveFileRenderTest then draws the screen with those values. They are two classes
 * because Paparazzi replaces the Android runtime, and OkHttp cannot build a client inside it.
 */
class LiveWeeklyScreenRenderTest {
    @Test
    fun captureWeeklyStateFromServer() =
        runBlocking {
            if (System.getenv("GS_LIVE") != "1") return@runBlocking
            val file = System.getenv("GS_LIVE_REFRESH_FILE")?.let(::File)?.takeIf { it.isFile && it.length() > 0 }
            assumeTrue("no live refresh token", file != null)
            val http = GsHttp(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
            System.getenv("GS_LIVE_DEVICE")?.let { http.deviceId = it }
            val session = AuthApi(http).refresh(file!!.readText().trim())
            file.writeText(session.refreshToken)
            http.accessToken = session.accessToken
            val rest = Postgrest(http)
            try {
                fun txt(e: kotlinx.serialization.json.JsonElement?): String =
                    if (e == null || e is kotlinx.serialization.json.JsonNull) "" else e.jsonPrimitive.content
                val me = Profile.from(rest.rows(profileQuery(session.userId)).first())
                val week = rest.rpcRows("my_weekly_day_off").first()
                val history =
                    rest
                        .rpcRows("my_weekly_history", buildJsonObject { put("p_limit", 12) })
                        .map { WeeklyLeaveRow.from(it) }
                println("live week row: $week")
                println("live history: ${history.map { "${it.leaveDate}/${it.status}" }}")

                val out =
                    buildJsonObject {
                        put("name", me.name)
                        put("day", week["day"]?.jsonPrimitive?.content ?: "0")
                        put("fixed", week["fixed_day"]?.jsonPrimitive?.content ?: "0")
                        put("used", week["month_used"]?.jsonPrimitive?.content ?: "0")
                        put("limit", week["month_limit"]?.jsonPrimitive?.content ?: "4")
                        put("status", txt(week["status"]))
                        put("note", txt(week["decision_note"]))
                        put(
                            "history",
                            buildJsonArray {
                                history.forEach { row ->
                                    add(
                                        buildJsonObject {
                                            put("leave", row.leaveDate)
                                            put("status", row.status)
                                            put("note", row.note ?: "")
                                        },
                                    )
                                }
                            },
                        )
                    }
                val target = File(System.getenv("GS_OUT") ?: "/tmp/live-week.json")
                target.writeText(
                    Json.encodeToString(
                        kotlinx.serialization.json.JsonObject
                            .serializer(),
                        out,
                    ),
                )
                println("wrote ${target.absolutePath}")
            } finally {
                http.close()
            }
        }
}
