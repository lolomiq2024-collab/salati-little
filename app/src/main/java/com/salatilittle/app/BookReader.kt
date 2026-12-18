package com.salatilittle.app

import android.content.Context
import android.net.Uri
import android.webkit.URLUtil
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.min

private const val BOOKS_PREF = "imported_books"
private const val MAX_PDF_BYTES = 50L * 1024L * 1024L

data class BookRecord(val id: String, val title: String, val source: String, val pages: Int, val textPath: String)
data class BookLesson(val title: String, val text: String, val page: Int)
data class BookQuestion(val prompt: String, val answer: String, val options: List<String>)

object BookRepository {
    fun list(context: Context): List<BookRecord> = runCatching {
        val array = JSONArray(context.getSharedPreferences("salati", Context.MODE_PRIVATE).getString(BOOKS_PREF, "[]"))
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            BookRecord(o.getString("id"), o.getString("title"), o.optString("source"), o.optInt("pages"), o.getString("textPath"))
        }.filter { File(it.textPath).exists() }
    }.getOrDefault(emptyList())

    fun delete(context: Context, book: BookRecord) {
        File(book.textPath).delete()
        save(context, list(context).filterNot { it.id == book.id })
    }

    private fun save(context: Context, books: List<BookRecord>) {
        val a = JSONArray()
        books.forEach { b -> a.put(JSONObject().apply { put("id", b.id); put("title", b.title); put("source", b.source); put("pages", b.pages); put("textPath", b.textPath) }) }
        context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit().putString(BOOKS_PREF, a.toString()).apply()
    }

    fun importUri(context: Context, uri: Uri, title: String, done: (Result<BookRecord>) -> Unit) {
        Thread {
            done(runCatching {
                val file = File(context.filesDir, "books/${UUID.randomUUID()}.pdf").apply { parentFile?.mkdirs() }
                context.contentResolver.openInputStream(uri).use { input -> requireNotNull(input) { "تعذر فتح الملف" }; file.outputStream().use { output -> input.copyTo(output); require(file.length() <= MAX_PDF_BYTES) { "حجم PDF أكبر من 50 ميغابايت" } } }
                importFile(context, file, title.ifBlank { "كتاب PDF" }, uri.toString())
            })
        }.start()
    }

    fun importUrl(context: Context, url: String, title: String, done: (Result<BookRecord>) -> Unit) {
        Thread {
            done(runCatching {
                require(URLUtil.isHttpsUrl(url)) { "استخدم رابط HTTPS مباشر لملف PDF" }
                val connection = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000; instanceFollowRedirects = true; requestMethod = "GET" }
                connection.connect()
                require(connection.responseCode in 200..299) { "تعذر تنزيل الملف (${connection.responseCode})" }
                require(connection.contentLengthLong <= MAX_PDF_BYTES || connection.contentLengthLong < 0) { "حجم PDF أكبر من 50 ميغابايت" }
                val file = File(context.filesDir, "books/${UUID.randomUUID()}.pdf").apply { parentFile?.mkdirs() }
                connection.inputStream.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
                require(file.length() <= MAX_PDF_BYTES) { "حجم PDF أكبر من 50 ميغابايت" }
                importFile(context, file, title.ifBlank { URLUtil.guessFileName(url, null, "application/pdf").removeSuffix(".pdf") }, url)
            })
        }.start()
    }

    private fun importFile(context: Context, pdf: File, title: String, source: String): BookRecord {
        PDFBoxResourceLoader.init(context)
        val textFile = File(context.filesDir, "books/${pdf.nameWithoutExtension}.txt")
        var pages = 0
        textFile.bufferedWriter().use { writer ->
            PDDocument.load(pdf).use { document ->
                pages = document.numberOfPages
                val stripper = PDFTextStripper()
                for (page in 1..pages) {
                    stripper.startPage = page; stripper.endPage = page
                    writer.append("\n\n--- الصفحة $page ---\n\n")
                    writer.append(stripper.getText(document).trim())
                }
            }
        }
        val record = BookRecord(pdf.nameWithoutExtension, title, source, pages, textFile.absolutePath)
        save(context, (list(context) + record).takeLast(5))
        return record
    }

    fun text(book: BookRecord): String = runCatching { File(book.textPath).readText() }.getOrDefault("")

    fun lessons(book: BookRecord): List<BookLesson> {
        val raw = text(book)
        val pageBlocks = raw.split(Regex("--- الصفحة (\\d+) ---"))
        val lessons = mutableListOf<BookLesson>()
        pageBlocks.forEachIndexed { index, block ->
            val clean = block.trim()
            if (clean.isBlank()) return@forEachIndexed
            val lines = clean.lines().map { it.trim() }.filter { it.length >= 3 }
            val heading = lines.firstOrNull { it.length in 4..90 && !it.endsWith(".") } ?: "صفحة ${index.coerceAtLeast(1)}"
            val content = clean.take(1800)
            lessons += BookLesson(heading, content, index.coerceAtLeast(1))
        }
        if (lessons.isNotEmpty()) return lessons.take(60)
        return raw.chunked(1800).mapIndexed { i, chunk -> BookLesson("درس ${i + 1}", chunk, i + 1) }
    }

    fun question(lesson: BookLesson): BookQuestion? {
        val sentence = lesson.text.replace(Regex("--- الصفحة \\d+ ---"), "").split(Regex("[.!؟。\n]")).map { it.trim() }.firstOrNull { it.length >= 12 } ?: return null
        val words = sentence.split(Regex("\\s+")).filter { it.length > 2 }
        if (words.size < 4) return null
        val answer = words[min(1, words.lastIndex)]
        val wrong = listOf("الكتاب", "الدرس", "المعلومة").filter { it != answer }
        return BookQuestion("اختر الكلمة الموجودة في بداية هذا المقطع:\n${sentence.take(100)}", answer, (listOf(answer) + wrong).shuffled())
    }
}

@Composable
fun BooksScreen(context: Context, onPickFile: () -> Unit, refreshSignal: Int = 0) {
    var books by remember { mutableStateOf(BookRepository.list(context)) }
    var selected by remember { mutableStateOf<BookRecord?>(null) }
    var url by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("أضف ملف PDF نصيًا ليصبح مصدر الدروس والشرح والاختبارات.") }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(refresh, refreshSignal) { books = BookRepository.list(context) }

    if (selected != null) {
        BookDetail(context, selected!!, onBack = { selected = null })
        return
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenTitle("كتب PDF", "المحتوى المستخرج يصبح دروسًا واختبارات")
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(title, { title = it }, label = { Text("اسم الكتاب (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextField(url, { url = it }, label = { Text("رابط PDF مباشر HTTPS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (url.isNotBlank()) { busy = true; message = "جارٍ تنزيل الكتاب واستخراج الصفحات..."; BookRepository.importUrl(context, url.trim(), title.trim()) { result -> busy = false; message = result.fold({ "تمت إضافة الكتاب. افتحه لقراءة الدروس والاختبار." }, { "تعذر استيراد PDF: ${it.message}" }); refresh++ } } }) { Icon(Icons.Default.MenuBook, null); Text("إضافة الرابط") }
                    OutlinedButton(onClick = onPickFile) { Icon(Icons.Default.UploadFile, null); Text("اختيار ملف") }
                }
                if (busy) CircularProgressIndicator()
                Text(message, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        if (books.isEmpty()) Text("لا توجد كتب مضافة بعد.", color = Color.White, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(books, key = { it.id }) { book ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBF0)), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.PictureAsPdf, null, tint = Color(0xFFC62828))
                        Column(Modifier.weight(1f)) { Text(book.title, fontWeight = FontWeight.Bold); Text("${book.pages} صفحة — مصدر النص محفوظ على الجهاز") }
                        Button(onClick = { selected = book }) { Text("فتح") }
                        OutlinedButton(onClick = { BookRepository.delete(context, book); refresh++ }) { Icon(Icons.Default.Delete, null); Text("حذف") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookDetail(context: Context, book: BookRecord, onBack: () -> Unit) {
    var lesson by remember { mutableStateOf<BookLesson?>(null) }
    var question by remember { mutableStateOf<BookQuestion?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    val lessons = remember(book.id) { BookRepository.lessons(book) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { OutlinedButton(onClick = onBack) { Text("رجوع") }; Text(book.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp)) }
        Text("تم استخراج ${lessons.size} درسًا من ${book.pages} صفحة. النص أدناه من PDF نفسه.", color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(lessons) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.title, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text(item.text.take(500), lineHeight = 26.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { lesson = item }) { Icon(Icons.Default.MenuBook, null); Text("شرح كامل") }
                            Button(onClick = { question = BookRepository.question(item); result = null }) { Icon(Icons.Default.Quiz, null); Text("اختبرني") }
                        }
                    }
                }
            }
        }
    }
    lesson?.let { item -> androidx.compose.material3.AlertDialog(onDismissRequest = { lesson = null }, title = { Text(item.title) }, text = { Text(item.text, lineHeight = 24.sp) }, confirmButton = { Button(onClick = { lesson = null }) { Text("إغلاق") } }) }
    question?.let { q -> androidx.compose.material3.AlertDialog(onDismissRequest = { question = null }, title = { Text("اختبار من الكتاب") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(q.prompt); q.options.forEach { option -> Button(onClick = { result = if (option == q.answer) "إجابة صحيحة" else "حاول مرة أخرى" }, modifier = Modifier.fillMaxWidth()) { Text(option) } }; result?.let { Text(it, fontWeight = FontWeight.Bold) } } }, confirmButton = { Button(onClick = { question = null }) { Text("إغلاق") } }) }
}
