package com.goldenshine.employee

import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.Postgrest
import com.goldenshine.employee.data.profileQuery
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.LogStatus
import com.goldenshine.employee.domain.Profile
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Base64

/**
 * The live check: the app's own HTTP stack, auth call, queries and row parsers, run against the real
 * project with a test account.
 *
 * Skipped unless `GS_LIVE_REFRESH_FILE` names a file holding that account's refresh token. The token
 * is never in the repository and never printed; the file is rewritten with the rotated token after
 * every run, because Supabase rotates it on use.
 *
 * Optional: `GS_LIVE_DEVICE` sets the `x-device-id` header the app always sends, and `GS_LIVE_AVATAR=1`
 * turns on the avatar round trip (upload, set_my_avatar, authenticated read back). The avatar object
 * and the profile's avatar_path are left for the caller to clean up, since the app has no delete.
 */
class LiveServerCheckTest {
    /**
     * Off by default. The check needs the network and a real account's token, so it is run on purpose
     * (`GS_LIVE=1`), never as part of the suite: a test that depends on the internet is a test that
     * goes red for a reason that has nothing to do with the build.
     */
    private fun tokenFile(): File? {
        if (System.getenv("GS_LIVE") != "1") return null
        return System.getenv("GS_LIVE_REFRESH_FILE")?.let(::File)?.takeIf { it.isFile && it.length() > 0 }
    }

    private fun open(): Triple<GsHttp, Postgrest, String> =
        runBlocking {
            val file = tokenFile()
            assumeTrue("no live refresh token", file != null)
            val http = GsHttp(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
            System.getenv("GS_LIVE_DEVICE")?.let { http.deviceId = it }
            val session = AuthApi(http).refresh(file!!.readText().trim())
            file.writeText(session.refreshToken)
            http.accessToken = session.accessToken
            Triple(http, Postgrest(http), session.userId)
        }

    @Test
    fun refreshProfileAndAttendanceComeFromTheRealServer() =
        runBlocking {
            val (http, rest, userId) = open()
            try {
                val rows = rest.rows(profileQuery(userId))
                assertTrue("the profile query returned no row", rows.isNotEmpty())
                val me = Profile.from(rows.first())
                assertEquals(userId, me.id)
                assertTrue("the profile has no name", me.name.isNotBlank())
                assertTrue("the profile has no phone", me.phone.isNotBlank())
                println("profile: ${me.name} / ${me.role} / ${me.phone} / site=${me.siteId} / shift=${me.shift}")

                val month =
                    java.time.YearMonth
                        .now(java.time.ZoneId.of("Africa/Cairo"))
                        .toString()
                val att =
                    rest
                        .rowsPaged(
                            "attendance?select=employee_id,site_id,day,at,via_gps,accuracy_m,point_name,shift_id,needs_review,review_reason" +
                                "&day=gte.$month-01&order=day.desc,at.desc",
                        ).map { AttendanceRow.from(it) }
                println("attendance rows this month: ${att.size}")
                assertTrue("an attendance row has no day", att.all { it.day.isNotBlank() })
                assertTrue("an attendance row has no time", att.all { it.time.isNotBlank() })

                val pay = rest.rpcRows("my_pay")
                assertTrue("my_pay returned no row", pay.isNotEmpty())
                println("my_pay: ${pay.first()}")

                val rules = rest.rpcJson("attend_rules_for", buildJsonObject { put("p_month", month) })
                assertNotNull("attend_rules_for returned nothing", rules)
                assertTrue(
                    "attend_rules_for is not an object or a list",
                    rules is JsonObject || rules is kotlinx.serialization.json.JsonArray,
                )
                println("attend_rules_for: ${rules.toString().take(180)}")

                val inbox = rest.rows("inbox?select=id,title,body,kind,ref,created_at,read_at&order=created_at.desc&limit=100")
                println("inbox rows: ${inbox.size}")
                val sites =
                    rest.rows(
                        "sites?select=id,name,city,client,lat,lon,radius_m,shift,status,p2_name,p2_lat,p2_lon,p2_radius_m&order=name",
                    )
                assertTrue("no sites came back", sites.isNotEmpty())
                println("sites: ${sites.size}")
            } finally {
                http.close()
            }
        }

    /**
     * 17 Dec 2026, his report: «كل الطلبات طالعة مرفوض». This reads the test account's real requests
     * through the app's own row parser and checks each one is named by how it actually ended.
     */
    @Test
    fun closedRequestsAreNamedByHowTheyEndedOnTheRealServer() =
        runBlocking {
            val (http, rest, userId) = open()
            try {
                val rows =
                    rest.rows(
                        "chain_requests?select=id,kind,employee_id,detail,amount,stage,gs_by,ops_by,created_at,received_at,ref,closed_reason,data" +
                            "&employee_id=eq.$userId&order=created_at.desc",
                    )
                val chain = rows.map { ChainRow.from(it) }
                println("chain rows: ${chain.size}")
                chain.forEach {
                    println("  stage=${it.stage} ended=${it.ended} reason=${it.closedReason} last=${it.lastRef} amount=${it.amount}")
                }
                val cancelled = chain.count { it.ended == LogStatus.CANCELLED }
                val rejected = chain.count { it.ended == LogStatus.REJECTED }
                println("cancelled=$cancelled rejected=$rejected completed=${chain.count { it.ended == LogStatus.COMPLETE }}")
                assertTrue("the test account has at least one cancelled request", cancelled >= 1)
                assertTrue("the test account has at least one rejected request", rejected >= 1)
                assertTrue(
                    "a request the employee cancelled must never read «مرفوض»",
                    chain.none { it.closedReason?.contains("ألغاه") == true && it.ended == LogStatus.REJECTED },
                )
            } finally {
                http.close()
            }
        }

    @Test
    fun avatarUploadSetAndReadBack() =
        runBlocking {
            assumeTrue("avatar round trip not requested", System.getenv("GS_LIVE_AVATAR") == "1")
            val (http, rest, userId) = open()
            try {
                val bytes = TINY_JPEG
                val path = "$userId/avatar.jpg"
                http.uploadObject("storage/v1/object/avatars/$path", bytes, "image/jpeg")
                println("uploaded ${bytes.size} bytes to avatars/$path")
                val set = rest.rpc("set_my_avatar", buildJsonObject { put("p_path", path) })
                println("set_my_avatar -> ${set.take(120)}")

                val row = rest.rows(profileQuery(userId)).firstOrNull()
                assertNotNull(row)
                val me = Profile.from(row!!)
                assertEquals("the server did not record the avatar path", path, me.avatarPath)
                assertTrue("avatar_updated_at is empty", me.avatarUpdatedAt.isNotBlank())
                println("profile now says avatar=${me.avatarPath} at ${me.avatarUpdatedAt}")

                val back = http.downloadObject("storage/v1/object/avatars/$path?v=${me.avatarUpdatedAt}")
                assertNotNull("the authenticated read returned nothing", back)
                assertEquals("the bytes read back are not the bytes uploaded", bytes.size, back!!.size)
                assertTrue("the bytes read back differ", bytes.contentEquals(back))
                println("read back ${back.size} bytes with ?v=${me.avatarUpdatedAt}")
            } finally {
                http.close()
            }
        }

    private companion object {
        /** A 1x1 JPEG: the smallest real image the bucket's content type will accept. */
        val TINY_JPEG: ByteArray =
            Base64.getDecoder().decode(
                "/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0a" +
                    "HBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAA" +
                    "AAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AKp//2Q==",
            )
    }
}
