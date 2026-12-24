package com.goldenshine.employee.core

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.delay

/**
 * The one HTTP door to Supabase (PostgREST, GoTrue and Storage all sit behind it).
 *
 * It carries the three things the Flutter client already relies on and that a rewrite must not lose:
 *  - the publishable key plus the signed-in bearer token on every call,
 *  - the per-device id header the server uses to approve a phone (`x-device-id`),
 *  - the server's `Date` header, which becomes the app's clock (see [GsClock]).
 *
 * Retries: timeouts, dropped connections, 408, 429 and 5xx are retried; a 4xx refusal is not, because
 * retrying a refusal is how a "no" turns into a duplicate write later.
 */
class GsHttp(
    val baseUrl: String,
    val anonKey: String,
    /**
     * 16 Dec 2026: the demo build. When true this client refuses every call before it opens a socket,
     * so a preview APK can never reach the server even by accident — the flag is the one switch the
     * owner asked for, and it sits on the only path every request takes.
     */
    val demo: Boolean = false,
) {
    private val client =
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                connectTimeoutMillis = 20_000
                socketTimeoutMillis = 40_000
                requestTimeoutMillis = 40_000
            }
        }

    @Volatile
    var accessToken: String? = null

    @Volatile
    var deviceId: String = ""

    /** Short deadlines while the splash screen is up, so a weak network cannot hold the app hostage. */
    @Volatile
    var bootMode: Boolean = false

    /** Called once per 401 to obtain a fresh access token. Returns true when the retry may proceed. */
    var onUnauthorized: (suspend () -> Boolean)? = null

    suspend fun call(
        method: HttpMethod,
        path: String,
        body: String? = null,
        auth: Boolean = true,
        retries: Int = 3,
        /** A call that legitimately takes longer than the app's shared 30s (Gold's model call). */
        timeoutMillis: Long? = null,
        /**
         * 22 Dec 2026 — the success status, reported before the body is returned. 201 and 202 are
         * answers a caller must tell apart from 200 (a check-in needs review, a duplicate is refused),
         * and this client used to drop the status on every success.
         */
        onStatus: ((Int) -> Unit)? = null,
    ): String {
        if (demo) throw GsError("وضع العرض التجريبي: مفيش اتصال بالسيرفر", permanent = true)
        var attempt = 0
        var refreshed = false
        while (true) {
            attempt++
            try {
                val response =
                    client.request("$baseUrl/$path") {
                        this.method = method
                        header("apikey", anonKey)
                        header("Accept", "application/json")
                        if (deviceId.isNotEmpty()) header("x-device-id", deviceId)
                        if (auth) accessToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                        if (body != null) {
                            contentType(ContentType.Application.Json)
                            setBody(body)
                        }
                        timeout {
                            val cap = timeoutMillis ?: if (bootMode) 8_000 else 30_000
                            requestTimeoutMillis = cap
                            connectTimeoutMillis = if (bootMode) 8_000 else 20_000
                            socketTimeoutMillis = cap
                        }
                    }
                GsClock.learnFromServerDate(response.headers[HttpHeaders.Date])
                val code = response.status.value
                val text = response.bodyAsText()
                if (code in 200..299) {
                    onStatus?.invoke(code)
                    return text
                }
                if (code == 401 && auth && !refreshed) {
                    refreshed = true
                    val renewed = onUnauthorized?.invoke() ?: false
                    if (renewed) continue
                }
                if (code == 401) throw GsError("انتهت الجلسة. سجّل دخولك من جديد", permanent = true, status = code)
                // Never English, never a status code: a technician reads a sentence about what to do.
                if (code >= 500) throw GsError("السيرفر مشغول دلوقتي. جرّب تاني بعد شوية", status = code)
                if (code == 408) throw GsError("السيرفر اتأخر في الرد. جرّب تاني", status = code)
                if (code == 429) throw GsError("طلبات كتير في وقت قصير. استنى شوية وجرّب تاني", status = code)
                // A refused call reaches a screen, so it is mapped to one Arabic sentence here and
                // the server body is never passed on (build 92 printed raw PostgREST JSON).
                throw GsError(
                    serverSentence(code, text),
                    permanent = true,
                    status = code,
                    raw = text,
                    reason = refusalReason(code, text),
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: GsError) {
                if (e.permanent) throw e
                if (attempt >= retries) throw e
            } catch (e: Exception) {
                if (attempt >= retries) {
                    // A slow server and a dead network are not the same thing, and telling a technician
                    // his internet is down when the answer was merely late is a lie about his own phone.
                    val slow =
                        e is java.io.InterruptedIOException ||
                            e is java.net.SocketTimeoutException ||
                            e is java.util.concurrent.TimeoutException ||
                            e::class.java.simpleName.contains("Timeout", ignoreCase = true)
                    // 23 Dec 2026 — «مفيش إنترنت» تتقال بس لما يكون الخطأ شبكة فعلاً. أي استثناء
                    // تاني (تحليل رد، خطأ برمجي) مابيتلبّسش على إنه انقطاع نت.
                    val network =
                        e is java.io.IOException ||
                            e is java.net.UnknownHostException ||
                            e is java.net.ConnectException ||
                            e is javax.net.ssl.SSLException
                    throw if (slow) {
                        GsError("الرد اتأخر", status = -1)
                    } else if (network) {
                        GsError("مفيش إنترنت. اتأكد من الاتصال وجرّب تاني", status = 0)
                    } else {
                        GsError("حصلت مشكلة في التطبيق. جرّب تاني", status = 0)
                    }
                }
            }
            delay(700L * attempt)
        }
    }

    /**
     * A raw byte upload to Supabase Storage, the same call the Flutter app makes for a machine photo:
     * `storage/v1/object/machines/<uid>/<ref>.jpg` with x-upsert. A 4xx is a permanent refusal, a 5xx
     * is worth retrying.
     */
    suspend fun uploadObject(
        path: String,
        bytes: ByteArray,
        contentType: String = "image/jpeg",
    ) {
        var attempt = 0
        var refreshed = false
        while (true) {
            attempt++
            try {
                val response =
                    client.request("$baseUrl/$path") {
                        method = HttpMethod.Post
                        header("apikey", anonKey)
                        if (deviceId.isNotEmpty()) header("x-device-id", deviceId)
                        accessToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                        header("x-upsert", "true")
                        contentType(ContentType.parse(contentType))
                        setBody(bytes)
                        timeout {
                            requestTimeoutMillis = 90_000
                            socketTimeoutMillis = 90_000
                        }
                    }
                GsClock.learnFromServerDate(response.headers[HttpHeaders.Date])
                val code = response.status.value
                if (code in 200..299) return
                if (code == 401 && !refreshed) {
                    refreshed = true
                    if (onUnauthorized?.invoke() == true) continue
                }
                if (code == 401) throw GsError("انتهت الجلسة. سجّل دخولك من جديد", permanent = true, status = code)
                if (code >= 500 || code == 408 || code == 429) throw GsError("server $code", status = code)
                throw GsError("photo $code", permanent = true, status = code)
            } catch (e: GsError) {
                if (e.permanent) throw e
                if (attempt >= 3) throw e
            } catch (e: Exception) {
                if (attempt >= 3) throw GsError("تعذر رفع الصورة. جرّب تاني", status = 0)
            }
            delay(700L * attempt)
        }
    }

    /**
     * An authenticated byte download from Supabase Storage. The avatars bucket is private, so the
     * photo is fetched with the person's own token — the same call as any other read, not a public
     * URL. 404 means there is no file, which is not an error worth retrying.
     */
    suspend fun downloadObject(path: String): ByteArray? {
        if (demo) return null
        var attempt = 0
        var refreshed = false
        while (true) {
            attempt++
            try {
                val response =
                    client.request("$baseUrl/$path") {
                        method = HttpMethod.Get
                        header("apikey", anonKey)
                        if (deviceId.isNotEmpty()) header("x-device-id", deviceId)
                        accessToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                        timeout {
                            requestTimeoutMillis = 60_000
                            socketTimeoutMillis = 60_000
                        }
                    }
                GsClock.learnFromServerDate(response.headers[HttpHeaders.Date])
                val code = response.status.value
                if (code == 404) return null
                if (code in 200..299) return response.bodyAsBytes()
                if (code == 401 && !refreshed) {
                    refreshed = true
                    if (onUnauthorized?.invoke() == true) continue
                }
                if (code == 401) throw GsError("انتهت الجلسة. سجّل دخولك من جديد", permanent = true, status = code)
                if (code >= 500 || code == 408 || code == 429) throw GsError("server $code", status = code)
                throw GsError("photo $code", permanent = true, status = code)
            } catch (e: GsError) {
                if (e.permanent) throw e
                if (attempt >= 2) return null
            } catch (e: Exception) {
                if (attempt >= 2) return null
            }
            delay(600L * attempt)
        }
    }

    /**
     * An authenticated storage DELETE: the person's own file, removed with the person's own token.
     * A 404 means the file is already gone, which is the state the caller wanted.
     */
    suspend fun deleteObject(path: String): Boolean {
        if (demo) return false
        var refreshed = false
        while (true) {
            val response =
                client.request("$baseUrl/$path") {
                    method = HttpMethod.Delete
                    header("apikey", anonKey)
                    if (deviceId.isNotEmpty()) header("x-device-id", deviceId)
                    accessToken?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                    timeout {
                        requestTimeoutMillis = 30_000
                        socketTimeoutMillis = 30_000
                    }
                }
            GsClock.learnFromServerDate(response.headers[HttpHeaders.Date])
            val code = response.status.value
            if (code in 200..299 || code == 404) return true
            if (code == 401 && !refreshed) {
                refreshed = true
                if (onUnauthorized?.invoke() == true) continue
            }
            throw GsError("photo $code", permanent = true, status = code)
        }
    }

    suspend fun get(
        path: String,
        auth: Boolean = true,
    ): String = call(HttpMethod.Get, path, auth = auth)

    suspend fun post(
        path: String,
        body: String,
        auth: Boolean = true,
    ): String = call(HttpMethod.Post, path, body = body, auth = auth, retries = 1)

    fun close() = client.close()
}
