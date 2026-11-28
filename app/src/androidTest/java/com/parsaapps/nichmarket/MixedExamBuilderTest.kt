package com.parsaapps.nichmarket

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.parsaapps.nichmarket.data.analysis.buildMixedExam
import com.parsaapps.nichmarket.data.model.Question
import com.parsaapps.nichmarket.data.model.QuestionPack
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class MixedExamBuilderTest {
    @Test fun filtersDifficultyAndRemapsIdsAcrossPacks() {
        val q1 = Question(1, "آسان یک", listOf("الف","ب","ج","د"), 0, "شرح", "عمومی", "آسان")
        val q2 = Question(2, "دشوار یک", listOf("الف","ب","ج","د"), 1, "شرح", "عمومی", "دشوار")
        val q3 = Question(2, "آسان دو", listOf("الف","ب","ج","د"), 2, "شرح", "حقوق", "آسان")
        val packs = listOf(
            QuestionPack("p1", "اول", questions = listOf(q1, q2)),
            QuestionPack("p2", "دوم", questions = listOf(q1.copy(text = "آسان یک تکراری"), q3))
        )
        val mixed = buildMixedExam(packs, "custom-test", "آسان", 20, 35, Random(7))
        assertEquals(3, mixed.questions.size)
        assertEquals(listOf(1, 2, 3), mixed.questions.map { it.id })
        assertTrue(mixed.questions.all { it.difficulty == "آسان" })
        assertEquals(35, mixed.durationMinutes)
    }

    @Test fun rejectsEmptyDifficultySelection() {
        val pack = QuestionPack("p", "بسته", questions = listOf(
            Question(1, "سؤال", listOf("الف","ب","ج","د"), 0, "شرح", "عمومی", "آسان")
        ))
        assertThrows(IllegalArgumentException::class.java) {
            buildMixedExam(listOf(pack), "custom-test", "دشوار", 5, 20, Random(1))
        }
    }
}
