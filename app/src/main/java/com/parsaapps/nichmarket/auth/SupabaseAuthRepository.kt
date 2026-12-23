package com.parsaapps.nichmarket.auth

import com.parsaapps.nichmarket.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class AuthOperationResult(val session: AuthSession? = null, val message: String, val success: Boolean)

/** Supabase Auth REST client. The public anon key is not a secret; service_role is never used here. */
class SupabaseAuthRepository(
    private val sessions: SecureSessionStore
) {
    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anonKey = BuildConfig.SUPABASE_ANON_KEY

    val isConfigured: Boolean
        get() = baseUrl.startsWith("https://") && anonKey.isNotBlank()

    suspend fun signUp(email: String, password: String, displayName: String): AuthOperationResult =
        requestAuth(
            "/auth/v1/signup",
            JSONObject()
                .put("email", normalizeEmail(email))
                .put("password", password)
                .put("data", JSONObject().put("display_name", displayName.trim()))
        )

    suspend fun signIn(email: String, password: String): AuthOperationResult =
        requestAuth(
            "/auth/v1/token?grant_type=password",
            JSONObject().put("email", normalizeEmail(email)).put("password", password)
        )

    suspend fun recoverPassword(email: String): AuthOperationResult = withContext(Dispatchers.IO) {
        if (!isConfigured) {
            return@withContext AuthOperationResult(message = "اتصال حساب پارسا اپس هنوز آماده نیست.", success = false)
        }
        if (!email.contains("@")) {
            return@withContext AuthOperationResult(message = "ایمیل معتبر وارد کنید.", success = false)
        }
        try {
            request("/auth/v1/recover", JSONObject().put("email", normalizeEmail(email)))
            AuthOperationResult(message = "اگر حسابی با این ایمیل وجود داشته باشد، لینک بازیابی ارسال می‌شود.", success = true)
        } catch (error: Exception) {
            AuthOperationResult(message = friendlyMessage(error), success = false)
        }
    }

    suspend fun signOut(): AuthOperationResult {
        val session = sessions.read()
        if (session != null && isConfigured) {
            runCatching { request("/auth/v1/logout", JSONObject(), session.accessToken) }
        }
        sessions.clear()
        return AuthOperationResult(message = "از حساب خارج شدید.", success = true)
    }

    suspend fun currentSession(): AuthSession? = withContext(Dispatchers.IO) {
        val session = sessions.read() ?: return@withContext null
        if (session.expiresAtEpochSeconds > System.currentTimeMillis() / 1000 + 60) {
            return@withContext session
        }
        if (!isConfigured || session.refreshToken.isBlank()) {
            sessions.clear()
            return@withContext null
        }
        runCatching {
            val body = JSONObject().put("refresh_token", session.refreshToken)
            val response = request("/auth/v1/token?grant_type=refresh_token", body)
            val refreshed = response.toSession(session.email)
            sessions.write(refreshed)
            refreshed
        }.getOrElse {
            sessions.clear()
            null
        }
    }

    private suspend fun requestAuth(path: String, body: JSONObject): AuthOperationResult =
        withContext(Dispatchers.IO) {
            if (!isConfigured) {
                return@withContext AuthOperationResult(
                    message = "اتصال حساب پارسا اپس موقتاً در دسترس نیست. لطفاً بعداً دوباره تلاش کنید.",
                    success = false
                )
            }
            val normalizedEmail = normalizeEmail(body.optString("email"))
            if (!normalizedEmail.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) ||
                body.optString("password").length < 8
            ) {
                return@withContext AuthOperationResult(
                    message = "ایمیل معتبر و رمز عبور حداقل ۸ کاراکتری وارد کنید.",
                    success = false
                )
            }
            body.put("email", normalizedEmail)
            try {
                val response = request(path, body)
                if (path == "/auth/v1/signup") {
                    // Supabase intentionally returns an obfuscated user for an existing,
                    // confirmed email when email confirmations are enabled. An empty
                    // identities array means no new account was created.
                    val user = response.optJSONObject("user") ?: response
                    val identities = user.optJSONArray("identities")
                    if (identities != null && identities.length() == 0) {
                        return@withContext AuthOperationResult(
                            message = "این ایمیل قبلاً ثبت‌نام و تأیید شده است. به‌جای ساخت حساب جدید وارد شوید یا از بازیابی رمز عبور استفاده کنید.",
                            success = false
                        )
                    }
                }
                val session = if (response.has("access_token")) response.toSession(body.optString("email")) else null
                if (session != null) sessions.write(session)
                AuthOperationResult(
                    session = session,
                    message = if (session != null) "ثبت‌نام و ورود با موفقیت انجام شد."
                    else "درخواست ثبت‌نام دریافت شد. اگر این ایمیل قبلاً حساب تأییدنشده داشته باشد، ممکن است لینک تأیید دوباره ارسال شود؛ صندوق ایمیل را بررسی کنید.",
                    success = true
                )
            } catch (error: Exception) {
                AuthOperationResult(message = friendlyMessage(error), success = false)
            }
        }

    private fun normalizeEmail(email: String): String = email.trim().lowercase(Locale.ROOT)

    private fun JSONObject.toSession(fallbackEmail: String): AuthSession {
        val user = optJSONObject("user") ?: this
        val expiresIn = optLong("expires_in", 3600L)
        return AuthSession(
            accessToken = getString("access_token"),
            refreshToken = optString("refresh_token"),
            expiresAtEpochSeconds = System.currentTimeMillis() / 1000 + expiresIn,
            userId = user.optString("id"),
            email = user.optString("email", fallbackEmail)
        )
    }

    private fun request(path: String, body: JSONObject, bearer: String? = null): JSONObject {
        if (!isConfigured) throw IOException("Backend is not configured")
        val connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("apikey", anonKey)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (bearer != null) setRequestProperty("Authorization", "Bearer $bearer")
        }
        return try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val parsed = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (status !in 200..299) {
                throw IOException(parsed.optString("msg").ifBlank {
                    parsed.optString("message").ifBlank {
                        parsed.optString("error_description").ifBlank {
                        parsed.optString("error").ifBlank {
                            parsed.optString("code").ifBlank { "خطای ارتباط با سرور ($status)" }
                        }
                    }
                    }
                })
            }
            parsed
        } finally {
            connection.disconnect()
        }
    }

    private fun friendlyMessage(error: Exception): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("Invalid login credentials", true) -> "ایمیل یا رمز عبور اشتباه است."
            message.contains("User already registered", true) || message.contains("email_exists", true) ||
                message.contains("user_already_exists", true) -> "این ایمیل قبلاً ثبت‌نام کرده است. وارد شوید یا رمز عبور را بازیابی کنید."
            message.contains("Email not confirmed", true) -> "ابتدا ایمیل خود را تأیید کنید."
            message.contains("Unable to resolve host", true) -> "اتصال اینترنت برقرار نیست."
            message.contains("signup_disabled", true) || message.contains("Signups not allowed", true) -> "ثبت‌نام فعلاً در دسترس نیست. لطفاً بعداً دوباره تلاش کنید."
            message.contains("over_email_send_rate_limit", true) || message.contains("rate limit", true) -> "تعداد درخواست‌ها زیاد است. چند دقیقه دیگر دوباره تلاش کنید."
            message.contains("weak_password", true) -> "رمز عبور قوی‌تری انتخاب کنید."
            else -> "ارتباط با حساب پارسا اپس برقرار نشد. دوباره تلاش کنید."
        }
    }
}
