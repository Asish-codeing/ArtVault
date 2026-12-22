package com.artvault.app

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.JavaNetCookieJar
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import java.net.CookiePolicy
import java.net.CookieManager as JavaCookieManager

const val API_BASE = "https://artvault-production-428cc489.up.railway.app/"

data class LoginBody(val identity: String, val password: String)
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

interface ArtVaultApi {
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
        instance ?: build().also { instance = it }
    }
    private fun build(): ArtVaultApi {
        val cookieManager = JavaCookieManager().apply { setCookiePolicy(CookiePolicy.ACCEPT_ALL) }
        val client = OkHttpClient.Builder().cookieJar(JavaNetCookieJar(cookieManager)).build()
        return Retrofit.Builder().baseUrl(API_BASE).client(client)
            .addConverterFactory(GsonConverterFactory.create()).build()
            .create(ArtVaultApi::class.java)
    }
}

fun String.asPlainRequestBody() = toRequestBody("text/plain".toMediaType())
