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
internal const val PARENT_WEB_APP_URL = "https://script.google.com/macros/s/AKfycbzChH6sHvZNK1-ymmlekHlRHQVJkM4VOjF-wH8tK-3-TI3Y1vliKPwkpxjrQX_5YafK/exec"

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
                    .apply()
            }
            connection.disconnect()
        } catch (_: Exception) {
            success = false
        }
        Handler(Looper.getMainLooper()).post { onComplete(success) }
    }.start()
}

/** يستعلم عن قرار الوالد المحفوظ في Apps Script دون منح الطفل صلاحية الاعتماد. */
internal fun refreshParentDecision(
    context: Context,
    onDecision: (String?) -> Unit
) {
    val token = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
        .getString("last_recitation_token", "").orEmpty()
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
