package com.parsaapps.nichmarket.sync

import com.parsaapps.nichmarket.BuildConfig
import com.parsaapps.nichmarket.auth.SupabaseAuthRepository
import com.parsaapps.nichmarket.data.UserStore
import com.parsaapps.nichmarket.data.model.ExamResult
import com.parsaapps.nichmarket.data.model.bookmarkKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class SyncResult(val success: Boolean, val message: String, val bookmarks: Int = 0, val attempts: Int = 0)

/**
 * همگام‌سازی افزایشی: بوکمارک‌ها به‌صورت اجتماع و کارنامه‌ها به‌صورت append-only.
 * برای حذف همگام‌شده و حل تعارض ویرایش‌ها به tombstone/version نیاز است و در این مرحله ادعا نمی‌شود.
 */
class SupabaseSyncRepository(
    private val auth: SupabaseAuthRepository,
    private val userStore: UserStore
) {
    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anonKey = BuildConfig.SUPABASE_ANON_KEY

    suspend fun sync(): SyncResult = withContext(Dispatchers.IO) {
        if (!baseUrl.startsWith("https://") || anonKey.isBlank()) {
            return@withContext SyncResult(false, "اتصال حساب پارسا اپس هنوز آماده نیست.")
        }
        val session = auth.currentSession()
            ?: return@withContext SyncResult(false, "ابتدا وارد حساب کاربری شوید.")
        if (!userStore.claimSyncOwner(session.userId)) {
            return@withContext SyncResult(
                false,
                "اطلاعات محلی قبلاً به حساب دیگری متصل شده است؛ برای جلوگیری از انتقال اطلاعات بین حساب‌ها، همگام‌سازی متوقف شد."
            )
        }
        try {
            val remoteBookmarks = readBookmarks(session.accessToken, session.userId)
            val remoteAttempts = readAttempts(session.accessToken, session.userId)
            userStore.mergeBookmarks(remoteBookmarks)
            userStore.mergeResults(remoteAttempts)

            val allBookmarks = userStore.bookmarks.first().toSet()
            val allAttempts = userStore.results.first()
            writeBookmarks(session.accessToken, session.userId, allBookmarks)
            writeAttempts(session.accessToken, session.userId, allAttempts)
            SyncResult(true, "همگام‌سازی انجام شد.", allBookmarks.size, allAttempts.size)
        } catch (error: Exception) {
            SyncResult(false, "همگام‌سازی ناموفق بود. اتصال اینترنت را بررسی کنید و دوباره تلاش کنید.")
        }
    }

    private fun readBookmarks(token: String, userId: String): Set<String> {
        val rows = request(
            "GET",
            "/rest/v1/bookmarks?select=pack_id,question_id&user_id=eq.$userId",
            token
        ) as? JSONArray ?: JSONArray()
        return buildSet {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(bookmarkKey(row.getString("pack_id"), row.getInt("question_id")))
            }
        }
    }

    private fun readAttempts(token: String, userId: String): List<ExamResult> {
        val rows = request(
            "GET",
            "/rest/v1/exam_attempts?select=*&user_id=eq.$userId&order=completed_at.desc&limit=100",
            token
        ) as? JSONArray ?: JSONArray()
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val answersObject = row.optJSONObject("answers") ?: JSONObject()
                val answers = buildMap {
                    val keys = answersObject.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        key.toIntOrNull()?.let { put(it, answersObject.optInt(key)) }
                    }
                }
                add(
                    ExamResult(
                        id = row.getString("id"),
                        packId = row.getString("pack_id"),
                        packTitle = row.getString("pack_title"),
                        date = row.getLong("completed_at"),
                        correct = row.getInt("correct_count"),
                        wrong = row.getInt("wrong_count"),
                        blank = row.getInt("blank_count"),
                        total = row.getInt("total_count"),
                        spentSeconds = row.getInt("spent_seconds"),
                        answers = answers
                    )
                )
            }
        }
    }

    private fun writeBookmarks(token: String, userId: String, bookmarks: Set<String>) {
        if (bookmarks.isEmpty()) return
        val rows = JSONArray()
        bookmarks.forEach { key ->
            val normalized = key.removePrefix("v2:")
            val separator = normalized.lastIndexOf(':')
            if (separator > 0) {
                val questionId = normalized.substring(separator + 1).toIntOrNull() ?: return@forEach
                val packId = normalized.substring(0, separator)
                if (packId.isNotBlank()) rows.put(
                    JSONObject()
                        .put("user_id", userId)
                        .put("pack_id", packId)
                        .put("question_id", questionId)
                )
            }
        }
        if (rows.length() > 0) {
            request(
                "POST",
                "/rest/v1/bookmarks?on_conflict=user_id,pack_id,question_id",
                token,
                rows,
                "resolution=ignore-duplicates,return=minimal"
            )
        }
    }

    private fun writeAttempts(token: String, userId: String, attempts: List<ExamResult>) {
        if (attempts.isEmpty()) return
        val rows = JSONArray()
        attempts.forEach { result ->
            val answers = JSONObject()
            result.answers.forEach { (questionId, option) -> answers.put(questionId.toString(), option) }
            rows.put(
                JSONObject()
                    .put("id", result.id)
                    .put("user_id", userId)
                    .put("pack_id", result.packId)
                    .put("pack_title", result.packTitle)
                    .put("completed_at", result.date)
                    .put("correct_count", result.correct)
                    .put("wrong_count", result.wrong)
                    .put("blank_count", result.blank)
                    .put("total_count", result.total)
                    .put("spent_seconds", result.spentSeconds)
                    .put("answers", answers)
            )
        }
        request("POST", "/rest/v1/exam_attempts?on_conflict=id", token, rows,
            "resolution=ignore-duplicates,return=minimal")
    }

    private fun request(
        method: String,
        path: String,
        token: String,
        body: Any? = null,
        prefer: String? = null
    ): Any? {
        val connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("apikey", anonKey)
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (prefer != null) setRequestProperty("Prefer", prefer)
            }
        }
        return try {
            if (body != null) {
                val bytes = body.toString().toByteArray(Charsets.UTF_8)
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = runCatching { JSONObject(raw).optString("message") }.getOrNull()
                throw IOException(detail?.takeIf(String::isNotBlank) ?: "خطای همگام‌سازی ($status)")
            }
            when {
                raw.isBlank() -> null
                raw.trimStart().startsWith("[") -> JSONArray(raw)
                raw.trimStart().startsWith("{") -> JSONObject(raw)
                else -> raw
            }
        } finally {
            connection.disconnect()
        }
    }
}
