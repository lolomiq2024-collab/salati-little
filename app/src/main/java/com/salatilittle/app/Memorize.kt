package com.salatilittle.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private const val ARABIC_RECOGNITION_LOCALE = "ar-SA"
private const val RECITATION_GROUP_SIZE = 5
private const val LAST_HEARD_TEXT = "last_heard_text"
private const val LAST_HEARD_GROUP = "last_heard_group"
private const val LAST_HEARD_RESULT = "last_heard_result"
private const val LAST_HEARD_DECISION = "last_heard_decision"

private data class SpeechCandidate(val text: String, val confidence: Float)

/** غلاف بسيط حول التعرف على الكلام في أندرويد. */
private class Listener(
    private val context: Context,
    private val onListening: (Boolean) -> Unit,
    private val onHeard: (List<SpeechCandidate>) -> Unit,
    private val onFailed: (Int) -> Unit
) : RecognitionListener {
    private var recognizer: SpeechRecognizer? = null

    fun start() {
        stop()
        val created = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = created
        created.setRecognitionListener(this)
        created.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            // لا نعتمد على لغة الهاتف؛ العربية هي لغة التسميع دائمًا.
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, ARABIC_RECOGNITION_LOCALE)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, ARABIC_RECOGNITION_LOCALE)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // إجبار الوضع دون اتصال يفشل عندما لا يكون نموذج العربية مثبتًا.
            // السماح بالخدمة الشبكية يجعل العربية تعمل مباشرة مع مزود التعرف المتاح.
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3000L)
        })
        onListening(true)
    }

    fun stop() {
        recognizer?.destroy()
        recognizer = null
        onListening(false)
    }

    override fun onResults(results: Bundle) {
        stop()
        val texts = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val confidence = results.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES) ?: floatArrayOf()
        onHeard(texts.mapIndexed { index, text -> SpeechCandidate(text, confidence.getOrNull(index) ?: -1f) })
    }

    override fun onError(error: Int) {
        stop()
        onFailed(error)
    }

    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}

private fun doneVerses(context: Context): Set<String> =
    context.getSharedPreferences("salati", Context.MODE_PRIVATE).getStringSet("verses", emptySet())!!.toSet()

/** يحفظ نجاح الآية، ويعلّم السورة محفوظة عند اكتمال آياتها. */
private fun saveVerse(context: Context, surah: Surah, index: Int) {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val verses = doneVerses(context) + "${surah.number}:$index"
    val editor = prefs.edit().putStringSet("verses", verses)
    if (surah.verses.indices.all { "${surah.number}:$it" in verses }) {
        editor.putStringSet("memorized", prefs.getStringSet("memorized", emptySet())!!.toSet() + surah.number.toString())
    }
    editor.apply()
}

/** يلغي اعتبار المجموعة محفوظة، فيبقى الطفل عليها. */
private fun removeVerses(context: Context, surah: Surah, start: Int, end: Int) {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val verses = doneVerses(context) - (start..end).map { "${surah.number}:$it" }.toSet()
    prefs.edit()
        .putStringSet("verses", verses)
        .putStringSet("memorized", prefs.getStringSet("memorized", emptySet())!!.toSet() - surah.number.toString())
        .apply()
}

/** النسخة السابقة كانت تحتسب المجموعة قبل اعتماد الوالدين؛ نعيد آخر مجموعة مرسلة لم تُعتمد. */
private fun removeUnapproved(context: Context, surah: Surah) {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val group = prefs.getString("last_recitation_group", null) ?: return
    if (!group.startsWith("${surah.number}:") || prefs.getString(decisionKey(group), null) == "approved") return
    val (start, end) = group.substringAfter(':').split('-').map { it.toInt() }
    if ((start..end).any { "${surah.number}:$it" in doneVerses(context) }) removeVerses(context, surah, start, end)
}

/** يسجل قرار الوالدين للمجموعة التي أُرسلت. */
private fun saveDecision(context: Context, surah: Surah, start: Int, end: Int, decision: String) {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val editor = prefs.edit().putString(decisionKey("${surah.number}:$start-$end"), decision)
    if (prefs.getString(LAST_HEARD_GROUP, null) == "سورة ${surah.name}، الآيات ${start + 1}-${end + 1}") {
        editor.putString(LAST_HEARD_DECISION, decision)
    }
    editor.apply()
    if (decision == "approved") (start..end).forEach { saveVerse(context, surah, it) }
    else removeVerses(context, surah, start, end)
}

/** يجلب قرارات الوالدين للمجموعات المعلقة حتى تظهر في نسب التقدم دون فتح شاشة التسميع. */
internal fun syncParentDecisions(context: Context, quran: Quran, onUpdated: () -> Unit) {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val sent = prefs.all.keys.filter { it.startsWith("recitation_token_") }.map { it.removePrefix("recitation_token_") }
    val groups = (sent + listOfNotNull(prefs.getString("last_recitation_group", null))).toSet()
    groups.filter { prefs.getString(decisionKey(it), null) != "approved" }.forEach { group ->
        val surah = quran.surahs.firstOrNull { it.number.toString() == group.substringBefore(':') } ?: return@forEach
        val (start, end) = group.substringAfter(':').split('-').map { it.toInt() }
        refreshParentDecision(context, group) { decision ->
            if (decision == "approved" || decision == "repeat") {
                saveDecision(context, surah, start, end, decision)
                onUpdated()
            }
        }
    }
}

private fun saveHeardForParents(context: Context, surah: Surah, start: Int, end: Int, heard: String, result: Recitation) {
    context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit()
        .putInt("last_surah", surah.number)
        .putString(LAST_HEARD_TEXT, heard)
        .putString(LAST_HEARD_GROUP, "سورة ${surah.name}، الآيات ${start + 1}-${end + 1}")
        .putString(LAST_HEARD_RESULT, when {
            result.passed -> "صحيحة"
            result.extra > 0 -> "تحتاج مراجعة؛ كلمات زائدة: ${result.extra}"
            else -> "تحتاج مراجعة؛ توجد كلمات ناقصة أو خاطئة"
        })
        .putString(LAST_HEARD_DECISION, "pending")
        .putLong("last_heard_time", System.currentTimeMillis())
        .apply()
}

private fun parentInstruction(context: Context, surah: Surah, start: Int, end: Int): String {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val group = "سورة ${surah.name}، الآيات ${start + 1}-${end + 1}"
    if (prefs.getString(LAST_HEARD_GROUP, null) != group) return "استمع للخمس آيات، ثم أخفها وسمّعها"
    return when (prefs.getString(LAST_HEARD_DECISION, "pending")) {
        "repeat" -> "طلب الوالدان إعادة هذه الخمس آيات، حاول مرة أخرى"
        "approved" -> "اعتمد الوالدان تسميع هذه الخمس آيات"
        else -> "نتيجة التسميع بانتظار اعتماد الوالدين"
    }
}

@Composable
fun MemorizeScreen(surah: Surah) {
    val context = LocalContext.current
    val firstPending = remember(surah.number) {
        removeUnapproved(context, surah)
        surah.verses.indices.firstOrNull { "${surah.number}:$it" !in doneVerses(context) } ?: 0
    }
    var index by remember(surah.number) { mutableIntStateOf((firstPending / RECITATION_GROUP_SIZE) * RECITATION_GROUP_SIZE) }
    val groupStart = index
    val groupEnd = minOf(groupStart + RECITATION_GROUP_SIZE - 1, surah.verses.lastIndex)
    val groupWords = remember(groupStart, surah.number) { (groupStart..groupEnd).flatMap { verseWords(surah.verses[it]) } }
    var hidden by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Recitation?>(null) }
    var heard by remember { mutableStateOf("") }
    var previous by remember { mutableStateOf("") }
    var message by remember(groupStart, surah.number) { mutableStateOf(parentInstruction(context, surah, groupStart, groupEnd)) }
    var listening by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<Int?>(null) }
    var done by remember { mutableStateOf(doneVerses(context)) }
    var sending by remember { mutableStateOf(false) }
    var sent by remember(groupStart, surah.number) { mutableStateOf(false) }

    val player = remember { VersePlayer(onVerse = { playing = it }, onError = { message = "تعذّر تشغيل الصوت. تأكد من اتصال الإنترنت." }) }

    // المجموعة لا تُحتسب إلا باعتماد الوالدين، وليس بالتصحيح الآلي.
    val approved = (groupStart..groupEnd).all { "${surah.number}:$it" in done }
    val group = "${surah.number}:$groupStart-$groupEnd"

    fun checkDecision() {
        refreshParentDecision(context, group) { decision ->
            if (decision != "approved" && decision != "repeat") return@refreshParentDecision
            val known = context.getSharedPreferences("salati", Context.MODE_PRIVATE).getString(decisionKey(group), null)
            saveDecision(context, surah, groupStart, groupEnd, decision)
            done = doneVerses(context)
            if (index != groupStart) return@refreshParentDecision
            if (decision == "approved") message = "اعتمد الوالدان التسميع، أحسنت. انتقل إلى الخمس التالية"
            else {
                message = "طلب الوالدان إعادة هذه الخمس آيات، حاول مرة أخرى"
                // نمسح المحاولة السابقة مرة واحدة فقط، لا عند كل استعلام.
                if (known != "repeat") { sent = false; result = null; heard = ""; previous = "" }
            }
        }
    }

    val listener = remember(groupStart, surah.number) {
        Listener(
            context,
            onListening = { listening = it },
            onHeard = { options ->
                val expected = (groupStart..groupEnd).flatMap { acceptedForms(surah.verses[it], surah.simple[it]) }
                // نأخذ أقرب الاحتمالات التي اقترحها الهاتف
                val best = options.map { candidate ->
                    val text = "$previous ${candidate.text}".trim()
                    text to (candidate.confidence to checkRecitation(expected, text))
                }.maxByOrNull { (_, scored) ->
                    val (confidence, r) = scored
                    r.words.count { it == WordStatus.CORRECT } * 2 -
                        r.words.count { it == WordStatus.WRONG || it == WordStatus.MISSED } -
                        r.extra + confidence.coerceAtLeast(0f)
                }
                if (best == null) message = "لم أسمعك جيداً، حاول مرة أخرى"
                else {
                    val (text, scored) = best
                    val check = scored.second
                    heard = text
                    result = check
                    saveHeardForParents(context, surah, groupStart, groupEnd, text, check)
                    val mistake = check.words.any { it == WordStatus.WRONG || it == WordStatus.MISSED }
                    message = when {
                        check.passed -> if (approved) "أحسنت! تلاوة صحيحة" else "أحسنت! أرسل التسميع للوالدين لاعتماده"
                        mistake -> "راجع الكلمات الحمراء، واستمع للصحيح ثم أعد"
                        check.extra > 0 -> "سمعت كلمات زائدة، أعد الآية"
                        else -> "أحسنت، أكمل بقية الآية"
                    }
                    if (mistake) player.play(surah, groupStart, true, endIndex = groupEnd)
                }
            },
            onFailed = { error ->
                message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "لم أسمعك جيداً، حاول مرة أخرى"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "التعرف على الصوت يحتاج إلى إنترنت"
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "خدمة التعرف لا تدعم العربية على هذا الجهاز"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "اسمح للتطبيق باستخدام الميكروفون"
                    else -> "تعذّر التعرف على الصوت ($error). حاول مرة أخرى."
                }
            }
        )
    }
    DisposableEffect(groupStart) {
        checkDecision()
        onDispose { listener.stop(); player.release() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { listener.stop(); player.stop() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { checkDecision() }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listener.start() else message = "اسمح للتطبيق باستخدام الميكروفون"
    }

    fun recite(append: Boolean) {
        player.stop()
        previous = if (append) heard else ""
        if (!append) { heard = ""; result = null; sent = false }
        hidden = true
        if (!SpeechRecognizer.isRecognitionAvailable(context)) message = "خدمة التعرف على الكلام غير متوفرة في هذا الهاتف"
        else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            message = "أنا أسمعك..."
            listener.start()
        } else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun goTo(target: Int) {
        listener.stop()
        player.stop()
        index = target
        hidden = false
        result = null
        heard = ""
        previous = ""
        message = "استمع للآية، ثم أخفها وسمّعها"
    }

    val text = buildAnnotatedString {
        groupWords.forEachIndexed { i, word ->
            when (result?.words?.get(i)) {
                WordStatus.CORRECT -> withStyle(SpanStyle(color = Color(0xFF12805C))) { append(word) }
                WordStatus.WRONG, WordStatus.MISSED -> withStyle(SpanStyle(color = Color(0xFFC62828))) { append(word) }
                else -> append(if (hidden) "ــــــ" else word)
            }
            append(" ")
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenTitle("تحفيظ سورة ${surah.name}", "الآيات ${groupStart + 1} إلى ${groupEnd + 1} معًا" + if (approved) " ✓" else "")
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBF0)), shape = RoundedCornerShape(18.dp)) {
            Text(text, Modifier.fillMaxWidth().padding(16.dp), color = Color(0xFF0F3B3A), style = TextStyle(fontFamily = QuranFont, fontSize = 28.sp, lineHeight = 54.sp, textDirection = TextDirection.Rtl, textAlign = TextAlign.Center))
        }
        Text(message, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.messageBox())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { listener.stop(); if (playing == null) player.play(surah, groupStart, true, endIndex = groupEnd) else player.stop() }) { Text(if (playing == null) "استمع للخمس آيات" else "إيقاف") }
            Button(onClick = { listener.stop(); player.play(surah, groupStart, true, times = 3, endIndex = groupEnd) }) { Text("كرّر ٣ مرات") }
            Button(onClick = { hidden = !hidden; result = null }) { Text(if (hidden) "أظهر" else "أخفِ") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { if (listening) listener.stop() else recite(false) }) { Text(if (listening) "إلغاء" else "🎤 سمّع") }
            if (!listening && result?.words?.any { it == WordStatus.PENDING } == true) Button(onClick = { recite(true) }) { Text("أكمل الخمس آيات") }
            if (!listening && result != null && !approved) {
                Button(
                    onClick = {
                        if (!sending && !sent) {
                            sending = true
                            sendRecitationToParent(context, surah, groupStart, groupEnd, heard, result!!) { delivered ->
                                sending = false
                                if (delivered) sent = true
                                message = if (delivered) "تم إرسال التسميع للوالدين بانتظار اعتمادهم" else "تم حفظ التسميع، تعذر إرسال البريد حاليًا"
                            }
                        }
                    },
                    enabled = !sending && !sent
                ) { Text(if (sending) "جارٍ الإرسال..." else if (sent) "تم الإرسال" else "إرسال للوالدين") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { goTo((index - RECITATION_GROUP_SIZE).coerceAtLeast(0)) }, enabled = index > 0) { Text("الخمس السابقة") }
            Button(onClick = { goTo(index + RECITATION_GROUP_SIZE) }, enabled = approved && index + RECITATION_GROUP_SIZE <= surah.verses.lastIndex) { Text("الخمس التالية") }
        }
        if (!approved && (sent || recitationToken(context, group).isNotEmpty())) Button(onClick = { checkDecision() }) { Text("تحقق من قرار الوالدين") }
        if (!approved) Text("تنتقل إلى الخمس التالية بعد اعتماد الوالدين.", color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.messageBox())
        if (heard.isNotEmpty()) Text("ما سمعه الهاتف: $heard", color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.messageBox())
        Text("لا يُرسل التسميع تلقائيًا. راجع النتيجة واضغط «إرسال للوالدين» عند رغبتك.", color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.messageBox())
        Text("التسميع الآلي يكشف الكلمات الخاطئة والناقصة فقط، ولا يصحح التجويد أو التشكيل. راجع مع معلم.", color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.messageBox())
    }
}
