package com.salatilittle.app

/**
 * مقارنة ما سمعه الهاتف بنص الآية كلمةً كلمة.
 * تكشف الكلمات الخاطئة والناقصة والزائدة فقط، ولا تحكم على التشكيل أو التجويد أو مخارج الحروف.
 */
enum class WordStatus { CORRECT, WRONG, MISSED, PENDING }

data class Recitation(val words: List<WordStatus>, val extra: Int) {
    val passed: Boolean get() = extra == 0 && words.all { it == WordStatus.CORRECT }
}

fun normalizeArabic(word: String): String = buildString {
    for (c in word) {
        when (c) {
            'أ', 'إ', 'آ', 'ٱ' -> append('ا')
            'ى' -> append('ي')
            'ة' -> append('ه')
            'ؤ' -> append('و')
            'ئ' -> append('ي')
            'ء', 'ـ' -> Unit
            in 'ا'..'ي' -> append(c) // الحركات خارج هذا المدى فتُحذف
        }
    }
}

/** كلمات الآية بالرسم العثماني دون علامات الوقف المنفصلة. */
fun verseWords(verse: String): List<String> = verse.split(' ').filter { normalizeArabic(it).isNotEmpty() }

/** الصيغ المقبولة لكل كلمة: الإملائية، والعثمانية بعد حذف الحركات. */
fun acceptedForms(verse: String, simple: String): List<Set<String>> {
    val plain = simple.split(' ').filter { it.isNotEmpty() }
    return verseWords(verse).mapIndexed { i, word ->
        val forms = mutableSetOf(normalizeArabic(word))
        plain.getOrNull(i)?.let { forms.add(normalizeArabic(it)) }
        if (normalizeArabic(word) == "ن") forms.add("نون")
        forms
    }
}

private val basmala = listOf("بسم", "الله", "الرحمن", "الرحيم")

fun checkRecitation(expected: List<Set<String>>, heard: String): Recitation {
    var said = heard.split(Regex("\\s+")).map(::normalizeArabic).filter { it.isNotEmpty() }
    if (said.take(4) == basmala && expected.firstOrNull()?.contains("بسم") != true) said = said.drop(4)

    val n = expected.size
    val m = said.size
    // cost[i][j]: أقل عدد أخطاء لمطابقة أول i كلمة من الآية مع أول j كلمة مسموعة
    val cost = Array(n + 1) { IntArray(m + 1) }
    for (i in 0..n) cost[i][0] = i
    for (j in 0..m) cost[0][j] = j
    fun same(i: Int, j: Int) = said[j] in expected[i]
    // قد يكتب الهاتف الكلمة الواحدة كلمتين، مثل «يا أيها»
    fun split(i: Int, j: Int) = j >= 1 && said[j - 1] + said[j] in expected[i]
    for (i in 1..n) for (j in 1..m) {
        var best = minOf(cost[i - 1][j - 1] + if (same(i - 1, j - 1)) 0 else 1, cost[i - 1][j] + 1, cost[i][j - 1] + 1)
        if (j >= 2 && split(i - 1, j - 1)) best = minOf(best, cost[i - 1][j - 2])
        cost[i][j] = best
    }

    // الكلمات التي لم يصل إليها القارئ بعد لا تُحسب خطأ
    // نختار بداية الآية الأقل أخطاءً، وعند التساوي الأقرب طولاً لما سُمع
    var end = 0
    for (i in 1..n) if (cost[i][m] < cost[end][m] || (cost[i][m] == cost[end][m] && kotlin.math.abs(i - m) < kotlin.math.abs(end - m))) end = i
    val status = MutableList(n) { WordStatus.PENDING }
    var extra = 0
    var i = end
    var j = m
    while (i > 0 || j > 0) {
        when {
            i > 0 && j > 0 && same(i - 1, j - 1) && cost[i][j] == cost[i - 1][j - 1] -> { status[i - 1] = WordStatus.CORRECT; i--; j-- }
            i > 0 && j >= 2 && split(i - 1, j - 1) && cost[i][j] == cost[i - 1][j - 2] -> { status[i - 1] = WordStatus.CORRECT; i--; j -= 2 }
            i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + 1 -> { status[i - 1] = WordStatus.WRONG; i--; j-- }
            i > 0 && cost[i][j] == cost[i - 1][j] + 1 -> { status[i - 1] = WordStatus.MISSED; i-- }
            else -> { extra++; j-- }
        }
    }
    return Recitation(status, extra)
}
