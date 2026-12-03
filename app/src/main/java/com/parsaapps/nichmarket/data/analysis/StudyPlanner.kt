package com.parsaapps.nichmarket.data.analysis

import com.parsaapps.nichmarket.data.model.ExamResult
import com.parsaapps.nichmarket.data.model.PlanDay
import com.parsaapps.nichmarket.data.model.WeeklyStudyPlan

/** Builds a seven-day local plan, prioritizing subjects with the lowest observed accuracy. */
fun generateWeeklyStudyPlan(results: List<ExamResult>, dailyGoal: Int, dailyMinutes: Int, now: Long = System.currentTimeMillis()): WeeklyStudyPlan {
    require(dailyGoal in 5..100)
    require(dailyMinutes in 10..240)
    val performance = linkedMapOf<String, Pair<Int, Int>>()
    results.forEach { result ->
        result.questionSnapshot.orEmpty().forEach { question ->
            if (question.subject.isNotBlank()) {
                val old = performance[question.subject] ?: (0 to 0)
                val correct = if (answerStatus(question, result.answers) == AnswerStatus.CORRECT) 1 else 0
                performance[question.subject] = (old.first + correct) to (old.second + 1)
            }
        }
    }
    val weak = performance.entries.sortedWith(
        compareBy<Map.Entry<String, Pair<Int, Int>>> {
            if (it.value.second == 0) 1f else it.value.first.toFloat() / it.value.second
        }.thenByDescending { it.value.second }
    ).map { it.key }.take(7)
    val weekdays = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
    val days = weekdays.mapIndexed { index, day ->
        val focus = if (weak.isEmpty()) emptyList() else listOf(weak[index % weak.size], weak[(index + 1) % weak.size]).distinct()
        PlanDay(day, dailyGoal, focus)
    }
    return WeeklyStudyPlan(dailyGoal, dailyMinutes, weak, days, now)
}
