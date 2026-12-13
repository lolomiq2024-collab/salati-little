package com.salatilittle.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import org.json.JSONObject

internal val QuranFont = FontFamily(Font(R.font.amiri_regular))
private val Green = Color(0xFF0F3B3A)
internal fun Modifier.messageBox() = background(Color(0xD90F3B3A), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
private val DoneGreen = Color(0xFF2EBD6B)

data class Surah(val number: Int, val name: String, val verses: List<String>, val simple: List<String>)
data class Quran(val basmala: String, val surahs: List<Surah>)

/** نص الجزأين 29 و30 (السور 67-114) من assets، ويعمل دون إنترنت. */
fun loadQuran(context: Context): Quran {
    val root = JSONObject(context.assets.open("quran_29_30.json").bufferedReader().use { it.readText() })
    val array = root.getJSONArray("surahs")
    val surahs = List(array.length()) { i ->
        val surah = array.getJSONObject(i)
        val verses = surah.getJSONArray("verses")
        val simple = surah.getJSONArray("simple")
        Surah(surah.getInt("id"), surah.getString("name"), List(verses.length()) { verses.getString(it) }, List(simple.length()) { simple.getString(it) })
    }
    return Quran(root.getString("basmala"), surahs)
}

private fun memorized(context: Context): Set<String> =
    context.getSharedPreferences("salati", Context.MODE_PRIVATE).getStringSet("memorized", emptySet())!!.toSet()

@Composable
fun SurahList(quran: Quran, juz: Int, onJuz: (Int) -> Unit, open: (Surah) -> Unit) {
    val done = memorized(LocalContext.current)
    val surahs = quran.surahs.filter { if (juz == 30) it.number >= 78 else it.number < 78 }
    TileGrid {
        item(span = { GridItemSpan(maxLineSpan) }) { ScreenTitle("القرآن الكريم", "اختر سورة لقراءتها والاستماع إليها") }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                listOf(30 to "جزء عمّ (30)", 29 to "جزء تبارك (29)").forEach { (number, label) ->
                    Text(label, color = if (juz == number) Green else Color.White, fontWeight = FontWeight.Bold,
                        modifier = Modifier.background(if (juz == number) Color(0xFFFFD23F) else Green, RoundedCornerShape(20.dp)).clickable { onJuz(number) }.padding(horizontal = 18.dp, vertical = 10.dp))
                }
            }
        }
        items(surahs, key = { it.number }) { surah ->
            Column(Modifier.clickable { open(surah) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Green, CircleShape).border(3.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Text(surah.name, color = Color(0xFFFFD23F), fontSize = 22.sp, fontFamily = QuranFont, textAlign = TextAlign.Center)
                    if (surah.number.toString() in done) Icon(Icons.Default.Check, "محفوظة", tint = Color.White, modifier = Modifier.align(Alignment.BottomStart).size(28.dp).background(DoneGreen, CircleShape).padding(4.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text("${surah.verses.size} آية", color = Color.White, fontSize = 13.sp, modifier = Modifier.background(Green, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
    }
}

/** يشغّل تلاوة الآيات من الإنترنت (مشاري العفاسي)، آية واحدة أو السورة متتابعة. */
internal class VersePlayer(private val onVerse: (Int?) -> Unit, private val onError: () -> Unit) {
    private var player: MediaPlayer? = null

    fun play(surah: Surah, index: Int, continuous: Boolean, times: Int = 1, endIndex: Int = surah.verses.lastIndex) {
        release()
        onVerse(index)
        val file = "%03d%03d.mp3".format(java.util.Locale.US, surah.number, index + 1)
        val next = MediaPlayer()
        player = next
        try {
            next.setAudioAttributes(AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).setUsage(AudioAttributes.USAGE_MEDIA).build())
            next.setDataSource("https://verses.quran.com/Alafasy/mp3/$file")
            next.setOnPreparedListener { it.start() }
            next.setOnCompletionListener {
                if (times > 1) play(surah, index, continuous, times - 1, endIndex)
                else if (continuous && index < endIndex) play(surah, index + 1, true, endIndex = endIndex)
                else stop()
            }
            next.setOnErrorListener { _, _, _ -> stop(); onError(); true }
            next.prepareAsync()
        } catch (e: Exception) {
            stop()
            onError()
        }
    }

    fun stop() {
        release()
        onVerse(null)
    }

    fun release() {
        player?.release()
        player = null
    }
}

@Composable
fun SurahScreen(quran: Quran, surah: Surah, memorize: () -> Unit) {
    val context = LocalContext.current
    var playing by remember { mutableStateOf<Int?>(null) }
    var failed by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(surah.number.toString() in memorized(context)) }
    val player = remember { VersePlayer(onVerse = { playing = it }, onError = { failed = true }) }
    DisposableEffect(Unit) { onDispose { player.release() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.stop() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { ScreenTitle("سورة ${surah.name}", "اضغط على أي آية للاستماع إليها") }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Button(onClick = { failed = false; if (playing == null) player.play(surah, 0, true) else player.stop() }) { Text(if (playing == null) "استمع للسورة" else "إيقاف") }
                Button(onClick = { player.stop(); memorize() }) { Text("🎤 التحفيظ والتسميع") }
                if (failed) Text("تعذّر تشغيل الصوت. تأكد من اتصال الإنترنت.", color = Color.White, modifier = Modifier.background(Color(0xFFB3261E), RoundedCornerShape(10.dp)).padding(8.dp))
            }
        }
        item { VerseCard(quran.basmala, highlighted = false) }
        itemsIndexed(surah.verses) { index, verse ->
            VerseCard("$verse ﴿${arabicNumber(index + 1)}﴾", highlighted = playing == index, onClick = { failed = false; player.play(surah, index, false) })
        }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = {
                    done = !done
                    val key = surah.number.toString()
                    val updated = if (done) memorized(context) + key else memorized(context) - key
                    context.getSharedPreferences("salati", Context.MODE_PRIVATE).edit().putStringSet("memorized", updated).apply()
                }) { Text(if (done) "محفوظة ✓" else "حفظت السورة") }
            }
        }
    }
}

@Composable
private fun VerseCard(text: String, highlighted: Boolean, onClick: (() -> Unit)? = null) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = onClick != null) { onClick?.invoke() },
        colors = CardDefaults.cardColors(containerColor = if (highlighted) Color(0xFFFFE9A8) else Color(0xFFFFFBF0)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(text, Modifier.fillMaxWidth().padding(14.dp), color = Green, style = TextStyle(fontFamily = QuranFont, fontSize = 26.sp, lineHeight = 50.sp, textDirection = TextDirection.Rtl, textAlign = TextAlign.Center))
    }
}

private fun arabicNumber(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")
