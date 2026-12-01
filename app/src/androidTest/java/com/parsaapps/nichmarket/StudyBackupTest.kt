package com.parsaapps.nichmarket

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.parsaapps.nichmarket.data.UserStore
import com.parsaapps.nichmarket.data.analysis.ReviewItem
import com.parsaapps.nichmarket.data.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class StudyBackupTest {
    @Test fun backupRestoresStudyDataButNeverPurchasesOrActiveExam() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fileA = File(context.cacheDir, "backup-a-${UUID.randomUUID()}.preferences_pb")
        val fileB = File(context.cacheDir, "backup-b-${UUID.randomUUID()}.preferences_pb")
        val scopeA = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val scopeB = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val storeA = UserStore(context, PreferenceDataStoreFactory.create(scope = scopeA) { fileA })
        val storeB = UserStore(context, PreferenceDataStoreFactory.create(scope = scopeB) { fileB })
        val question = Question(1, "نمونه", listOf("الف", "ب", "ج", "د"), 1, "توضیح", "حقوق")
        val pack = QuestionPack("custom-test", "آزمون ترکیبی", durationMinutes = 20, questions = listOf(question))
        try {
            storeA.addPurchase("private-purchase-sku")
            storeA.toggleBookmark("pack", 1)
            storeA.addResult(ExamResult("result-1", "pack", "بسته", 100, 0, 1, 0, 1, 20,
                answers = mapOf(1 to 0), questionSnapshot = listOf(question)))
            storeA.saveReviewItem(ReviewItem("pack", "بسته", question, 200))
            storeA.saveWeeklyPlan(WeeklyStudyPlan(15, 40, listOf("حقوق"), listOf(PlanDay("شنبه", 15, listOf("حقوق")))))
            storeA.saveCustomPack(pack)
            val backup = storeA.exportBackup()
            assertFalse(backup.contains("private-purchase-sku"))
            storeB.addPurchase("destination-purchase-sku")
            storeB.restoreBackup(backup)
            assertEquals(setOf("destination-purchase-sku"), storeB.purchasedSkus.first())
            assertEquals(listOf("v2:pack:1"), storeB.bookmarks.first())
            assertEquals("result-1", storeB.results.first().single().id)
            assertEquals("pack:1", storeB.reviewItems.first().single().key)
            assertEquals(15, storeB.weeklyPlan.first()?.dailyQuestionGoal)
            assertEquals("custom-test", storeB.customPacks.first().single().id)
            assertNull(storeB.activeExam.first())
        } finally {
            scopeA.cancel(); scopeB.cancel(); fileA.delete(); fileB.delete()
        }
    }

    @Test fun rejectsMalformedQuestionsInsideCustomPacks() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "backup-malformed-${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = UserStore(context, PreferenceDataStoreFactory.create(scope = scope) { file })
        val invalid = """{"schemaVersion":1,"customPacks":[{"id":"custom-bad","title":"bad","questions":[{"id":1,"text":"bad","options":["a"],"answerIndex":4}]}]}"""
        try {
            assertTrue(runCatching { store.restoreBackup(invalid) }.isFailure)
            assertTrue(store.customPacks.first().isEmpty())
        } finally { scope.cancel(); file.delete() }
    }

    @Test fun rejectsUnknownBackupVersion() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "backup-invalid-${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = UserStore(context, PreferenceDataStoreFactory.create(scope = scope) { file })
        try {
            val error = runCatching { store.restoreBackup("""{"schemaVersion":99}""") }.exceptionOrNull()
            assertNotNull(error)
        } finally { scope.cancel(); file.delete() }
    }
}
