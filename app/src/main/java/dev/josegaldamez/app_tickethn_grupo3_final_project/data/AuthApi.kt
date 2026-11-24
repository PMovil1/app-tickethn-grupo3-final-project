package dev.josegaldamez.app_tickethn_grupo3_final_project.data

import android.graphics.Bitmap
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Streaming

internal data class AuthSession(
    val email: String,
    val fullName: String?,
    val accessToken: String,
    val refreshToken: String,
    val roles: Set<String>?
)

internal class AuthApiException(val status: Int, val code: String?) : Exception()

internal const val ORGANIZER_ROLE = "ORGANIZADOR"
internal const val VALIDATOR_ROLE = "VALIDADOR"

internal const val TICKET_HN_API_URL =
    "https://api-tickethn-grupo3-final-project-337965348211.us-central1.run.app/api/"

private val gson = Gson()

internal object AuthApi {
    private val service = Retrofit.Builder()
        .baseUrl(TICKET_HN_API_URL)
        .client(OkHttpClient.Builder().retryOnConnectionFailure(false).build())
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()
        .create(AuthService::class.java)

    suspend fun register(name: String, email: String, password: String) {
        service.register(RegisterRequest(name, email, password)).requireSuccess()
    }

    suspend fun verifyEmail(email: String, code: String) {
        service.verifyEmail(VerifyEmailRequest(email, code)).requireSuccess()
    }

    suspend fun resendVerification(email: String) {
        service.resendVerification(EmailRequest(email)).requireSuccess()
    }

    suspend fun login(email: String, password: String): AuthSession =
        readSession { service.login(LoginRequest(email, password)) }

    suspend fun refresh(refreshToken: String): AuthSession =
        readSession { service.refresh(RefreshRequest(refreshToken)) }

    suspend fun readAvatar(accessToken: String): Bitmap? {
        val response = service.readAvatar("Bearer $accessToken")
        response.requireSuccess()
        if (response.code() == 204) return null
        val body = response.body() ?: throw IOException("Profile photo is missing")
        return body.use {
            withContext(Dispatchers.IO) {
                val source = it.source()
                if (source.request(MAX_AVATAR_BYTES.toLong() + 1)) throw IOException("Profile photo is too large")
                decodeProfilePhoto(source.readByteArray())
            }
        }
    }

    suspend fun replaceAvatar(accessToken: String, jpeg: ByteArray) {
        val body = RequestBody.create(MediaType.parse("image/jpeg"), jpeg)
        service.replaceAvatar("Bearer $accessToken", body).requireSuccess()
    }

    suspend fun readRoles(accessToken: String): Set<String> {
        val response = try {
            service.me("Bearer $accessToken")
        } catch (error: JsonParseException) {
            throw IOException("Invalid profile response", error)
        }
        response.requireSuccess()
        return response.body()?.roles?.toSet() ?: throw IOException("Missing account roles")
    }

    suspend fun logout(session: AuthSession) {
        service.logout("Bearer ${session.accessToken}", RefreshRequest(session.refreshToken)).requireSuccess()
    }

    private suspend fun readSession(call: suspend () -> Response<SessionResponse>): AuthSession {
        val response = try {
            call()
        } catch (error: JsonParseException) {
            throw IOException("Invalid authentication response", error)
        }
        response.requireSuccess()
        val body = response.body()
        val email = body?.user?.email
        val fullName = body?.user?.fullName?.trim()?.takeIf { it.isNotEmpty() }
        val accessToken = body?.accessToken
        val refreshToken = body?.refreshToken
        if (email.isNullOrBlank() || accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
            throw IOException("Incomplete authentication response")
        }
        return AuthSession(email, fullName, accessToken, refreshToken, body?.user?.roles?.toSet())
    }
}

internal fun Response<*>.requireSuccess() {
    if (isSuccessful) return
    val errorCode = try {
        errorBody()?.charStream()?.use { gson.fromJson(it, ErrorResponse::class.java)?.error?.code }
    } catch (_: JsonParseException) {
        null
    }
    throw AuthApiException(code(), errorCode)
}

private interface AuthService {
    @GET("auth/me")
    suspend fun me(@Header("Authorization") authorization: String): Response<SessionUser>

    @Streaming
    @GET("auth/me/avatar")
    suspend fun readAvatar(@Header("Authorization") authorization: String): Response<ResponseBody>

    @PUT("auth/me/avatar")
    suspend fun replaceAvatar(@Header("Authorization") authorization: String, @Body body: RequestBody): Response<Unit>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): Response<Unit>

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): Response<SessionResponse>

    @POST("auth/verify-email")
    suspend fun verifyEmail(@Body body: VerifyEmailRequest): Response<Unit>

    @POST("auth/resend-verification")
    suspend fun resendVerification(@Body body: EmailRequest): Response<Unit>

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): Response<SessionResponse>

    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") authorization: String, @Body body: RefreshRequest): Response<Unit>
}

private class RegisterRequest(@SerializedName("full_name") val name: String, val email: String, val password: String)
private class LoginRequest(val email: String, val password: String)
private class VerifyEmailRequest(val email: String, val code: String)
private class EmailRequest(val email: String)
private class RefreshRequest(@SerializedName("refresh_token") val refreshToken: String)
private class SessionResponse(
    @SerializedName("access_token") val accessToken: String?,
    @SerializedName("refresh_token") val refreshToken: String?,
    val user: SessionUser?
)
private class SessionUser(
    val email: String?,
    @SerializedName("full_name") val fullName: String?,
    val roles: List<String>?
)
private class ErrorResponse(val error: ErrorDetail?)
private class ErrorDetail(val code: String?)
