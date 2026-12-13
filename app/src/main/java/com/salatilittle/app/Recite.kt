package com.salatilittle.app

/**
 * مقارنة ما سمعه الهاتف بنص الآية كلمةً كلمة.
 * تكشف الكلمات الخاطئة والناقصة والزائدة، مع تجاهل الحركات وعلامات الوقف.
 * لا تحكم على التجويد أو مخارج الحروف، لأن ذلك يحتاج نموذجًا صوتيًا متخصصًا.
 */
enum class WordStatus { CORRECT, WRONG, MISSED, PENDING }

data class Recitation(val words: List<WordStatus>, val extra: Int) {
    val passed: Boolean get() = extra == 0 && words.all { it == WordStatus.CORRECT }
}

private val arabicMarks = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
private val tokenPattern = Regex("[\\p{L}\\p{M}]+")

/**
 * توحيد النص العربي كما يخرج من مزودات التعرف المختلفة.
 * يشمل ذلك الحركات، التطويل، أشكال الهمزة، الألف المقصورة والتاء المربوطة.
 */
fun normalizeArabic(word: String): String = buildString {
    val clean = word.replace(arabicMarks, "").replace('ـ', ' ')
    for (c in clean) {
        when (c) {
            'أ', 'إ', 'آ', 'ٱ' -> append('ا')
            'ى' -> append('ي')
            'ة' -> append('ه')
            'ؤ' -> append('و')
            'ئ' -> append('ي')
            'ء' -> Unit
            in 'ا'..'ي' -> append(c)
            else -> if (c.isLetter()) append(c)
        }
    }
}

/** استخراج الكلمات مع إزالة علامات الوقف والرموز المرفقة بالكلمة. */
private fun normalizedTokens(text: String): List<String> =
    tokenPattern.findAll(text).map { normalizeArabic(it.value) }.filter { it.isNotEmpty() }.toList()

/** كلمات الآية بالرسم العثماني دون علامات الوقف المنفصلة. */
fun verseWords(verse: String): List<String> = normalizedTokens(verse)

/** الصيغ المقبولة لكل كلمة: الإملائية والعثمانية بعد التطبيع. */
fun acceptedForms(verse: String, simple: String): List<Set<String>> {
    val quranWords = verseWords(verse)
    val plain = normalizedTokens(simple)
    return quranWords.mapIndexed { i, word ->
        buildSet {
            add(word)
            plain.getOrNull(i)?.let(::add)
            // بعض محركات التعرف تنطق الحرف المقطّع باسمه.
            if (word == "ن") add("نون")
            if (word == "الم") addAll(listOf("الف لام ميم", "الم"))
        }
    }
}

private val basmala = listOf("بسم", "الله", "الرحمن", "الرحيم")

private enum class Move { MATCH, SPLIT, MERGE, SUBSTITUTE, MISSING, EXTRA }

/**
 * محاذاة ديناميكية للكلمات:
 * - MATCH: كلمة صحيحة
 * - SUBSTITUTE: كلمة في موضعها لكنها خاطئة
 * - MISSING: كلمة من الآية لم تُسمع
 * - EXTRA: كلمة زائدة قالها الطفل أو أضافها محرك التعرف
 * - SPLIT/MERGE: معالجة أخطاء تقسيم الكلمات الشائعة في التعرف العربي
 */
fun checkRecitation(expected: List<Set<String>>, heard: String): Recitation {
    var said = normalizedTokens(heard)
    if (said.take(4) == basmala && expected.firstOrNull()?.contains("بسم") != true) {
        said = said.drop(4)
    }

    val n = expected.size
    val m = said.size
    if (n == 0) return Recitation(emptyList(), m)

    val cost = Array(n + 1) { IntArray(m + 1) }
    val move = Array(n + 1) { arrayOfNulls<Move>(m + 1) }
    for (i in 1..n) {
        cost[i][0] = cost[i - 1][0] + 1
        move[i][0] = Move.MISSING
    }
    for (j in 1..m) {
        cost[0][j] = cost[0][j - 1] + 1
        move[0][j] = Move.EXTRA
    }

    fun same(i: Int, j: Int): Boolean = said[j] in expected[i]
    fun split(i: Int, j: Int): Boolean =
        j >= 1 && said[j - 1] + said[j] in expected[i]
    fun merge(i: Int, j: Int): Boolean =
        i >= 2 && expected[i - 2].any { left ->
            expected[i - 1].any { right -> left + right == said[j] }
        }

    for (i in 1..n) for (j in 1..m) {
        val candidates = mutableListOf(
            Triple(cost[i - 1][j - 1] + if (same(i - 1, j - 1)) 0 else 2, if (same(i - 1, j - 1)) Move.MATCH else Move.SUBSTITUTE, 0),
            Triple(cost[i - 1][j] + 1, Move.MISSING, 1),
            Triple(cost[i][j - 1] + 1, Move.EXTRA, 2)
        )
        if (j >= 2 && split(i - 1, j - 1)) {
            candidates += Triple(cost[i - 1][j - 2], Move.SPLIT, 3)
        }
        if (i >= 2 && merge(i - 1, j - 1)) {
            candidates += Triple(cost[i - 2][j - 1], Move.MERGE, 4)
        }
        val best = candidates.minWith(compareBy<Triple<Int, Move, Int>> { it.first }.thenBy { it.third })
        cost[i][j] = best.first
        move[i][j] = best.second
    }

    // نقيّم نهاية ما قاله الطفل فقط؛ ما بعد هذه النقطة يبقى PENDING وليس MISSED.
    var end = 0
    for (i in 1..n) {
        val better = cost[i][m] < cost[end][m]
        val sameCostMoreCoverage = cost[i][m] == cost[end][m] && i > end
        if (better || sameCostMoreCoverage) end = i
    }

    val status = MutableList(n) { WordStatus.PENDING }
    var extra = 0
    var i = end
    var j = m
    while (i > 0 || j > 0) {
        when (move[i][j]) {
            Move.MATCH -> {
                status[i - 1] = WordStatus.CORRECT
                i--; j--
            }
            Move.SUBSTITUTE -> {
                status[i - 1] = WordStatus.WRONG
                i--; j--
            }
            Move.SPLIT -> {
                status[i - 1] = WordStatus.CORRECT
                i--; j -= 2
            }
            Move.MERGE -> {
                status[i - 1] = WordStatus.CORRECT
                status[i - 2] = WordStatus.CORRECT
                i -= 2; j--
            }
            Move.MISSING -> {
                status[i - 1] = WordStatus.MISSED
                i--
            }
            Move.EXTRA -> {
                extra++
                j--
            }
            null -> break
        }
    }
    return Recitation(status, extra)
}
