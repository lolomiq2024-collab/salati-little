package com.salatilittle.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** تقدم التسميع: لا تُحتسب إلا الآيات التي اعتمدها الوالدان. */
data class RecitationProgress(
    val surahName: String?,
    val surahDone: Int,
    val surahTotal: Int,
    val juz: Int,
    val juzDone: Int,
    val juzTotal: Int
)

private fun juzOf(surah: Int) = if (surah >= 78) 30 else 29

private fun percent(done: Int, total: Int) = if (total == 0) 0 else done * 100 / total

/** السورة المقصودة هي آخر سورة سمّعها الطفل. */
fun recitationProgress(context: Context, quran: Quran): RecitationProgress {
    val prefs = context.getSharedPreferences("salati", Context.MODE_PRIVATE)
    val approved = prefs.getStringSet("verses", emptySet())!!
    // من سمّع قبل هذا التحديث لا يوجد له إلا رقم السورة في آخر إرسال.
    val last = prefs.getInt("last_surah", prefs.getString("last_recitation_group", null)?.substringBefore(':')?.toIntOrNull() ?: 0)
    val surah = quran.surahs.firstOrNull { it.number == last }
    val juz = surah?.let { juzOf(it.number) } ?: 30
    fun done(s: Surah) = s.verses.indices.count { "${s.number}:$it" in approved }
    val inJuz = quran.surahs.filter { juzOf(it.number) == juz }
    return RecitationProgress(
        surah?.name, surah?.let { done(it) } ?: 0, surah?.verses?.size ?: 0,
        juz, inJuz.sumOf { done(it) }, inJuz.sumOf { it.verses.size }
    )
}

@Composable
fun ProgressBars(progress: RecitationProgress, textColor: Color, barColor: Color, trackColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            progress.surahName?.let { "نسبة الإنجاز في سورة $it: ${percent(progress.surahDone, progress.surahTotal)}%" } ?: "لم يبدأ التسميع بعد",
            color = textColor, fontWeight = FontWeight.Bold
        )
        if (progress.surahName != null) {
            LinearProgressIndicator(progress = { percent(progress.surahDone, progress.surahTotal) / 100f }, modifier = Modifier.fillMaxWidth(), color = barColor, trackColor = trackColor)
            Text("${progress.surahDone} من ${progress.surahTotal} آية", color = textColor, fontSize = 13.sp)
        }
        Text("تقدم الطفل في ${if (progress.juz == 30) "جزء عمّ" else "جزء تبارك"}: ${percent(progress.juzDone, progress.juzTotal)}%", color = textColor, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(progress = { percent(progress.juzDone, progress.juzTotal) / 100f }, modifier = Modifier.fillMaxWidth(), color = barColor, trackColor = trackColor)
        Text("${progress.juzDone} من ${progress.juzTotal} آية", color = textColor, fontSize = 13.sp)
    }
}
