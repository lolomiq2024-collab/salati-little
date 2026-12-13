package com.salatilittle.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

private val Mint = Color(0xFF2D8B72)
private val Cream = Color(0xFFF7F9F5)
private val Gold = Color(0xFFE4A93A)
private val Ink = Color(0xFF20302B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SalatiLittleApp(applicationContext) }
    }
}

data class Lesson(val title: String, val description: String, val icon: String)

private val wudu = listOf(
    Lesson("النية", "نستعد للوضوء وننوي الطهارة للصلاة.", "١"),
    Lesson("غسل الكفين", "نغسل الكفين ثلاث مرات.", "٢"),
    Lesson("المضمضة والاستنشاق", "نتمضمض ونستنشق بلطف.", "٣"),
    Lesson("غسل الوجه", "نغسل الوجه كاملًا.", "٤"),
    Lesson("غسل اليدين", "نغسل اليد اليمنى ثم اليسرى إلى المرفقين.", "٥"),
    Lesson("مسح الرأس والأذنين", "نمسح الرأس والأذنين.", "٦"),
    Lesson("غسل الرجلين", "نغسل الرجل اليمنى ثم اليسرى إلى الكعبين.", "٧")
)

private val prayer = listOf(
    Lesson("تكبيرة الإحرام", "نبدأ الصلاة بقول: الله أكبر.", "١"),
    Lesson("القيام والقراءة", "نقف ونقرأ ما تيسر من القرآن.", "٢"),
    Lesson("الركوع", "نركع ونقول: سبحان ربي العظيم.", "٣"),
    Lesson("السجود", "نسجد ونقول: سبحان ربي الأعلى.", "٤"),
    Lesson("التشهد", "نجلس ونقرأ التشهد.", "٥"),
    Lesson("التسليم", "نختم الصلاة بالتسليم يمينًا ويسارًا.", "٦")
)

@Composable
fun SalatiLittleApp(context: Context) {
    var tab by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf("home") }
    var progress by remember { mutableIntStateOf(context.getSharedPreferences("salati", Context.MODE_PRIVATE).getInt("progress", 0)) }
    val saveProgress: (Int) -> Unit = { value ->
        progress = value.coerceIn(0, 100)
        context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit().putInt("progress", progress).apply()
    }

    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = Mint, background = Cream)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Cream) {
            Scaffold(
                topBar = { if (screen != "home") InnerTopBar(screen) { screen = "home" } },
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        NavigationBarItem(selected = tab == 0, onClick = { tab = 0; screen = "home" }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("الرئيسية") })
                        NavigationBarItem(selected = tab == 1, onClick = { tab = 1; screen = "parent" }, icon = { Icon(Icons.Default.Lock, null) }, label = { Text("للوالدين") })
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (screen) {
                        "wudu" -> LessonList("تعلم الوضوء", wudu, progress, saveProgress)
                        "prayer" -> LessonList("تعلم الصلاة", prayer, progress, saveProgress)
                        "game" -> OrderingGame(progress, saveProgress)
                        "parent" -> ParentArea(progress)
                        else -> Home(progress) { destination -> screen = destination }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InnerTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(title = { Text(title, fontWeight = FontWeight.Bold) }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع") } })
}

@Composable
fun Home(progress: Int, open: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("السلام عليكم يا بطل!", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("هيا نتعلم الصلاة خطوة بخطوة", color = Color.Gray, fontSize = 16.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Mint), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.ChildCare, null, tint = Color.White, modifier = Modifier.size(40.dp)); Spacer(Modifier.size(12.dp)); Text("رحلتك التعليمية", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
                    Text("أكملت $progress% من الدروس", color = Color.White)
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = Color.White.copy(alpha = .35f))
                }
            }
        }
        item { SectionButton("تعلم الوضوء", "خطوات الوضوء بطريقة سهلة", Icons.Default.Favorite) { open("wudu") } }
        item { SectionButton("تعلم الصلاة", "تعرف على الحركات والأذكار", Icons.Default.MenuBook) { open("prayer") } }
        item { SectionButton("لعبة ترتيب الصلاة", "رتب الخطوات واختبر معلوماتك", Icons.Default.Extension) { open("game") } }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3D6)), shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.School, null, tint = Gold); Spacer(Modifier.size(12.dp)); Text("نصيحة اليوم: التعلم يحتاج إلى صبر وتكرار.", color = Ink) }
            }
        }
    }
}

@Composable
fun SectionButton(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(2.dp)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(Color(0xFFE7F4EF), RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = Mint, modifier = Modifier.size(28.dp)) }
            Spacer(Modifier.size(14.dp)); Column { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink); Text(subtitle, color = Color.Gray) }
        }
    }
}

@Composable
fun LessonList(title: String, lessons: List<Lesson>, progress: Int, save: (Int) -> Unit) {
    var completed by remember { mutableStateOf(setOf<Int>()) }
    LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Ink); Spacer(Modifier.height(4.dp)); Text("اضغط على أي خطوة لقراءتها، ثم اختر أكملتها.", color = Color.Gray) }
        itemsIndexed(lessons) { index, lesson ->
            Card(colors = CardDefaults.cardColors(containerColor = if (index in completed) Color(0xFFE7F4EF) else Color.White), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(lesson.icon, color = Mint, fontSize = 24.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.size(12.dp)); Text(lesson.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink) }
                    Spacer(Modifier.height(8.dp)); Text(lesson.description, color = Color.DarkGray); Spacer(Modifier.height(10.dp))
                    Button(onClick = { completed = completed + index; save((completed.size * 100) / lessons.size) }, enabled = index !in completed) { Text(if (index in completed) "تم الإنجاز" else "أكملت الخطوة") }
                }
            }
        }
    }
}

@Composable
fun OrderingGame(progress: Int, save: (Int) -> Unit) {
    val correct = listOf("القيام", "الركوع", "السجود", "التشهد", "التسليم")
    var items by remember { mutableStateOf(correct.shuffled()) }
    var message by remember { mutableStateOf("اضغط على العناصر بالترتيب الصحيح") }
    var next by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("لعبة ترتيب الصلاة", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(message, color = Color.Gray)
        items.forEach { item ->
            Card(modifier = Modifier.fillMaxWidth().clickable(enabled = next < correct.size) {
                if (item == correct[next]) { next++; message = if (next == correct.size) "أحسنت! رتبت الخطوات بشكل صحيح." else "رائع، اختر الخطوة التالية."; if (next == correct.size) save(100) }
                else message = "حاول مرة أخرى: ما الخطوة التالية؟"
            }, colors = CardDefaults.cardColors(containerColor = Color.White)) { Text(item, Modifier.padding(18.dp).fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }
        if (next == correct.size) Button(onClick = { items = correct.shuffled(); next = 0; message = "اضغط على العناصر بالترتيب الصحيح" }) { Text("العب مرة أخرى") }
    }
}

@Composable
fun ParentArea(progress: Int) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("منطقة الوالدين", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Ink)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("تقدم الطفل", fontWeight = FontWeight.Bold, fontSize = 20.sp); LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth()); Text("نسبة الإنجاز: $progress%") }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3D6)), shape = RoundedCornerShape(18.dp)) { Text("تنبيه: هذا الإصدار تجريبي. راجع المحتوى مع جهة شرعية موثوقة قبل اعتماده للتعليم العام.", Modifier.padding(18.dp), color = Ink) }
    }
}
