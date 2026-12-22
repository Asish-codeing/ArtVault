package com.artvault.app

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.net.CookiePolicy

const val API_BASE = "https://artvault-backend-w0nl.onrender.com/"

data class LoginBody(val identity: String, val password: String)
data class PaymentSubmission(val username: String, val email: String, val password: String, val upiTransactionId: String)
data class PaymentRequestResult(val id: Long, val username: String, val email: String, val amount: String?, val status: String, val submittedAt: String?)
data class LoginResult(val message: String?, val username: String?, val role: String?)
data class CurrentUser(val userId: Long, val username: String)
data class Drawing(
    val id: Long, val title: String, val description: String?, val imageUrl: String,
    val ownerUserId: Long, val artistUsername: String?, val uploadedAt: String?
)
data class CommentItem(
    val id: Long, val drawingId: Long, val userId: Long,
    val commentText: String, val createdAt: String?
)
data class CommentBody(val commentText: String)
data class LikeStatus(val count: Long, val liked: Boolean)
data class AdminUser(
    val id: Long, val username: String, val email: String,
    val role: String, val createdAt: String?
)
data class AdminStatus(val isAdmin: Boolean)
data class MessageResult(val message: String?)

private data class SavedCookie(
    val name: String, val value: String, val domain: String, val path: String,
    val expiresAt: Long, val secure: Boolean, val httpOnly: Boolean, val hostOnly: Boolean
)

private class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs = context.getSharedPreferences("artvault_http_cookies", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val type = object : TypeToken<List<SavedCookie>>() {}.type
    private val lock = Any()

    private fun read(): MutableList<SavedCookie> =
        runCatching { gson.fromJson<List<SavedCookie>>(prefs.getString("cookies", "[]"), type)?.toMutableList() }
            .getOrNull() ?: mutableListOf()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) = synchronized(lock) {
        val now = System.currentTimeMillis()
        val saved = read()
        cookies.forEach { cookie ->
            saved.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            if (cookie.expiresAt > now) {
                saved.add(SavedCookie(cookie.name, cookie.value, cookie.domain, cookie.path,
                    cookie.expiresAt, cookie.secure, cookie.httpOnly, cookie.hostOnly))
            }
        }
        prefs.edit().putString("cookies", gson.toJson(saved)).apply()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        val now = System.currentTimeMillis()
        val saved = read()
        val valid = saved.filter { it.expiresAt > now }
        if (valid.size != saved.size) prefs.edit().putString("cookies", gson.toJson(valid)).apply()
        valid.mapNotNull { item ->
            runCatching {
                val builder = Cookie.Builder().name(item.name).value(item.value)
                if (item.hostOnly) builder.hostOnlyDomain(item.domain) else builder.domain(item.domain)
                builder.path(item.path).expiresAt(item.expiresAt)
                if (item.secure) builder.secure()
                if (item.httpOnly) builder.httpOnly()
                builder.build()
            }.getOrNull()
        }.filter { it.matches(url) }
    }
}

interface ArtVaultApi {
    @POST("api/payments/request")
    suspend fun submitPaymentRequest(@Body body: PaymentSubmission): PaymentRequestResult
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginBody): LoginResult
    @GET("api/auth/me")
    suspend fun me(): CurrentUser
    @POST("api/auth/logout")
    suspend fun logout(): MessageResult
    @GET("api/drawings")
    suspend fun drawings(): List<Drawing>
    @Multipart
    @POST("api/drawings/upload")
    suspend fun upload(
        @Part("title") title: okhttp3.RequestBody,
        @Part("description") description: okhttp3.RequestBody,
        @Part file: MultipartBody.Part
    ): MessageResult
    @GET("api/comments/{drawingId}")
    suspend fun comments(@Path("drawingId") drawingId: Long): List<CommentItem>
    @POST("api/comments/{drawingId}")
    suspend fun addComment(@Path("drawingId") drawingId: Long, @Body body: CommentBody): MessageResult
    @GET("api/likes/{drawingId}")
    suspend fun likeStatus(@Path("drawingId") drawingId: Long): LikeStatus
    @POST("api/likes/{drawingId}")
    suspend fun toggleLike(@Path("drawingId") drawingId: Long): LikeStatus
    @GET("api/admin/status")
    suspend fun adminStatus(): AdminStatus
    @GET("api/admin/users")
    suspend fun adminUsers(): List<AdminUser>
}

object ApiClient {
    @Volatile private var instance: ArtVaultApi? = null
    fun get(context: Context): ArtVaultApi = instance ?: synchronized(this) {
        instance ?: build(context.applicationContext).also { instance = it }
    }
    private fun build(context: Context): ArtVaultApi {
        val client = OkHttpClient.Builder().cookieJar(PersistentCookieJar(context)).build()
        return Retrofit.Builder().baseUrl(API_BASE).client(client)
            .addConverterFactory(GsonConverterFactory.create()).build()
            .create(ArtVaultApi::class.java)
    }
}

fun String.asPlainRequestBody() = toRequestBody("text/plain".toMediaType())
