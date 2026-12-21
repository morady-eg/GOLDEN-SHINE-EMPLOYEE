package com.goldenshine.employee.core

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * What the refused-requests history shows for one stored reason.
 *
 * Build 92 and earlier stored the server's raw error body in the phone's outbox, so a phone that
 * upgraded still carries rows like
 * `{"code":"P0001","details":null,"hint":null,"message":"مش وقت حضورك دلوقتي…"}`. Those rows cannot be
 * rewritten without losing the audit trail, so the sentence is cleaned when it is shown: the person
 * reads the message the server wrote, never a payload, and a row that cannot be read says one plain
 * thing instead of a JSON fragment.
 *
 */
fun readableRefusal(stored: String): String {
    val text = stored.trim()
    if (text.isEmpty()) return UNREADABLE_REFUSAL
    // A payload, whole or cut short by the old 300-character store, is still a payload.
    val looksLikeJson = text.startsWith("{") || text.startsWith("[") || text.contains("\"message\"")
    // Old rows can also be plain English ("not allowed", "photo 500"): a technician reads Arabic, so
    // anything without an Arabic letter becomes the same plain line.
    if (!looksLikeJson) return if (text.any { it in '\u0600'..'\u06FF' }) text else UNREADABLE_REFUSAL
    val message = messageFrom(text)
    return when {
        message.isNullOrBlank() -> UNREADABLE_REFUSAL
        message.any { it in '\u0600'..'\u06FF' } -> message
        // The server wrote something in another language, or a machine code: neither is shown.
        else -> UNREADABLE_REFUSAL
    }
}

/**
 * What a row says when its own words cannot be shown. It says the request was refused and was not
 * recorded, and who to ask. It does not offer a retry: the queue write was dropped, so telling the
 * person to try again would promise something the phone cannot deliver.
 */
const val UNREADABLE_REFUSAL = "مرفوض من السيرفر، والطلب مش متسجل. كلّم مدير النظام."

/** The `message` field of a JSON envelope, even when the text was truncated before the closing brace. */
private fun messageFrom(text: String): String? {
    try {
        val root = GsJson.parseToJsonElement(text).jsonObject
        root["message"]?.jsonPrimitive?.content?.let { return it }
        root["msg"]?.jsonPrimitive?.content?.let { return it }
    } catch (_: Exception) {
        // Not a whole document, which is the normal case for a row stored before this fix.
    }
    val match = Regex("\"(?:message|msg)\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(text) ?: return null
    return match.groupValues[1]
        .replace("\\\"", "\"")
        .replace("\\n", " ")
        .replace("\\\\", "\\")
}
