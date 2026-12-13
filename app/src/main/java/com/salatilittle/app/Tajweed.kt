package com.salatilittle.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** قسم أحكام التجويد (رواية حفص عن عاصم من طريق الشاطبية). */

private val Dark = Color(0xFF0F3B3A)
private val Paper = Color(0xFFFFFBF0)
private val Right = Color(0xFF12805C)
private val Wrong = Color(0xFFC62828)
private const val TUHFA = "tuhfa"

/** مثال من المصحف: الكلمات من [from] إلى [to] (تبدأ من صفر) في الآية [ayah]. */
private data class Example(val surah: Int, val ayah: Int, val from: Int, val to: Int, val note: String)
private data class Rule(val name: String, val explanation: String, val examples: List<Example>)
private data class Question(val text: String, val answer: String, val wrong: List<String>)
private data class Chapter(val id: String, val title: String, val intro: String, val rules: List<Rule>, val questions: List<Question>, val poemSections: List<Int>)
private data class PoemSection(val title: String, val verses: List<String>)

private val noon = Chapter(
    "noon", "النون الساكنة والتنوين",
    "النون الساكنة نون بلا حركة (نْ)، والتنوين نون ساكنة نسمعها في آخر الاسم ولا نكتبها. لهما أربعة أحكام بحسب الحرف الذي يأتي بعدهما.",
    listOf(
        Rule("١. الإظهار الحلقي", "ننطق النون واضحة دون غنة زائدة قبل ستة أحرف تخرج من الحلق: ء هـ ع ح غ خ.", listOf(
            Example(106, 4, 5, 6, "نون ساكنة بعدها خاء"),
            Example(96, 2, 2, 3, "نون ساكنة بعدها عين"),
            Example(97, 3, 3, 4, "نون ساكنة بعدها همزة"),
            Example(101, 11, 0, 1, "تنوين بعده حاء"))),
        Rule("٢. الإدغام بغنة", "ندخل النون في الحرف الذي بعدها مع غنة (صوت من الأنف) بمقدار حركتين. حروفه في كلمة «يَنْمُو»: ي ن م و.", listOf(
            Example(99, 7, 0, 1, "نون ساكنة بعدها ياء"),
            Example(111, 5, 3, 4, "نون ساكنة بعدها ميم"),
            Example(88, 8, 1, 2, "تنوين بعده نون"),
            Example(85, 3, 0, 1, "تنوين بعده واو"))),
        Rule("٣. الإدغام بغير غنة", "ندخل النون في الحرف الذي بعدها دون غنة، وحرفاه: ل ر.", listOf(
            Example(104, 1, 0, 1, "تنوين بعده لام"),
            Example(78, 36, 1, 2, "نون ساكنة بعدها راء"))),
        Rule("تنبيه: الإظهار المطلق", "إذا جاءت النون الساكنة وبعدها ياء أو واو في كلمة واحدة فلا ندغم، بل نظهرها: الدُّنْيَا، بُنْيَان، قِنْوَان، صِنْوَان.", listOf(
            Example(79, 38, 2, 2, "نظهر النون"))),
        Rule("٤. الإقلاب", "إذا جاء بعدها حرف الباء (ب) قلبناها ميمًا مخفاة مع الغنة.", listOf(
            Example(98, 4, 6, 7, "نون ساكنة بعدها باء في كلمتين"),
            Example(104, 4, 1, 1, "نون ساكنة بعدها باء في كلمة"))),
        Rule("٥. الإخفاء الحقيقي", "ننطق النون بين الإظهار والإدغام مع الغنة، قبل خمسة عشر حرفًا: ص ذ ث ك ج ش ق س د ط ز ف ت ض ظ.", listOf(
            Example(113, 2, 0, 1, "نون ساكنة بعدها شين"),
            Example(109, 3, 1, 1, "نون ساكنة بعدها تاء"),
            Example(98, 3, 1, 2, "تنوين بعده قاف")))
    ),
    listOf(
        Question("ما حكم «مِنْ خَوْفٍ»؟", "إظهار حلقي", listOf("إدغام بغنة", "إقلاب", "إخفاء حقيقي")),
        Question("ما حكم «مَن يَعْمَلْ»؟", "إدغام بغنة", listOf("إظهار حلقي", "إدغام بغير غنة", "إقلاب")),
        Question("ما حكم «مِن رَّبِّكَ»؟", "إدغام بغير غنة", listOf("إدغام بغنة", "إخفاء حقيقي", "إظهار حلقي")),
        Question("ما حكم «مِنۢ بَعْدِ»؟", "إقلاب", listOf("إظهار حلقي", "إدغام بغنة", "إخفاء حقيقي")),
        Question("ما حكم «مِن شَرِّ»؟", "إخفاء حقيقي", listOf("إظهار حلقي", "إقلاب", "إدغام بغير غنة")),
        Question("ما حرف الإقلاب؟", "الباء", listOf("الميم", "النون", "اللام")),
        Question("لماذا نظهر النون في «الدُّنْيَا»؟", "لأن النون والياء في كلمة واحدة", listOf("لأن الياء من حروف الحلق", "لأنها تنوين", "لأنها آخر الآية"))
    ),
    listOf(1) // أرقام أبواب التحفة، تبدأ من صفر (0 = المقدمة)
)

private val meem = Chapter(
    "meem", "الميم الساكنة",
    "الميم الساكنة (مْ) لها ثلاثة أحكام. ومعها نتعلم غنة النون والميم المشددتين.",
    listOf(
        Rule("١. الإخفاء الشفوي", "إذا جاء بعد الميم الساكنة باء (ب) أخفيناها مع الغنة.", listOf(
            Example(105, 4, 0, 1, "ميم ساكنة بعدها باء"))),
        Rule("٢. إدغام المثلين الصغير", "إذا جاء بعدها ميم (م) أدغمنا الميمين ميمًا واحدة مشددة مع الغنة.", listOf(
            Example(106, 4, 1, 2, "ميم ساكنة بعدها ميم"))),
        Rule("٣. الإظهار الشفوي", "مع باقي الحروف ننطق الميم واضحة، ونحرص على إظهارها خاصة قبل الواو والفاء.", listOf(
            Example(109, 6, 0, 1, "ميم ساكنة بعدها دال"),
            Example(105, 1, 0, 1, "ميم ساكنة بعدها تاء"))),
        Rule("النون والميم المشددتان", "نغنّ النون المشددة (نّ) والميم المشددة (مّ) بمقدار حركتين.", listOf(
            Example(78, 1, 0, 0, "ميم مشددة"),
            Example(114, 1, 3, 3, "نون مشددة")))
    ),
    listOf(
        Question("ما حكم «تَرْمِيهِم بِحِجَارَةٍ»؟", "إخفاء شفوي", listOf("إدغام مثلين صغير", "إظهار شفوي", "إقلاب")),
        Question("ما حكم «أَطْعَمَهُم مِّن»؟", "إدغام مثلين صغير", listOf("إخفاء شفوي", "إظهار شفوي", "إدغام بغير غنة")),
        Question("ما حكم «لَكُمْ دِينُكُمْ»؟", "إظهار شفوي", listOf("إخفاء شفوي", "إدغام مثلين صغير", "إقلاب")),
        Question("ما حرف الإخفاء الشفوي؟", "الباء", listOf("الميم", "الواو", "الفاء")),
        Question("كم حركة نغنّ في «عَمَّ»؟", "حركتان", listOf("أربع حركات", "ست حركات", "لا غنة فيها"))
    ),
    listOf(2, 3)
)

private val madd = Chapter(
    "madd", "المدود",
    "المد هو إطالة الصوت بحرف المد: الألف بعد فتح، والواو الساكنة بعد ضم، والياء الساكنة بعد كسر. ونقيسه بالحركات.",
    listOf(
        Rule("المد الطبيعي (حركتان)", "حرف مد ليس قبله همز، وليس بعده همز ولا سكون.", listOf(
            Example(114, 5, 3, 3, "واو مدية"))),
        Rule("المد المتصل (٤ أو ٥ حركات)", "حرف مد بعده همزة في الكلمة نفسها، وحكمه الوجوب.", listOf(
            Example(110, 1, 1, 1, "ألف بعدها همزة"))),
        Rule("المد المنفصل (٤ أو ٥ حركات)", "حرف المد في آخر كلمة، والهمزة في أول الكلمة التالية، وحكمه الجواز.", listOf(
            Example(108, 1, 0, 1, "مد منفصل"),
            Example(109, 2, 0, 1, "مد منفصل"))),
        Rule("المد العارض للسكون (٢ أو ٤ أو ٦)", "حرف مد بعده حرف نسكّنه لأننا وقفنا عليه.", listOf(
            Example(83, 6, 4, 4, "عند الوقف"))),
        Rule("مد اللين (٢ أو ٤ أو ٦ عند الوقف)", "واو أو ياء ساكنة قبلها فتح، وبعدها حرف نقف عليه بالسكون.", listOf(
            Example(106, 4, 6, 6, "قف على الكلمة"),
            Example(106, 1, 1, 1, "قف على الكلمة"))),
        Rule("مد البدل (حركتان)", "همزة بعدها حرف مد.", listOf(
            Example(103, 3, 2, 2, "مد بدل"))),
        Rule("مد العوض (حركتان)", "عند الوقف على تنوين الفتح نقرؤه ألفًا.", listOf(
            Example(110, 2, 6, 6, "قف على الكلمة"))),
        Rule("مد الصلة (الصغرى حركتان، والكبرى ٤ أو ٥)", "هاء الضمير للمفرد الغائب بين حرفين متحركين، نمدّها عند الوصل. وتكون كبرى إذا جاء بعدها همزة.", listOf(
            Example(110, 3, 4, 5, "صلة صغرى"),
            Example(104, 3, 2, 3, "صلة كبرى"))),
        Rule("المد اللازم (٦ حركات)", "حرف مد بعده سكون ثابت وصلًا ووقفًا. ومنه الكلمي في كلمة، والحرفي في حروف أوائل السور.", listOf(
            Example(69, 1, 0, 0, "لازم كلمي مثقل"),
            Example(79, 34, 2, 2, "لازم كلمي مثقل"),
            Example(68, 1, 0, 0, "لازم حرفي مخفف")))
    ),
    listOf(
        Question("كم حركة للمد الطبيعي؟", "حركتان", listOf("أربع حركات", "خمس حركات", "ست حركات")),
        Question("ما نوع المد في «جَآءَ»؟", "متصل", listOf("منفصل", "طبيعي", "لازم")),
        Question("ما نوع المد في «إِنَّآ أَعْطَيْنَٰكَ»؟", "منفصل", listOf("متصل", "عوض", "لين")),
        Question("كم حركة للمد اللازم؟", "ست حركات", listOf("حركتان", "أربع حركات", "خمس حركات")),
        Question("ما نوع المد عند الوقف على «قُرَيْشٍ»؟", "مد لين", listOf("مد بدل", "مد متصل", "مد لازم")),
        Question("ما نوع المد في «ءَا» من «ءَامَنُواْ»؟", "مد بدل", listOf("مد عوض", "مد صلة", "مد لين"))
    ),
    listOf(6, 7, 8)
)

private val chapters = listOf(noon, meem, madd)

private fun loadTuhfa(context: Context): List<PoemSection> {
    val sections = mutableListOf<Pair<String, MutableList<String>>>()
    context.assets.open("tuhfat_alatfal.txt").bufferedReader().useLines { lines ->
        lines.filter { it.isNotBlank() }.forEach { line ->
            if (line.startsWith("## ")) sections.add(line.removePrefix("## ") to mutableListOf())
            else sections.last().second.add(line.replace(" | ", "  ✦  "))
        }
    }
    return sections.map { PoemSection(it.first, it.second) }
}

private fun bestScore(context: Context, id: String) =
    context.getSharedPreferences("salati", Context.MODE_PRIVATE).getInt("tajweed_best_$id", 0)

/** [chapter] = null لقائمة الأبواب. */
@Composable
fun TajweedScreen(quran: Quran, chapter: String?, onChapter: (String) -> Unit) {
    val context = LocalContext.current
    val poem = remember { loadTuhfa(context) }
    val selected = chapters.firstOrNull { it.id == chapter }
    when {
        chapter == TUHFA -> TuhfaList(poem)
        selected != null -> ChapterScreen(quran, selected, selected.poemSections.map { poem[it] })
        else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { ScreenTitle("أحكام التجويد", "اختر درسًا") }
            items(chapters) { c ->
                val best = bestScore(context, c.id)
                MenuCard(c.title, if (best > 0) "أفضل نتيجة: $best من ${c.questions.size}" else "درس واختبار") { onChapter(c.id) }
            }
            item { MenuCard("متن تحفة الأطفال", "للشيخ سليمان الجمزوري") { onChapter(TUHFA) } }
            item { Text("راجع الدروس مع معلم تجويد، فالنطق الصحيح يؤخذ بالتلقي.", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().messageBox()) }
        }
    }
}

@Composable
private fun MenuCard(title: String, subtitle: String, onClick: () -> Unit) {
    PaperCard(Modifier.clickable(onClick = onClick)) {
        Text(title, color = Dark, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Dark, fontSize = 14.sp)
    }
}

@Composable
private fun PaperCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Paper), shape = RoundedCornerShape(18.dp)) {
        Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun QuranText(text: String, size: Int = 26) {
    Text(text, Modifier.fillMaxWidth(), color = Dark, style = TextStyle(fontFamily = QuranFont, fontSize = size.sp, lineHeight = (size * 1.9f).sp, textDirection = TextDirection.Rtl, textAlign = TextAlign.Center))
}

@Composable
private fun PoemCard(section: PoemSection) {
    PaperCard {
        Text(section.title, Modifier.fillMaxWidth(), color = Right, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center)
        section.verses.forEach { QuranText(it, 20) }
    }
}

@Composable
private fun TuhfaList(poem: List<PoemSection>) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("تحفة الأطفال", "نظم الشيخ سليمان الجمزوري") }
        items(poem) { PoemCard(it) }
    }
}

@Composable
private fun ChapterScreen(quran: Quran, chapter: Chapter, poem: List<PoemSection>) {
    var quiz by remember(chapter.id) { mutableStateOf(false) }
    var showPoem by remember(chapter.id) { mutableStateOf(false) }
    if (quiz) {
        BackHandler { quiz = false }
        Quiz(chapter) { quiz = false }
        return
    }

    var playing by remember { mutableStateOf<Example?>(null) }
    var current by remember { mutableStateOf<Example?>(null) }
    var failed by remember { mutableStateOf(false) }
    val player = remember { VersePlayer(onVerse = { playing = if (it == null) null else current }, onError = { failed = true }) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.stop() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle(chapter.title, "اقرأ الحكم ثم استمع للأمثلة") }
        item { PaperCard { Text(chapter.intro, color = Dark, fontSize = 18.sp) } }
        if (failed) item { Text("تعذّر تشغيل الصوت. تأكد من اتصال الإنترنت.", color = Color.White, modifier = Modifier.messageBox()) }
        items(chapter.rules) { rule ->
            PaperCard {
                Text(rule.name, color = Right, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(rule.explanation, color = Dark, fontSize = 17.sp)
                rule.examples.forEach { example ->
                    val surah = quran.surahs.first { it.number == example.surah }
                    val words = surah.verses[example.ayah - 1].split(" ").subList(example.from, example.to + 1)
                    QuranText(words.joinToString(" "))
                    Text("${example.note} — سورة ${surah.name}، الآية ${example.ayah}", Modifier.fillMaxWidth(), color = Dark, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        Button(onClick = {
                            failed = false
                            if (playing == example) player.stop()
                            else { current = example; player.play(surah, example.ayah - 1, false) }
                        }) { Text(if (playing == example) "إيقاف" else "استمع للآية") }
                    }
                }
            }
        }
        if (showPoem) items(poem) { PoemCard(it) }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                Button(onClick = { showPoem = !showPoem }) { Text(if (showPoem) "أخفِ أبيات التحفة" else "أبيات التحفة لهذا الدرس") }
                Button(onClick = { player.stop(); quiz = true }) { Text("اختبر نفسك") }
            }
        }
    }
}

@Composable
private fun Quiz(chapter: Chapter, close: () -> Unit) {
    val context = LocalContext.current
    var round by remember { mutableIntStateOf(0) }
    val questions = remember(round) { chapter.questions.shuffled().map { it to (it.wrong + it.answer).shuffled() } }
    var index by remember(round) { mutableIntStateOf(0) }
    var score by remember(round) { mutableIntStateOf(0) }
    var chosen by remember(round) { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("اختبار: ${chapter.title}", if (index < questions.size) "السؤال ${index + 1} من ${questions.size}" else "انتهى الاختبار") }
        if (index < questions.size) {
            val (question, options) = questions[index]
            item { PaperCard { QuranText(question.text, 22) } }
            items(options) { option ->
                val color = when {
                    chosen == null -> Dark
                    option == question.answer -> Right
                    option == chosen -> Wrong
                    else -> Dark
                }
                PaperCard(Modifier.clickable(enabled = chosen == null) { chosen = option; if (option == question.answer) score++ }) {
                    val mark = if (chosen == null) "" else if (option == question.answer) " ✓" else if (option == chosen) " ✗" else ""
                    Text(option + mark, Modifier.fillMaxWidth(), color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
            if (chosen != null) item {
                Button(onClick = {
                    chosen = null
                    index++
                    if (index == questions.size && score > bestScore(context, chapter.id)) {
                        context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit().putInt("tajweed_best_${chapter.id}", score).apply()
                    }
                }) { Text("التالي") }
            }
        } else item {
            PaperCard {
                Text("نتيجتك: $score من ${questions.size}", Modifier.fillMaxWidth(), color = Dark, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Button(onClick = { round++ }) { Text("أعد الاختبار") }
                Button(onClick = close) { Text("ارجع للدرس") }
            }
        }
    }
}
