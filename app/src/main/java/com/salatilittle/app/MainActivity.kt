package com.salatilittle.app

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Mint = Color(0xFF2D8B72)
private val Cream = Color(0xFFF7F9F5)
private val Gold = Color(0xFFE4A93A)
private val Ink = Color(0xFF20302B)
private val Night = Color(0xFF0F3B3A)
private val Scrim = Color(0xD90F3B3A)
private val TitleYellow = Color(0xFFFFD23F)

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        // اجعل العربية لغة التطبيق من لحظة إنشائه، بغض النظر عن لغة الهاتف.
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(Locale("ar", "SA"))
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SalatiLittleApp(applicationContext) }
    }
}

data class Lesson(val title: String, val description: String, @DrawableRes val icon: Int)

private val wudu = listOf(
    Lesson("النية", "نستعد للوضوء وننوي الطهارة للصلاة.", R.drawable.ic_wudu_niyyah),
    Lesson("غسل الكفين", "نغسل الكفين ثلاث مرات.", R.drawable.ic_wudu_hands),
    Lesson("المضمضة والاستنشاق", "نتمضمض ونستنشق بلطف.", R.drawable.ic_wudu_mouth),
    Lesson("غسل الوجه", "نغسل الوجه كاملًا.", R.drawable.ic_wudu_face),
    Lesson("غسل اليدين", "نغسل اليد اليمنى ثم اليسرى إلى المرفقين.", R.drawable.ic_wudu_arms),
    Lesson("مسح الرأس والأذنين", "نمسح الرأس والأذنين.", R.drawable.ic_wudu_head),
    Lesson("غسل الرجلين", "نغسل الرجل اليمنى ثم اليسرى إلى الكعبين.", R.drawable.ic_wudu_feet)
)

private val prayer = listOf(
    Lesson("تكبيرة الإحرام", "نبدأ الصلاة بقول: الله أكبر.", R.drawable.ic_prayer_takbeer),
    Lesson("القيام والقراءة", "نقف ونقرأ ما تيسر من القرآن.", R.drawable.ic_prayer_qiyam),
    Lesson("الركوع", "نركع ونقول: سبحان ربي العظيم.", R.drawable.ic_prayer_ruku),
    Lesson("السجود", "نسجد ونقول: سبحان ربي الأعلى.", R.drawable.ic_prayer_sujud),
    Lesson("التشهد", "نجلس ونقرأ التشهد.", R.drawable.ic_prayer_tashahhud),
    Lesson("التسليم", "نختم الصلاة بالتسليم يمينًا ويسارًا.", R.drawable.ic_prayer_tasleem)
)

@Composable
fun SalatiLittleApp(context: Context) {
    var tab by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf("home") }
    var progress by remember { mutableIntStateOf(context.getSharedPreferences("salati", Context.MODE_PRIVATE).getInt("progress", 0)) }
    val quran = remember { loadQuran(context) }
    var juz by remember { mutableIntStateOf(30) }
    var surah by remember { mutableStateOf<Surah?>(null) }
    var tajweedChapter by remember { mutableStateOf<String?>(null) }
    var parentEmail by remember { mutableStateOf(context.getSharedPreferences("salati", Context.MODE_PRIVATE).getString(PARENT_EMAIL_PREF, "").orEmpty()) }
    var parentEmailDraft by remember { mutableStateOf(parentEmail) }
    var childName by remember { mutableStateOf(context.getSharedPreferences("salati", Context.MODE_PRIVATE).getString(CHILD_NAME_PREF, "").orEmpty()) }
    var childAge by remember { mutableStateOf(context.getSharedPreferences("salati", Context.MODE_PRIVATE).getString(CHILD_AGE_PREF, "").orEmpty()) }
    var childNameDraft by remember { mutableStateOf(childName) }
    var childAgeDraft by remember { mutableStateOf(childAge) }
    var invalidParentEmail by remember { mutableStateOf(false) }
    var invalidChildData by remember { mutableStateOf(false) }
    val goBack: () -> Unit = { if (screen == "tajweed" && tajweedChapter != null) tajweedChapter = null else if (screen == "hifz") screen = "surah" else if (screen == "surah") screen = "quran" else { screen = "home"; tab = 0 } }
    BackHandler(enabled = screen != "home") { goBack() }
    val saveProgress: (Int) -> Unit = { value ->
        progress = value.coerceIn(0, 100)
        context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit().putInt("progress", progress).apply()
    }

    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = Mint, background = Cream)) {
        if (parentEmail.isBlank() || childName.isBlank() || childAge.isBlank()) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("إعداد بريد الوالدين", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("أدخل اسم الطفل وعمره وبريد الوالد الذي ستصل إليه نتائج تسميع الخمس آيات وروابط اعتمادها أو طلب إعادتها.", textAlign = TextAlign.Center)
                        TextField(
                            value = childNameDraft,
                            onValueChange = { childNameDraft = it; invalidChildData = false },
                            label = { Text("اسم الطفل") },
                            singleLine = true,
                            isError = invalidChildData
                        )
                        TextField(
                            value = childAgeDraft,
                            onValueChange = { childAgeDraft = it; invalidChildData = false },
                            label = { Text("عمر الطفل") },
                            singleLine = true,
                            isError = invalidChildData
                        )
                        TextField(
                            value = parentEmailDraft,
                            onValueChange = { parentEmailDraft = it; invalidParentEmail = false },
                            label = { Text("بريد الوالد") },
                            singleLine = true,
                            isError = invalidParentEmail
                        )
                        if (invalidChildData) Text("أدخل اسم الطفل وعمرًا صحيحًا", color = Color(0xFFC62828))
                        if (invalidParentEmail) Text("أدخل بريدًا إلكترونيًا صحيحًا", color = Color(0xFFC62828))
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        val email = parentEmailDraft.trim()
                        val age = childAgeDraft.trim().toIntOrNull()
                        val validChild = childNameDraft.trim().isNotEmpty() && age != null && age in 1..99
                        val validEmail = email.contains("@") && email.contains(".")
                        invalidChildData = !validChild
                        invalidParentEmail = !validEmail
                        if (validChild && validEmail) {
                            context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit()
                                .putString(PARENT_EMAIL_PREF, email)
                                .putString(CHILD_NAME_PREF, childNameDraft.trim())
                                .putString(CHILD_AGE_PREF, age.toString())
                                .apply()
                            parentEmail = email
                            childName = childNameDraft.trim()
                            childAge = age.toString()
                        }
                    }) { Text("حفظ البريد") }
                }
            )
        }
        Surface(modifier = Modifier.fillMaxSize(), color = Night) {
            Image(painterResource(R.drawable.bg_main), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Scaffold(
                containerColor = Color.Transparent,
                topBar = { if (screen != "home") InnerTopBar { goBack() } },
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        NavigationBarItem(selected = tab == 0, onClick = { tab = 0; screen = "home" }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("الرئيسية") })
                        NavigationBarItem(selected = tab == 1, onClick = { tab = 1; screen = "parent" }, icon = { Icon(Icons.Default.Lock, null) }, label = { Text("للوالدين") })
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (screen) {
                        "wudu" -> {
                            var showVideo by remember { mutableStateOf(true) }
                            LessonList("تعلم الوضوء", wudu, progress, saveProgress, onVideo = { showVideo = true })
                            if (showVideo) LessonVideoDialog(R.raw.wudu_video) { showVideo = false }
                        }
                        "prayer" -> {
                            var showVideo by remember { mutableStateOf(true) }
                            LessonList("تعلم الصلاة", prayer, progress, saveProgress, onVideo = { showVideo = true })
                            if (showVideo) LessonVideoDialog(R.raw.prayer_video) { showVideo = false }
                        }
                        "game" -> OrderingGame(progress, saveProgress)
                        "tajweed" -> TajweedScreen(quran, tajweedChapter) { tajweedChapter = it }
                        "parent" -> ParentArea(progress)
                        "quran" -> SurahList(quran, juz, onJuz = { juz = it }) { surah = it; screen = "surah" }
                        "surah" -> surah?.let { SurahScreen(quran, it) { screen = "hifz" } }
                        "hifz" -> surah?.let { MemorizeScreen(it) }
                        else -> Home(progress) { destination -> tajweedChapter = null; screen = destination }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InnerTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = {},
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White) } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(Modifier.background(Scrim, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = TitleYellow, textAlign = TextAlign.Center)
        Text(subtitle, color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun TileGrid(content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        content = content
    )
}

@Composable
fun Tile(title: String, @DrawableRes icon: Int, done: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Column(Modifier.clickable(enabled = enabled, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Image(painterResource(icon), null, Modifier.fillMaxSize().clip(CircleShape).border(3.dp, Color.White, CircleShape))
            if (done) Icon(Icons.Default.Check, "تم", tint = Color.White, modifier = Modifier.align(Alignment.BottomStart).size(28.dp).background(Color(0xFF2EBD6B), CircleShape).border(2.dp, Color.White, CircleShape).padding(4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.background(Scrim, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@Composable
fun Home(progress: Int, open: (String) -> Unit) {
    TileGrid {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenTitle("القرآن الكريم للأطفال", "هيا نتعلم القرآن خطوة بخطوة") }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(colors = CardDefaults.cardColors(containerColor = Scrim), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.ChildCare, null, tint = Color.White, modifier = Modifier.size(40.dp)); Spacer(Modifier.size(12.dp)); Text("رحلتك التعليمية", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
                    Text("أكملت $progress% من الدروس", color = Color.White)
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = Color.White.copy(alpha = .35f))
                }
            }
        }
        item { Tile("تعلم الوضوء", R.drawable.ic_home_wudu) { open("wudu") } }
        item { Tile("تعلم الصلاة", R.drawable.ic_home_prayer) { open("prayer") } }
        item { Tile("لعبة الترتيب", R.drawable.ic_home_game) { open("game") } }
        item { Tile("جزء عمّ وتبارك", R.drawable.ic_home_quran) { open("quran") } }
        item { Tile("أحكام التجويد", R.drawable.ic_home_tajweed) { open("tajweed") } }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3D6)), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.School, null, tint = Gold); Spacer(Modifier.size(12.dp)); Text("نصيحة اليوم: التعلم يحتاج إلى صبر وتكرار.", color = Ink) }
            }
        }
    }
}

@Composable
fun LessonList(title: String, lessons: List<Lesson>, progress: Int, save: (Int) -> Unit, onVideo: (() -> Unit)? = null) {
    var completed by remember { mutableStateOf(setOf<Int>()) }
    var selected by remember { mutableStateOf<Int?>(null) }
    TileGrid {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenTitle(title, "اضغط على أي خطوة لقراءتها") }
        if (onVideo != null) item(span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Button(onClick = onVideo) { Text("▶ شاهد الفيديو") } }
        }
        itemsIndexed(lessons) { index, lesson -> Tile(lesson.title, lesson.icon, done = index in completed) { selected = index } }
    }
    selected?.let { index ->
        val lesson = lessons[index]
        AlertDialog(
            onDismissRequest = { selected = null },
            icon = { Image(painterResource(lesson.icon), null, Modifier.size(140.dp).clip(CircleShape)) },
            title = { Text(lesson.title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) },
            text = { Text(lesson.description, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = { completed = completed + index; save((completed.size * 100) / lessons.size); selected = null }, enabled = index !in completed) { Text(if (index in completed) "تم الإنجاز" else "أكملت الخطوة") }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("إغلاق") } }
        )
    }
}

@Composable
fun OrderingGame(progress: Int, save: (Int) -> Unit) {
    val correct = listOf("القيام", "الركوع", "السجود", "التشهد", "التسليم")
    val icons = mapOf(
        "القيام" to R.drawable.ic_prayer_qiyam,
        "الركوع" to R.drawable.ic_prayer_ruku,
        "السجود" to R.drawable.ic_prayer_sujud,
        "التشهد" to R.drawable.ic_prayer_tashahhud,
        "التسليم" to R.drawable.ic_prayer_tasleem
    )
    var items by remember { mutableStateOf(correct.shuffled()) }
    var message by remember { mutableStateOf("اضغط على العناصر بالترتيب الصحيح") }
    var next by remember { mutableIntStateOf(0) }
    TileGrid {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenTitle("لعبة ترتيب الصلاة", message) }
        itemsIndexed(items) { _, item ->
            val done = correct.indexOf(item) < next
            Tile(item, icons.getValue(item), done = done, enabled = !done) {
                if (item == correct[next]) { next++; message = if (next == correct.size) "أحسنت! رتبت الخطوات بشكل صحيح." else "رائع، اختر الخطوة التالية."; if (next == correct.size) save(100) }
                else message = "حاول مرة أخرى: ما الخطوة التالية؟"
            }
        }
        if (next == correct.size) item(span = { GridItemSpan(maxLineSpan) }) { Button(onClick = { items = correct.shuffled(); next = 0; message = "اضغط على العناصر بالترتيب الصحيح" }) { Text("العب مرة أخرى") } }
    }
}

@Composable
fun ParentArea(progress: Int) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val lastHeard = prefs.getString("last_heard_text", "").orEmpty()
    val lastGroup = prefs.getString("last_heard_group", "").orEmpty()
    val lastResult = prefs.getString("last_heard_result", "").orEmpty()
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenTitle("منطقة الوالدين", "متابعة تقدم الطفل")
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("تقدم الطفل", fontWeight = FontWeight.Bold, fontSize = 20.sp); LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth()); Text("نسبة الإنجاز: $progress%") }
        }
        if (lastHeard.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBF0)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("آخر تسميع للطفل", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
                    Text(lastGroup, color = Ink)
                    Text("نتيجة التصحيح: $lastResult", color = if (lastResult == "صحيحة") Color(0xFF12805C) else Color(0xFFC62828), fontWeight = FontWeight.Bold)
                    val decision = prefs.getString("last_heard_decision", "pending").orEmpty()
                    Text(when (decision) {
                        "approved" -> "الحالة: اعتمدها الوالدان"
                        "repeat" -> "الحالة: طُلبت إعادة الخمس آيات"
                        else -> "الحالة: بانتظار قرار الوالدين"
                    }, color = Ink, fontWeight = FontWeight.Bold)
                    Text(lastHeard, color = Ink, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3D6)), shape = RoundedCornerShape(18.dp)) { Text("تنبيه: هذا الإصدار تجريبي. راجع المحتوى مع جهة شرعية موثوقة قبل اعتماده للتعليم العام.", Modifier.padding(18.dp), color = Ink) }
    }
}
