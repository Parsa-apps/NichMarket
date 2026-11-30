package com.parsaapps.nichmarket.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.parsaapps.nichmarket.data.model.ActiveExam
import com.parsaapps.nichmarket.data.model.AppSettings
import com.parsaapps.nichmarket.data.model.AppTheme
import com.parsaapps.nichmarket.data.model.ExamResult
import com.parsaapps.nichmarket.data.model.WeeklyStudyPlan
import com.parsaapps.nichmarket.data.model.QuestionPack
import com.parsaapps.nichmarket.data.model.Question
import com.parsaapps.nichmarket.data.model.UserBackup
import kotlinx.coroutines.flow.first
import com.parsaapps.nichmarket.data.model.bookmarkKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "nich_market")

/**
 * ذخیره‌سازی وضعیت کاربر: خریدها، بوکمارک‌ها و کارنامه آزمون‌ها
 * (با DataStore؛ بدون نیاز به سرور)
 */
class UserStore(private val context: Context, private val store: DataStore<Preferences> = context.dataStore) {
    fun bootCount(): Int? = android.provider.Settings.Global.getInt(
        context.contentResolver, android.provider.Settings.Global.BOOT_COUNT, -1
    ).takeIf { it >= 0 }

    private val json = Json { ignoreUnknownKeys = true }

    private fun isValidBackupQuestion(question: Question): Boolean =
        question.text.isNotBlank() && question.options.size == 4 &&
            question.options.all { it.isNotBlank() } &&
            question.answerIndex in question.options.indices &&
            !question.explanation.isNullOrBlank()
    private val KEY_PURCHASES = stringPreferencesKey("purchased_skus")
    private val KEY_BOOKMARKS = stringPreferencesKey("bookmarks")
    private val KEY_RESULTS = stringPreferencesKey("results")
    private val KEY_REVIEW_ITEMS = stringPreferencesKey("spaced_review_items")
    private val KEY_WEEKLY_PLAN = stringPreferencesKey("weekly_study_plan")
    private val KEY_CUSTOM_PACKS = stringPreferencesKey("custom_exam_packs")
    private val KEY_ACTIVE_EXAM = stringPreferencesKey("active_exam")
    private val KEY_THEME = stringPreferencesKey("theme_mode")
    private val KEY_LARGE_TEXT = booleanPreferencesKey("large_text")
    private val KEY_AUTO_ADVANCE = booleanPreferencesKey("auto_advance")
    private val KEY_HIDE_TIMER = booleanPreferencesKey("hide_timer")
    private val KEY_DAILY_GOAL = intPreferencesKey("daily_goal")
    private val KEY_REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    private val KEY_SYNC_OWNER = stringPreferencesKey("sync_owner_user_id")

    val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            theme = AppTheme.entries.firstOrNull { it.name == prefs[KEY_THEME] } ?: AppTheme.SYSTEM,
            largeText = prefs[KEY_LARGE_TEXT] ?: false,
            autoAdvance = prefs[KEY_AUTO_ADVANCE] ?: false,
            hideTimer = prefs[KEY_HIDE_TIMER] ?: false,
            dailyGoal = (prefs[KEY_DAILY_GOAL] ?: 10).coerceIn(5, 100),
            reduceMotion = prefs[KEY_REDUCE_MOTION] ?: false
        )
    }
    suspend fun setTheme(value: AppTheme) { store.edit { it[KEY_THEME] = value.name } }
    suspend fun setLargeText(value: Boolean) { store.edit { it[KEY_LARGE_TEXT] = value } }
    suspend fun setAutoAdvance(value: Boolean) { store.edit { it[KEY_AUTO_ADVANCE] = value } }
    suspend fun setHideTimer(value: Boolean) { store.edit { it[KEY_HIDE_TIMER] = value } }
    suspend fun setReduceMotion(value: Boolean) { store.edit { it[KEY_REDUCE_MOTION] = value } }
    suspend fun setDailyGoal(value: Int) { require(value in 5..100); store.edit { it[KEY_DAILY_GOAL] = value } }
    suspend fun resetSettings() { store.edit {
        it.remove(KEY_THEME); it.remove(KEY_LARGE_TEXT); it.remove(KEY_AUTO_ADVANCE); it.remove(KEY_HIDE_TIMER); it.remove(KEY_DAILY_GOAL); it.remove(KEY_REDUCE_MOTION)
    } }


    val purchasedSkus: Flow<Set<String>> = store.data.map { prefs ->
        prefs[KEY_PURCHASES]?.let { json.decodeFromString(SetSerializer(String.serializer()), it) } ?: emptySet()
    }

    val bookmarks: Flow<List<String>> = store.data.map { prefs ->
        prefs[KEY_BOOKMARKS]?.let { json.decodeFromString(ListSerializer(String.serializer()), it) }
            ?: emptyList()
    }

    val results: Flow<List<ExamResult>> = store.data.map { prefs ->
        prefs[KEY_RESULTS]?.let { json.decodeFromString(ListSerializer(ExamResult.serializer()), it) }
            ?: emptyList()
    }

    val reviewItems: Flow<List<com.parsaapps.nichmarket.data.analysis.ReviewItem>> = store.data.map { prefs ->
        prefs[KEY_REVIEW_ITEMS]?.let {
            json.decodeFromString(ListSerializer(com.parsaapps.nichmarket.data.analysis.ReviewItem.serializer()), it)
        } ?: emptyList()
    }

    val weeklyPlan: Flow<WeeklyStudyPlan?> = store.data.map { prefs ->
        prefs[KEY_WEEKLY_PLAN]?.let { json.decodeFromString(WeeklyStudyPlan.serializer(), it) }
    }
    val customPacks: Flow<List<QuestionPack>> = store.data.map { prefs ->
        prefs[KEY_CUSTOM_PACKS]?.let { json.decodeFromString(ListSerializer(QuestionPack.serializer()), it) } ?: emptyList()
    }
    val activeExam: Flow<ActiveExam?> = store.data.map { prefs ->
        prefs[KEY_ACTIVE_EXAM]?.let { json.decodeFromString(ActiveExam.serializer(), it) }
    }

    /** Start or replace only the session the caller has explicitly seen. */
    suspend fun beginExam(draft: ActiveExam, expectedSessionId: String?): Boolean {
        var written = false
        store.edit { prefs ->
            val current = prefs[KEY_ACTIVE_EXAM]?.let { json.decodeFromString(ActiveExam.serializer(), it) }
            if (current?.sessionId == expectedSessionId) {
                prefs[KEY_ACTIVE_EXAM] = json.encodeToString(ActiveExam.serializer(), draft)
                written = true
            }
        }
        return written
    }

    /** Ignore late writes from old revisions or from a previous exam. */
    suspend fun updateExam(draft: ActiveExam): Boolean {
        var found = false
        store.edit { prefs ->
            val current = prefs[KEY_ACTIVE_EXAM]?.let { json.decodeFromString(ActiveExam.serializer(), it) }
            if (current?.sessionId == draft.sessionId) {
                found = true
                if (draft.revision > current.revision) {
                    prefs[KEY_ACTIVE_EXAM] = json.encodeToString(ActiveExam.serializer(), draft)
                }
            }
        }
        return found
    }

    suspend fun discardExam(sessionId: String) {
        store.edit { prefs ->
            val current = prefs[KEY_ACTIVE_EXAM]?.let { json.decodeFromString(ActiveExam.serializer(), it) }
            if (current?.sessionId == sessionId) prefs.remove(KEY_ACTIVE_EXAM)
        }
    }

    /** Save the result and remove its draft in the same DataStore transaction. */
    suspend fun completeExam(result: ExamResult, sessionId: String) {
        store.edit { prefs ->
            val current = prefs[KEY_RESULTS]
                ?.let { json.decodeFromString(ListSerializer(ExamResult.serializer()), it) } ?: emptyList()
            val active = prefs[KEY_ACTIVE_EXAM]?.let { json.decodeFromString(ActiveExam.serializer(), it) }
            check(active?.sessionId == sessionId || current.any { it.id == result.id }) {
                "Exam session is no longer active"
            }
            val withoutDuplicate = current.filterNot { it.id == result.id }
            prefs[KEY_RESULTS] = json.encodeToString(
                ListSerializer(ExamResult.serializer()), listOf(result) + withoutDuplicate.take(99)
            )
            val reviewSerializer = ListSerializer(com.parsaapps.nichmarket.data.analysis.ReviewItem.serializer())
            val existingReview = prefs[KEY_REVIEW_ITEMS]?.let { json.decodeFromString(reviewSerializer, it) } ?: emptyList()
            val updatedReview = com.parsaapps.nichmarket.data.analysis.mergeMissedQuestions(existingReview, result)
            if (updatedReview.isNotEmpty()) prefs[KEY_REVIEW_ITEMS] = json.encodeToString(reviewSerializer, updatedReview)
            if (active?.sessionId == sessionId) prefs.remove(KEY_ACTIVE_EXAM)
        }
    }

    suspend fun saveWeeklyPlan(plan: WeeklyStudyPlan) {
        store.edit { it[KEY_WEEKLY_PLAN] = json.encodeToString(WeeklyStudyPlan.serializer(), plan) }
    }
    suspend fun saveCustomPack(pack: QuestionPack) {
        require(pack.id.startsWith("custom-") && pack.questions.isNotEmpty())
        store.edit { prefs ->
            val serializer = ListSerializer(QuestionPack.serializer())
            val current = prefs[KEY_CUSTOM_PACKS]?.let { json.decodeFromString(serializer, it) } ?: emptyList()
            prefs[KEY_CUSTOM_PACKS] = json.encodeToString(serializer, (listOf(pack) + current.filterNot { it.id == pack.id }).take(20))
        }
    }
    suspend fun exportBackup(): String {
        val prefs = store.data.first()
        val backup = UserBackup(
            bookmarks = prefs[KEY_BOOKMARKS]?.let { json.decodeFromString(ListSerializer(String.serializer()), it) } ?: emptyList(),
            results = prefs[KEY_RESULTS]?.let { json.decodeFromString(ListSerializer(ExamResult.serializer()), it) } ?: emptyList(),
            reviewItems = prefs[KEY_REVIEW_ITEMS]?.let { json.decodeFromString(ListSerializer(com.parsaapps.nichmarket.data.analysis.ReviewItem.serializer()), it) } ?: emptyList(),
            settings = settings.first(),
            weeklyPlan = prefs[KEY_WEEKLY_PLAN]?.let { json.decodeFromString(WeeklyStudyPlan.serializer(), it) },
            customPacks = prefs[KEY_CUSTOM_PACKS]?.let { json.decodeFromString(ListSerializer(QuestionPack.serializer()), it) } ?: emptyList()
        )
        return json.encodeToString(UserBackup.serializer(), backup)
    }
    /** Restores study data only; purchases and active exam/payment state remain untouched. */
    suspend fun restoreBackup(content: String) {
        require(content.length <= 8_000_000) { "Backup file is too large" }
        val backup = json.decodeFromString(UserBackup.serializer(), content)
        require(backup.schemaVersion == 1) { "Unsupported backup version" }
        require(backup.bookmarks.size <= 20_000 && backup.results.size <= 1000 && backup.reviewItems.size <= 50_000 && backup.customPacks.size <= 20) { "Backup limits exceeded" }
        require(backup.results.map { it.id }.distinct().size == backup.results.size)
        require(backup.results.all { result ->
            result.total >= 0 && result.correct >= 0 && result.wrong >= 0 && result.blank >= 0 &&
                (result.questionSnapshot == null || result.questionSnapshot.all(::isValidBackupQuestion))
        }) { "Invalid exam result data" }
        require(backup.reviewItems.all { it.packId.isNotBlank() && isValidBackupQuestion(it.question) }) { "Invalid review data" }
        require(backup.customPacks.map { it.id }.distinct().size == backup.customPacks.size)
        require(backup.customPacks.all { pack ->
            pack.id.startsWith("custom-") && pack.questions.isNotEmpty() &&
                pack.questions.size <= 1000 && pack.questions.map { it.id }.distinct().size == pack.questions.size &&
                pack.questions.all(::isValidBackupQuestion)
        }) { "Invalid custom exam data" }
        store.edit { prefs ->
            prefs[KEY_BOOKMARKS] = json.encodeToString(ListSerializer(String.serializer()), backup.bookmarks.distinct())
            prefs[KEY_RESULTS] = json.encodeToString(ListSerializer(ExamResult.serializer()), backup.results.take(100))
            prefs[KEY_REVIEW_ITEMS] = json.encodeToString(ListSerializer(com.parsaapps.nichmarket.data.analysis.ReviewItem.serializer()), backup.reviewItems.distinctBy { it.key })
            prefs[KEY_THEME] = backup.settings.theme.name
            prefs[KEY_LARGE_TEXT] = backup.settings.largeText
            prefs[KEY_AUTO_ADVANCE] = backup.settings.autoAdvance
            prefs[KEY_HIDE_TIMER] = backup.settings.hideTimer
            prefs[KEY_DAILY_GOAL] = backup.settings.dailyGoal.coerceIn(5, 100)
            prefs[KEY_REDUCE_MOTION] = backup.settings.reduceMotion
            if (backup.weeklyPlan != null) prefs[KEY_WEEKLY_PLAN] = json.encodeToString(WeeklyStudyPlan.serializer(), backup.weeklyPlan) else prefs.remove(KEY_WEEKLY_PLAN)
            prefs[KEY_CUSTOM_PACKS] = json.encodeToString(ListSerializer(QuestionPack.serializer()), backup.customPacks)
        }
    }
    suspend fun saveReviewItem(item: com.parsaapps.nichmarket.data.analysis.ReviewItem) {
        store.edit { prefs ->
            val serializer = ListSerializer(com.parsaapps.nichmarket.data.analysis.ReviewItem.serializer())
            val current = prefs[KEY_REVIEW_ITEMS]?.let { json.decodeFromString(serializer, it) } ?: emptyList()
            prefs[KEY_REVIEW_ITEMS] = json.encodeToString(serializer, current.filterNot { it.key == item.key } + item)
        }
    }

    suspend fun removeReviewItem(key: String) {
        store.edit { prefs ->
            val serializer = ListSerializer(com.parsaapps.nichmarket.data.analysis.ReviewItem.serializer())
            val current = prefs[KEY_REVIEW_ITEMS]?.let { json.decodeFromString(serializer, it) } ?: emptyList()
            prefs[KEY_REVIEW_ITEMS] = json.encodeToString(serializer, current.filterNot { it.key == key })
        }
    }

    suspend fun addPurchase(sku: String) {
        store.edit { prefs ->
            val current = prefs[KEY_PURCHASES]
                ?.let { json.decodeFromString(SetSerializer(String.serializer()), it) } ?: emptySet()
            prefs[KEY_PURCHASES] = json.encodeToString(SetSerializer(String.serializer()), current + sku)
        }
    }

    suspend fun addPurchases(skus: Set<String>) {
        store.edit { prefs ->
            val current = prefs[KEY_PURCHASES]
                ?.let { json.decodeFromString(SetSerializer(String.serializer()), it) } ?: emptySet()
            prefs[KEY_PURCHASES] = json.encodeToString(SetSerializer(String.serializer()), current + skus)
        }
    }

    suspend fun toggleBookmark(packId: String, questionId: Int, legacy: Boolean = false) {
        store.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]
                ?.let { json.decodeFromString(ListSerializer(String.serializer()), it) }
                ?: emptyList()
            val key = if (legacy) "$packId:$questionId" else bookmarkKey(packId, questionId)
            val updated = if (key in current) current - key else current + key
            prefs[KEY_BOOKMARKS] = json.encodeToString(ListSerializer(String.serializer()), updated)
        }
    }

    suspend fun addResult(result: ExamResult) {
        store.edit { prefs ->
            val current = prefs[KEY_RESULTS]
                ?.let { json.decodeFromString(ListSerializer(ExamResult.serializer()), it) }
                ?: emptyList()
            prefs[KEY_RESULTS] = json.encodeToString(
                ListSerializer(ExamResult.serializer()), listOf(result) + current.take(99)
            )
        }
    }

    suspend fun deleteResult(id: String) {
        store.edit { prefs ->
            val current = prefs[KEY_RESULTS]?.let { json.decodeFromString(ListSerializer(ExamResult.serializer()), it) } ?: emptyList()
            prefs[KEY_RESULTS] = json.encodeToString(ListSerializer(ExamResult.serializer()), current.filterNot { it.id == id })
        }
    }


    /** Bind local data to one account; never silently transfer it to another account. */
    suspend fun claimSyncOwner(userId: String): Boolean {
        if (userId.isBlank()) return false
        var allowed = false
        store.edit { prefs ->
            val owner = prefs[KEY_SYNC_OWNER]
            when {
                owner == null -> { prefs[KEY_SYNC_OWNER] = userId; allowed = true }
                owner == userId -> allowed = true
                else -> allowed = false
            }
        }
        return allowed
    }

    /** Cloud bookmarks are merged additively; deletions require tombstones and are not synced yet. */
    suspend fun mergeBookmarks(remote: Set<String>) {
        if (remote.isEmpty()) return
        store.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]
                ?.let { json.decodeFromString(ListSerializer(String.serializer()), it) } ?: emptyList()
            val merged = (current.toSet() + remote).filter(String::isNotBlank).distinct()
            prefs[KEY_BOOKMARKS] = json.encodeToString(ListSerializer(String.serializer()), merged)
        }
    }

    /** Exam history is append-only in cloud; merge by stable result ID. */
    suspend fun mergeResults(remote: List<ExamResult>) {
        if (remote.isEmpty()) return
        store.edit { prefs ->
            val current = prefs[KEY_RESULTS]
                ?.let { json.decodeFromString(ListSerializer(ExamResult.serializer()), it) } ?: emptyList()
            val merged = (current + remote).distinctBy { it.id }
                .sortedByDescending { it.date }.take(100)
            prefs[KEY_RESULTS] = json.encodeToString(ListSerializer(ExamResult.serializer()), merged)
        }
    }

    suspend fun clearResults() {
        store.edit { it.remove(KEY_RESULTS) }
    }
}
