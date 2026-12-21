package com.goldenshine.employee.domain

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * 18 Dec 2026, the owner's decision: every permission decision comes from the server.
 *
 * `my_permissions()` answers once when the app opens with the role, whether this app may open at all,
 * the reason when it may not, and the same `perm()` answers the panel uses — 24 modules, each with its
 * actions. Nothing here decides anything: it reads the reply and answers questions about it. When no
 * reply is in hand, [EMPTY] answers no to every permission, so a screen shows no write button rather
 * than a button that would be refused.
 */
data class Permissions(
    val role: String,
    val roleLabel: String,
    val appAccess: Boolean,
    val reason: String?,
    /** module -> (action -> allowed), exactly as the server sent it. */
    val perms: Map<String, Map<String, Boolean>>,
) {
    /**
     * 20 Dec 2026 — السيرفر الجديد بيرجّع `perms` كقايمة أسماء (`["self.view"]`) مش كخريطة
     * وحدة→إجراءات. الحقل ده بيتقرا من الشكلين، والبوابة بتتبني عليه: الموظف هو اللي السيرفر
     * رجّعله `self.view` — مفيش قايمة أدوار في التطبيق بتقرر.
     */
    val selfView: Boolean
        get() =
            // الشكل المسطح («self.view») والشكل المتداخل (self → view) الاتنين بيتقراوا.
            perms["self.view"]?.isNotEmpty() == true ||
                perms["self.view"]?.get("") == true ||
                perms["self"]?.get("view") == true

    /** A permission the server did not send is not granted: an absent key never reads as yes. */
    fun allows(
        module: String,
        action: String,
    ): Boolean =
        // 20 Dec 2026: السيرفر بيرجّع `perms` كقايمة مسطحة (`["self.view"]`)، والقايمة دي محفوظة
        // بمفتاح «module.action». الاتنين بيتقراوا هنا.
        // 20 Dec 2026 — مراجعة: وجود المفتاح لوحده مش صلاحية. لازم الفعل نفسه بالاسم الدقيق،
        // في الشكل المسطح («requests.add») أو المتداخل (requests → add).
        perms["$module.$action"] != null || perms[module]?.get(action) == true

    /**
     * 20 Dec 2026 — هل الحساب مسموح له يكتب طلب؟ السيرفر بيسمّيها `requests.add` في قايمة `perms`،
     * ومفيش موديول «الاعتراضات» ولا «المهام والبلاغات» على السيرفر الجديد. الزرار مش بيظهر
     * لو الصلاحية مش موجودة، بدل ما الفني يكتب طلب كامل ويترفض.
     */
    fun canCreateRequest(): Boolean =
        allows("requests", "add") || allows(MODULE_OBJECTIONS, ACTION_CREATE)

    /** The line the lock screen prints: the server's own words, never a sentence written here. */
    val refusal: String? get() = reason?.takeIf { it.isNotBlank() }

    companion object {
        /** What the app holds before the answer arrives, and when the network is down. */
        val EMPTY = Permissions("", "", appAccess = false, reason = null, perms = emptyMap())

        /** The module names the app's own actions are checked against, spelled as the panel spells them. */
        const val MODULE_ACCOUNT = "حسابي"
        const val MODULE_OBJECTIONS = "الاعتراضات"
        const val MODULE_TASKS = "المهام والبلاغات"
        const val MODULE_MATERIALS = "طلبات الخامات"
        const val ACTION_CREATE = "create"

        fun from(json: JsonObject): Permissions {
            val perms =
                buildMap {
                    when (val raw = json["perms"]) {
                        // الشكل الجديد: قايمة أسماء صلاحيات.
                        is kotlinx.serialization.json.JsonArray ->
                            raw.forEach { element ->
                                val name = (element as? JsonPrimitive)?.contentOrNull.orEmpty()
                                if (name.isNotBlank()) put(name, mapOf("" to true))
                            }
                        // الشكل القديم: وحدة → إجراءات.
                        is JsonObject ->
                            raw.forEach { (module, actions) ->
                                val row = (actions as? JsonObject) ?: return@forEach
                                put(
                                    module,
                                    buildMap {
                                        row.forEach { (action, value) ->
                                            put(action, (value as? JsonPrimitive)?.booleanOrNull == true)
                                        }
                                    },
                                )
                            }
                        else -> Unit
                    }
                }

            // JSON null arrives as a JsonPrimitive whose content is the word "null"; it is not a value.
            fun text(key: String): String {
                val value = json[key]
                if (value is JsonNull) return ""
                return (value as? JsonPrimitive)?.content.orEmpty()
            }
            return Permissions(
                role = text("role"),
                roleLabel = text("role_label"),
                appAccess = text("app_access") == "true",
                reason = text("reason").takeIf { it.isNotBlank() },
                perms = perms,
            )
        }

        /** Tolerant of a one-element array, which PostgREST hands back for a set-returning function. */
        fun of(element: kotlinx.serialization.json.JsonElement?): Permissions? =
            when (element) {
                is JsonObject -> from(element)
                is kotlinx.serialization.json.JsonArray -> (element.firstOrNull() as? JsonObject)?.let(::from)
                else -> null
            }
    }
}
