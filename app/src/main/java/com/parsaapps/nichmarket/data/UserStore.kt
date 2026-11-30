package com.parsaapps.nichmarket.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.parsaapps.nichmarket.data.model.ExamResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "nich_market")

/**
 * ذخیره‌سازی محلی کاربر؛ آفلاین و مستقل از حساب کاربری.
 * داده خراب یا قدیمی نباید باعث کرش جریان DataStore شود.
 */
class UserStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val purchasesKey = stringPreferencesKey("purchased_skus")
    private val bookmarksKey = stringPreferencesKey("bookmarks")
    private val resultsKey = stringPreferencesKey("results")
    private val syncOwnerKey = stringPreferencesKey("sync_owner_user_id")

    val purchasedSkus: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        decode<Set<String>>(prefs[purchasesKey]).filter(String::isNotBlank).toSet()
    }

    val bookmarks: Flow<List<String>> = context.dataStore.data.map { prefs ->
        decode<List<String>>(prefs[bookmarksKey]).filter(String::isNotBlank).distinct()
    }

    val results: Flow<List<ExamResult>> = context.dataStore.data.map { prefs ->
        decode<List<ExamResult>>(prefs[resultsKey]).take(100)
    }

    private inline fun <reified T> decode(raw: String?): T {
        val value = raw ?: return defaultValue()
        return runCatching { json.decodeFromString<T>(value) }.getOrElse { defaultValue() }
    }

    @Suppress("UNCHECKED_CAST")
    private inline fun <reified T> defaultValue(): T = when (T::class) {
        Set::class -> emptySet<String>() as T
        List::class -> emptyList<Any>() as T
        else -> error("Unsupported DataStore value type: ${T::class}")
    }

    /** Prevents local data from one signed-in account being uploaded to another account. */
    suspend fun claimSyncOwner(userId: String): Boolean {
        if (userId.isBlank()) return false
        var allowed = false
        context.dataStore.edit { prefs ->
            val owner = prefs[syncOwnerKey]
            when {
                owner == null -> { prefs[syncOwnerKey] = userId; allowed = true }
                owner == userId -> allowed = true
                else -> allowed = false
            }
        }
        return allowed
    }

    suspend fun addPurchase(sku: String) {
        require(sku.isNotBlank()) { "SKU cannot be blank" }
        context.dataStore.edit { prefs ->
            val current = decode<Set<String>>(prefs[purchasesKey])
            prefs[purchasesKey] = json.encodeToString(current + sku)
        }
    }

    suspend fun setPurchases(skus: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[purchasesKey] = json.encodeToString(skus.filter(String::isNotBlank).toSet())
        }
    }

    suspend fun toggleBookmark(packId: String, questionId: Int) {
        require(packId.isNotBlank()) { "Pack ID cannot be blank" }
        context.dataStore.edit { prefs ->
            val current = decode<List<String>>(prefs[bookmarksKey])
            val key = "$packId:$questionId"
            val updated = if (key in current) current - key else current + key
            prefs[bookmarksKey] = json.encodeToString(updated.distinct())
        }
    }

    suspend fun addResult(result: ExamResult) {
        context.dataStore.edit { prefs ->
            val current = decode<List<ExamResult>>(prefs[resultsKey])
            prefs[resultsKey] = json.encodeToString((listOf(result) + current).take(100))
        }
    }

    suspend fun mergeBookmarks(remote: Set<String>) {
        if (remote.isEmpty()) return
        context.dataStore.edit { prefs ->
            val merged = decode<List<String>>(prefs[bookmarksKey]).toSet() + remote
            prefs[bookmarksKey] = json.encodeToString(merged.filter(String::isNotBlank).sorted())
        }
    }

    suspend fun mergeResults(remote: List<ExamResult>) {
        if (remote.isEmpty()) return
        context.dataStore.edit { prefs ->
            val merged = (decode<List<ExamResult>>(prefs[resultsKey]) + remote)
                .distinctBy { it.id }
                .sortedByDescending { it.date }
                .take(100)
            prefs[resultsKey] = json.encodeToString(merged)
        }
    }

    suspend fun clearResults() {
        context.dataStore.edit { prefs -> prefs.remove(resultsKey) }
    }
}
