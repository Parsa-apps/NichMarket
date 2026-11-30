package com.parsaapps.nichmarket.data

import android.content.Context
import android.util.Log
import com.parsaapps.nichmarket.BuildConfig
import com.parsaapps.nichmarket.data.model.Category
import com.parsaapps.nichmarket.data.model.QuestionPack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** بانک سؤال آفلاین با قابلیت دریافت نسخه‌های منتشرشده و اعتبارسنجی checksum. */
class QuestionRepository(private val context: Context) {
    @Serializable
    private data class Index(val files: List<String> = emptyList())

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val _categories = MutableStateFlow(loadCategories())
    val categoriesFlow: StateFlow<List<Category>> = _categories.asStateFlow()
    val categories: List<Category> get() = _categories.value
    val legacyCategories: List<Category> by lazy { loadCategories("questions_legacy", includeCache = false) }

    val allSkus: List<String>
        get() = categories.flatMap { category -> category.packages.mapNotNull { it.sku } }.distinct()

    fun findCategory(id: String): Category? = categories.firstOrNull { it.id == id }

    fun findPack(packId: String): QuestionPack? =
        categories.asSequence().flatMap { it.packages }.firstOrNull { it.id == packId }

    fun findLegacyPack(packId: String): QuestionPack? =
        legacyCategories.asSequence().flatMap { it.packages }.firstOrNull { it.id == packId }

    /**
     * آخرین نسخه‌های منتشرشده را می‌گیرد، SHA-256 را بررسی می‌کند و فقط فایل معتبر را cache می‌کند.
     * شکست شبکه یا checksum نامعتبر، محتوای محلی قبلی را حذف نمی‌کند.
     */
    suspend fun refreshPublishedBanks(): Int = withContext(Dispatchers.IO) {
        val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
        val anonKey = BuildConfig.SUPABASE_ANON_KEY
        if (!baseUrl.startsWith("https://") || anonKey.isBlank()) return@withContext 0

        var updated = 0
        try {
            val metadata = httpGet(
                "$baseUrl/rest/v1/question_bank_releases?select=bank_slug,version,checksum_sha256,storage_path&status=eq.published&order=published_at.desc",
                anonKey
            )
            val rows = JSONArray(metadata)
            val seenSlugs = mutableSetOf<String>()
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val slug = row.optString("bank_slug")
                if (slug.isBlank() || !seenSlugs.add(slug)) continue
                val path = row.optString("storage_path")
                val expected = row.optString("checksum_sha256").lowercase()
                if (path.isBlank() || expected.length != 64) continue

                val encodedPath = path.split('/').joinToString("/") {
                    URLEncoder.encode(it, Charsets.UTF_8.name()).replace("+", "%20")
                }
                val directory = File(context.filesDir, "question_cache").apply { mkdirs() }
                val target = File(directory, "$slug.json")
                if (target.exists() && sha256(target.readBytes()) == expected) continue

                val content = httpGet("$baseUrl/storage/v1/object/question-banks/$encodedPath", anonKey)
                val actual = sha256(content.toByteArray(Charsets.UTF_8))
                if (actual != expected) {
                    Log.w("NichMarketBank", "Checksum mismatch for $slug v${row.optInt("version")}")
                    continue
                }

                val category = runCatching { json.decodeFromString<Category>(content) }.getOrNull()
                    ?: continue
                if (category.id != slug || !isValid(category)) {
                    Log.w("NichMarketBank", "Invalid bank structure for $slug")
                    continue
                }
                val temporary = File(directory, "$slug.json.tmp")
                temporary.writeText(content, Charsets.UTF_8)
                if (!temporary.renameTo(target)) {
                    temporary.delete()
                    continue
                }
                updated++
            }
        } catch (error: Exception) {
            Log.w("NichMarketBank", "Remote bank refresh failed; local data remains available", error)
        }

        if (updated > 0) _categories.value = loadCategories()
        updated
    }

    private fun isValid(category: Category): Boolean {
        if (category.id.isBlank() || category.title.isBlank() || category.packages.isEmpty()) return false
        if (category.packages.map { it.id }.distinct().size != category.packages.size) return false
        return category.packages.all { pack ->
            pack.id.isNotBlank() && pack.questions.isNotEmpty() &&
                pack.questions.map { it.id }.distinct().size == pack.questions.size &&
                pack.questions.all { question ->
                    question.text.isNotBlank() && question.options.size == 4 &&
                        question.answerIndex in 0..3 && question.options.all(String::isNotBlank) &&
                        !question.explanation.isNullOrBlank()
                }
        }
    }

    private fun loadCategories(directory: String = "questions", includeCache: Boolean = true): List<Category> {
        val byId = linkedMapOf<String, Category>()
        try {
            val indexText = context.assets.open("$directory/index.json")
                .bufferedReader().use { it.readText() }
            val index = json.decodeFromString<Index>(indexText)
            index.files.forEach { file ->
                try {
                    val content = context.assets.open("$directory/$file")
                        .bufferedReader().use { it.readText() }
                    val category = sanitize(json.decodeFromString<Category>(content), file)
                    byId[category.id] = category
                } catch (error: Exception) {
                    Log.w("NichMarketBank", "Skipped invalid bundled bank: $file", error)
                }
            }
        } catch (error: Exception) {
            Log.e("NichMarketBank", "Could not read bundled question index", error)
        }

        if (includeCache) {
        val cache = File(context.filesDir, "question_cache")
        cache.listFiles { file -> file.isFile && file.extension == "json" }
            ?.forEach { file ->
                try {
                    val category = json.decodeFromString<Category>(file.readText(Charsets.UTF_8))
                    if (isValid(category)) byId[category.id] = category
                } catch (error: Exception) {
                    Log.w("NichMarketBank", "Skipped invalid cached bank: ${file.name}", error)
                }
            }
        }
        return byId.values.toList()
    }

    private fun sanitize(category: Category, file: String): Category {
        val cleanPackages = category.packages.map { pack ->
            val seenIds = mutableSetOf<Int>()
            val cleanQuestions = pack.questions.filter { question ->
                val valid = question.text.isNotBlank() && question.options.size == 4 &&
                    question.options.all(String::isNotBlank) && question.answerIndex in question.options.indices &&
                    !question.explanation.isNullOrBlank() && seenIds.add(question.id)
                if (!valid) Log.w("NichMarketBank", "Skipped invalid question in $file/${pack.id}: ${question.id}")
                valid
            }
            pack.copy(questions = cleanQuestions)
        }
        return category.copy(packages = cleanPackages)
    }

    private fun httpGet(url: String, anonKey: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("apikey", anonKey)
            // Legacy anon keys are JWTs; modern sb_publishable keys are not bearer JWTs.
            if (anonKey.startsWith("eyJ")) setRequestProperty("Authorization", "Bearer $anonKey")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val status = connection.responseCode
            if (status !in 200..299) throw IllegalStateException("HTTP $status")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
