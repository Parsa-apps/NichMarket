package com.parsaapps.nichmarket

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.parsaapps.nichmarket.data.analysis.generateWeeklyStudyPlan
import com.parsaapps.nichmarket.data.model.ExamResult
import com.parsaapps.nichmarket.data.model.Question
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudyPlannerTest {
    @Test fun planHasSevenDaysAndPrioritizesWeakSubjects() {
        val questions = listOf(
            Question(1, "سؤال آسان", listOf("الف","ب","ج","د"), 0, "شرح", "ریاضی"),
            Question(2, "سؤال سخت", listOf("الف","ب","ج","د"), 1, "شرح", "حقوق")
        )
        val result = ExamResult("r", "p", "بسته", 100, 1, 1, 0, 2, 90,
            answers = mapOf(1 to 0, 2 to 0), questionSnapshot = questions)
        val plan = generateWeeklyStudyPlan(listOf(result), 25, 45, 1234L)
        assertEquals(7, plan.days.size)
        assertEquals(25, plan.days.first().questionTarget)
        assertEquals(45, plan.dailyMinutes)
        assertEquals("حقوق", plan.focusSubjects.first())
        assertEquals(1234L, plan.createdAtEpochMs)
    }

    @Test fun emptyHistoryCreatesGeneralPlan() {
        val plan = generateWeeklyStudyPlan(emptyList(), 10, 30, 5L)
        assertEquals(7, plan.days.size)
        assertTrue(plan.focusSubjects.isEmpty())
        assertTrue(plan.days.all { it.focusSubjects.isEmpty() })
    }
}
