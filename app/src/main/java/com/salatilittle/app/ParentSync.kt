package com.salatilittle.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal const val PARENT_EMAIL_PREF = "parent_email"
internal const val CHILD_NAME_PREF = "child_name"
internal const val CHILD_AGE_PREF = "child_age"
internal const val PARENT_WEB_APP_URL = "https://salati-parent-sync.salati-little.workers.dev"

/** يرسل نتيجة مجموعة التسميع إلى Gmail الوالد عبر Google Apps Script. */
internal fun sendRecitationToParent(
    context: Context,
    surah: Surah,
    start: Int,
    end: Int,
    heardText: String,
    result: Recitation,
    onComplete: (Boolean) -> Unit
) {
    val parentEmail = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
        .getString(PARENT_EMAIL_PREF, "").orEmpty()
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val childName = prefs.getString(CHILD_NAME_PREF, "").orEmpty()
    val childAge = prefs.getString(CHILD_AGE_PREF, "").orEmpty()
    if (parentEmail.isBlank()) {
        onComplete(false)
        return
    }

    Thread {
        var success = false
        try {
            val payload = JSONObject()
                .put("parentEmail", parentEmail)
                .put("childName", if (childName.isBlank()) "الطفل" else "$childName (العمر: $childAge)")
                .put("childAge", childAge)
                .put("surah", surah.name)
                .put("groupStart", start + 1)
                .put("groupEnd", end + 1)
                .put("heardText", heardText)
                .put("result", if (result.passed) "صحيحة" else "تحتاج مراجعة")

            val connection = (URL(PARENT_WEB_APP_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(response)
            success = json.optBoolean("ok", false)
            if (success) {
                context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit()
                    .putString("last_recitation_token", json.optString("token"))
                    .putString("last_recitation_group", "${surah.number}:$start-$end")
                    // رمز مستقل لكل مجموعة حتى لا يضيع القرار إذا أرسل الطفل من سورة أخرى.
                    .putString(tokenKey("${surah.number}:$start-$end"), json.optString("token"))
                    .remove(decisionKey("${surah.number}:$start-$end"))
                    .apply()
            }
            connection.disconnect()
        } catch (_: Exception) {
            success = false
        }
        Handler(Looper.getMainLooper()).post { onComplete(success) }
    }.start()
}

private fun tokenKey(group: String) = "recitation_token_$group"

internal fun decisionKey(group: String) = "recitation_decision_$group"

/** رمز آخر إرسال لهذه المجموعة، أو فارغ إن لم تُرسل. */
internal fun recitationToken(context: Context, group: String): String {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    prefs.getString(tokenKey(group), null)?.let { return it }
    // الإرسال من النسخة السابقة كان يحفظ رمزًا واحدًا فقط.
    return if (prefs.getString("last_recitation_group", null) == group) prefs.getString("last_recitation_token", "").orEmpty() else ""
}

/** يستعلم عن قرار الوالد المحفوظ في Apps Script دون منح الطفل صلاحية الاعتماد. */
internal fun refreshParentDecision(
    context: Context,
    group: String,
    onDecision: (String?) -> Unit
) {
    val token = recitationToken(context, group)
    if (token.isBlank()) return

    Thread {
        var decision: String? = null
        try {
            val url = "$PARENT_WEB_APP_URL?action=status&token=${java.net.URLEncoder.encode(token, "UTF-8")}"
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 15000
            }
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            decision = JSONObject(response).optString("decision", null)
            connection.disconnect()
        } catch (_: Exception) {
            decision = null
        }
        Handler(Looper.getMainLooper()).post { onDecision(decision) }
    }.start()
}
