package com.parsaapps.nichmarket.data.analysis

import com.parsaapps.nichmarket.data.model.QuestionPack
import kotlin.random.Random

/** Builds a detached mixed pack; caller must verify ownership before passing source packs. */
fun buildMixedExam(
    sourcePacks: List<QuestionPack>,
    id: String,
    difficulty: String,
    count: Int,
    minutes: Int,
    random: Random = Random.Default
): QuestionPack {
    require(id.startsWith("custom-"))
    require(sourcePacks.isNotEmpty())
    require(count in 5..100)
    require(minutes in 5..180)
    val gathered = sourcePacks.flatMap { pack ->
        pack.questions.filter { difficulty == "همه" || it.difficulty == difficulty }.map { pack.id to it }
    }.distinctBy { it.first to it.second.id }
    require(gathered.isNotEmpty()) { "No questions match the selected difficulty" }
    val sampled = gathered.shuffled(random).take(count.coerceAtMost(gathered.size))
        .mapIndexed { index, pair -> pair.second.copy(id = index + 1) }
    return QuestionPack(
        id = id,
        title = "آزمون ترکیبی ${sampled.size} سؤالی",
        description = "ساخته‌شده از ${sourcePacks.size} بسته فعال شما",
        durationMinutes = minutes,
        questions = sampled
    )
}
